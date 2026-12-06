package main

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/corazawaf/coraza/v3"
)

// wafWith builds a WAF whose TX model is set by a phase-1 SecAction and whose
// phase-2 rule uses the given operator, mirroring the generated rule chains.
func wafWith(t *testing.T, setvars, operator string) coraza.WAF {
	t.Helper()
	waf, err := coraza.NewWAF(coraza.NewWAFConfig().WithDirectives(
		"SecAction \"id:1,phase:1,pass,nolog," + setvars + "\"\n" +
			"SecRule ARGS \"@" + operator + "\" \"id:2,phase:2,deny,status:406\"\n"))
	if err != nil {
		t.Fatalf("waf: %v", err)
	}
	return waf
}

func request(t *testing.T, waf coraza.WAF, arg string) *httptest.ResponseRecorder {
	t.Helper()
	tx := waf.NewTransaction()
	defer func() { tx.ProcessLogging(); tx.Close() }()
	tx.ProcessConnection("127.0.0.1", 1234, "127.0.0.1", 80)
	tx.ProcessURI("/?ps="+arg, "GET", "HTTP/1.1")
	tx.ProcessRequestHeaders()
	if _, _, err := tx.ReadRequestBodyFrom(strings.NewReader("")); err != nil {
		t.Fatalf("body: %v", err)
	}
	if _, err := tx.ProcessRequestBody(); err != nil {
		t.Fatalf("body phase: %v", err)
	}
	rec := httptest.NewRecorder()
	if it := tx.Interruption(); it != nil {
		rec.WriteHeader(it.Status)
	} else {
		rec.WriteHeader(http.StatusOK)
	}
	return rec
}

func TestLengthOperator(t *testing.T) {
	waf := wafWith(t, "setvar:tx.mean=7.87,setvar:tx.std=2.502,setvar:tx.threshold=0.10,setvar:tx.name=ps", "rocawebLength")
	// 50 chars: Chebychev distance ~0.0035 < 0.1 -> abnormal
	if rec := request(t, waf, strings.Repeat("a", 50)); rec.Code != 406 {
		t.Errorf("long value: want 406, got %d", rec.Code)
	}
	// 8 chars: distance 1.0 (length <= mean is false, (2.5/0.13)^2 huge) -> normal
	if rec := request(t, waf, "abcdefgh"); rec.Code != 200 {
		t.Errorf("normal value: want 200, got %d", rec.Code)
	}
}

func TestQualityOperator(t *testing.T) {
	waf := wafWith(t, "setvar:tx.mean=8,setvar:tx.std=2,setvar:tx.name=ps", "rocawebQuality")
	if rec := request(t, waf, strings.Repeat("a", 20)); rec.Code != 406 {
		t.Errorf("|20-8| > 3*2: want 406, got %d", rec.Code)
	}
	if rec := request(t, waf, "abcdefgh"); rec.Code != 200 {
		t.Errorf("|8-8| <= 6: want 200, got %d", rec.Code)
	}
}

func TestTokensOperator(t *testing.T) {
	waf := wafWith(t, "setvar:tx.name=ps,setvar:tx.token0=alpha,setvar:tx.token1=beta", "rocawebTokens")
	if rec := request(t, waf, "alpha"); rec.Code != 200 {
		t.Errorf("known token: want 200, got %d", rec.Code)
	}
	if rec := request(t, waf, "gamma"); rec.Code != 406 {
		t.Errorf("unknown token: want 406, got %d", rec.Code)
	}
}

func TestCharDistOperator(t *testing.T) {
	// uniform-ish 6-distinct-char value matches a flat ICD; a single repeated
	// character collapses the occurrence table and must deviate.
	waf := wafWith(t, "setvar:tx.name=ps,setvar:tx.icd0=0.166,setvar:tx.icd1=0.166,setvar:tx.icd2=0.166,setvar:tx.icd3=0.166,setvar:tx.icd4=0.166,setvar:tx.icd5=0.166", "rocawebCharDist")
	if rec := request(t, waf, strings.Repeat("a", 30)); rec.Code != 406 {
		t.Errorf("single-char value: want 406, got %d", rec.Code)
	}
}
