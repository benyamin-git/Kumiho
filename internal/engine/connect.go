package engine

import (
	"context"
	"errors"
	"fmt"
	"io"
	"math/rand/v2"
	"net"
	"net/http"
	"net/url"
	"reflect"
	"strings"
	"sync"
	"time"

	"github.com/benyamin-git/kumiho/internal/api"
	"github.com/benyamin-git/kumiho/internal/dns"
	"github.com/benyamin-git/kumiho/internal/fxa"
	"github.com/benyamin-git/kumiho/internal/guardian"
	"github.com/benyamin-git/kumiho/internal/httpproxy"
	"github.com/benyamin-git/kumiho/internal/logging"
	"github.com/benyamin-git/kumiho/internal/platform"
	"github.com/benyamin-git/kumiho/internal/relay"
	"github.com/benyamin-git/kumiho/internal/serverlist"
	"github.com/benyamin-git/kumiho/internal/settings"
	"github.com/benyamin-git/kumiho/internal/socks"
	"github.com/benyamin-git/kumiho/internal/tlsplit"
	"github.com/benyamin-git/kumiho/internal/tun"
	"github.com/benyamin-git/kumiho/internal/upstream"
)

// upstreamSession is the data-plane surface the engine uses; the concrete
// *upstream.Session implements it (and tests substitute fakes).
type upstreamSession interface {
	OpenStream(ctx context.Context, host string, port int) (net.Conn, error)
	Totals() (up, down int64)
	IsConnected() bool
	Close() error
}

// defaultDialUpstream normalizes a failed dial to a nil interface. Returning
// upstream.Dial's typed nil *Session directly would wrap it in a non-nil
// upstreamSession, defeating Connect's nil check and handing a nil session to
// the data path.
func defaultDialUpstream(ctx context.Context, opts upstream.Options) (upstreamSession, error) {
	sess, err := upstream.Dial(ctx, opts)
	if err != nil {
		return nil, err
	}
	if sess == nil {
		return nil, errors.New("upstream: dial returned a nil session")
	}
	return sess, nil
}

// isNilSession reports whether sess is nil or a typed-nil pointer. A typed
// nil stored in the interface is not equal to nil; a dialer must never be
// allowed to turn a failed connect into a data path over a nil session.
func isNilSession(sess upstreamSession) bool {
	if sess == nil {
		return true
	}
	v := reflect.ValueOf(sess)
	return v.Kind() == reflect.Ptr && v.IsNil()
}

// fatalError stops the tunnel until user action (quota, token).
type fatalError struct{ msg string }

func (e *fatalError) Error() string { return e.msg }

// isEdgeBlocked reports whether the VPN edge refused the CONNECT with 451.
// This is a data-path refusal: the control-plane relay cannot fix it.
func isEdgeBlocked(err error) bool {
	var rejected *upstream.ConnectRejected
	return errors.As(err, &rejected) && rejected.Status == http.StatusUnavailableForLegalReasons
}

// Dial retry backoff for the initial connect sequence (PLAN.md §2.4); vars
// so tests can compress it.
var (
	dialRetryBackoffMin = 2 * time.Second
	dialRetryBackoffMax = 8 * time.Second
)

// DNS constructors are variables so tests can assert that one resolver (and
// therefore one cache and suppression map) is shared by the DNS listener and
// the SOCKS UDP relay.
var (
	newDNSResolver = dns.NewResolver
	newDNSListener = dns.NewWithResolver
)

