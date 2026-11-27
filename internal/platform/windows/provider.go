//go:build windows

package windows

import (
	"context"
	"errors"
	"net"
	"os"
	"sync"

	"github.com/benyamin-git/kumiho/internal/fxa"
	"github.com/benyamin-git/kumiho/internal/netcfg"
	"github.com/benyamin-git/kumiho/internal/platform"
	"github.com/benyamin-git/kumiho/internal/settings"
)

// Provider implements platform.Provider with the Windows mechanisms.
// Interface configuration lives in netcfg.go, link monitoring in netmon.go.
type Provider struct {
	// bypassMu guards the cached physical-interface indexes used by the
	// bypass dialer (bypass.go).
	bypassMu sync.Mutex
	bypass   map[uint16]bypassInterface
}

// New returns the Windows provider.
func New() *Provider { return &Provider{} }

// Name returns the provider name.
func (p *Provider) Name() string { return "windows" }

// UserAgent returns the frozen Mozilla API UA (D25).
func (p *Provider) UserAgent() string { return fxa.UserAgent }

// TunDefaults returns the Windows tunnel interface name and address.
func (p *Provider) TunDefaults() platform.TunDefaults {
	return platform.TunDefaults{Name: netcfg.DefaultTunName, Addr: netcfg.DefaultTunAddr}
}

// DNSListenAddr returns the in-TUN resolver address.
func (p *Provider) DNSListenAddr() string {
	return net.JoinHostPort(netcfg.DefaultTunAddr, "53")
}

// OpenDevice creates the Wintun adapter. FD adoption is not a Windows
// capability; the engine always passes -1 (Linux parity).
func (p *Provider) OpenDevice(_ context.Context, spec platform.DeviceSpec) (platform.Device, error) {
	if spec.FD >= 0 {
		return nil, errors.New("windows: cannot adopt an existing fd")
	}
	return openDevice(spec.Name, spec.MTU)
}

// NetConfig returns the real route/DNS network configuration.
func (p *Provider) NetConfig() platform.NetConfig { return &netConfig{} }

// BypassDialer and the physical-interface pinning live in bypass.go: while the
// tunnel owns the default route, a plain dial would re-enter the Wintun.

// Paths returns the machine-wide paths with environment overrides applied.
func (p *Provider) Paths() settings.Paths { return windowsPaths() }

// ControlEndpoint returns the named-pipe control endpoint (D7/D19).
// KUMIHO_CONTROL_ENDPOINT relocates it so a dev daemon can listen beside the
// installed service, which owns the machine-wide default pipe.
func (p *Provider) ControlEndpoint() string {
	if v := os.Getenv(settings.EnvControlEndpoint); v != "" {
		return v
	}
	return `\\.\pipe\kumiho\control`
}

// ChownControlEndpoint is a no-op: the pipe ACL is applied by the server when
// it creates the pipe.
func (p *Provider) ChownControlEndpoint(string) {}

var _ platform.Provider = (*Provider)(nil)
