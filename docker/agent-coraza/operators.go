package main

import (
	"html"
	"math"
	"sort"
	"strconv"
	"strings"

	"github.com/corazawaf/coraza/v3/collection"
	"github.com/corazawaf/coraza/v3/experimental/plugins"
	"github.com/corazawaf/coraza/v3/experimental/plugins/plugintypes"
	"github.com/corazawaf/coraza/v3/types/variables"
)

// Ports of validation/src/main/lua/*.lua (roadmap Phase 4b).
// An operator returns true when the parameter value DEVIATES from the learned
// contract (i.e. the rule matches and the default disruptive action applies).
// Values are lowercased and HTML-entity-decoded, as the Lua validators did via
// m.getvars("ARGS", {"lowercase", "htmlEntityDecode"}).

func init() {
	plugins.RegisterOperator("rocawebLength", factory(lengthCheck))
	plugins.RegisterOperator("rocawebQuality", factory(qualityCheck))
	plugins.RegisterOperator("rocawebTokens", factory(tokensCheck))
	plugins.RegisterOperator("rocawebCharDist", factory(charDistCheck))
}

type check func(tx plugintypes.TransactionState, value string) bool

type rocawebOperator struct{ check check }

func factory(c check) plugintypes.OperatorFactory {
	return func(plugintypes.OperatorOptions) (plugintypes.Operator, error) {
		return &rocawebOperator{check: c}, nil
	}
}

func (o *rocawebOperator) Evaluate(tx plugintypes.TransactionState, _ string) bool {
	name := first(tx, "name")
	if name == "" {
		return false
	}
	for _, v := range tx.Collection(variables.Args).(collection.Keyed).Get(name) {
		if o.check(tx, strings.ToLower(html.UnescapeString(v))) {
			return true
		}
	}
	return false
}

func first(tx plugintypes.TransactionState, key string) string {
	vs := tx.Collection(variables.TX).(collection.Keyed).Get(key)
	if len(vs) == 0 {
		return ""
	}
	return vs[0]
}

func txFloat(tx plugintypes.TransactionState, key string) (float64, bool) {
	v := first(tx, key)
	if v == "" {
		return 0, false
	}
	f, err := strconv.ParseFloat(v, 64)
	return f, err == nil
}

// attributelength.lua: Chebychev inequality on the value length.
func lengthCheck(tx plugintypes.TransactionState, value string) bool {
	mean, ok1 := txFloat(tx, "mean")
	std, ok2 := txFloat(tx, "std")
	threshold, ok3 := txFloat(tx, "threshold")
	if !ok1 || !ok2 || !ok3 {
		return false
	}
	length := float64(len(value))
	distance := 1.0
	if length > mean {
		distance = (std / (length - mean)) * (std / (length - mean))
	}
	return distance < threshold
}

// qualitycontrol.lua: 3-sigma length check.
func qualityCheck(tx plugintypes.TransactionState, value string) bool {
	mean, ok1 := txFloat(tx, "mean")
	std, ok2 := txFloat(tx, "std")
	if !ok1 || !ok2 {
		return false
	}
	return math.Abs(float64(len(value))-mean) > 3*std
}

// tokenfinder.lua: value must belong to the learned token list TX.token0..N.
func tokensCheck(tx plugintypes.TransactionState, value string) bool {
	for i := 0; ; i++ {
		t := first(tx, "token"+strconv.Itoa(i))
		if t == "" {
			break
		}
		if strings.EqualFold(t, value) {
			return false
		}
	}
	return true
}

// chi-square critical value for df=5, alpha=0.05 (cephes.chdtri(5, 0.05)).
const chiSquareCritical5 = 11.070497693516815

// attributecharacterdistribution.lua: chi-square goodness of fit over the
// sorted per-character occurrence counts, binned to the 6 learned ICD bins.
func charDistCheck(tx plugintypes.TransactionState, value string) bool {
	icd := make([]float64, 0, 6)
	for i := 0; i < 6; i++ {
		v, ok := txFloat(tx, "icd"+strconv.Itoa(i))
		if !ok {
			return false
		}
		icd = append(icd, v)
	}
	length := float64(len(value))
	expected := make([]float64, 6)
	for i, p := range icd {
		expected[i] = p * length
	}

	counts := map[rune]int{}
	for _, c := range value {
		counts[c]++
	}
	observed := make([]int, 0, len(counts))
	for _, n := range counts {
		observed = append(observed, n)
	}
	sort.Sort(sort.Reverse(sort.IntSlice(observed)))

	bins := observed
	if len(observed) != len(expected) {
		bins = []int{
			sumRange(observed, 0, 1),
			sumRange(observed, 1, 4),
			sumRange(observed, 4, 7),
			sumRange(observed, 7, 12),
			sumRange(observed, 12, 16),
			sumRange(observed, 16, len(observed)),
		}
	}
	khi := 0.0
	for i, e := range expected {
		if e <= 0 || i >= len(bins) {
			continue
		}
		d := float64(bins[i]) - e
		khi += d * d / e
	}
	return khi > chiSquareCritical5
}

// sumRange sums observed[i:j] with Lua-style 1-based inclusive bounds translated
// to 0-based half-open: getBins used [1], [2..4], [5..7], [8..12], [13..16], [17..].
func sumRange(observed []int, from, to int) int {
	s := 0
	for i := from; i < to && i < len(observed); i++ {
		s += observed[i]
	}
	return s
}