// Connect brings up the tunnel (PLAN.md §12): access token → Guardian pass →
// HTTP/2 session; full mode adds TUN + netstack + netcfg + DNS, proxy-only
// mode starts just the local SOCKS5 listener.
func (c *Controller) Connect(ctx context.Context, req api.ConnectPayload) error {
	c.mu.Lock()
	if c.session != nil || c.state == StateConnecting {
		c.mu.Unlock()
		return &api.RemoteError{Code: api.CodeBadRequest, Message: "already connected; disconnect first"}
	}
	if c.tokens == nil {
		c.mu.Unlock()
		return &api.RemoteError{Code: api.CodeNotAuthenticated, Message: "sign in first (kumiho login)"}
	}
	c.setStateLocked(StateConnecting)
	c.connectGen++
	gen := c.connectGen
	c.mu.Unlock()
	c.notify()

	if err := c.selectAccount(ctx); err != nil {
		if re := c.regionBlocked(err); re != nil {
			err = re
		}
		c.connectFailed(gen, err)
		return err
	}
	if err := c.EnsureFreshToken(ctx); err != nil {
		c.connectFailed(gen, fmt.Errorf("refresh access token: %w", err))
		if re := c.regionBlocked(err); re != nil {
			return re
		}
		return err
	}

	// A prepared or recently fetched pass covers a restart within its
	// lifetime. Resolve the server list from the disk cache in that window:
	// the bootstrap data was refreshed by prepare, so a blocked refresh must
	// not defeat the pass we already hold.
	pass := c.cachedPass()

	countries, err := c.Locations(ctx, false)
	if err != nil {
		if pass != nil {
			if cached, ferr := c.diskCacheFallback(err); ferr == nil {
				countries = cached
				c.mu.Lock()
				c.locations = cached
				c.mu.Unlock()
				err = nil
			}
		}
		if err != nil {
			c.connectFailed(gen, err)
			return err
		}
	}
	if req.Fastest {
		fastest, ferr := c.fastestCandidate(countries)
		if ferr != nil {
			c.connectFailed(gen, ferr)
			return ferr
		}
		req.LocationCode = fastest.CountryCode
		req.CityCode = fastest.CityCode
		req.Server = fastest.Address()
	}
	cand, err := resolveCandidate(countries, req, c.store.State())
	if err != nil {
		c.connectFailed(gen, err)
		return err
	}

	if pass == nil {
		pass, err = c.acquirePass(ctx)
		if err != nil {
			err = c.mapPassError(err)
			c.connectFailed(gen, err)
			return err
		}
	}

	// Initial dial: up to 4 attempts with full-jitter backoff, alternating
	// edges — same city, then same country (PLAN.md §2.4).
	sequence := append([]serverlist.Candidate{cand}, serverlist.AlternateCandidates(countries, cand, 3)...)
	var sess upstreamSession
	var lastErr error
	for attempt := 1; attempt <= 4; attempt++ {
		next := sequence[(attempt-1)%len(sequence)]
		opts, optErr := c.upstreamOptions(ctx, next, c.passFor(pass))
		if optErr != nil {
			// A proxy misconfiguration cannot heal by retrying; surface it
			// without burning attempts or backing off.
			lastErr = optErr
			break
		}
		sess, err = c.dialUpstream(ctx, opts)
		if err == nil {
			cand = next
			break
		}
		lastErr = err
		if isEdgeBlocked(err) {
			// A 451 is a regional refusal of the data path, not a flaky
			// edge: do not try alternates or count the server as failed.
			break
		}
		if c.routeProbe() {
			c.noteServerFailure(next.Address())
		}
		if ctx.Err() != nil {
			break
		}
		if attempt < 4 {
			backoff := dialRetryBackoffMin + time.Duration(rand.Int64N(int64(dialRetryBackoffMax-dialRetryBackoffMin)))
			c.log.Logf(logging.Warn, "tunnel", "dial %s attempt %d/4 failed: %v (retrying in %s)",
				next.Address(), attempt, err, backoff.Round(time.Millisecond))
			select {
			case <-time.After(backoff):
			case <-ctx.Done():
			}
		}
	}
	if isNilSession(sess) {
		if isEdgeBlocked(lastErr) {
			re := &api.RemoteError{Code: api.CodeRegionBlocked, Message: edgeBlockedMessage}
			c.connectFailed(gen, re)
			return re
		}
		if lastErr == nil {
			lastErr = errors.New("upstream: dial returned a nil session")
		}
		err = fmt.Errorf("connect %s: %w", cand.Address(), lastErr)
		c.connectFailed(gen, err)
		return err
	}
	c.clearServerFailures(cand.Address())
	c.log.Logf(logging.Info, "tunnel", "edge session up (%s); starting the data path", cand.Address())
	c.rememberEdgePeer(cand.Host, sess)

	if err := c.store.UpdateState(func(s *settings.State) {
		s.SelectedLocation = cand.CountryCode
		s.SelectedCity = cand.CityCode
		s.SelectedServer = cand.Address()
	}); err != nil {
		c.log.Logf(logging.Warn, "tunnel", "could not persist the selection: %v", err)
	}

	// Publish the session before the data path starts: DNS, SOCKS and the TUN
	// engine dial through it live, and a later watchdog redial swaps it in
	// place (PLAN.md §4.2).
	c.mu.Lock()
	if !c.connectAttemptLiveLocked(gen) {
		// A disconnect landed while we were dialing, or a newer attempt owns
		// the state machine; abandon this session.
		c.mu.Unlock()
		_ = sess.Close()
		return errors.New("connect was cancelled by a disconnect")
	}
	c.session = sess
	c.cand = cand
	c.proxyOnly = req.ProxyOnly
	c.mu.Unlock()

	res, err := c.startTunnel(ctx, req.ProxyOnly)
	if err != nil {
		c.mu.Lock()
		if c.session == sess {
			c.session = nil
		}
		c.mu.Unlock()
		_ = sess.Close()
		c.connectFailed(gen, err)
		return err
	}

	stop := make(chan struct{})
	c.mu.Lock()
	if !c.connectAttemptLiveLocked(gen) {
		// A disconnect landed while the data path was starting.
		c.mu.Unlock()
		res.Close()
		_ = sess.Close()
		c.mu.Lock()
		if c.session == sess {
			c.session = nil
		}
		c.mu.Unlock()
		return errors.New("connect was cancelled by a disconnect")
	}
	c.resources = res
	c.socksSrv = res.socks
	c.pass = pass
	c.quota = quotaFromPass(pass)
	c.exitIP, c.exitCountry = "", ""
	c.metricsStop = stop
	c.authRejected = false
	if req.ProxyOnly {
		c.setStateLocked(StateProxyOnly)
	} else {
		c.setStateLocked(StateConnected)
	}
	c.mu.Unlock()

	socksAddr := res.socks.Addr()
	mode := "full tunnel"
	if req.ProxyOnly {
		mode = "proxy-only"
	}
	c.log.Logf(logging.Info, "tunnel", "connected via %s (%s/%s, %s; SOCKS5 on %s)",
		cand.Address(), cand.CountryCode, cand.CityCode, mode, socksAddr)
	c.notify()

	c.mu.Lock()
	connected := c.state == StateConnected || c.state == StateProxyOnly
	c.mu.Unlock()
	if connected {
		c.recordRecent(cand)
	}

	cfg := c.store.EffectiveConfig()
	c.startMetrics(stop)
	c.startPassRenewal(stop, pass)
	c.startQuotaPoll(stop)
	c.startWatchdog(stop)
	if cfg.ExitCheck && c.exitCheckURL != "" {
		go c.exitCheck(stop, socksAddr.String(), cand.CountryCode)
	}
	return nil
}

