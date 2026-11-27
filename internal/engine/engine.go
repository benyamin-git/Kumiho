// Package engine implements the embeddable kumiho core: the session state
// machine, token persistence, and connection control (PLAN.md §4-5).
package engine

import (
	"context"
	"errors"
	"fmt"
	"io/fs"
	"net"
	"net/http"
	"net/http/cookiejar"
	"os"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"
	"unicode"

	"github.com/benyamin-git/kumiho/internal/api"
	"github.com/benyamin-git/kumiho/internal/fastly"
	"github.com/benyamin-git/kumiho/internal/fxa"
	"github.com/benyamin-git/kumiho/internal/guardian"
	"github.com/benyamin-git/kumiho/internal/logging"
	"github.com/benyamin-git/kumiho/internal/platform"
	"github.com/benyamin-git/kumiho/internal/relay"
	"github.com/benyamin-git/kumiho/internal/serverlist"
	"github.com/benyamin-git/kumiho/internal/settings"
	"github.com/benyamin-git/kumiho/internal/socks"
	"github.com/benyamin-git/kumiho/internal/tlsplit"
	"github.com/benyamin-git/kumiho/internal/upstream"
)

// State is the daemon connection state machine (PLAN.md §4.1). Only the
// authentication states are reachable until M3/M4 add the tunnel.
type State string

const (
	StateUnauthenticated State = "UNAUTHENTICATED"
	StateIdle            State = "IDLE"
	StateConnecting      State = "CONNECTING"
	StateConnected       State = "CONNECTED"
	StateReconnecting    State = "RECONNECTING"
	StateWaitingNetwork  State = "WAITING_NETWORK"
	StateProxyOnly       State = "PROXY_ONLY"
	StateFatal           State = "FATAL"
)

const (
	// errnoAccountUnverified is FxA's login error for an account that needs
	// an emailed unblock code.
	errnoAccountUnverified = 125
)

const (
	regionBlockedNoRelayMessage = "This region is blocking Mozilla's servers (HTTP 451). Open Blocked region and try Prepare again; if it still fails, use another VPN or set a relay in Settings → Region."
	regionBlockedRelayFailed    = "Mozilla returned HTTP 451 and the configured relay failed: %s. Check the relay URL in Settings → Region; the token is optional."
	edgeBlockedMessage          = "The VPN edge refused this region (HTTP 451). A control-plane relay cannot fix the VPN data path; connect from a supported region."
	bootstrapRequiredMessage    = "The prepared pass expired. Open Blocked region and prepare again."
)

var firefoxVersionPattern = regexp.MustCompile(`Firefox/([0-9][^\s;)]*)`)

// parseFirefoxVersion extracts the Firefox version from a browser user agent.
// An absent or malformed version is empty, which makes filter expressions that
// need env.version fail open.
func parseFirefoxVersion(ua string) string {
	m := firefoxVersionPattern.FindStringSubmatch(ua)
	if len(m) < 2 {
		return ""
	}
	return m[1]
}

// loginStepTimeout bounds one sign-in step, including an image CAPTCHA
// answered by a person.
const loginStepTimeout = 10 * time.Minute

type pendingLogin struct {
	email              string
	sessionToken       string
	authPW             string
	verificationMethod string
	verificationReason string
	method             string
	step               string
	targetID           string
	// sessionVerified records that the email code or authenticator code was
	// accepted. A failed token exchange can then be retried without asking
	// for a code the server has already consumed.
	sessionVerified bool
	// run owns the in-flight FxA call. A challenged login blocks inside the
	// Fastly solver until a client submits the captcha answer.
	run          *loginRun
	captcha      *captchaChallenge
	captchaImage string
	captchaTried bool
}

// loginRun is one in-flight sign-in step. result carries the state the
// goroutine reached; captcha carries one image the solver needs a person to
// read. cancel stops both waits.
type loginRun struct {
	result  chan api.LoginState
	captcha chan *captchaChallenge
	cancel  context.CancelFunc
}

// login2faRequest is the pending flow's state at the moment a code submit or
// resend starts. The worker reads only this snapshot, never the mutable
// pending struct.
type login2faRequest struct {
	email              string
	sessionToken       string
	authPW             string
	verificationMethod string
	verificationReason string
	method             string
	code               string
	sessionVerified    bool
	resend             bool
}

// captchaChallenge is one image waiting for a person's answer.
type captchaChallenge struct {
	image  string
	answer chan string
}

var (
	// errRefreshSessionChanged reports that a token refresh finished after
	// the account session it started under had already changed.
	errRefreshSessionChanged = errors.New("the account session changed while the access token was being renewed")
	// errLoginSessionChanged reports that a sign-in finished after the
	// account session it started under had already changed.
	errLoginSessionChanged = errors.New("the account session changed while signing in")
)

// Controller owns the daemon session state and login state machine.
type Controller struct {
	store *settings.Store
	log   *logging.Ring
	fxa   *fxa.Client

	httpClient      *http.Client
	serverListURL   string
	serverListCache string

	// jar is the one cookie jar shared by every control-plane HTTP client
	// (httpClient, fxa.HTTP, guardian.HTTP) and the challenge solver for
	// the controller's lifetime, so a solved challenge cookie reaches all
	// of them.
	jar http.CookieJar
	// solver is the Fastly anti-bot challenge solver, wired as fxa.Solver
	// and guardian.OnChallenge.
	solver *fastly.Solver

	// relayToken caches the write-only relay secret read from disk; relayMu
	// guards it because control-plane transports read it off the request path.
	relayMu    sync.RWMutex
	relayToken string
	// relayUsed records whether the last prepare fetched a control-plane
	// request through the relay.
	relayUsed atomic.Bool
	// profile is the last Firefox Account identity fetched by prepare.
	profile *fxa.Profile

	guardian             *guardian.Client
	rotationBudget       time.Duration
	rotationQuotaTimeout time.Duration
	exitCheckURL         string
	plat                 platform.Provider
	nc                   platform.NetConfig
	userAgent            string
	// firefoxVersion is the browser version used by server-list JEXL
	// expressions. It is parsed once from the FxA browser identity.
	firefoxVersion string

	// upstreamDialer is the bypass dialer for edge connections (nil until
	// UseBypassDialer runs, which is fine for tests).
	upstreamDialer *net.Dialer

	// bootstrap resolves edge hostnames outside the tunnel (marked sockets);
	// empty when unavailable, in which case the system resolver is used.
	bootstrap []bootstrapResolver
	edgeMu    sync.Mutex
	edgeIPs   map[string]edgeEntry

	// dialUpstream is injectable for tests; it defaults to upstream.Dial.
	dialUpstream      func(ctx context.Context, opts upstream.Options) (upstreamSession, error)
	socksPortOverride int

	mu     sync.Mutex
	state  State
	since  time.Time
	email  string
	tokens *fxa.Tokens
	// accounts is the v2 account store; activeID selects one account and
	// rotationNotice is shown by the Account screen after a skipped rotation.
	// legacyNotice is shown once after superseded opaque browser accounts are
	// removed on load.
	accounts       *accountsFile
	activeID       string
	rotationNotice string
	legacyNotice   string
	// Browser sign-in is daemon-owned: PKCE material, the exchanged tokens and
	// status polling all live here, never in a client. The flow has no
	// listener; clients hand back the full HTTPS success redirect URL.
	browser        *browserLogin
	browserTimeout time.Duration
	// authGen fences network work that started under one account session
	// from publishing into the next. It is bumped on every sign-in and
	// sign-out, under mu.
	authGen  uint64
	pending  *pendingLogin
	onChange []func()

	// connectGen fences an in-flight connect attempt from publishing into a
	// later one. It is bumped when a connect starts and when a disconnect
	// cancels, under mu.
	connectGen uint64

	locations    []serverlist.Country
	locationsRaw []byte
	locationsAt  time.Time

	// Real-delay ping cache. Samples are keyed by the lower-cased canonical
	// candidate address; pingMu guards the map independently of mu so a run
	// never blocks status or connect reads.
	pingConcurrency int
	pingTimeout     time.Duration
	pingCacheTTL    time.Duration
	pingMu          sync.Mutex
	pings           map[string]pingSample

	// Tunnel state (PLAN.md §4.1).
	session      upstreamSession
	socksSrv     *socks.Server
	resources    *tunnelResources
	pass         *guardian.Pass
	passPrepared bool
	quota        *api.Quota
	exitIP       string
	exitCountry  string
	totalsUp     int64
	totalsDown   int64
	ratesUp      float64
	ratesDown    float64
	metricsStop  chan struct{}
	watchdogDone chan struct{}
	proxyOnly    bool
	cand         serverlist.Candidate
	authRejected bool

	// Data-plane health (PLAN.md §4.2): consecutive destination timeouts for
	// streamFailSession. A success resets the run; ten trip it and the
	// watchdog redials. DNS provider timeouts are deliberately not counted.
	streamFailures    int
	streamFailSession upstreamSession

	// Watchdog knobs, captured at construction so the connection-lifetime
	// goroutines never read the package-level defaults (tests rewrite those
	// between runs; -race rightly flags that otherwise).
	watchdogInterval time.Duration
	redialJitterMin  time.Duration
	redialJitterMax  time.Duration
	routeProbe       func() bool
}

// netcfgLogfSetter is the optional capability a platform NetConfig implements
// to receive the engine-wired logger.
type netcfgLogfSetter interface {
	SetLogf(func(format string, args ...any))
}

