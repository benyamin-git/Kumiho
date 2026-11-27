package engine

import (
	"context"
	"errors"
	"net"
	"sync"
	"sync/atomic"
	"testing"

	"github.com/benyamin-git/kumiho/internal/upstream"
)

// scriptedSession returns its queued errors in order; an empty queue opens an
// in-memory stream. It is a minimal upstreamSession for health tests.
type scriptedSession struct {
	mu      sync.Mutex
	results []error
	closed  atomic.Bool
}

func (s *scriptedSession) OpenStream(context.Context, string, int) (net.Conn, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	if len(s.results) == 0 {
		server, client := net.Pipe()
		_ = client.Close()
		return server, nil
	}
	err := s.results[0]
	s.results = s.results[1:]
	if err != nil {
		return nil, err
	}
	server, client := net.Pipe()
	_ = client.Close()
	return server, nil
}

func (s *scriptedSession) Totals() (int64, int64) { return 0, 0 }
func (s *scriptedSession) IsConnected() bool      { return !s.closed.Load() }
func (s *scriptedSession) Close() error {
	s.closed.Store(true)
	return nil
}

func healthController(t *testing.T, sess upstreamSession) *Controller {
	t.Helper()
	ctrl, _ := newTestController(t, loginOKHandler(t))
	ctrl.mu.Lock()
	ctrl.session = sess
	ctrl.mu.Unlock()
	return ctrl
}

func TestTenDestinationTimeoutsRecycleTheSession(t *testing.T) {
	sess := &scriptedSession{results: make([]error, streamFailureLimit)}
	for i := range sess.results {
		sess.results[i] = context.DeadlineExceeded
	}
	ctrl := healthController(t, sess)

	for i := 0; i < streamFailureLimit-1; i++ {
		if _, err := ctrl.dataPlaneDial(context.Background(), "example.com", 443); !errors.Is(err, context.DeadlineExceeded) {
			t.Fatalf("dial %d error = %v, want DeadlineExceeded", i, err)
		}
	}
	if sess.closed.Load() {
		t.Fatal("session recycled before the tenth consecutive timeout")
	}
	if _, err := ctrl.dataPlaneDial(context.Background(), "example.com", 443); !errors.Is(err, context.DeadlineExceeded) {
		t.Fatalf("tenth dial error = %v, want DeadlineExceeded", err)
	}
	if !sess.closed.Load() {
		t.Fatal("session not recycled at the tenth consecutive timeout")
	}
}

func TestSuccessfulStreamResetsTheTimeoutRun(t *testing.T) {
	results := make([]error, 0, streamFailureLimit)
	for i := 0; i < streamFailureLimit-1; i++ {
		results = append(results, context.DeadlineExceeded)
	}
	results = append(results, nil) // one success
	results = append(results, context.DeadlineExceeded)
	sess := &scriptedSession{results: results}
	ctrl := healthController(t, sess)

	for range results {
		conn, _ := ctrl.dataPlaneDial(context.Background(), "example.com", 443)
		if conn != nil {
			_ = conn.Close()
		}
	}
	if sess.closed.Load() {
		t.Fatal("a success must reset the timeout run")
	}
}

func TestClientCancellationDoesNotCount(t *testing.T) {
	results := make([]error, 0, streamFailureLimit*2)
	for i := 0; i < streamFailureLimit*2; i++ {
		results = append(results, context.Canceled)
	}
	sess := &scriptedSession{results: results}
	ctrl := healthController(t, sess)

	for range results {
		_, _ = ctrl.dataPlaneDial(context.Background(), "example.com", 443)
	}
	if sess.closed.Load() {
		t.Fatal("a client cancellation must not recycle the session")
	}
}

func TestConnectTimeoutCounts(t *testing.T) {
	if !isDestinationTimeout(&upstream.ConnectTimeout{Authority: "example.com:443"}) {
		t.Fatal("a ConnectTimeout must count as a destination timeout")
	}
	if isDestinationTimeout(errors.New("connection refused")) {
		t.Fatal("an ordinary refusal must not count")
	}
}

func TestNewSessionClearsTheRun(t *testing.T) {
	first := &scriptedSession{results: make([]error, streamFailureLimit-1)}
	for i := range first.results {
		first.results[i] = context.DeadlineExceeded
	}
	ctrl := healthController(t, first)
	for range first.results {
		_, _ = ctrl.dataPlaneDial(context.Background(), "example.com", 443)
	}

	second := &scriptedSession{results: []error{context.DeadlineExceeded}}
	ctrl.mu.Lock()
	ctrl.session = second
	ctrl.mu.Unlock()

	_, _ = ctrl.dataPlaneDial(context.Background(), "example.com", 443)
	if second.closed.Load() {
		t.Fatal("a new session must start with a clean timeout run")
	}
}
