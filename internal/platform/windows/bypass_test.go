//go:build windows

package windows

import (
	"net"
	"testing"

	"golang.org/x/sys/windows"
)

func TestBypassBindable(t *testing.T) {
	cases := []struct {
		ip   string
		want bool
	}{
		{"203.0.113.10", true},
		{"2606:4700:4700::1111", true},
		{"127.0.0.1", false},
		{"::1", false},
		{"0.0.0.0", false},
		{"10.0.0.5", false},
		{"172.16.4.1", false},
		{"192.168.1.1", false},
		{"169.254.1.1", false},
		{"fe80::1", false},
		{"224.0.0.1", false},
		{"fc00::1", false},
		{"100.64.0.1", false},
		{"100.127.255.254", false},
		{"::ffff:100.64.0.1", false},
		{"fd7a:115c:a1e0::1", false},
		{"100.128.0.1", true}, // just outside the CGNAT /10
	}
	for _, tc := range cases {
		if got := bypassBindable(net.ParseIP(tc.ip)); got != tc.want {
			t.Errorf("bypassBindable(%s) = %v, want %v", tc.ip, got, tc.want)
		}
	}
}

func TestPhysicalInterfaceIndexFrom(t *testing.T) {
	const tunnelLUID = uint64(99)
	adapters := []adapterInfo{
		{luid: tunnelLUID, ifIndex4: 90, ifIndex6: 91, operUp: true, metric4: 0, metric6: 0},
		{luid: 22, ifIndex4: 220, ifIndex6: 221, operUp: true, metric4: 25, metric6: 25},
	}
	routes := []windows.MibIpForwardRow2{
		routeRow(tunnelLUID, net.IPv4zero, 0, net.IPv4zero, 0),
		routeRow(22, net.IPv4zero, 0, net.IPv4(192, 168, 1, 1), 0),
		routeRow(tunnelLUID, net.IPv6zero, 0, net.IPv6zero, 0),
		routeRow(22, net.IPv6zero, 0, net.ParseIP("fe80::1"), 0),
	}

	if got := physicalInterfaceIndexFrom(routes, adapters, tunnelLUID, windows.AF_INET); got != 220 {
		t.Fatalf("IPv4 physical index = %d, want 220", got)
	}
	if got := physicalInterfaceIndexFrom(routes, adapters, tunnelLUID, windows.AF_INET6); got != 221 {
		t.Fatalf("IPv6 physical index = %d, want 221", got)
	}

	// A route whose LUID is absent from the adapter table cannot be pinned.
	orphan := []windows.MibIpForwardRow2{routeRow(44, net.IPv4zero, 0, net.IPv4(192, 168, 2, 1), 0)}
	if got := physicalInterfaceIndexFrom(orphan, adapters, tunnelLUID, windows.AF_INET); got != 0 {
		t.Fatalf("orphan route index = %d, want 0", got)
	}
}
