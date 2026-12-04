package theme

import (
	"fmt"
	"math"
)

// This file holds the OKLCH colour math: the standard OKLab formulas
// (Björn Ottosson's reference) over linear-light sRGB, performed with
// stdlib math only. No colour library is involved.

// oklch is a colour in the cylindrical OKLCH form of OKLab: perceptual
// lightness L in [0,1], chroma C, and hue H in degrees.
type oklch struct {
	L, C, H float64
}

// linearRGB converts the OKLCH colour to linear-light sRGB without clipping.
func (c oklch) linearRGB() (r, g, b float64) {
	h := c.H * math.Pi / 180
	oa := c.C * math.Cos(h)
	ob := c.C * math.Sin(h)
	l := c.L + 0.3963377774*oa + 0.2158037573*ob
	m := c.L - 0.1055613458*oa - 0.0638541728*ob
	s := c.L - 0.0894841775*oa - 1.2914855480*ob
	l3, m3, s3 := l*l*l, m*m*m, s*s*s
	return 4.0767416621*l3 - 3.3077115913*m3 + 0.2309699292*s3,
		-1.2684380046*l3 + 2.6097574011*m3 - 0.3413193965*s3,
		-0.0041960863*l3 - 0.7034186147*m3 + 1.7076147010*s3
}

// inGamut reports whether the colour's linear-light sRGB channels all sit in
// [0,1]. The sRGB transfer function is monotone, so checking linear values
// is equivalent to checking the encoded ones.
func (c oklch) inGamut() bool {
	r, g, b := c.linearRGB()
	return r >= 0 && r <= 1 && g >= 0 && g <= 1 && b >= 0 && b <= 1
}

// clip applies the house gamut rule: out-of-gamut colours halve their chroma
// repeatedly until the first in-gamut value is reached. It never searches
// back up toward the gamut boundary; the documented primaries depend on this
// exact rule.
func (c oklch) clip() oklch {
	for c.C > 0 && !c.inGamut() {
		c.C /= 2
	}
	return c
}

// clipBoundary returns the largest in-gamut chroma at the colour's lightness
// and hue. The accent feature panel's documented light-blue value (#ecf4ff)
// is this boundary value; the palette's halving rule would wash it out.
func (c oklch) clipBoundary() oklch {
	if c.inGamut() {
		return c
	}
	lo, hi := 0.0, c.C
	for i := 0; i < 24; i++ {
		mid := (lo + hi) / 2
		if (oklch{L: c.L, C: mid, H: c.H}).inGamut() {
			lo = mid
		} else {
			hi = mid
		}
	}
	c.C = lo
	return c
}

// hexBoundary renders the accent panel roles, which use the boundary clip.
func (c oklch) hexBoundary() string { return c.clipBoundary().hex() }

// hex renders the colour as a lowercase "#rrggbb" literal: clipped per the
// house rule, gamma-encoded to sRGB and rounded to the nearest 8-bit value
// per channel.
func (c oklch) hex() string {
	c = c.clip()
	r, g, b := c.linearRGB()
	q := func(v float64) uint8 {
		v = linearToSRGB(v)
		v = math.Min(1, math.Max(0, v))
		return uint8(math.Round(v * 255))
	}
	return fmt.Sprintf("#%02x%02x%02x", q(r), q(g), q(b))
}

// srgbToLinear is the standard sRGB transfer function, encoded to linear.
func srgbToLinear(v float64) float64 {
	if v <= 0.04045 {
		return v / 12.92
	}
	return math.Pow((v+0.055)/1.055, 2.4)
}

// linearToSRGB is the inverse sRGB transfer function, linear to encoded.
func linearToSRGB(v float64) float64 {
	if v <= 0.0031308 {
		return 12.92 * v
	}
	return 1.055*math.Pow(v, 1/2.4) - 0.055
}