// tunnelResources owns every teardown step of one connection attempt.
type tunnelResources struct {
	mu        sync.Mutex
	proxyOnly bool
	log       *logging.Ring
	nc        platform.NetConfig
	ncfg      platform.NetConfigSpec
	closed    bool
	tunName   string
	dev       platform.Device
	engine    *tun.Engine
	dns       *dns.Server
	socks     *socks.Server
	httpProxy *httpproxy.Server
}

// Close tears the tunnel down in reverse order; safe to call twice.
func (r *tunnelResources) Close() {
	if r == nil {
		return
	}
	r.mu.Lock()
	dnsSrv, engine, dev, socksSrv := r.dns, r.engine, r.dev, r.socks
	httpSrv := r.httpProxy
	nc, ncfg, proxyOnly := r.nc, r.ncfg, r.proxyOnly
	r.closed = true
	r.dns, r.engine, r.dev, r.socks, r.httpProxy, r.nc = nil, nil, nil, nil, nil, nil
	r.mu.Unlock()

	if dnsSrv != nil {
		dnsSrv.Stop()
	}
	if nc != nil && !proxyOnly {
		// Cleanup while the interface still exists, so `resolvectl revert`
		// succeeds quietly instead of racing the device's removal. Residue
		// the platform could not remove is reported, not hidden.
		if err := nc.Cleanup(context.Background(), ncfg); err != nil {
			if r.log != nil {
				r.log.Logf(logging.Warn, "tunnel", "%v", err)
			}
		}
	}
	if engine != nil {
		engine.Stop() // closes the TUN device, which unblocks its reader
	}
	if dev != nil {
		_ = dev.Close() // idempotent when the engine closed it already
	}
	// Reverse start order: the HTTP proxy starts after SOCKS, so it stops
	// first. Both listeners are independent.
	if httpSrv != nil {
		httpSrv.Stop()
	}
	if socksSrv != nil {
		socksSrv.Stop()
	}
}

// Reapply re-renders the network configuration (used when the kill switch
// is toggled while connected).
func (r *tunnelResources) Reapply(ctx context.Context, cfg platform.NetConfigSpec) error {
	// Hold the lock across Apply: Close sets closed and then runs Cleanup, so
	// either this re-apply finishes first or it is refused, and a torn-down
	// tunnel can never be re-applied afterwards.
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.closed || r.nc == nil {
		return errors.New("netcfg: tunnel is not active")
	}
	if err := r.nc.Apply(ctx, cfg); err != nil {
		return err
	}
	r.ncfg = cfg
	return nil
}

// devName returns the TUN interface name (or the default).
func (r *tunnelResources) devName() string {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.dev != nil {
		return r.dev.Name()
	}
	return r.tunName
}

// startTunnel builds the data path: full mode adds TUN + netstack + netcfg +
// the DNS resolver; both modes start the local SOCKS5 listener and, when
// http_proxy is on, the local HTTP proxy. User-traffic dialers go through
// c.dataPlaneDial (health accounting) and DNS provider dials through
// c.openStream; a watchdog redial swaps sessions under both (PLAN.md §4.2).
func (c *Controller) startTunnel(ctx context.Context, proxyOnly bool) (*tunnelResources, error) {
	cfg := c.store.EffectiveConfig()
	res := &tunnelResources{proxyOnly: proxyOnly, log: c.log}
	fail := func(err error) (*tunnelResources, error) {
		// Log before teardown so a stuck teardown step can never hide the
		// real cause (it did during M4 acceptance).
		c.log.Logf(logging.Warn, "tunnel", "setup failed, tearing down: %v", err)
		res.Close()
		return nil, err
	}

	// One resolver feeds both the local DNS listener (full mode) and the
	// SOCKS UDP relay (both modes), so the cache and suppression map are
	// shared and proxy-only mode can answer DNS without the TUN listener.
	resolver, err := newDNSResolver(c.openStream, cfg.DoHProvider, cfg.DNSUpstream, c.log.Logf)
	if err != nil {
		return fail(err)
	}

	if !proxyOnly {
		tunDef := c.plat.TunDefaults()
		c.log.Logf(logging.Info, "tunnel", "creating TUN %s (MTU %d)", tunDef.Name, cfg.MTU)
		dev, err := c.plat.OpenDevice(ctx, platform.DeviceSpec{Name: tunDef.Name, MTU: cfg.MTU, FD: -1})
		if err != nil {
			return fail(err)
		}
		res.dev = dev
		res.tunName = tunDef.Name

		userspaceDNS := false
		if p, ok := c.plat.(platform.UserspaceDNS); ok {
			userspaceDNS = p.UserspaceDNS()
		}
		var dnsSrv *dns.Server
		var dnsAddr string
		var tunOpts []tun.Option
		if userspaceDNS {
			dnsSrv = newDNSListener(resolver)
			dnsAddr = c.plat.DNSListenAddr()
			tunOpts = append(tunOpts, tun.WithDNS(dnsSrv, dnsAddr))
		}

		engine, err := tun.Start(dev, cfg.MTU, c.dataPlaneDial, func(format string, args ...any) {
			c.log.Logf(logging.Debug, "tun", format, args...)
		}, tunOpts...)
		if err != nil {
			return fail(fmt.Errorf("start netstack: %w", err))
		}
		res.engine = engine

		res.nc = c.nc
		res.ncfg = c.netcfgConfig(dev.Name())
		c.log.Logf(logging.Info, "tunnel", "applying network configuration (kill switch %v)", res.ncfg.KillSwitch)
		if err := c.nc.Apply(ctx, res.ncfg); err != nil {
			return fail(fmt.Errorf("apply network configuration: %w", err))
		}

		if userspaceDNS {
			// Android cannot bind port 53; the VpnService routes the
			// advertised resolver into the TUN and the stack answers it.
			c.log.Logf(logging.Info, "tunnel", "resolver served in-tunnel on %s (DoH through the tunnel)", dnsAddr)
		} else {
			dnsSrv = newDNSListener(resolver)
			dnsAddr = c.plat.DNSListenAddr()
			dnsSrv.Addr = dnsAddr
			if err := dnsSrv.Start(); err != nil {
				return fail(fmt.Errorf("start DNS resolver: %w", err))
			}
			res.dns = dnsSrv
			c.log.Logf(logging.Info, "tunnel", "resolver up on %s (DoH through the tunnel)", dnsSrv.Addr)
		}
	}

	port := cfg.SocksPort
	if c.socksPortOverride > 0 {
		port = c.socksPortOverride
	}
	socksSrv := &socks.Server{
		Bind:           cfg.SocksBind,
		Port:           port,
		Dial:           c.dataPlaneDial,
		Resolve:        resolver.Resolve,
		OnAuthRejected: c.noteAuthRejected,
		Logf:           c.log.Logf,
	}
	if err := socksSrv.Start(); err != nil {
		return fail(err)
	}
	res.socks = socksSrv

	if cfg.HTTPProxy {
		httpSrv := &httpproxy.Server{
			Bind: cfg.SocksBind,
			Port: cfg.HTTPProxyPort,
			Dial: c.dataPlaneDial,
			Logf: c.log.Logf,
		}
		if err := httpSrv.Start(); err != nil {
			return fail(fmt.Errorf("start http proxy: %w", err))
		}
		// Assign only after a successful Start: a failed listener stays nil
		// so Close has nothing to stop for it.
		res.httpProxy = httpSrv
	}
	return res, nil
}