// New creates a controller; call Start before serving requests.
func New(store *settings.Store, ring *logging.Ring, client *fxa.Client, plat platform.Provider) *Controller {
	if plat == nil {
		panic("engine: nil platform provider")
	}
	ua := plat.UserAgent()
	// FxA's edge blocks the MozillaVPN UA on its OAuth endpoints; Guardian
	// still requires it, so the two control planes keep separate identities.
	client.UserAgent = fxa.BrowserUserAgent
	c := &Controller{
		store:           store,
		log:             ring,
		fxa:             client,
		plat:            plat,
		nc:              plat.NetConfig(),
		userAgent:       ua,
		firefoxVersion:  parseFirefoxVersion(fxa.BrowserUserAgent),
		httpClient:      &http.Client{Timeout: 20 * time.Second},
		serverListURL:   serverlist.RecordsURL,
		serverListCache: filepath.Join(filepath.Dir(store.Paths().State), "serverlist.json"),
		guardian:        guardian.NewClient(),
		rotationBudget:  15 * time.Second,
		// Quota is one HEAD (or a pass fallback) per account; a short cap
		// keeps a stalled Guardian from holding up the whole connect.
		rotationQuotaTimeout: 5 * time.Second,
		exitCheckURL:         "https://www.cloudflare.com/cdn-cgi/trace",
		browserTimeout:       10 * time.Minute,
		dialUpstream:         defaultDialUpstream,
		state:                StateUnauthenticated,
		since:                time.Now(),

		watchdogInterval: defaultWatchdogInterval,
		redialJitterMin:  defaultRedialJitterMin,
		redialJitterMax:  defaultRedialJitterMax,
		routeProbe:       plat.HasDefaultRoute,

		pingConcurrency: pingProbeConcurrency,
		pingTimeout:     pingProbeTimeout,
		pingCacheTTL:    pingCacheTTL,
		pings:           make(map[string]pingSample),
	}
	c.guardian.UserAgent = ua
	if ls, ok := c.nc.(netcfgLogfSetter); ok {
		ls.SetLogf(ringLogf(ring))
	}

	// One cookie jar for the controller's lifetime, shared by every
	// control-plane client and the challenge solver: a cookie installed by
	// a solved challenge must be seen by all of them.
	jar, _ := cookiejar.New(nil) // cannot fail with nil options
	c.jar = jar
	c.httpClient.Jar = jar
	if client.HTTP == nil {
		client.HTTP = &http.Client{Timeout: 30 * time.Second}
	}
	c.fxa.HTTP.Jar = jar
	c.guardian.HTTP.Jar = jar

	// Wire the Fastly anti-bot solver into both challenge callbacks. Enabled
	// reads the effective config on every call (D31: solve_challenges applies
	// immediately, not at connect time). Logf is the ring's warn logger with
	// the solver's "fastly" tag; a nil ring must stay a no-op because
	// (*logging.Ring).Logf panics on a nil receiver.
	c.solver = &fastly.Solver{
		HTTP:      c.httpClient,
		SharedJar: jar,
		Enabled: func() bool {
			return c.store.EffectiveConfig().SolveChallenges
		},
	}
	if ring != nil {
		c.solver.Logf = ring.Logf
	}
	c.fxa.Solver = c.solver
	c.guardian.OnChallenge = c.solver.Solve
	c.reloadRelayToken()
	return c
}

// relayConfig is read by the relay transport on every request so settings
// changes apply without rebuilding the control-plane clients.
func (c *Controller) relayConfig() relay.Config {
	c.relayMu.RLock()
	token := c.relayToken
	c.relayMu.RUnlock()
	return relay.Config{
		URL:   c.store.EffectiveConfig().RelayURL,
		Token: token,
	}
}

// reloadRelayToken refreshes the in-memory relay secret from disk. Missing
// files mean no token; other read errors are logged without the value.
func (c *Controller) reloadRelayToken() {
	token, err := c.store.RelayToken()
	if err != nil {
		if !errors.Is(err, fs.ErrNotExist) && c.log != nil {
			c.log.Logf(logging.Warn, "relay", "could not read relay token: %v", err)
		}
		token = ""
	}
	c.relayMu.Lock()
	c.relayToken = token
	c.relayMu.Unlock()
}

// regionBlocked maps a control-plane HTTP 451 (direct or through the relay) to
// the client-facing region code. It returns nil for every other error.
func (c *Controller) regionBlocked(err error) *api.RemoteError {
	if err == nil {
		return nil
	}
	var existing *api.RemoteError
	if errors.As(err, &existing) && existing.Code == api.CodeRegionBlocked {
		return existing
	}
	var blocked *relay.BlockedError
	if errors.As(err, &blocked) {
		message := regionBlockedNoRelayMessage
		if blocked.RelayConfigured {
			reason := "the relay also returned HTTP 451"
			if blocked.RelayErr != nil {
				reason = blocked.RelayErr.Error()
			}
			message = fmt.Sprintf(regionBlockedRelayFailed, reason)
		}
		return &api.RemoteError{Code: api.CodeRegionBlocked, Message: message}
	}
	var fxaErr *fxa.APIError
	if errors.As(err, &fxaErr) && fxaErr.StatusCode == http.StatusUnavailableForLegalReasons {
		return &api.RemoteError{Code: api.CodeRegionBlocked, Message: regionBlockedNoRelayMessage}
	}
	var guardianErr *guardian.HTTPError
	if errors.As(err, &guardianErr) && guardianErr.Status == http.StatusUnavailableForLegalReasons {
		return &api.RemoteError{Code: api.CodeRegionBlocked, Message: regionBlockedNoRelayMessage}
	}
	var serverListErr *serverlist.HTTPError
	if errors.As(err, &serverListErr) && serverListErr.Status == http.StatusUnavailableForLegalReasons {
		return &api.RemoteError{Code: api.CodeRegionBlocked, Message: regionBlockedNoRelayMessage}
	}
	return nil
}

// TestRelay probes the configured relay through the allowlisted server-list
// head. It is the only path that contacts the relay without a preceding 451.
func (c *Controller) TestRelay(ctx context.Context) api.RelayTestResult {
	cfg := c.relayConfig()
	if strings.TrimSpace(cfg.URL) == "" {
		return api.RelayTestResult{Error: "relay_url is not set"}
	}
	res, err := relay.Test(ctx, c.httpClient, cfg)
	if err != nil {
		return api.RelayTestResult{Status: res.Status, Error: err.Error()}
	}
	ms := float64(res.Latency) / float64(time.Millisecond)
	return api.RelayTestResult{OK: true, Status: res.Status, LatencyMS: &ms}
}

func ringLogf(ring *logging.Ring) func(format string, args ...any) {
	if ring == nil {
		return nil
	}
	return func(format string, args ...any) {
		ring.Logf(logging.Info, "netcfg", format, args...)
	}
}

func (c *Controller) setStateLocked(s State) {
	c.state = s
	c.since = time.Now()
}

// OnChange registers a callback fired after visible state changes.
func (c *Controller) OnChange(fn func()) {
	c.mu.Lock()
	c.onChange = append(c.onChange, fn)
	c.mu.Unlock()
}

func (c *Controller) notify() {
	c.mu.Lock()
	fns := make([]func(), len(c.onChange))
	copy(fns, c.onChange)
	c.mu.Unlock()
	for _, fn := range fns {
		fn()
	}
}

// currentSession returns the live upstream session (nil when idle).
func (c *Controller) currentSession() upstreamSession {
	c.mu.Lock()
	defer c.mu.Unlock()
	return c.session
}

// openStream dials one TCP stream through the live upstream session. The TUN
// engine, SOCKS server and DNS resolver all go through this indirection so a
// watchdog redial can swap sessions under them (PLAN.md §4.2).
func (c *Controller) openStream(ctx context.Context, host string, port int) (net.Conn, error) {
	sess := c.currentSession()
	if sess == nil {
		return nil, errors.New("kumiho: not connected")
	}
	return sess.OpenStream(ctx, host, port)
}

// tlsSplitMode reads the effective TLS fragmentation mode. Config validation
// rejects unknown values, so the error path only guards against a config that
// bypassed it; a bad value disables fragmentation instead of failing dials.
func (c *Controller) tlsSplitMode() tlsplit.Mode {
	cfg := c.store.EffectiveConfig()
	mode, err := tlsplit.ParseMode(cfg.TLSSplit)
	if err != nil {
		c.log.Logf(logging.Warn, "tlsplit", "invalid tls_split, disabling fragmentation: %v", err)
		return tlsplit.Off
	}
	return mode
}

// noteAuthRejected recycles the session after the edge refused the proxy
// pass; the watchdog redials with a freshly minted pass (PLAN.md §2.4).
func (c *Controller) noteAuthRejected() {
	c.mu.Lock()
	first := !c.authRejected
	c.authRejected = true
	sess := c.session
	c.mu.Unlock()
	if first {
		c.log.Logf(logging.Warn, "tunnel", "the edge rejected the proxy pass; recycling the session")
	}
	if sess != nil {
		_ = sess.Close()
	}
}

// Start loads the persisted account store. It never performs network I/O;
// call EnsureFreshToken in the background to renew stale access tokens.
func (c *Controller) Start(_ context.Context) error {
	paths := c.store.Paths()
	f, exists, err := loadAccounts(accountsPath(paths))
	if err != nil {
		return err
	}
	if !exists {
		f, err = migrateAccounts(paths, c.store.State())
		if err != nil {
			return err
		}
	}

	c.mu.Lock()
	defer c.mu.Unlock()
	c.accounts = f
	c.activeID = f.Active
	if _, err := c.removeLegacyAccountsLocked(); err != nil {
		c.accounts = nil
		c.activeID = ""
		return err
	}
	active := c.activeAccountLocked()
	if active == nil && len(f.Accounts) > 0 {
		active = mostRecentlyUsedAccount(f)
		f.Active = active.ID
		if err := saveAccounts(accountsPath(paths), f); err != nil {
			return err
		}
		c.activeID = active.ID
	}
	c.since = time.Now()
	if active == nil {
		f.Active = ""
		c.activeID = ""
		c.email = ""
		c.tokens = nil
		c.pass = nil
		c.passPrepared = false
		_ = os.Remove(c.store.PassPath())
		c.state = StateUnauthenticated
		return nil
	}
	c.activeID = active.ID
	c.email = active.Email
	c.tokens = active.Tokens()
	c.startPassLocked()
	if c.accountSessionUsable(active) {
		c.state = StateIdle
		c.log.Logf(logging.Info, "auth", "restored session for %s", c.email)
	} else {
		c.state = StateUnauthenticated
	}
	return nil
}

// removeLegacyAccountsLocked prunes accounts left by the superseded opaque
// browser flow, persists the pruned store plus the rollback token copy, and
// selects the most recently used remaining account when the active one was
// removed. Callers hold c.mu.
func (c *Controller) removeLegacyAccountsLocked() (bool, error) {
	if c.accounts == nil {
		return false, nil
	}
	clearedFields := 0
	for _, a := range c.accounts.Accounts {
		if a != nil && a.Method == MethodPassword && a.Browser != nil {
			clearedFields++
		}
	}
	removed := removeLegacyBrowserAccounts(c.accounts)
	if removed == 0 && clearedFields == 0 {
		return false, nil
	}
	if removed > 0 && c.activeAccountLocked() == nil {
		if mru := mostRecentlyUsedAccount(c.accounts); mru != nil {
			c.activeID = mru.ID
			c.accounts.Active = mru.ID
		} else {
			c.activeID = ""
			c.accounts.Active = ""
		}
	}
	// Persist the cleanup and refresh the tokens.json rollback copy so a
	// removed opaque token cannot survive an upgrade.
	if err := c.saveAccountsLocked(true); err != nil {
		return true, err
	}
	if removed > 0 {
		c.legacyNotice = legacyBrowserRemovalNotice
		c.log.Logf(logging.Info, "auth", "removed %d legacy browser account(s)", removed)
	}
	return true, nil
}

// accountSessionUsable reports whether Start may present the active account
// as a usable session. Every method needs a live FxA access token or a refresh
// token, and a durable re-authentication flag always makes it unusable.
func (c *Controller) accountSessionUsable(a *Account) bool {
	if a == nil || a.ReauthRequired {
		return false
	}
	tokens := a.Tokens()
	if tokens == nil {
		return false
	}
	return c.fxa.AccessTokenValid(tokens) || strings.TrimSpace(tokens.RefreshToken) != ""
}

