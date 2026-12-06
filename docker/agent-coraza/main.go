// Package main implements the RoCaWeb agent: a Coraza-based reverse proxy.
//
// Roadmap Phase 4b: replaces the EOL ModSecurity 2.9/Apache agent. The four
// Lua contract validators are ported to Coraza custom operators (operators.go)
// and OWASP CRS 4 provides generic attack coverage.
package main

import (
	"bytes"
	"fmt"
	"io"
	"log"
	"net"
	"net/http"
	"net/http/httputil"
	"net/url"
	"os"
	"path/filepath"
	"strconv"
	"strings"

	"github.com/corazawaf/coraza/v3"
	"github.com/corazawaf/coraza/v3/types"
)

func env(key, def string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return def
}

// captureWriter records the backend response so it can be fed to the WAF
// (response phases) before being forwarded to the client.
type captureWriter struct {
	header http.Header
	status int
	body   bytes.Buffer
}

func (c *captureWriter) Header() http.Header { return c.header }
func (c *captureWriter) WriteHeader(code int) {
	if c.status == 0 {
		c.status = code
	}
}
func (c *captureWriter) Write(b []byte) (int, error) {
	if c.status == 0 {
		c.status = http.StatusOK
	}
	return c.body.Write(b)
}

func interrupt(w http.ResponseWriter, it *types.Interruption) {
	status := it.Status
	if status == 0 {
		status = http.StatusForbidden
	}
	w.WriteHeader(status)
}

func main() {
	// Healthcheck mode for container orchestrators (distroless: no shell).
	if len(os.Args) > 1 && os.Args[1] == "-healthcheck" {
		resp, err := http.Get("http://localhost" + env("LISTEN_ADDR", ":8080") + "/healthz")
		if err != nil || resp.StatusCode != http.StatusOK {
			os.Exit(1)
		}
		os.Exit(0)
	}

	backend := env("BACKEND_URL", "http://juiceshop:3000")
	engine := env("SEC_RULE_ENGINE", "DetectionOnly")
	rulesDir := env("RULES_DIR", "/opt/rocaweb/rules")
	crsDir := env("CRS_DIR", "/opt/crs")
	auditLog := env("AUDIT_LOG", "/var/log/apache2/modsec_alert.log")
	listen := env("LISTEN_ADDR", ":8080")

	target, err := url.Parse(backend)
	if err != nil {
		log.Fatalf("BACKEND_URL: %v", err)
	}
	if err := os.MkdirAll(filepath.Dir(auditLog), 0o755); err != nil {
		log.Fatalf("audit log dir: %v", err)
	}

	// WithRootFS(os.DirFS("/")) requires root-relative include paths.
	relCRS := strings.TrimPrefix(crsDir, "/")
	relRules := strings.TrimPrefix(rulesDir, "/")
	directives := fmt.Sprintf(`SecRuleEngine %s
SecRequestBodyAccess On
SecRequestBodyLimit 13107200
SecResponseBodyAccess On
SecResponseBodyLimit 5242880
SecResponseBodyMimeType text/plain text/html application/json
SecAuditEngine RelevantOnly
SecAuditLog %s
SecAuditLogFormat Native
SecAuditLogParts ABIJDEFHZ
Include %s/crs-setup.conf
Include %s/rules/*.conf
Include %s/*.conf
`, engine, auditLog, relCRS, relCRS, relRules)

	waf, err := coraza.NewWAF(coraza.NewWAFConfig().
		WithDirectives(directives).
		WithRootFS(os.DirFS("/")).
		WithErrorCallback(func(mr types.MatchedRule) {
			log.Printf("matched rule %d: %s", mr.Rule().ID(), mr.Message())
		}))
	if err != nil {
		log.Fatalf("waf init: %v", err)
	}
	log.Printf("RoCaWeb agent (Coraza): engine=%s backend=%s", engine, backend)

	proxy := httputil.NewSingleHostReverseProxy(target)

	http.HandleFunc("/healthz", func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusOK)
	})
	http.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) {
		tx := waf.NewTransaction()
		defer func() {
			tx.ProcessLogging()
			tx.Close()
		}()

		host, portStr, _ := net.SplitHostPort(r.RemoteAddr)
		port, _ := strconv.Atoi(portStr)
		tx.ProcessConnection(host, port, "", 0)
		tx.ProcessURI(r.URL.RequestURI(), r.Method, r.Proto)
		// Go keeps Host outside r.Header; CRS requires it (rule 920280).
		tx.AddRequestHeader("Host", r.Host)
		for k, vs := range r.Header {
			for _, v := range vs {
				tx.AddRequestHeader(k, v)
			}
		}
		if it := tx.ProcessRequestHeaders(); it != nil {
			interrupt(w, it)
			return
		}
		if r.Body != nil {
			if _, _, err := tx.ReadRequestBodyFrom(r.Body); err != nil {
				log.Printf("request body: %v", err)
			}
		}
		if it, err := tx.ProcessRequestBody(); err != nil {
			log.Printf("request body phase: %v", err)
		} else if it != nil {
			interrupt(w, it)
			return
		}
		if it := tx.Interruption(); it != nil {
			interrupt(w, it)
			return
		}

		rec := &captureWriter{header: make(http.Header)}
		proxy.ServeHTTP(rec, r)
		if rec.status == 0 {
			rec.status = http.StatusBadGateway
		}
		for k, vs := range rec.header {
			for _, v := range vs {
				tx.AddResponseHeader(k, v)
			}
		}
		if it := tx.ProcessResponseHeaders(rec.status, r.Proto); it != nil {
			interrupt(w, it)
			return
		}
		if _, _, err := tx.ReadResponseBodyFrom(bytes.NewReader(rec.body.Bytes())); err != nil {
			log.Printf("response body: %v", err)
		}
		if it, err := tx.ProcessResponseBody(); err != nil {
			log.Printf("response body phase: %v", err)
		} else if it != nil {
			interrupt(w, it)
			return
		}
		if it := tx.Interruption(); it != nil {
			interrupt(w, it)
			return
		}
		for k, vs := range rec.header {
			for _, v := range vs {
				w.Header().Add(k, v)
			}
		}
		w.WriteHeader(rec.status)
		_, _ = io.Copy(w, bytes.NewReader(rec.body.Bytes()))
	})

	log.Fatal(http.ListenAndServe(listen, nil))
}