// CleanupStaleNetcfg removes routes/rules/nft/resolved artifacts a crashed
// engine may have left behind (PLAN.md §4.3). Called once at startup, only
// after the engine owns the control socket.
func (c *Controller) CleanupStaleNetcfg() {
	if err := c.nc.Cleanup(context.Background(), c.netcfgConfig(c.plat.TunDefaults().Name)); err != nil {
		c.log.Logf(logging.Warn, "tunnel", "stale cleanup: %v", err)
	}
}

// netcfgConfig renders the current policy-routing configuration.
func (c *Controller) netcfgConfig(tunName string) platform.NetConfigSpec {
	cfg := c.store.EffectiveConfig()
	return platform.NetConfigSpec{
		TunName:      tunName,
		TunAddr:      c.plat.TunDefaults().Addr,
		TunMTU:       cfg.MTU,
		KillSwitch:   c.store.EffectiveKillSwitch(),
		AllowLAN:     cfg.AllowLAN,
		ExcludeCIDRs: cfg.ExcludeCIDRs,
	}
}

// ReapplyNetcfg re-renders the nftables/routing configuration for the active
// full tunnel (kill-switch toggle). It returns the applier's error so a caller
// can refuse to report a setting change it could not enforce; it is a nil
// no-op in proxy-only or idle states.
func (c *Controller) ReapplyNetcfg(ctx context.Context) error {
	c.mu.Lock()
	res := c.resources
	c.mu.Unlock()
	if res == nil || res.proxyOnly {
		return nil
	}
	if err := res.Reapply(ctx, c.netcfgConfig(res.devName())); err != nil {
		c.log.Logf(logging.Warn, "netcfg", "re-apply failed: %v", err)
		return err
	}
	return nil
}

// controlPlaneDial returns the DialContext shared by every control-plane HTTP
// client. While a live tunnel exists, it dials the target through the local
// SOCKS5 listener (remote name resolution, marked bypass dialer as the
// loopback hop), so every control-plane request travels through the tunnel.
// While disconnected or reconnecting it uses the marked dialer directly,
// resolving through the bootstrap path first: the system resolver may be gone
// with the tunnel, and TLS SNI still comes from the URL host.
// base is the marked platform dialer in production and a fake in tests.
func (c *Controller) controlPlaneDial(base func(context.Context, string, string) (net.Conn, error)) func(context.Context, string, string) (net.Conn, error) {
	return func(ctx context.Context, network, addr string) (net.Conn, error) {
		var conn net.Conn
		var err error
		c.mu.Lock()
		srv, sess := c.socksSrv, c.session
		c.mu.Unlock()
		if srv != nil && sess != nil && sess.IsConnected() {
			proxyAddr := srv.Addr()
			if proxyAddr == nil {
				return nil, errors.New("control plane: the local proxy is not listening")
			}
			proxy, perr := newProxyDialer("socks5h://"+proxyAddr.String(), c.upstreamDialer, c.log.Logf)
			if perr != nil {
				return nil, perr
			}
			conn, err = proxy.DialContext(ctx, network, addr)
		} else {
			dialAddr := addr
			if host, port, splitErr := net.SplitHostPort(addr); splitErr == nil && net.ParseIP(host) == nil {
				if ip := c.resolveOutside(host); ip != "" {
					dialAddr = net.JoinHostPort(ip, port)
				}
			}
			conn, err = base(ctx, network, dialAddr)
		}
		if err != nil {
			return nil, err
		}
		// Best-effort no-delay so split ClientHello writes are not coalesced;
		// never fail the dial for it.
		if tc, ok := conn.(interface{ SetNoDelay(bool) error }); ok {
			_ = tc.SetNoDelay(true)
		}
		return tlsplit.Wrap(conn, c.tlsSplitMode()), nil
	}
}