func findAccountLocked(f *accountsFile, id string) *Account {
	if f == nil || strings.TrimSpace(id) == "" {
		return nil
	}
	for _, a := range f.Accounts {
		if a != nil && a.ID == id {
			return a
		}
	}
	return nil
}

func mostRecentlyUsedAccount(f *accountsFile) *Account {
	if f == nil {
		return nil
	}
	var best *Account
	for _, a := range f.Accounts {
		if a == nil {
			continue
		}
		if best == nil || a.LastUsedAt.After(best.LastUsedAt) ||
			(a.LastUsedAt.Equal(best.LastUsedAt) && a.AddedAt.After(best.AddedAt)) {
			best = a
		}
	}
	return best
}

func emailAccount(f *accountsFile, email string) *Account {
	if f == nil {
		return nil
	}
	email = strings.TrimSpace(email)
	for _, a := range f.Accounts {
		if a != nil && strings.EqualFold(strings.TrimSpace(a.Email), email) {
			return a
		}
	}
	return nil
}

// tunnelActiveLocked reports whether switching accounts would race a live
// data path. Callers hold c.mu.
func (c *Controller) tunnelActiveLocked() bool {
	return c.session != nil || c.socksSrv != nil || c.resources != nil ||
		c.state == StateConnecting || c.state == StateConnected || c.state == StateProxyOnly
}

// activeAccountLocked returns the selected account. Callers hold c.mu.
func (c *Controller) activeAccountLocked() *Account {
	if c.accounts == nil {
		return nil
	}
	id := c.activeID
	if id == "" {
		id = c.accounts.Active
	}
	return findAccountLocked(c.accounts, id)
}

// setActiveLocked selects a, updates the session fields and bumps the auth
// generation. It does not clear the durable re-authentication flag or persist;
// the caller saves after mutating the file. Callers hold c.mu.
func (c *Controller) setActiveLocked(a *Account) {
	c.authGen++
	now := time.Now()
	c.since = now
	if a == nil {
		c.activeID = ""
		c.email = ""
		c.tokens = nil
		if c.accounts != nil {
			c.accounts.Active = ""
		}
		if !c.tunnelActiveLocked() {
			c.state = StateUnauthenticated
		}
		return
	}
	c.activeID = a.ID
	c.email = a.Email
	c.tokens = a.Tokens()
	a.LastUsedAt = now
	a.LastError = ""
	if c.accounts != nil {
		c.accounts.Active = a.ID
		c.accounts.LastMethod = a.Method
	}
	if !c.tunnelActiveLocked() {
		c.state = StateIdle
	}
}

// ensureAccountsLocked loads accounts.json for entry points that run before
// Start (the embedded Android engine and tests call login directly). Callers
// hold c.mu.
func (c *Controller) ensureAccountsLocked() error {
	if c.accounts != nil {
		return nil
	}
	paths := c.store.Paths()
	f, exists, err := loadAccounts(accountsPath(paths))
	if err != nil {
		return err
	}
	if !exists {
		f, err = migrateAccounts(paths, c.store.State())
		if err != nil {
			return err
		}
	}
	c.accounts = f
	if c.activeID == "" {
		c.activeID = f.Active
	}
	if _, err := c.removeLegacyAccountsLocked(); err != nil {
		return err
	}
	if c.activeAccountLocked() == nil && len(f.Accounts) > 0 {
		if a := mostRecentlyUsedAccount(f); a != nil {
			c.activeID = a.ID
			f.Active = a.ID
		}
	}
	return nil
}

// saveAccountsLocked persists the account file and the legacy state/token
// pair. Callers hold c.mu. A legacy token-copy failure is logged, never
// returned: accounts.json is the authoritative store.
func (c *Controller) saveAccountsLocked(syncLegacy bool) error {
	if c.accounts == nil {
		c.accounts = &accountsFile{Version: 2}
	}
	active := c.activeAccountLocked()
	if active == nil {
		c.accounts.Active = ""
	} else {
		c.accounts.Active = active.ID
	}
	path := accountsPath(c.store.Paths())
	if len(c.accounts.Accounts) == 0 {
		if err := os.Remove(path); err != nil && !os.IsNotExist(err) {
			return err
		}
	} else if err := saveAccounts(path, c.accounts); err != nil {
		return err
	}
	email := ""
	if active != nil {
		email = active.Email
	}
	if err := c.store.UpdateState(func(s *settings.State) { s.Email = email }); err != nil {
		c.log.Logf(logging.Warn, "auth", "could not persist account email: %v", err)
	}
	if syncLegacy {
		c.syncLegacyTokensLocked()
	}
	return nil
}

// syncLegacyTokensLocked rewrites the rollback copy. Callers hold c.mu.
func (c *Controller) syncLegacyTokensLocked() {
	var tokens *fxa.Tokens
	if a := c.activeAccountLocked(); a != nil {
		tokens = a.Tokens()
	}
	if err := syncTokensCopy(c.store.Paths().Tokens, tokens); err != nil {
		c.log.Logf(logging.Warn, "auth", "could not sync tokens.json: %v", err)
	}
}

// EnsureFreshToken renews the active account's stale access token. A browser
// account with a permanently rejected refresh token is marked for re-auth and
// kept; a password account keeps the existing drop-on-rejection behaviour.
func (c *Controller) EnsureFreshToken(ctx context.Context) error {
	c.mu.Lock()
	active := c.activeAccountLocked()
	tokens := c.tokens
	reauth := active != nil && active.ReauthRequired
	c.mu.Unlock()
	if tokens == nil {
		return errors.New("not signed in")
	}
	if reauth {
		return errors.New("the account needs sign-in again (kumiho login)")
	}
	if c.fxa.AccessTokenValid(tokens) {
		return nil
	}
	return c.refreshAccessToken(ctx)
}

// refreshAccessToken force-renews the access token (also used when Guardian
// rejects it mid-session). A MethodBrowser account whose refresh token is
// permanently rejected gets the durable re-auth flag and keeps its row; a
// password account is dropped exactly as before.
func (c *Controller) refreshAccessToken(ctx context.Context) error {
	c.mu.Lock()
	active := c.activeAccountLocked()
	tokens := c.tokens
	gen := c.authGen
	method, id := "", ""
	if active != nil {
		method, id = active.Method, active.ID
	}
	c.mu.Unlock()
	if tokens == nil {
		return errors.New("not signed in")
	}
	if strings.TrimSpace(tokens.RefreshToken) == "" {
		if method == MethodBrowser {
			c.markReauthIf(gen, true, id, "browser sign-in cannot be renewed; sign in again")
			return errors.New("the browser sign-in cannot be renewed; sign in again (kumiho login)")
		}
		c.dropActiveIf(gen, true, "stored session cannot be renewed")
		return errors.New("stored session cannot be renewed; sign in again")
	}

	refreshed, err := c.fxa.RefreshWithClient(ctx, tokens.RefreshToken, tokens.ClientID)
	if err != nil {
		if re := c.regionBlocked(err); re != nil {
			return re
		}
		var apiErr *fxa.APIError
		if errors.As(err, &apiErr) && apiErr.PermanentRefreshRejection() {
			if method == MethodBrowser {
				c.markReauthIf(gen, true, id, "browser refresh token rejected; sign in again")
			} else {
				c.dropActiveIf(gen, true, "refresh token rejected")
			}
		}
		return err
	}

	c.mu.Lock()
	if c.authGen != gen {
		c.mu.Unlock()
		return errRefreshSessionChanged
	}
	active = c.activeAccountLocked()
	if active == nil {
		// Legacy callers can still hold a token set without an account.
		if err := saveTokens(c.store.Paths().Tokens, refreshed); err != nil {
			c.mu.Unlock()
			return err
		}
	} else {
		old := active.FxA
		active.FxA = refreshed
		// Persist while still holding mu so a sign-out cannot bump the
		// generation and delete the account file between check and write.
		if err := c.saveAccountsLocked(true); err != nil {
			active.FxA = old
			c.mu.Unlock()
			return err
		}
	}
	c.tokens = refreshed
	c.mu.Unlock()
	c.log.Logf(logging.Info, "auth", "renewed FxA access token")
	c.notify()
	return nil
}

// LoginEmail starts the password login state machine. It no longer refuses
// when another account is signed in: accounts switch on completion.
func (c *Controller) LoginEmail(email string) api.LoginState {
	return c.LoginStart(MethodPassword, email, "")
}

// LoginStart starts a browser or password sign-in. accountID selects an
// existing account for re-authentication; an empty value adds/switches to the
// email's account.
func (c *Controller) LoginStart(method, email, accountID string) api.LoginState {
	method = strings.ToLower(strings.TrimSpace(method))
	if method == "" {
		method = MethodPassword
	}
	email = strings.TrimSpace(email)
	accountID = strings.TrimSpace(accountID)
	if method != MethodPassword && method != MethodBrowser {
		return api.LoginState{Step: "error", Error: fmt.Sprintf("unknown sign-in method %q", method)}
	}
	if email != "" && strings.IndexFunc(email, invalidEmailRune) >= 0 {
		return api.LoginState{
			Step:   "email",
			Method: loginMethod(method),
			Email:  email,
			Error:  "enter a valid email address",
		}
	}

	c.mu.Lock()
	if err := c.ensureAccountsLocked(); err != nil {
		c.mu.Unlock()
		return api.LoginState{Step: "error", Method: loginMethod(method), Email: email, Error: err.Error()}
	}
	target := findAccountLocked(c.accounts, accountID)
	if accountID != "" && target == nil {
		c.mu.Unlock()
		return api.LoginState{Step: "error", Method: loginMethod(method), Email: email, Error: "account not found"}
	}
	if target != nil && email == "" {
		email = target.Email
	}
	if c.browser != nil {
		// A flow past its deadline must not block a fresh sign-in of either
		// method even if no status poll has run since it expired.
		c.expireBrowserLocked(c.browser)
		if c.browser.active {
			if method == MethodBrowser {
				state := c.browser.state
				state.Error = "a browser sign-in is already in progress; cancel it first"
				c.mu.Unlock()
				return state
			}
			c.mu.Unlock()
			return api.LoginState{
				Step:   "error",
				Method: "email",
				Email:  email,
				Error:  "cancel the browser sign-in first",
			}
		}
		// A terminal browser state belongs to the previous attempt; clear it
		// before starting a new sign-in of either method.
		c.browser = nil
	}
	if method == MethodBrowser && c.pending != nil {
		c.mu.Unlock()
		return api.LoginState{
			Step:   "error",
			Method: MethodBrowser,
			Email:  email,
			Error:  "finish or cancel the password sign-in first",
		}
	}
	if method == MethodPassword && email == "" {
		c.mu.Unlock()
		return api.LoginState{Step: "email", Method: "email", Error: "email is required"}
	}
	if c.tunnelActiveLocked() && (accountID == "" || accountID != c.activeID) {
		c.mu.Unlock()
		return api.LoginState{
			Step:   "error",
			Method: loginMethod(method),
			Email:  email,
			Error:  "disconnect first; adding or switching accounts needs the tunnel off",
		}
	}
	if method == MethodBrowser {
		pkce, err := fxa.NewPKCE(c.fxa.Rand)
		if err != nil {
			c.mu.Unlock()
			return api.LoginState{
				Step:   "error",
				Method: MethodBrowser,
				Email:  email,
				Error:  friendlyBrowserError(err),
			}
		}
		loginID, err := newAccountID()
		if err != nil {
			c.mu.Unlock()
			return api.LoginState{
				Step:   "error",
				Method: MethodBrowser,
				Email:  email,
				Error:  friendlyBrowserError(err),
			}
		}
		// Re-authentication pins the stored account email and asks FxA to
		// force that identity; adding an account only prefills a supplied
		// email and lets the user change it.
		forceAuth := false
		if accountID != "" && target != nil {
			if stored := strings.TrimSpace(target.Email); stored != "" {
				email = stored
				forceAuth = true
			}
		}
		authorizationURL := c.fxa.AuthorizationURL(email, forceAuth, pkce.State, pkce.Challenge)
		b := &browserLogin{
			id:         loginID,
			state:      api.LoginState{Step: "browser", Method: MethodBrowser, URL: authorizationURL, LoginID: loginID},
			targetID:   accountID,
			active:     true,
			verifier:   pkce.Verifier,
			oauthState: pkce.State,
			created:    time.Now(),
			gen:        c.authGen,
		}
		c.browser = b
		state := b.state
		c.mu.Unlock()
		return state
	}
	// Clearing the old password before replacing the pending state means an
	// in-flight unblock/TOTP retry can never reuse a previous password.
	c.cancelPendingLocked()
	c.pending = &pendingLogin{
		email:    email,
		method:   "email",
		step:     "password",
		targetID: accountID,
	}
	c.mu.Unlock()
	return api.LoginState{Step: "password", Email: email, Method: "email"}
}

