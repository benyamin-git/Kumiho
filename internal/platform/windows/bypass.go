//go:build windows

package windows

import (
	"math/bits"
	"net"
	"syscall"
	"time"

	"golang.org/x/sys/windows"
)

// Winsock interface-selection options (ws2ipdef.h). IP_UNICAST_IF takes the
// IPv4 interface index in network byte order; IPV6_UNICAST_IF takes the IPv6
// index in host byte order.
const (
	ipUnicastIF   = 31
	ipv6UnicastIF = 31
)

// bypassIndexTTL bounds how long a discovered physical interface index is
// reused. A short cache keeps a dial storm (DoH, retries) from walking the
// route and adapter tables for every socket while still following a network
// switch quickly.
const bypassIndexTTL = 5 * time.Second

// bypassInterface is one cached physical default-interface index.
type bypassInterface struct {
	index uint32
	at    time.Time
}

// bypassSpecialTargets are destinations that must keep the route the OS
// chose even though they are global unicast: Tailscale has its own adapter
// and pinning it to the internet-facing NIC would break peer access.
var bypassSpecialTargets = func() []*net.IPNet {
	var out []*net.IPNet
	for _, cidr := range tailscaleRanges {
		if _, network, err := net.ParseCIDR(cidr); err == nil {
			out = append(out, network)
		}
	}
	return out
}()

// BypassDialer returns a dialer that pins engine-owned sockets to the
// physical default interface. Windows has no SO_MARK; while the tunnel owns
// the /0 routes a plain dial re-enters the Wintun and cannot recover.
func (p *Provider) BypassDialer() *net.Dialer {
	return &net.Dialer{Control: p.bindPhysicalInterface}
}

// bindPhysicalInterface runs before connect(). It only binds public
// destinations: loopback (the local SOCKS/HTTP proxy hop), private/LAN
// (upstream proxies) and Tailscale must keep the route the OS chose,
// otherwise a multihomed or Tailscale setup breaks.
func (p *Provider) bindPhysicalInterface(_, address string, conn syscall.RawConn) error {
	host, _, err := net.SplitHostPort(address)
	if err != nil {
		return nil
	}
	ip := net.ParseIP(host)
	if ip == nil || !bypassBindable(ip) {
		return nil
	}
	family := familyOf(ip)
	index := p.physicalInterfaceIndex(family)
	if index == 0 {
		return nil
	}
	var sockErr error
	if cerr := conn.Control(func(fd uintptr) {
		if family == windows.AF_INET {
			// Winsock wants the IPv4 index in network byte order; passing it
			// host-order silently selects a different interface.
			value := int(bits.ReverseBytes32(index))
			sockErr = windows.SetsockoptInt(windows.Handle(fd), windows.IPPROTO_IP, ipUnicastIF, value)
			return
		}
		sockErr = windows.SetsockoptInt(windows.Handle(fd), windows.IPPROTO_IPV6, ipv6UnicastIF, int(index))
	}); cerr != nil {
		return cerr
	}
	return sockErr
}

// bypassBindable reports whether forcing the physical default interface is
// safe for ip.
func bypassBindable(ip net.IP) bool {
	if ip == nil || ip.IsUnspecified() || ip.IsLoopback() || ip.IsMulticast() ||
		ip.IsLinkLocalUnicast() || ip.IsPrivate() {
		return false
	}
	if v4 := ip.To4(); v4 != nil {
		ip = v4
	}
	for _, network := range bypassSpecialTargets {
		if network.Contains(ip) {
			return false
		}
	}
	return true
}

// physicalInterfaceIndex returns the IPv4 or IPv6 index of the physical
// default interface, or 0 when the physical network has no default route.
func (p *Provider) physicalInterfaceIndex(family uint16) uint32 {
	p.bypassMu.Lock()
	defer p.bypassMu.Unlock()
	if entry, ok := p.bypass[family]; ok && time.Since(entry.at) < bypassIndexTTL {
		return entry.index
	}
	routes, err := getIPForwardTable2(family)
	if err != nil {
		return 0
	}
	adapters, err := collectAdapters()
	if err != nil {
		return 0
	}
	index := physicalInterfaceIndexFrom(routes, adapters, tunnelAdapterLUID(), family)
	if index == 0 {
		// Do not cache a missing route: a reconnect must see the interface
		// as soon as it returns.
		return 0
	}
	if p.bypass == nil {
		p.bypass = make(map[uint16]bypassInterface)
	}
	p.bypass[family] = bypassInterface{index: index, at: time.Now()}
	return index
}

// physicalInterfaceIndexFrom maps the best non-tunnel default route's LUID to
// the adapter's index for family.
func physicalInterfaceIndexFrom(routes []windows.MibIpForwardRow2, adapters []adapterInfo, tunnelLUID uint64, family uint16) uint32 {
	luid, _, ok := physicalDefault(routes, adapters, tunnelLUID, family)
	if !ok {
		return 0
	}
	for _, a := range adapters {
		if a.luid != luid {
			continue
		}
		if family == windows.AF_INET {
			return a.ifIndex4
		}
		return a.ifIndex6
	}
	return 0
}