// UseBypassDialer tags every engine-owned socket with SO_MARK 0x2 so the
// policy-routing mark chain never routes control-plane traffic into the
// tunnel (PLAN.md §3.2). Called once at engine start.
func (c *Controller) UseBypassDialer() {
	c.reloadRelayToken()
	dial := c.plat.BypassDialer()
	dialContext := c.controlPlaneDial(dial.DialContext)
	relayLogf := func(format string, args ...any) {
		if c.log != nil {
			c.log.Logf(logging.Info, "relay", format, args...)
		}
	}
	newClient := func(timeout time.Duration, passThrough ...string) *http.Client {
		base := &http.Transport{
			DialContext:       dialContext,
			ForceAttemptHTTP2: true,
		}
		tr := relay.NewTransport(base, c.relayConfig, relayLogf)
		tr.SetPassThrough(passThrough...)
		tr.SetUseHook(func() { c.relayUsed.Store(true) })
		return &http.Client{
			Timeout:   timeout,
			Transport: tr,
		}
	}
	c.httpClient = newClient(20 * time.Second)
	// The FxA client handles a primary-host 451 itself, by retrying Mozilla's
	// sibling auth host before the relay. Pass the primary host through so the
	// relay wrapper does not swallow the 451; the sibling request still falls
	// back to the relay when both hosts are blocked.
	c.fxa.HTTP = newClient(30*time.Second, "api.accounts.firefox.com")
	c.guardian.HTTP = newClient(30 * time.Second)
	// Re-attach the one shared jar to the rebuilt clients and re-point the
	// solver at the rebuilt control-plane client, so a challenge solved
	// after the bypass dialer landed still installs cookies the retrying
	// client will send. UseBypassDialer runs once at engine start, before
	// any request path can invoke the solver, so the re-point is not
	// concurrent with Solve.
	c.httpClient.Jar = c.jar
	c.fxa.HTTP.Jar = c.jar
	c.guardian.HTTP.Jar = c.jar
	c.solver.HTTP = c.httpClient
	c.upstreamDialer = dial

	// Bootstrap resolvers for edge hostnames (PLAN.md §3.5 role 1): marked
	// sockets keep working when the tunnel is down, unlike the system
	// resolver, which then points at the dead in-tunnel resolver.
	cfg := c.store.EffectiveConfig()
	c.bootstrap = newBootstrapResolvers(dial.DialContext, cfg.DoHProvider, cfg.DNSUpstream, c.log.Logf)
}

// renewalDelay mirrors PLAN.md §2.3: half the remaining lifetime, clamped to
// [15 s, 30 min], never later than expiry−30 s; 4 min when unknown.
func renewalDelay(pass *guardian.Pass, now time.Time) time.Duration {
	if pass == nil || pass.ExpiresAt == 0 {
		return 4 * time.Minute
	}
	remaining := time.Unix(pass.ExpiresAt, 0).Sub(now)
	if remaining <= 0 {
		return 15 * time.Second
	}
	delay := remaining / 2
	if limit := remaining - 30*time.Second; delay > limit {
		delay = limit
	}
	delay = delay.Round(time.Second)
	switch {
	case delay < 15*time.Second:
		return 15 * time.Second
	case delay > 30*time.Minute:
		return 30 * time.Minute
	default:
		return delay
	}
}

// startPassRenewal swaps fresh proxy passes into the live session in place
// (existing streams keep running; new streams pick up the new bearer).
func (c *Controller) startPassRenewal(stop <-chan struct{}, initial *guardian.Pass) {
	go func() {
		current := initial
		for {
			delay := renewalDelay(current, time.Now())
			timer := time.NewTimer(delay)
			select {
			case <-stop:
				timer.Stop()
				return
			case <-timer.C:
			}

			ctx, cancel := context.WithTimeout(context.Background(), 60*time.Second)
			renewed, err := c.acquirePass(ctx)
			cancel()
			// The fetch can outlive the connection (or the login that owned
			// it): once stop is closed the pass belongs to a dead generation
			// and must not be published, even as a fatal error.
			if stopped(stop) {
				return
			}
			if err != nil {
				var fatal *fatalError
				if errors.As(err, &fatal) {
					c.fatalStop("pass renewal failed: " + fatal.Error())
					return
				}
				c.log.Logf(logging.Warn, "tunnel", "pass renewal failed, retrying in 30s: %v", err)
				retry := time.NewTimer(30 * time.Second)
				select {
				case <-stop:
					retry.Stop()
					return
				case <-retry.C:
				}
				continue
			}
			c.mu.Lock()
			// stopTunnel closes stop under this same mutex, so this check
			// orders with teardown: either we publish before it and
			// clearSession wipes the fields afterwards, or we skip.
			if stopped(stop) {
				c.mu.Unlock()
				return
			}
			c.pass = renewed
			c.quota = quotaFromPass(renewed)
			c.mu.Unlock()
			current = renewed
			c.log.Logf(logging.Info, "tunnel", "proxy pass renewed (expires %s)",
				time.Unix(renewed.ExpiresAt, 0).Format(time.RFC3339))
			c.notify()
		}
	}()
}