func loginMethod(method string) string {
	if method == MethodBrowser {
		return MethodBrowser
	}
	return "email"
}

// invalidEmailRune reports characters that never belong in an email address:
// control characters (Windows IME noise reaches the daemon as NUL) and
// whitespace.
func invalidEmailRune(r rune) bool { return r < 0x20 || r == 0x7f || unicode.IsSpace(r) }

// LoginPassword performs the FxA login and either completes it or moves to
// the 2FA or CAPTCHA step. A challenged request is answered by the person in
// the client; the daemon-owned run stays blocked inside the solver until
// LoginCaptcha delivers their answer.
func (c *Controller) LoginPassword(ctx context.Context, password string) api.LoginState {
	c.mu.Lock()
	pending := c.pending
	gen := c.authGen
	if pending == nil || pending.email == "" {
		c.mu.Unlock()
		return api.LoginState{Step: "email", Method: "email", Error: "enter your email first"}
	}
	if password == "" {
		email := pending.email
		c.mu.Unlock()
		return api.LoginState{Step: "password", Email: email, Method: "email", Error: "password is required"}
	}
	if pending.run != nil {
		if pending.step != "captcha" {
			email := pending.email
			c.mu.Unlock()
			return api.LoginState{Step: "password", Email: email, Method: "email", Error: "sign-in is already in progress"}
		}
		// A fresh password submit replaces the captcha attempt.
		pending.run.cancel()
		pending.run = nil
		pending.captcha = nil
		pending.captchaImage = ""
		pending.captchaTried = false
	}
	email := pending.email
	run := startLoginRunLocked(ctx, pending, "password", func(runCtx context.Context, run *loginRun) api.LoginState {
		return c.runPasswordLogin(runCtx, pending, run, gen, password)
	})
	c.mu.Unlock()
	return c.awaitLoginRun(ctx, pending, run, email)
}

// startLoginRunLocked installs the daemon-owned run for one sign-in step.
// Callers hold c.mu, have checked the pending flow and cleared any prior run.
// The run outlives the client call that starts it: its context drops the
// request's cancellation but keeps its values, and LoginCaptcha, LoginCancel
// or the deadline ends the wait.
func startLoginRunLocked(ctx context.Context, pending *pendingLogin, step string, fn func(context.Context, *loginRun) api.LoginState) *loginRun {
	runCtx, cancel := context.WithTimeout(context.WithoutCancel(ctx), loginStepTimeout)
	run := &loginRun{
		result:  make(chan api.LoginState, 1),
		captcha: make(chan *captchaChallenge),
		cancel:  cancel,
	}
	pending.run = run
	pending.step = step
	pending.captcha = nil
	pending.captchaImage = ""
	pending.captchaTried = false
	go func() {
		state := fn(runCtx, run)
		cancel()
		run.result <- state
	}()
	return run
}

// withPersonCaptcha bridges Fastly's image solver to one run. The solver
// blocks until LoginCaptcha delivers an answer or the run is canceled.
func withPersonCaptcha(ctx context.Context, run *loginRun) context.Context {
	return fastly.WithCaptchaSolver(ctx, func(ctx context.Context, image string) (string, error) {
		request := &captchaChallenge{image: image, answer: make(chan string, 1)}
		select {
		case run.captcha <- request:
		case <-ctx.Done():
			return "", ctx.Err()
		}
		select {
		case answer := <-request.answer:
			if strings.TrimSpace(answer) == "" {
				return "", context.Canceled
			}
			return answer, nil
		case <-ctx.Done():
			return "", ctx.Err()
		}
	})
}

// LoginCaptcha answers the image CAPTCHA a sign-in is waiting on. An empty
// answer asks for the browser flow instead, so a terminal client that cannot
// show an image still has a way forward.
func (c *Controller) LoginCaptcha(ctx context.Context, answer string) api.LoginState {
	answer = strings.TrimSpace(answer)
	c.mu.Lock()
	pending := c.pending
	if pending == nil || pending.email == "" || pending.run == nil ||
		pending.step != "captcha" || pending.captcha == nil {
		c.mu.Unlock()
		return api.LoginState{Step: "email", Method: "email", Error: "sign-in was interrupted; start again"}
	}
	run, request, email := pending.run, pending.captcha, pending.email
	if answer == "" {
		run.cancel()
		pending.run = nil
		pending.captcha = nil
		pending.captchaImage = ""
		pending.captchaTried = false
		c.mu.Unlock()
		c.log.Logf(logging.Warn, "auth", "sign-in for %s needs a captcha; switching to the browser", email)
		state, _ := c.startBrowserFallback(pending)
		return state
	}
	pending.captcha = nil
	pending.captchaImage = ""
	c.mu.Unlock()

	request.answer <- answer
	return c.awaitLoginRun(ctx, pending, run, email)
}

// awaitLoginRun waits for the run's final state or its next CAPTCHA. It
// publishes a waiting CAPTCHA on the pending state so status polls can render
// the same image.
func (c *Controller) awaitLoginRun(ctx context.Context, pending *pendingLogin, run *loginRun, email string) api.LoginState {
	for {
		select {
		case state := <-run.result:
			c.mu.Lock()
			if c.pending == pending && pending.run == run {
				pending.run = nil
				pending.captcha = nil
				pending.captchaImage = ""
				// A failed step must not leave the status view stuck on the
				// captcha page it just left.
				switch state.Step {
				case "password", "2fa":
					pending.step = state.Step
				}
			}
			c.mu.Unlock()
			return state
		case request := <-run.captcha:
			c.mu.Lock()
			if c.pending != pending || pending.run != run {
				c.mu.Unlock()
				// The flow was replaced or canceled; let the solver unwind.
				request.answer <- ""
				continue
			}
			first := !pending.captchaTried
			pending.step = "captcha"
			pending.captcha = request
			pending.captchaImage = request.image
			pending.captchaTried = true
			email = pending.email
			method := pending.method
			if method == "" {
				method = "email"
			}
			verificationMethod, verificationReason := pending.verificationMethod, pending.verificationReason
			c.mu.Unlock()
			state := api.LoginState{
				Step:               "captcha",
				Email:              email,
				Method:             method,
				VerificationMethod: verificationMethod,
				VerificationReason: verificationReason,
				CaptchaImage:       request.image,
			}
			if !first {
				state.Error = "that captcha answer was not accepted; try again"
			}
			c.log.Logf(logging.Warn, "auth", "sign-in for %s needs an image captcha", email)
			c.notify()
			return state
		case <-ctx.Done():
			c.mu.Lock()
			email = pending.email
			method := pending.method
			if method == "" {
				method = "email"
			}
			step := "password"
			if pending.verificationMethod != "" {
				step = "2fa"
			}
			if c.pending == pending && pending.run == run {
				pending.run = nil
				pending.captcha = nil
				pending.captchaImage = ""
				pending.step = step
			}
			c.mu.Unlock()
			run.cancel()
			return api.LoginState{Step: step, Email: email, Method: method, Error: "sign-in timed out; try again"}
		}
	}
}

// runPasswordLogin is the daemon-owned FxA call. It runs off the request
// goroutine so a CAPTCHA can pause it without blocking the control socket.
func (c *Controller) runPasswordLogin(ctx context.Context, pending *pendingLogin, run *loginRun, gen uint64, password string) api.LoginState {
	ctx = withPersonCaptcha(ctx, run)

	email := pending.email
	authPW := fxa.AuthPW(email, password)
	res, err := c.fxa.LoginWithAuthPW(ctx, email, authPW)
	if err != nil {
		// A sign-out or a replaced flow cancels the request; report that
		// fence instead of the transport error it produced.
		c.mu.Lock()
		changed := c.authGen != gen || c.pending != pending
		c.mu.Unlock()
		if changed {
			return api.LoginState{Step: "done", Email: email, Error: errLoginSessionChanged.Error()}
		}
		// A challenge is the one failure the browser can always clear. The
		// password form is a fast path, not the only door: continue in the
		// background-owned browser flow instead of dead-ending on Fastly.
		if ctx.Err() == nil && isChallengeError(err) {
			state, started := c.startBrowserFallback(pending)
			if started {
				c.log.Logf(logging.Warn, "auth", "password sign-in challenged for %s; continuing in the browser", email)
				return state
			}
			if state.Step == "done" || state.Step == "email" {
				// The browser could not start; its refusal (account limit,
				// active tunnel, bad email) is more useful than the generic
				// challenge error.
				c.log.Logf(logging.Warn, "auth", "password sign-in challenged for %s; browser fallback unavailable: %s", email, state.Error)
				return state
			}
		}
		var apiErr *fxa.APIError
		if errors.As(err, &apiErr) && apiErr.Errno == errnoAccountUnverified &&
			apiErr.VerificationReason == "unblock-code" {
			c.mu.Lock()
			if c.authGen != gen || c.pending != pending {
				c.mu.Unlock()
				return api.LoginState{Step: "done", Email: email, Error: errLoginSessionChanged.Error()}
			}
			pending.authPW = authPW
			pending.verificationMethod = apiErr.VerificationMethod
			pending.verificationReason = apiErr.VerificationReason
			pending.method = "unblock"
			pending.step = "2fa"
			c.mu.Unlock()

			state := api.LoginState{
				Step:               "2fa",
				Email:              email,
				Method:             "unblock",
				VerificationMethod: apiErr.VerificationMethod,
				VerificationReason: apiErr.VerificationReason,
			}
			if sendErr := c.fxa.SendUnblockCode(ctx, email); sendErr != nil {
				c.log.Logf(logging.Warn, "auth", "could not send unblock code for %s: %v", email, sendErr)
				state.Error = "could not send the unblock code: " + friendlyLoginError(sendErr) +
					"; enter a code if you already have one"
			} else {
				c.log.Logf(logging.Info, "auth", "unblock code sent to %s", email)
			}
			return state
		}
		c.mu.Lock()
		if c.pending == pending {
			pending.authPW = ""
		}
		c.mu.Unlock()
		c.log.Logf(logging.Warn, "auth", "login failed for %s: %v", email, err)
		return api.LoginState{Step: "password", Email: email, Method: "email", Error: friendlyLoginError(err)}
	}
	if !res.Verified {
		method := "2fa"
		if res.VerificationMethod == "totp-2fa" {
			method = "totp"
		}
		c.mu.Lock()
		if c.authGen != gen || c.pending != pending {
			c.mu.Unlock()
			return api.LoginState{Step: "done", Email: email, Error: errLoginSessionChanged.Error()}
		}
		pending.sessionToken = res.SessionToken
		pending.verificationMethod = res.VerificationMethod
		pending.verificationReason = res.VerificationReason
		pending.method = method
		pending.step = "2fa"
		c.mu.Unlock()
		c.log.Logf(logging.Info, "auth", "verification required (%s) for %s", res.VerificationMethod, email)
		return api.LoginState{
			Step:               "2fa",
			Email:              email,
			Method:             method,
			VerificationMethod: res.VerificationMethod,
			VerificationReason: res.VerificationReason,
		}
	}
	// The password already authenticated the session; a failed token
	// exchange can retry without asking for a code that does not exist.
	c.markSessionVerified(pending, gen, res.SessionToken)
	return c.completeLogin(ctx, email, res.SessionToken, gen)
}

