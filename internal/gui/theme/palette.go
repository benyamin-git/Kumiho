package theme

import (
	"fmt"
	"math"
	"strings"
)

// roleSpec is one role of a colour family: the role name plus the OKLCH
// lightness and chroma factor for the light theme and for the dark theme
// (the dark column also serves OLED), exactly as the house-style reference
// documents them.
type roleSpec struct {
	name                string
	lightL, lightFactor float64
	darkL, darkFactor   float64
}

// family applies a seed chroma scale and hue offset before the per-role
// factors: the primary family uses the seed unchanged; secondary scales the
// seed chroma by .28; tertiary scales by .46 and rotates the hue by +60°.
type family struct {
	chromaScale float64
	hueOffset   float64
	roles       []roleSpec
}

var families = []family{
	{1.0, 0, []roleSpec{
		{"primary", 0.4955, 1.0, 0.74, 1.0},
		{"on-primary", 1.0, 0, 0.325, 1.04},
		{"primary-container", 0.918, 0.36, 0.41, 1.02},
		{"on-primary-container", 0.24, 1.05, 0.918, 0.36},
		{"surface-tint", 0.4955, 1.0, 0.74, 1.0},
		{"inverse-primary", 0.835, 0.72, 0.4955, 1.0},
	}},
	{0.28, 0, []roleSpec{
		{"secondary", 0.4859, 1.0, 0.8303, 1.04},
		{"on-secondary", 1.0, 0, 0.3124, 1.01},
		{"secondary-container", 0.9163, 1.02, 0.4005, 0.95},
		{"on-secondary-container", 0.2272, 0.97, 0.9163, 1.02},
	}},
	{0.46, 60, []roleSpec{
		{"tertiary", 0.4904, 1.0, 0.8367, 1.1},
		{"on-tertiary", 1.0, 0, 0.3171, 0.94},
		{"tertiary-container", 0.9184, 0.76, 0.4044, 0.98},
		{"on-tertiary-container", 0.2323, 0.9, 0.9184, 0.76},
	}},
}

// neutrals is the house neutral table. The neutrals are fixed anchors: the
// table's exact documented hexes, never accent-tinted. The five surface rungs
// are fixed per theme; in Dark and OLED they climb from the page.
var neutrals = map[Theme]struct {
	background     string
	onSurface      string
	outline        string
	outlineVariant string
	outlineSoft    string
	ladder         [5]string
}{
	Light: {"#fffbfe", "#1c1b1f", "#79747e", "#cac4d0", "#ece6ea",
		[5]string{"#ffffff", "#f8f4f6", "#f2ecef", "#ece5e9", "#e6e0e9"}},
	Dark: {"#141318", "#e6e1e5", "#938f99", "#35333b", "#242229",
		[5]string{"#17161b", "#1a191e", "#1d1c21", "#211f25", "#242228"}},
	OLED: {"#000000", "#e8e6ea", "#6f6a74", "#232328", "#17171a",
		[5]string{"#060608", "#0a0a0b", "#0e0e10", "#121214", "#161618"}},
}

// accentRole is one role of the accent feature panel with its per-theme
// lightness and seed-chroma factor.
type accentRole struct {
	name   string
	lightL float64
	lightF float64
	darkL  float64
	darkF  float64
	oledL  float64
	oledF  float64
}

// accentPanel is the one accent treatment reserved for a screen's primary
// object or action. It derives from the active seed like the other families.
var accentPanel = []accentRole{
	{"primary-surface", 0.965, 0.10, 0.23, 0.10, 0.172, 0.10},
	{"primary-line", 0.82, 0.23, 0.36, 0.23, 0.335, 0.23},
}

// status is the house status table; status colours are fixed, never tinted.
var status = map[Theme]struct {
	profit  string
	loss    string
	warning string
}{
	Light: {"#146c2e", "#b3261e", "#7a5900"},
	Dark:  {"#6dd58c", "#f2b8b5", "#ffdf9e"},
	OLED:  {"#6dd58c", "#ffb4ab", "#ffdf9e"},
}

// cssOrder is the frozen emission order of the custom properties
// (controller ruling 3). color-scheme is emitted before all of them.
var cssOrder = []string{
	"primary", "on-primary", "primary-container", "on-primary-container",
	"surface-tint", "inverse-primary",
	"primary-surface", "primary-line",
	"secondary", "on-secondary", "secondary-container", "on-secondary-container",
	"tertiary", "on-tertiary", "tertiary-container", "on-tertiary-container",
	"background", "on-surface", "outline", "outline-variant", "outline-soft",
	"surface-container-1", "surface-container-2", "surface-container-3",
	"surface-container-4", "surface-container-5",
	"profit", "loss", "warning",
}

// values assembles the palette for a validated theme and accent, keyed by
// custom-property name.
func values(t Theme, a Accent) map[string]string {
	v := make(map[string]string, len(cssOrder))
	for _, f := range families {
		hue := math.Mod(a.Hue+f.hueOffset, 360)
		for _, r := range f.roles {
			L, factor := r.darkL, r.darkFactor
			if t == Light {
				L, factor = r.lightL, r.lightFactor
			}
			v[r.name] = oklch{L: L, C: a.Chroma * f.chromaScale * factor, H: hue}.hex()
		}
	}
	for _, r := range accentPanel {
		L, factor := r.darkL, r.darkF
		switch t {
		case Light:
			L, factor = r.lightL, r.lightF
		case OLED:
			L, factor = r.oledL, r.oledF
		}
		v[r.name] = oklch{L: L, C: a.Chroma * factor, H: a.Hue}.hexBoundary()
	}
	n := neutrals[t]
	v["background"] = n.background
	v["on-surface"] = n.onSurface
	v["outline"] = n.outline
	v["outline-variant"] = n.outlineVariant
	v["outline-soft"] = n.outlineSoft
	for i, hex := range n.ladder {
		v[fmt.Sprintf("surface-container-%d", i+1)] = hex
	}
	s := status[t]
	v["profit"] = s.profit
	v["loss"] = s.loss
	v["warning"] = s.warning
	return v
}

// cssBlock renders the :root{...} block for a validated theme and palette:
// color-scheme first (light for Light, dark for Dark and OLED), then every
// custom property in cssOrder.
func cssBlock(t Theme, v map[string]string) string {
	scheme := "dark"
	if t == Light {
		scheme = "light"
	}
	var b strings.Builder
	b.WriteString(":root{color-scheme:")
	b.WriteString(scheme)
	for _, name := range cssOrder {
		b.WriteString(";--")
		b.WriteString(name)
		b.WriteByte(':')
		b.WriteString(v[name])
	}
	b.WriteByte('}')
	return b.String()
}