// stopped reports whether the connection's stop channel is closed. stopTunnel
// closes it under c.mu, so callers that check it while holding c.mu are
// ordered against teardown.
func stopped(stop <-chan struct{}) bool {
	select {
	case <-stop:
		return true
	default:
		return false
	}
}

// Disconnect tears the tunnel down (idempotent for FATAL states).
func (c *Controller) Disconnect() error {
	c.mu.Lock()
	active := c.session != nil || c.socksSrv != nil || c.state == StateConnecting || c.state == StateFatal
	c.mu.Unlock()
	if !active {
		return &api.RemoteError{Code: api.CodeBadRequest, Message: "not connected"}
	}
	c.stopTunnel("user disconnect")
	return nil
}

// Shutdown tears the data path down on engine exit (PLAN.md §4.3): stop the
// tunnel, delete its rules/nft table, revert DNS and stop the SOCKS listener.
// Unlike Disconnect it is silent when nothing is up, so Run can always call
// it; a stopped service must leave no residue behind (the kill-switch rules
// would otherwise outlive the engine).
func (c *Controller) Shutdown() {
	c.cancelBrowser()
	c.cancelPending()
	c.stopTunnel("daemon shutdown")
}

// stopTunnel closes the data path and returns the state machine to IDLE.
func (c *Controller) stopTunnel(reason string) {
	c.mu.Lock()
	c.connectGen++ // an attempt that is still dialing must not publish
	sess, res := c.session, c.resources
	stop := c.metricsStop
	wasConnected := sess != nil
	c.session, c.socksSrv, c.resources, c.metricsStop = nil, nil, nil, nil
	c.proxyOnly = false
	c.cand = serverlist.Candidate{}
	c.authRejected = false
	if stop != nil {
		close(stop)
	}
	c.exitIP, c.exitCountry = "", ""
	c.ratesUp, c.ratesDown = 0, 0
	if c.state != StateUnauthenticated {
		c.setStateLocked(StateIdle)
	}
	c.mu.Unlock()

	if res != nil {
		res.Close()
	}
	if sess != nil {
		_ = sess.Close()
	}
	if wasConnected {
		c.log.Logf(logging.Info, "tunnel", "disconnected (%s)", reason)
	}
	c.notify()
}

func (c *Controller) connectFailed(gen uint64, err error) {
	var fatal *fatalError
	c.mu.Lock()
	if c.connectGen != gen {
		// A disconnect or a newer connect attempt superseded this one; it
		// must not publish the failure into the newer attempt's state.
		c.mu.Unlock()
		return
	}
	if errors.As(err, &fatal) {
		c.setStateLocked(StateFatal)
		c.mu.Unlock()
		c.log.Logf(logging.Error, "tunnel", "fatal: %v", err)
		c.notify()
		return
	}
	if c.state != StateUnauthenticated {
		c.setStateLocked(StateIdle)
	}
	c.mu.Unlock()
	c.log.Logf(logging.Warn, "tunnel", "connect failed: %v", err)
	c.notify()
}

// connectAttemptLiveLocked reports whether an in-flight connect attempt may
// still publish its session; callers hold c.mu.
func (c *Controller) connectAttemptLiveLocked(gen uint64) bool {
	return c.connectGen == gen && c.state == StateConnecting
}

// acquirePass fetches a Guardian proxy pass and persists it for reconnects
// within its lifetime. The fetch mirrors the reference retry chain:
// 401/403 → refresh access token → retry → activate → retry once.
func (c *Controller) acquirePass(ctx context.Context) (*guardian.Pass, error) {
	pass, err := c.fetchPass(ctx)
	if err != nil {
		return nil, err
	}
	c.persistPass(pass)
	return pass, nil
}

func (c *Controller) fetchPass(ctx context.Context) (*guardian.Pass, error) {
	tokens := c.currentTokens()
	if tokens == nil {
		return nil, &api.RemoteError{Code: api.CodeNotAuthenticated, Message: "sign in first (kumiho login)"}
	}

	pass, err := c.guardian.FetchPass(ctx, tokens.AccessToken)
	if err == nil {
		return pass, nil
	}
	switch {
	case guardian.IsQuotaExceeded(err):
		return nil, &fatalError{"the account's VPN quota is exhausted; the tunnel stays off until the quota resets"}
	case guardian.IsUnauthorized(err):
		if rerr := c.refreshAccessToken(ctx); rerr != nil {
			return nil, fmt.Errorf("Guardian rejected the access token and refreshing failed: %w", rerr)
		}
		tokens = c.currentTokens()
		if tokens == nil {
			// Logout cleared the session while the refresh was in flight.
			return nil, &api.RemoteError{Code: api.CodeNotAuthenticated, Message: "signed out while fetching the proxy pass"}
		}
		pass, err = c.guardian.FetchPass(ctx, tokens.AccessToken)
		if err == nil {
			return pass, nil
		}
		if !guardian.IsUnauthorized(err) {
			return nil, err
		}
		if _, aerr := c.guardian.Activate(ctx, tokens.AccessToken); aerr != nil {
			if guardian.IsUnauthorized(aerr) {
				return nil, &fatalError{"Mozilla rejected the account session; sign in again (kumiho login)"}
			}
			return nil, fmt.Errorf("activate Guardian entitlement: %w", aerr)
		}
		c.log.Logf(logging.Info, "guardian", "activated the VPN entitlement after a token rejection")
		pass, err = c.guardian.FetchPass(ctx, tokens.AccessToken)
		if err != nil {
			return nil, err
		}
		return pass, nil
	case guardian.IsChallenge(err):
		// The joined error distinguishes a disabled solver (no retries, no
		// I/O) from an enabled solve that failed; the wording differs.
		return nil, errors.New(challengeFailureMessage(err))
	default:
		return nil, err
	}
}