// startBrowserFallback abandons a password attempt that hit the anti-bot edge
// and starts the equivalent browser flow for the same email and account. The
// browser path runs Mozilla's own page, so a Fastly challenge change cannot
// break it. started is false when the browser flow cannot start (for example
// the tunnel came up between the request and the fallback); the password
// pending state is restored so the caller can still report the challenge or
// surface the browser's refusal.
func (c *Controller) startBrowserFallback(pending *pendingLogin) (api.LoginState, bool) {
	if pending == nil {
		return api.LoginState{}, false
	}
	c.mu.Lock()
	if c.pending != pending {
		c.mu.Unlock()
		return api.LoginState{}, false
	}
	email, targetID := pending.email, pending.targetID
	if pending.run != nil {
		pending.run.cancel()
		pending.run = nil
	}
	c.cancelPendingLocked()
	c.mu.Unlock()

	state := c.LoginStart(MethodBrowser, email, targetID)
	if state.Step == "browser" && state.URL != "" {
		// The state is healthy: Error stays empty so every client opens the
		// WebView and starts polling instead of treating the notice as a
		// failed flow. The caller logs why the form switched.
		return state, true
	}

	c.mu.Lock()
	if c.pending == nil && c.browser == nil {
		c.pending = pending
	}
	c.mu.Unlock()
	return state, false
}

// isChallengeError reports whether err is a Fastly anti-bot challenge (or a
// solver failure joined to one), as opposed to a normal API rejection.
func isChallengeError(err error) bool {
	var chErr *fxa.ChallengeError
	return errors.As(err, &chErr)
}

// Login2FA verifies an authenticator code, an unblock code, the emailed
// code, or with an empty code re-checks the email-link flow via
// GET /session/status. Resend asks Firefox Accounts for a fresh code
// instead of submitting one.
func (c *Controller) Login2FA(ctx context.Context, p api.Login2FAPayload) api.LoginState {
	code := strings.TrimSpace(p.Code)
	c.mu.Lock()
	pending := c.pending
	gen := c.authGen
	if pending == nil || pending.email == "" {
		c.mu.Unlock()
		return api.LoginState{Step: "email", Method: "email", Error: "sign-in was interrupted; start again"}
	}
	if pending.run != nil {
		if pending.step != "captcha" {
			email := pending.email
			c.mu.Unlock()
			return api.LoginState{Step: "2fa", Email: email, Method: "2fa", Error: "sign-in is already in progress"}
		}
		// A fresh code submit replaces the captcha attempt.
		pending.run.cancel()
		pending.run = nil
		pending.captcha = nil
		pending.captchaImage = ""
		pending.captchaTried = false
	}
	req := login2faRequest{
		email:              pending.email,
		sessionToken:       pending.sessionToken,
		authPW:             pending.authPW,
		verificationMethod: pending.verificationMethod,
		verificationReason: pending.verificationReason,
		method:             pending.method,
		code:               code,
		sessionVerified:    pending.sessionVerified,
		resend:             p.Resend,
	}
	// Reject states that cannot make a request before starting a worker.
	if req.resend && req.verificationMethod == "totp-2fa" {
		c.mu.Unlock()
		return login2faState(req, "totp", "resend is not available for an authenticator code")
	}
	if req.resend && req.verificationMethod == "email" {
		c.mu.Unlock()
		return login2faState(req, "email", "resend is not available for the email link")
	}
	unblock := req.verificationMethod == "email-2fa" && req.verificationReason == "unblock-code"
	if req.sessionToken == "" && !unblock {
		c.mu.Unlock()
		return api.LoginState{Step: "email", Method: "email", Error: "sign-in was interrupted; start again"}
	}
	if !req.resend && !req.sessionVerified {
		switch {
		case req.verificationMethod == "totp-2fa" && req.code == "":
			c.mu.Unlock()
			return login2faState(req, "totp", "enter the authenticator code")
		case unblock && req.code == "":
			c.mu.Unlock()
			return login2faState(req, "unblock", "enter the unblock code sent to your email")
		}
	}
	run := startLoginRunLocked(ctx, pending, "2fa", func(runCtx context.Context, run *loginRun) api.LoginState {
		return c.run2FA(runCtx, pending, run, gen, req)
	})
	c.mu.Unlock()
	return c.awaitLoginRun(ctx, pending, run, req.email)
}

// login2faMethod names the verification surface a request belongs to.
func login2faMethod(req login2faRequest) string {
	switch {
	case req.verificationMethod == "totp-2fa":
		return "totp"
	case req.verificationMethod == "email-2fa" && req.verificationReason == "unblock-code":
		return "unblock"
	}
	if req.method == "" {
		return "2fa"
	}
	return req.method
}

// login2faState keeps the verification fields on a 2FA reply so the client
// returns to the same code screen after an error or a resend.
func login2faState(req login2faRequest, method, message string) api.LoginState {
	return api.LoginState{
		Step:               "2fa",
		Email:              req.email,
		Method:             method,
		VerificationMethod: req.verificationMethod,
		VerificationReason: req.verificationReason,
		Error:              message,
	}
}

// run2FA is the daemon-owned verification and token exchange. It runs off
// the request goroutine so a challenge on any step can wait for a person.
func (c *Controller) run2FA(ctx context.Context, pending *pendingLogin, run *loginRun, gen uint64, req login2faRequest) api.LoginState {
	ctx = withPersonCaptcha(ctx, run)
	method := login2faMethod(req)

	// The code was already accepted on an earlier submit; a failed token
	// exchange must not ask for a code the server has consumed.
	if req.sessionVerified {
		return c.completeLogin(ctx, req.email, req.sessionToken, gen)
	}

	switch {
	case req.verificationMethod == "totp-2fa":
		if err := c.fxa.VerifyTOTP(ctx, req.sessionToken, req.code); err != nil {
			c.log.Logf(logging.Warn, "auth", "authenticator verification for %s failed: %v", req.email, err)
			return login2faState(req, "totp", friendlyLoginError(err))
		}
		c.markSessionVerified(pending, gen, req.sessionToken)
	case req.verificationMethod == "email-2fa" && req.verificationReason == "unblock-code":
		if req.resend {
			if err := c.fxa.SendUnblockCode(ctx, req.email); err != nil {
				c.log.Logf(logging.Warn, "auth", "could not resend the unblock code for %s: %v", req.email, err)
				return login2faState(req, "unblock", friendlyLoginError(err))
			}
			c.log.Logf(logging.Info, "auth", "unblock code resent to %s", req.email)
			state := login2faState(req, "unblock", "")
			state.CodeSent = true
			return state
		}
		res, err := c.fxa.LoginUnblock(ctx, req.email, req.authPW, req.code)
		if err != nil {
			c.log.Logf(logging.Warn, "auth", "unblock verification for %s failed: %v", req.email, err)
			return login2faState(req, "unblock", friendlyLoginError(err))
		}
		if !res.Verified {
			c.mu.Lock()
			if c.authGen != gen || c.pending != pending {
				c.mu.Unlock()
				return api.LoginState{Step: "done", Email: req.email, Error: errLoginSessionChanged.Error()}
			}
			pending.sessionToken = res.SessionToken
			if res.VerificationMethod != "" {
				pending.verificationMethod = res.VerificationMethod
			}
			if res.VerificationReason != "" {
				pending.verificationReason = res.VerificationReason
			}
			pending.method = "unblock"
			pending.step = "2fa"
			state := api.LoginState{
				Step:               "2fa",
				Email:              pending.email,
				Method:             "unblock",
				VerificationMethod: pending.verificationMethod,
				VerificationReason: pending.verificationReason,
			}
			c.mu.Unlock()
			return state
		}
		// The unblock code authenticated the session; a failed token
		// exchange can retry without asking for the consumed code again.
		c.markSessionVerified(pending, gen, res.SessionToken)
		return c.completeLogin(ctx, req.email, res.SessionToken, gen)

	default:
		if req.resend {
			if err := c.fxa.ResendCode(ctx, req.sessionToken); err != nil {
				c.log.Logf(logging.Warn, "auth", "could not resend the verification code for %s: %v", req.email, err)
				return login2faState(req, method, friendlyLoginError(err))
			}
			c.log.Logf(logging.Info, "auth", "verification code resent to %s", req.email)
			state := login2faState(req, method, "")
			state.CodeSent = true
			return state
		}
		if req.code == "" {
			state, err := c.fxa.SessionStatus(ctx, req.sessionToken)
			if err != nil {
				c.log.Logf(logging.Warn, "auth", "session status for %s failed: %v", req.email, err)
				return login2faState(req, method, friendlyLoginError(err))
			}
			if state != "verified" {
				return login2faState(req, method, "email link not confirmed yet; click the link in the email, then press Enter")
			}
		} else if err := c.fxa.VerifyCode(ctx, req.sessionToken, req.code); err != nil {
			c.log.Logf(logging.Warn, "auth", "verification code for %s failed: %v", req.email, err)
			return login2faState(req, method, friendlyLoginError(err))
		}
		c.markSessionVerified(pending, gen, req.sessionToken)
	}
	return c.completeLogin(ctx, req.email, req.sessionToken, gen)
}

