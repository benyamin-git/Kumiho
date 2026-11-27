package engine

import (
	"context"
	"errors"
	"net"

	"github.com/benyamin-git/kumiho/internal/logging"
	"github.com/benyamin-git/kumiho/internal/upstream"
)

// streamFailureLimit matches PLAN.md §4.2: ten distinct destination timeouts
// with no successful stream in between mean the session is wedged even though
// its TCP connection to the edge still looks open.
const streamFailureLimit = 10

// dataPlaneDial is the stream dialer for user traffic (the TUN engine, SOCKS
// and the HTTP proxy). Unlike openStream it records the outcome, so a session
// whose edge stopped forwarding is closed and redialed by the watchdog. DNS
// provider dials keep using openStream: a slow DoH endpoint says nothing
// about the session's data path.
func (c *Controller) dataPlaneDial(ctx context.Context, host string, port int) (net.Conn, error) {
	conn, err := c.openStream(ctx, host, port)
	c.noteStreamOutcome(err)
	return conn, err
}

// noteStreamOutcome advances the consecutive-timeout run and recycles the
// session at the limit. Client cancellations and ordinary refusals do not
// count and do not reset it; only a success or a new session does.
func (c *Controller) noteStreamOutcome(err error) {
	c.mu.Lock()
	sess := c.session
	if sess == nil {
		c.streamFailures, c.streamFailSession = 0, nil
		c.mu.Unlock()
		return
	}
	if sess != c.streamFailSession {
		c.streamFailSession = sess
		c.streamFailures = 0
	}
	if err == nil {
		c.streamFailures = 0
		c.mu.Unlock()
		return
	}
	if !isDestinationTimeout(err) {
		c.mu.Unlock()
		return
	}
	c.streamFailures++
	n := c.streamFailures
	c.mu.Unlock()

	if n < streamFailureLimit {
		return
	}
	if n == streamFailureLimit {
		c.log.Logf(logging.Warn, "watchdog",
			"%d consecutive destination timeouts; recycling the upstream session", n)
	}
	// Closing under no lock lets the watchdog observe a dead session on its
	// next tick and redial, while existing streams fail fast instead of
	// hanging on a wedged edge.
	_ = sess.Close()
}

// isDestinationTimeout reports whether err means the destination did not
// answer in time, as opposed to a client cancellation or a protocol error.
func isDestinationTimeout(err error) bool {
	if errors.Is(err, context.DeadlineExceeded) {
		return true
	}
	var timeout *upstream.ConnectTimeout
	return errors.As(err, &timeout)
}