func (c *Controller) currentTokens() *fxa.Tokens {
	c.mu.Lock()
	defer c.mu.Unlock()
	return c.tokens
}

// Keepalive contract (PLAN.md §8, D14): the ping is sent after 15 s idle and
// the session fails when no answer arrives within the profile's timeout.
// standard (and any empty/unknown value) keeps the reference client's 10 s;
// slow stretches it to 25 s for lossy links.
const (
	keepaliveIdle        = 15 * time.Second
	keepaliveCheck       = 3 * time.Second
	keepaliveTimeout     = 10 * time.Second
	keepaliveTimeoutSlow = 25 * time.Second
)

// keepaliveTimeoutFor maps the effective keepalive_profile to the ping
// timeout. The fallback is standard so an empty or unrecognised value can
// never disable the liveness check.
func keepaliveTimeoutFor(profile string) time.Duration {
	if profile == "slow" {
		return keepaliveTimeoutSlow
	}
	return keepaliveTimeout
}

// upstreamOptions builds the data-plane dial options for one edge candidate.
// With upstream_proxy set, the edge dial goes through the proxy: resolveEdge
// is skipped entirely (the proxy resolves the hostname remotely, so no local
// DNS lookup and no bootstrap race happens), except that an explicit
// edge_address still pins the dial target — the proxy then receives the IP
// literal while TLS SNI and the HTTP/2 :authority keep cand.Host. A malformed
// proxy URL (validation should already reject it) returns a *proxyConfigError
// instead of dialing direct or panicking; callers surface it.
// passFor returns the pass token source for one dial. The live pass wins so a
// renewal is visible to long-lived sessions; the freshly acquired initial pass
// covers the window before it is published on the controller.
func (c *Controller) passFor(initial *guardian.Pass) func() string {
	return func() string {
		c.mu.Lock()
		defer c.mu.Unlock()
		if c.pass != nil {
			return c.pass.Token
		}
		if initial != nil {
			return initial.Token
		}
		return ""
	}
}

func (c *Controller) upstreamOptions(ctx context.Context, cand serverlist.Candidate, passFn func() string) (upstream.Options, error) {
	if passFn == nil {
		passFn = c.passFor(nil)
	}
	// Read the effective config on every call so a keepalive profile change
	// applies to the next connect or watchdog redial without a restart
	// (D31).
	cfg := c.store.EffectiveConfig()
	mode := c.tlsSplitMode()
	opts := upstream.Options{
		Host:             cand.Host,
		Port:             cand.Port,
		KeepaliveCheck:   keepaliveCheck,
		KeepaliveIdle:    keepaliveIdle,
		KeepaliveTimeout: keepaliveTimeoutFor(cfg.KeepaliveProfile),
		// Older Android TV CA stores lack GlobalSign Root E46, which the
		// Fastly MASQUE edge chain uses; the pool carries the system roots
		// plus that anchor.
		RootCAs: upstream.EdgeRootCAs(),
		// The marked direct dialer stays wired for the direct path and as
		// the dialer that reaches the proxy itself.
		Dialer: c.upstreamDialer,
		WrapConn: func(conn net.Conn) net.Conn {
			// Applied by upstream.Dial after the proxy hop, exactly once,
			// before the TLS handshake (T2.2 handoff).
			return tlsplit.Wrap(conn, mode)
		},
		Pass: passFn,
		Logf: c.log.Logf,
	}

	if cfg.UpstreamProxy == "" {
		pinned := cfg.EdgeAddress
		if pinned == "" {
			// Resolve edge names outside the tunnel: the system resolver
			// points at the in-tunnel server while connected and cannot
			// answer during an outage (PLAN.md §3.5 role 1).
			pinned = c.resolveEdge(ctx, cand.Host)
		}
		opts.PinnedIP = pinned
		return opts, nil
	}

	proxy, err := newProxyDialer(cfg.UpstreamProxy, c.upstreamDialer, c.log.Logf)
	if err != nil {
		return upstream.Options{}, err
	}
	opts.PinnedIP = cfg.EdgeAddress // empty = remote resolution by the proxy
	opts.DialContext = proxy.DialContext
	return opts, nil
}