// markSessionVerified records that the server accepted the password or code,
// so a later retry can skip straight to the token exchange. A non-empty
// session token is remembered for that retry.
func (c *Controller) markSessionVerified(pending *pendingLogin, gen uint64, sessionToken string) {
	c.mu.Lock()
	if c.authGen == gen && c.pending == pending {
		if sessionToken != "" {
			pending.sessionToken = sessionToken
		}
		pending.sessionVerified = true
	}
	c.mu.Unlock()
}

func (c *Controller) completeLogin(ctx context.Context, email, sessionToken string, gen uint64) api.LoginState {
	c.mu.Lock()
	pending := c.pending
	targetID := ""
	if pending != nil {
		targetID = pending.targetID
	}
	c.mu.Unlock()

	tokens, err := c.fxa.ExchangeSession(ctx, sessionToken)
	if err != nil && ctx.Err() == nil {
		// The legacy fxa-credentials route is the historical path and still
		// answers on some hosts; keep it as the second attempt.
		legacyTokens, legacyErr := c.fxa.OAuthToken(ctx, sessionToken)
		if legacyErr == nil {
			tokens, err = legacyTokens, nil
		} else if isChallengeError(legacyErr) || !isChallengeError(err) {
			err = legacyErr
		}
	}
	if err != nil {
		// The token exchange is the one step with no code left to retry: a
		// hard edge block there must not dead-end the whole sign-in. Hand the
		// same account to the browser flow, exactly like a challenged
		// password request.
		if ctx.Err() == nil && isChallengeError(err) {
			state, started := c.startBrowserFallback(pending)
			if started {
				c.log.Logf(logging.Warn, "auth", "token exchange for %s is blocked; continuing in the browser", email)
				return state
			}
			if state.Step == "done" || state.Step == "email" {
				c.log.Logf(logging.Warn, "auth", "token exchange for %s is blocked; browser fallback unavailable: %s", email, state.Error)
				return state
			}
		}
		c.log.Logf(logging.Warn, "auth", "could not fetch OAuth tokens for %s: %v", email, err)
		c.mu.Lock()
		if pending == nil || c.authGen != gen || c.pending != pending {
			c.mu.Unlock()
			return api.LoginState{Step: "done", Email: email, Error: errLoginSessionChanged.Error()}
		}
		// A password-only attempt has no code screen to return to: keep the
		// error on the password step so a retry is possible there.
		step := "2fa"
		if pending.verificationMethod == "" {
			step = "password"
		}
		state := api.LoginState{
			Step:               step,
			Email:              email,
			Method:             pending.method,
			VerificationMethod: pending.verificationMethod,
			VerificationReason: pending.verificationReason,
			Error:              "could not fetch OAuth tokens: " + friendlyLoginError(err),
		}
		c.mu.Unlock()
		return state
	}

	c.mu.Lock()
	if pending == nil || c.authGen != gen || c.pending != pending {
		c.mu.Unlock()
		return api.LoginState{Step: "done", Email: email, Error: errLoginSessionChanged.Error()}
	}
	if targetID != "" {
		target := findAccountLocked(c.accounts, targetID)
		if target == nil {
			c.cancelPendingLocked()
			c.mu.Unlock()
			return api.LoginState{Step: "error", Email: email, Error: "account not found"}
		}
		if !strings.EqualFold(strings.TrimSpace(target.Email), strings.TrimSpace(email)) {
			c.cancelPendingLocked()
			c.mu.Unlock()
			return api.LoginState{
				Step:  "error",
				Email: email,
				Error: "the sign-in email does not match the account being re-authenticated",
			}
		}
	}
	if c.accounts == nil {
		c.accounts = &accountsFile{Version: 2}
	}
	// Everything below mutates the store and the session fields. Keep a
	// snapshot so a failed save leaves no half-applied account behind.
	previousAccounts := cloneAccountsFile(c.accounts)
	previousActive := c.activeID
	previousEmail := c.email
	previousTokens := c.tokens
	previousState, previousSince, previousAuthGen := c.state, c.since, c.authGen
	previousPass, previousPassPrepared := c.pass, c.passPrepared
	existing := emailAccount(c.accounts, email)
	if c.tunnelActiveLocked() && (existing == nil || existing.ID != c.activeID) {
		c.cancelPendingLocked()
		c.mu.Unlock()
		return api.LoginState{
			Step:  "error",
			Email: email,
			Error: "disconnect first; the tunnel came up while signing in to another account",
		}
	}
	candidate := &Account{
		Email:      email,
		Method:     MethodPassword,
		FxA:        tokens,
		LastUsedAt: time.Now(),
	}
	account, err := c.accounts.upsert(candidate)
	if errors.Is(err, ErrAccountLimit) {
		c.cancelPendingLocked()
		c.mu.Unlock()
		return api.LoginState{Step: "done", Email: email, Error: "account limit reached (5); remove one first"}
	}
	if err != nil {
		c.cancelPendingLocked()
		c.mu.Unlock()
		return api.LoginState{Step: "done", Email: email, Error: "signed in, but saving the account failed: " + err.Error()}
	}
	// A successful password sign-in also clears a stale durable re-auth flag
	// and any leftover opaque browser token on the same email. Only login
	// clears it; switching accounts does not.
	account.ReauthRequired = false
	account.Browser = nil
	account.LastError = ""
	c.accounts.LastMethod = MethodPassword
	// Save the account and rollback token copy before publishing the new
	// session fields. c.mu is held throughout, so no client can observe the
	// temporary active ID.
	c.activeID = account.ID
	account.LastUsedAt = time.Now()
	if err := c.saveAccountsLocked(true); err != nil {
		c.accounts = previousAccounts
		c.activeID, c.email, c.tokens = previousActive, previousEmail, previousTokens
		c.state, c.since, c.authGen = previousState, previousSince, previousAuthGen
		c.pass, c.passPrepared = previousPass, previousPassPrepared
		c.mu.Unlock()
		return api.LoginState{Step: "done", Email: email, Error: "signed in, but persisting the account failed: " + err.Error()}
	}
	c.setActiveLocked(account)
	c.cancelPendingLocked()
	activeEmail := account.Email
	c.mu.Unlock()

	if !strings.EqualFold(previousEmail, activeEmail) {
		c.mu.Lock()
		c.discardCachedPassLocked()
		c.mu.Unlock()
		c.deletePassFile()
	}
	c.log.Logf(logging.Info, "auth", "signed in as %s", activeEmail)
	c.notify()
	return api.LoginState{Step: "done", Email: activeEmail}
}

func badRequestError(message string) error {
	return &api.RemoteError{Code: api.CodeBadRequest, Message: message}
}

// Accounts returns the Account screen snapshot.
func (c *Controller) Accounts() api.AccountsView {
	c.mu.Lock()
	defer c.mu.Unlock()
	var loadErr error
	if c.accounts == nil {
		loadErr = c.ensureAccountsLocked()
	}
	view := summarizeAccounts(c.accounts, c.store.EffectiveConfig())
	switch {
	case c.rotationNotice != "":
		view.Notice = c.rotationNotice
	case c.legacyNotice != "":
		view.Notice = c.legacyNotice
		c.legacyNotice = ""
	}
	if loadErr != nil {
		view.Error = loadErr.Error()
	}
	return view
}

// UseAccount switches the active account. It refuses while a tunnel is up so
// an account never changes under live streams.
func (c *Controller) UseAccount(id string) error {
	id = strings.TrimSpace(id)
	c.mu.Lock()
	if err := c.ensureAccountsLocked(); err != nil {
		c.mu.Unlock()
		return err
	}
	a := findAccountLocked(c.accounts, id)
	if a == nil {
		c.mu.Unlock()
		return badRequestError("account not found")
	}
	if c.tunnelActiveLocked() {
		c.mu.Unlock()
		return badRequestError("disconnect first; switching accounts needs the tunnel off")
	}
	previousStore := cloneAccountsFile(c.accounts)
	previousActiveID, previousEmail, previousTokens := c.activeID, c.email, c.tokens
	previousState, previousSince, previousAuthGen := c.state, c.since, c.authGen
	previousPass, previousPassPrepared := c.pass, c.passPrepared
	c.setActiveLocked(a)
	c.pass = nil
	c.passPrepared = false
	err := c.saveAccountsLocked(true)
	if err != nil {
		c.accounts = previousStore
		c.activeID, c.email, c.tokens = previousActiveID, previousEmail, previousTokens
		c.state, c.since, c.authGen = previousState, previousSince, previousAuthGen
		c.pass, c.passPrepared = previousPass, previousPassPrepared
		c.mu.Unlock()
		return err
	}
	c.mu.Unlock()
	c.deletePassFile()
	c.notify()
	return nil
}

// RemoveAccount removes one account and selects the most recently used
// remaining account when the active one was removed.
func (c *Controller) RemoveAccount(id string) error {
	id = strings.TrimSpace(id)
	c.mu.Lock()
	if err := c.ensureAccountsLocked(); err != nil {
		c.mu.Unlock()
		return err
	}
	a := findAccountLocked(c.accounts, id)
	if a == nil {
		c.mu.Unlock()
		return badRequestError("account not found")
	}
	activeRemoved := a.ID == c.activeID
	if activeRemoved && c.tunnelActiveLocked() {
		c.mu.Unlock()
		return badRequestError("disconnect first; removing the active account needs the tunnel off")
	}
	removedTokens := a.Tokens()
	if len(c.accounts.Accounts) == 1 {
		c.mu.Unlock()
		c.clearSession("account removed")
		c.revokeAccountTokens(removedTokens)
		return nil
	}
	previousStore := cloneAccountsFile(c.accounts)
	previousActiveID, previousEmail, previousTokens := c.activeID, c.email, c.tokens
	previousState, previousSince, previousAuthGen := c.state, c.since, c.authGen
	previousPass, previousPassPrepared := c.pass, c.passPrepared
	kept := make([]*Account, 0, len(c.accounts.Accounts)-1)
	for _, existing := range c.accounts.Accounts {
		if existing.ID != a.ID {
			kept = append(kept, existing)
		}
	}
	c.accounts.Accounts = kept
	if activeRemoved {
		c.setActiveLocked(mostRecentlyUsedAccount(c.accounts))
		c.pass = nil
		c.passPrepared = false
	}
	err := c.saveAccountsLocked(true)
	if err != nil {
		c.accounts = previousStore
		c.activeID, c.email, c.tokens = previousActiveID, previousEmail, previousTokens
		c.state, c.since, c.authGen = previousState, previousSince, previousAuthGen
		c.pass, c.passPrepared = previousPass, previousPassPrepared
		c.mu.Unlock()
		return err
	}
	if c.pending != nil && c.pending.targetID == a.ID {
		c.cancelPendingLocked()
	}
	c.mu.Unlock()
	if activeRemoved {
		c.deletePassFile()
	}
	c.revokeAccountTokens(removedTokens)
	c.notify()
	return nil
}

// UpdateAccount renames one account. An empty label resets it to the email.
func (c *Controller) UpdateAccount(id, label string) error {
	id = strings.TrimSpace(id)
	c.mu.Lock()
	if err := c.ensureAccountsLocked(); err != nil {
		c.mu.Unlock()
		return err
	}
	a := findAccountLocked(c.accounts, id)
	if a == nil {
		c.mu.Unlock()
		return badRequestError("account not found")
	}
	normalized, err := normalizeLabel(label, a.Email)
	if err != nil {
		c.mu.Unlock()
		return badRequestError(err.Error())
	}
	previousLabel := a.Label
	a.Label = normalized
	err = c.saveAccountsLocked(false)
	if err != nil {
		a.Label = previousLabel
	}
	c.mu.Unlock()
	if err != nil {
		return err
	}
	c.notify()
	return nil
}

// SetAccountRotation changes the next-connect rotation settings. A threshold
// of zero keeps the current value; otherwise it must be 1-50.
func (c *Controller) SetAccountRotation(enabled bool, threshold int) error {
	if threshold < 0 || threshold > 50 {
		return badRequestError("rotation_threshold must be between 1 and 50 (or 0 to keep it)")
	}
	value := "off"
	if enabled {
		value = "on"
	}
	if err := c.store.SetOverride("account_rotation", value); err != nil {
		return accountSettingError("account_rotation", err)
	}
	if threshold > 0 {
		if err := c.store.SetOverride("rotation_threshold", strconv.Itoa(threshold)); err != nil {
			return accountSettingError("rotation_threshold", err)
		}
	}
	c.notify()
	return nil
}

func accountSettingError(key string, err error) error {
	if errors.Is(err, settings.ErrUnknownSetting) {
		return &api.RemoteError{
			Code:    api.CodeUnsupportedSetting,
			Message: fmt.Sprintf("setting %q is not runtime-changeable yet", key),
		}
	}
	return &api.RemoteError{Code: api.CodeBadRequest, Message: err.Error()}
}

// pendingStateLocked returns the sign-in step visible in Snapshot. Callers
// hold c.mu.
func (c *Controller) pendingStateLocked() *api.LoginState {
	if c.browser != nil {
		state := c.browser.state
		return &state
	}
	if c.pending == nil || c.pending.email == "" {
		return nil
	}
	step := c.pending.step
	if step == "" {
		step = "password"
	}
	return &api.LoginState{
		Step:               step,
		Email:              c.pending.email,
		Method:             c.pending.method,
		VerificationMethod: c.pending.verificationMethod,
		VerificationReason: c.pending.verificationReason,
		CaptchaImage:       c.pending.captchaImage,
	}
}

// cancelPendingLocked stops the pending password flow, including any
// in-flight FxA call, and forgets it. Callers hold c.mu.
func (c *Controller) cancelPendingLocked() {
	if c.pending == nil {
		return
	}
	if c.pending.run != nil {
		c.pending.run.cancel()
		c.pending.run = nil
	}
	c.pending.authPW = ""
	c.pending = nil
}

// cancelPending stops and forgets any pending password flow.
func (c *Controller) cancelPending() {
	c.mu.Lock()
	c.cancelPendingLocked()
	c.mu.Unlock()
}

// Logout best-effort revokes every stored FxA refresh token, then always
// clears local state and returns to UNAUTHENTICATED. A failed or offline
// revoke never blocks local sign-out.
func (c *Controller) Logout() error {
	c.revokeRefreshTokens()
	c.clearSession("user logout")
	return nil
}

// revokeAccountTokens best-effort destroys one removed account's refresh
// token. Local removal never depends on the result.
func (c *Controller) revokeAccountTokens(t *fxa.Tokens) {
	if t == nil || strings.TrimSpace(t.RefreshToken) == "" {
		return
	}
	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	if err := c.fxa.Destroy(ctx, t.RefreshToken); err != nil {
		c.log.Logf(logging.Warn, "auth", "could not revoke the removed account's refresh token: %v", err)
	}
}

// revokeRefreshTokens calls the FxA destroy endpoint for every distinct
// refresh token in the account store (and the active token set) under one
// five-second budget. Failures are logged and ignored; local sign-out follows
// regardless.
func (c *Controller) revokeRefreshTokens() {
	c.mu.Lock()
	var refreshTokens []string
	seen := make(map[string]struct{})
	add := func(t *fxa.Tokens) {
		if t == nil {
			return
		}
		token := strings.TrimSpace(t.RefreshToken)
		if token == "" {
			return
		}
		if _, ok := seen[token]; ok {
			return
		}
		seen[token] = struct{}{}
		refreshTokens = append(refreshTokens, token)
	}
	if c.accounts != nil {
		for _, a := range c.accounts.Accounts {
			if a != nil {
				add(a.FxA)
			}
		}
	}
	add(c.tokens)
	c.mu.Unlock()
	if len(refreshTokens) == 0 {
		return
	}

	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	for _, token := range refreshTokens {
		if err := c.fxa.Destroy(ctx, token); err != nil {
			c.log.Logf(logging.Warn, "auth", "could not revoke a Firefox account refresh token: %v", err)
		}
	}
	c.log.Logf(logging.Info, "auth", "attempted to revoke %d Firefox account refresh token(s)", len(refreshTokens))
}

func (c *Controller) clearSession(reason string) {
	c.clearSessionIf(0, false, reason)
}

// clearSessionIf resets the controller to UNAUTHENTICATED. When requireMatch
// is set it only clears if the auth generation still equals gen, so a stale
// in-flight refresh cannot sign out a newer session.
func (c *Controller) clearSessionIf(gen uint64, requireMatch bool, reason string) bool {
	c.mu.Lock()
	if requireMatch && c.authGen != gen {
		c.mu.Unlock()
		return false
	}
	// A browser flow must not outlive the session: cancel it before the
	// account swap and tunnel teardown. Its Wait result is discarded by the
	// generation fence below even if it completed concurrently.
	c.cancelBrowserLocked()
	// Bump the generation before clearing the token file below: an in-flight
	// refresh that captured the old generation must neither publish nor save
	// after sign-out, whichever side wins the race.
	c.authGen++
	clearedGen := c.authGen
	c.tokens = nil
	c.cancelPendingLocked()
	c.email = ""
	c.accounts = nil
	c.activeID = ""
	c.rotationNotice = ""
	c.legacyNotice = ""
	c.state = StateUnauthenticated
	c.since = time.Now()
	// Signing out wipes the account and usage view: an unauthenticated
	// snapshot must not expose the previous session's quota, exit, totals,
	// rates or pass (v0.4.0 spec). Clear the full set before the tunnel
	// teardown so a slow teardown cannot leave account data visible.
	c.quota = nil
	c.exitIP = ""
	c.exitCountry = ""
	c.totalsUp = 0
	c.totalsDown = 0
	c.ratesUp = 0
	c.ratesDown = 0
	c.pass = nil
	c.passPrepared = false
	c.mu.Unlock()

	c.stopTunnel("session cleared")

	var clearErr, accountsErr, stateErr error
	cleared := false
	c.mu.Lock()
	// A new sign-in may have completed while the tunnel was tearing down.
	// Keep its files and persisted email; the old generation must not delete
	// or overwrite the newer session's credentials.
	if c.authGen == clearedGen {
		cleared = true
		clearErr = clearTokens(c.store.Paths().Tokens)
		if rmErr := os.Remove(c.store.PassPath()); rmErr != nil && !os.IsNotExist(rmErr) {
			c.log.Logf(logging.Warn, "auth", "could not remove the prepared pass: %v", rmErr)
		}
		if err := os.Remove(accountsPath(c.store.Paths())); err != nil && !os.IsNotExist(err) {
			accountsErr = err
		}
		stateErr = c.store.UpdateState(func(s *settings.State) { s.Email = "" })
	}
	c.mu.Unlock()

	if clearErr != nil {
		c.log.Logf(logging.Warn, "auth", "could not remove tokens: %v", clearErr)
	}
	if accountsErr != nil {
		c.log.Logf(logging.Warn, "auth", "could not remove accounts: %v", accountsErr)
	}
	if stateErr != nil {
		c.log.Logf(logging.Warn, "auth", "could not clear stored email: %v", stateErr)
	}
	if cleared {
		c.log.Logf(logging.Info, "auth", "session cleared (%s)", reason)
	} else {
		c.log.Logf(logging.Info, "auth", "session cleared (%s); a newer sign-in kept its credentials", reason)
	}
	c.notify()
	return true
}

// dropActiveIf removes only the active account after a permanent token
// failure and selects the most recently used remaining account. It runs only
// without a live tunnel: an active tunnel is torn down first, so streams never
// switch accounts underneath. When no account remains the whole session is
// cleared. The generation fence prevents an in-flight refresh from dropping a
// newer login.
func (c *Controller) dropActiveIf(gen uint64, requireMatch bool, reason string) bool {
	c.mu.Lock()
	if requireMatch && c.authGen != gen {
		c.mu.Unlock()
		return false
	}
	if c.accounts == nil || len(c.accounts.Accounts) == 0 || c.activeAccountLocked() == nil {
		c.mu.Unlock()
		return c.clearSessionIf(gen, requireMatch, reason)
	}
	if c.tunnelActiveLocked() {
		c.mu.Unlock()
		c.stopTunnel("account removed")
		c.mu.Lock()
		if requireMatch && c.authGen != gen {
			c.mu.Unlock()
			return false
		}
	}
	if c.accounts == nil || len(c.accounts.Accounts) <= 1 || c.activeAccountLocked() == nil {
		c.mu.Unlock()
		return c.clearSessionIf(gen, requireMatch, reason)
	}
	active := c.activeAccountLocked()
	kept := c.accounts.Accounts[:0]
	for _, a := range c.accounts.Accounts {
		if a.ID != active.ID {
			kept = append(kept, a)
		}
	}
	c.accounts.Accounts = kept
	c.setActiveLocked(mostRecentlyUsedAccount(c.accounts))
	if c.pending != nil && c.pending.targetID == active.ID {
		c.cancelPendingLocked()
	}
	err := c.saveAccountsLocked(true)
	c.mu.Unlock()
	if err != nil {
		c.log.Logf(logging.Warn, "auth", "could not persist account removal: %v", err)
	}
	c.log.Logf(logging.Warn, "auth", "account removed: %s", reason)
	c.notify()
	return true
}