// resolveCandidate picks the connect target from the request, the persisted
// selection, or the recommended location (PLAN.md §2.4).
func resolveCandidate(countries []serverlist.Country, req api.ConnectPayload, persisted settings.State) (serverlist.Candidate, error) {
	if req.Server != "" {
		for _, cand := range serverlist.Candidates(countries, req.LocationCode, req.CityCode) {
			if cand.Address() == req.Server || cand.Host == req.Server {
				return cand, nil
			}
		}
		return serverlist.Candidate{}, &api.RemoteError{
			Code:    api.CodeBadRequest,
			Message: fmt.Sprintf("server %q is not in the server list; refresh with: kumiho locations --refresh", req.Server),
		}
	}
	if req.LocationCode != "" {
		cands := serverlist.Candidates(countries, req.LocationCode, req.CityCode)
		if len(cands) == 0 {
			return serverlist.Candidate{}, &api.RemoteError{
				Code:    api.CodeBadRequest,
				Message: fmt.Sprintf("no servers for location %q", req.LocationCode),
			}
		}
		if strings.EqualFold(req.LocationCode, serverlist.RecommendedCode) {
			return cands[rand.IntN(len(cands))], nil
		}
		return cands[0], nil
	}

	if persisted.SelectedServer != "" {
		for _, cand := range serverlist.Candidates(countries, persisted.SelectedLocation, persisted.SelectedCity) {
			if cand.Address() == persisted.SelectedServer {
				return cand, nil
			}
		}
	}
	if persisted.SelectedLocation != "" {
		if cands := serverlist.Candidates(countries, persisted.SelectedLocation, persisted.SelectedCity); len(cands) > 0 {
			return cands[0], nil
		}
	}

	if cands := serverlist.Candidates(countries, serverlist.RecommendedCode, ""); len(cands) > 0 {
		return cands[rand.IntN(len(cands))], nil
	}
	for _, country := range countries {
		if cands := serverlist.Candidates(countries, country.Code, ""); len(cands) > 0 {
			return cands[0], nil
		}
	}
	return serverlist.Candidate{}, &api.RemoteError{Code: api.CodeInternal, Message: "the server list has no usable servers"}
}

func quotaFromPass(pass *guardian.Pass) *api.Quota {
	if pass == nil {
		return nil
	}
	if pass.QuotaLimit == nil && pass.QuotaRemaining == nil && pass.QuotaReset == nil {
		return nil
	}
	return &api.Quota{
		Limit:     pass.QuotaLimit,
		Remaining: pass.QuotaRemaining,
		Reset:     pass.QuotaReset,
	}
}

// startMetrics samples session totals every 2 s (PLAN.md §4.2). It follows
// the live session so a watchdog redial does not stall the rates.
func (c *Controller) startMetrics(stop <-chan struct{}) {
	go func() {
		ticker := time.NewTicker(2 * time.Second)
		defer ticker.Stop()
		var lastUp, lastDown int64
		for {
			select {
			case <-stop:
				return
			case <-ticker.C:
			}
			sess := c.currentSession()
			var up, down int64
			if sess != nil {
				up, down = sess.Totals()
				if up < lastUp || down < lastDown {
					// The session was swapped; restart the rate baseline.
					lastUp, lastDown = up, down
				}
			}
			c.mu.Lock()
			// stopTunnel closes stop under this same mutex, so a sample taken
			// from a session that is being torn down cannot resurrect the
			// totals clearSession just wiped.
			if stopped(stop) {
				c.mu.Unlock()
				return
			}
			c.ratesUp = float64(up-lastUp) / 2
			c.ratesDown = float64(down-lastDown) / 2
			c.totalsUp, c.totalsDown = up, down
			c.mu.Unlock()
			lastUp, lastDown = up, down
			c.notify()
		}
	}()
}

// exitCheck fetches Cloudflare's trace through the local SOCKS listener
// (PLAN.md §2.4: once per connect, non-fatal).
func (c *Controller) exitCheck(stop <-chan struct{}, socksAddr, expectedCountry string) {
	proxyURL, err := url.Parse("socks5://" + socksAddr)
	if err != nil {
		return
	}
	transport := &http.Transport{Proxy: http.ProxyURL(proxyURL)}
	client := &http.Client{Transport: transport, Timeout: 20 * time.Second}
	defer client.CloseIdleConnections()

	ctx, cancel := context.WithTimeout(context.Background(), 20*time.Second)
	defer cancel()
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, c.exitCheckURL, nil)
	if err != nil {
		return
	}
	ua := c.userAgent
	if ua == "" {
		ua = fxa.UserAgent
	}
	req.Header.Set("User-Agent", ua)
	resp, err := client.Do(req)
	if err != nil {
		c.log.Logf(logging.Debug, "exitcheck", "exit check failed (non-fatal): %v", err)
		return
	}
	defer resp.Body.Close()
	body, err := io.ReadAll(io.LimitReader(resp.Body, 64<<10))
	if err != nil {
		c.log.Logf(logging.Debug, "exitcheck", "exit check read failed (non-fatal): %v", err)
		return
	}
	ip, country := parseCloudflareTrace(string(body))
	if ip == "" && country == "" {
		c.log.Logf(logging.Debug, "exitcheck", "exit check returned no usable trace data")
		return
	}

	c.mu.Lock()
	// stopTunnel closes stop under this same mutex, so this check is ordered
	// against teardown: an exit check from the previous connection cannot
	// publish its address into a later session.
	if stopped(stop) {
		c.mu.Unlock()
		return
	}
	c.exitIP, c.exitCountry = ip, country
	c.mu.Unlock()
	c.log.Logf(logging.Info, "exitcheck", "exit IP %s (%s)", ip, country)
	if country != "" &&
		!strings.EqualFold(expectedCountry, serverlist.RecommendedCode) &&
		!strings.EqualFold(country, expectedCountry) {
		c.log.Logf(logging.Warn, "exitcheck", "exit country %s does not match the selected %s", country, expectedCountry)
	}
	c.notify()
}

func parseCloudflareTrace(body string) (ip, country string) {
	for _, line := range strings.Split(body, "\n") {
		switch {
		case strings.HasPrefix(line, "ip="):
			ip = strings.TrimSpace(strings.TrimPrefix(line, "ip="))
		case strings.HasPrefix(line, "loc="):
			country = strings.TrimSpace(strings.TrimPrefix(line, "loc="))
		}
	}
	return ip, country
}