// Snapshot returns the current status for TUI/CLI clients.
func (c *Controller) Snapshot() api.Status {
	c.mu.Lock()
	defer c.mu.Unlock()
	persisted := c.store.State()
	// An unauthenticated snapshot must not expose the previous session's
	// account or usage data, even during a short teardown window in which a
	// live session object is still attached.
	accountVisible := c.state != StateUnauthenticated
	email := c.email
	if !accountVisible {
		email = ""
	}
	st := api.Status{
		State:         string(c.state),
		Authenticated: c.tokens != nil && accountVisible,
		Email:         email,
		Since:         c.since.Unix(),
		KillSwitch:    c.store.EffectiveKillSwitch(),
		Autoconnect:   c.store.EffectiveAutoconnect(),
		Location:      persisted.SelectedLocation,
		Server:        persisted.SelectedServer,
		ProxyOnly:     c.state == StateProxyOnly || (persisted.ProxyOnly != nil && *persisted.ProxyOnly),
	}
	if accountVisible && c.tokens != nil {
		st.TokenExpires = c.tokens.ExpiresAt
	}
	if accountVisible && c.pass != nil {
		st.PassExpires = c.pass.ExpiresAt
	}
	if accountVisible && c.quota != nil {
		st.Quota = c.quota
	}
	if accountVisible && c.session != nil {
		st.ExitIP, st.ExitCountry = c.exitIP, c.exitCountry
		up, down := c.session.Totals()
		if up == 0 && down == 0 {
			up, down = c.totalsUp, c.totalsDown
		}
		st.Totals = &api.ByteCounters{Up: up, Down: down}
		st.Rates = &api.ByteRates{Up: c.ratesUp, Down: c.ratesDown}
	} else if accountVisible && (c.totalsUp > 0 || c.totalsDown > 0) {
		// Keep the last session's totals visible after disconnect.
		st.Totals = &api.ByteCounters{Up: c.totalsUp, Down: c.totalsDown}
		st.Rates = &api.ByteRates{}
	}
	switch {
	case c.resources != nil && !c.resources.proxyOnly:
		st.DNS = c.plat.DNSListenAddr() + " (DoH through the tunnel)"
		st.IPv6 = "blackholed"
	case c.session != nil:
		st.DNS = "system (proxy-only mode)"
		st.IPv6 = "untouched"
	}
	view := summarizeAccounts(c.accounts, c.store.EffectiveConfig())
	st.Accounts = view.Accounts
	if active := c.activeAccountLocked(); active != nil {
		st.ActiveAccount = active.ID
	}
	st.Login = c.pendingStateLocked()
	return st
}

// Settings returns the runtime settings snapshot (effective values plus the
// list of keys currently overridden from the admin config).
func (c *Controller) Settings() api.SettingsView {
	cfg := c.store.EffectiveConfig()
	return api.SettingsView{
		SocksPort:            cfg.SocksPort,
		MTU:                  cfg.MTU,
		ExitCheck:            cfg.ExitCheck,
		DoHProvider:          cfg.DoHProvider,
		DNSUpstream:          cfg.DNSUpstream,
		EdgeAddress:          cfg.EdgeAddress,
		UpstreamProxy:        cfg.UpstreamProxy,
		ExcludeCIDRs:         cfg.ExcludeCIDRs,
		AllowLAN:             cfg.AllowLAN,
		LogLevel:             cfg.LogLevel,
		Language:             cfg.Language,
		RedactTargets:        cfg.RedactTargets,
		KillSwitch:           cfg.KillSwitch,
		Autoconnect:          cfg.Autoconnect,
		KillSwitchEffective:  c.store.EffectiveKillSwitch(),
		AutoconnectEffective: c.store.EffectiveAutoconnect(),
		QuotaPollMinutes:     cfg.QuotaPollMinutes,
		TLSSplit:             cfg.TLSSplit,
		HTTPProxy:            cfg.HTTPProxy,
		HTTPProxyPort:        cfg.HTTPProxyPort,
		SolveChallenges:      cfg.SolveChallenges,
		KeepaliveProfile:     cfg.KeepaliveProfile,
		AccountRotation:      cfg.AccountRotation,
		RotationThreshold:    cfg.RotationThreshold,
		RelayURL:             cfg.RelayURL,
		RelayTokenSet:        c.store.RelayTokenSet(),
		AllowLocked:          cfg.AllowLocked,
		Overridden:           c.store.OverriddenKeys(),
	}
}

// SetSetting changes one runtime setting (no override reset).
func (c *Controller) SetSetting(key, value string) error {
	return c.ApplySetting(api.SettingsSetPayload{Key: key, Value: value})
}

// ApplySetting validates and persists one runtime setting change and pushes
// it to its live consumers. Connection-scoped settings are picked up on the
// next connect; log_level and redact_targets apply immediately. Reset drops
// the override so the admin config applies again.
func (c *Controller) ApplySetting(p api.SettingsSetPayload) error {
	key := strings.TrimSpace(p.Key)
	if key == "relay_token" {
		if p.Reset {
			if err := c.store.ClearRelayToken(); err != nil {
				return &api.RemoteError{Code: api.CodeInternal, Message: fmt.Sprintf("relay_token: %v", err)}
			}
		} else {
			token := strings.TrimSpace(p.Value)
			if token == "" {
				return &api.RemoteError{
					Code:    api.CodeBadRequest,
					Message: "relay_token: must not be empty; reset to clear",
				}
			}
			if err := c.store.SetRelayToken(token); err != nil {
				return &api.RemoteError{Code: api.CodeInternal, Message: fmt.Sprintf("relay_token: %v", err)}
			}
		}
		c.reloadRelayToken()
		c.notify()
		return nil
	}
	// Snapshot the prior kill_switch override before it is mutated, so a failed
	// live re-apply can be rolled back instead of leaving the persisted setting
	// describing a policy the running tunnel never adopted.
	var prevKillSwitch *bool
	if st := c.store.State(); st.KillSwitch != nil {
		v := *st.KillSwitch
		prevKillSwitch = &v
	}
	var err error
	if p.Reset {
		err = c.store.ClearOverride(key)
	} else {
		err = c.store.SetOverride(key, p.Value)
	}
	switch {
	case errors.Is(err, settings.ErrUnknownSetting):
		return &api.RemoteError{
			Code:    api.CodeUnsupportedSetting,
			Message: fmt.Sprintf("setting %q is not runtime-changeable yet", key),
		}
	case err != nil:
		return &api.RemoteError{Code: api.CodeBadRequest, Message: err.Error()}
	}

	switch key {
	case "kill_switch":
		if rerr := c.ReapplyNetcfg(context.Background()); rerr != nil {
			c.revertKillSwitchOverride(prevKillSwitch)
			c.notify()
			return &api.RemoteError{
				Code:    api.CodeInternal,
				Message: fmt.Sprintf("kill_switch not applied: %v", rerr),
			}
		}
	case "log_level", "redact_targets":
		c.applyLoggingSettings()
	}
	c.notify()
	return nil
}

// revertKillSwitchOverride restores the kill_switch override captured before a
// failed live re-apply. It is best effort: a revert failure is logged, not
// returned, because the caller is already reporting the apply failure.
func (c *Controller) revertKillSwitchOverride(prev *bool) {
	var err error
	if prev == nil {
		err = c.store.ClearOverride("kill_switch")
	} else if *prev {
		err = c.store.SetOverride("kill_switch", "on")
	} else {
		err = c.store.SetOverride("kill_switch", "off")
	}
	if err != nil {
		c.log.Logf(logging.Warn, "settings", "revert kill_switch override: %v", err)
	}
}

// applyLoggingSettings pushes the effective log level and sanitizer into the
// live ring (both are always-on consumers of their settings).
func (c *Controller) applyLoggingSettings() {
	cfg := c.store.EffectiveConfig()
	if lvl, err := logging.ParseLevel(cfg.LogLevel); err == nil {
		c.log.SetMinLevel(lvl)
	}
	c.log.SetSanitize(logging.Sanitizer(cfg.RedactTargets))
}

// Account returns the Account screen snapshot: local session facts plus a
// best-effort Guardian entitlement lookup (PLAN.md §6). Failures of the
// online lookup are reported in Error without hiding the local fields.
func (c *Controller) Account(ctx context.Context) api.AccountInfo {
	c.mu.Lock()
	active := c.activeAccountLocked()
	tokens := c.tokens
	activeID := ""
	info := api.AccountInfo{Email: c.email}
	if active != nil {
		activeID = active.ID
		info.ID = active.ID
		info.Label = active.Label
		info.Method = active.Method
		info.ReauthRequired = active.ReauthRequired
		info.Email = active.Email
	}
	c.mu.Unlock()
	if tokens == nil {
		info.Error = "not signed in"
		return info
	}
	info.TokenExpires = tokens.ExpiresAt

	ent, err := c.guardian.Account(ctx, tokens.AccessToken)
	var refreshErr error
	if err != nil && guardian.IsUnauthorized(err) {
		// Every method now uses the same FxA refresh path. A permanent
		// browser rejection sets the durable re-auth flag inside the refresh.
		if rerr := c.refreshAccessToken(ctx); rerr == nil {
			if t := c.currentTokens(); t != nil {
				info.TokenExpires = t.ExpiresAt
				ent, err = c.guardian.Account(ctx, t.AccessToken)
			}
		} else {
			refreshErr = rerr
		}
	}
	if err != nil {
		if activeID != "" {
			c.mu.Lock()
			if a := findAccountLocked(c.accounts, activeID); a != nil {
				info.ReauthRequired = a.ReauthRequired
				info.Label = a.Label
				info.Method = a.Method
			}
			c.mu.Unlock()
		}
		if re := c.regionBlocked(err); re != nil {
			info.Error = re.Message
		} else if re := c.regionBlocked(refreshErr); re != nil {
			info.Error = re.Message
		} else {
			info.Error = err.Error()
		}
		return info
	}
	info.UID = ent.UID
	info.Subscribed = ent.Subscribed
	info.MaxBytes = ent.MaxBytes
	info.LimitedBandwidth = ent.LimitedBandwidth
	info.QuotaRemaining = ent.QuotaRemaining
	if activeID != "" {
		c.mu.Lock()
		if a := findAccountLocked(c.accounts, activeID); a != nil {
			if ent.MaxBytes != nil || ent.QuotaRemaining != nil {
				a.Quota = &api.Quota{Limit: ent.MaxBytes, Remaining: ent.QuotaRemaining}
			}
			info.ReauthRequired = a.ReauthRequired
		}
		c.mu.Unlock()
	}
	return info
}

// challengeFailureMessage renders the user-facing wording for a failed
// anti-bot challenge. The two cases are deliberately different: with
// solve_challenges off the challenge never got a solver (fastly.ErrDisabled
// joined by the FxA/Guardian clients), while an enabled solve that failed
// suggests retrying or turning the setting off.
func challengeFailureMessage(err error) string {
	if errors.Is(err, fastly.ErrDisabled) {
		return "anti-bot challenge solving is disabled; enable solve_challenges and try again"
	}
	return "could not solve the anti-bot challenge; retry or disable solve_challenges"
}

func friendlyLoginError(err error) string {
	var apiErr *fxa.APIError
	if errors.As(err, &apiErr) {
		return apiErr.Message
	}
	var chErr *fxa.ChallengeError
	if errors.As(err, &chErr) {
		return challengeFailureMessage(err)
	}
	if errors.Is(err, context.DeadlineExceeded) {
		return "the request timed out; check the host clock and network"
	}
	if errors.Is(err, context.Canceled) {
		return "the request was cancelled"
	}
	return err.Error()
}
