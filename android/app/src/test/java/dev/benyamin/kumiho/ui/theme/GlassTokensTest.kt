package dev.benyamin.kumiho.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.pow
import kotlin.math.roundToInt
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the ClyTrade v0.13.7 glass/backdrop tokens for every house theme and
 * keeps the opaque control outline at least 3:1 against every surface rung,
 * checks every accent's pool RGB and fixed per-theme alphas against the Go
 * palette fixture, and runs the composite contrast check for body text over
 * the worst point of the centered accent pool in each theme × accent.
 */
class GlassTokensTest {

    private val fixture: JSONObject by lazy {
        val text = checkNotNull(
            GlassTokensTest::class.java.getResourceAsStream("/palette.json"),
        ) { "palette.json fixture is missing from test resources" }.use { it.readBytes().decodeToString() }
        JSONObject(text)
    }

    private fun rgba(hex: Long, alpha: Float): Color =
        Color(0xFF000000L or hex).copy(alpha = alpha)

    @Test
    fun `light glass tokens match ClyTrade v0-13-7`() {
        val g = glassColors(ThemeId.LIGHT)
        assertEquals(rgba(0xFFFFFF, 0.36f), g.panel)
        assertEquals(rgba(0xFFFFFF, 0.74f), g.sheet)
        assertEquals(rgba(0xFFFFFF, 0.64f), g.menu)
        assertEquals(rgba(0xFFFFFF, 0.64f), g.chrome)
        assertEquals(rgba(0xFFFFFF, 0.24f), g.panelSub)
        assertEquals(rgba(0xFFFFFF, 0.18f), g.tint)
        assertEquals(rgba(0x1C1C1C, 0.045f), g.tile)
        assertEquals(rgba(0xE2E2E2, 0.68f), g.hover)
        assertEquals(rgba(0xFFFFFF, 0.16f), g.sheen)
        assertEquals(rgba(0xFFFFFF, 0.14f), g.sheenSub)
        assertEquals(rgba(0xFFFFFF, 0.45f), g.edge)
        assertEquals(rgba(0xFFFFFF, 0.44f), g.controlSheen)
        assertEquals(rgba(0xFFFFFF, 0.12f), g.controlSheenSoft)
        assertEquals(rgba(0xFFFFFF, 0.80f), g.controlEdge)
        assertEquals(Color.Black.copy(alpha = 0.05f), g.controlShade)
        assertEquals(Color.Black, g.shadow)
        assertEquals(GlassLift(offsetY = 14.dp, blur = 36.dp, alpha = 0.07f), g.lift)
        assertEquals(GlassLift(offsetY = 2.dp, blur = 10.dp, alpha = 0.12f), g.subLift)
        assertEquals(
            listOf(
                GlassLift(offsetY = 8.dp, blur = 20.dp, spread = (-6).dp, alpha = 0.16f),
                GlassLift(offsetY = 2.dp, blur = 6.dp, alpha = 0.04f),
            ),
            g.chromeLift,
        )
        assertEquals(rgba(0x35639C, 0.32f), g.poolA)
        assertEquals(rgba(0x35639C, 0.15f), g.poolB)
        assertEquals(rgba(0x1C1C1C, 0.16f), g.vignette)
        assertEquals(0.04f, g.noiseOpacity)
        assertEquals(Color(0xFFC7C7C7), g.controlOutline)
        assertEquals(Color(0xFF767676), g.controlOutlineOpaque)
    }

    @Test
    fun `dark glass tokens match ClyTrade v0-13-7`() {
        val g = glassColors(ThemeId.DARK)
        assertEquals(rgba(0x141414, 0.14f), g.panel)
        assertEquals(rgba(0x141414, 0.14f), g.sheet)
        assertEquals(rgba(0x141414, 0.68f), g.menu)
        assertEquals(rgba(0x141414, 0.68f), g.chrome)
        assertEquals(rgba(0x0A0A0A, 0.10f), g.panelSub)
        assertEquals(rgba(0xFFFFFF, 0.055f), g.tint)
        assertEquals(rgba(0xFFFFFF, 0.045f), g.tile)
        assertEquals(rgba(0x2D2D2D, 0.26f), g.hover)
        assertEquals(rgba(0xFFFFFF, 0.03f), g.sheen)
        assertEquals(rgba(0xFFFFFF, 0.025f), g.sheenSub)
        assertEquals(rgba(0xFFFFFF, 0.07f), g.edge)
        assertEquals(rgba(0xFFFFFF, 0.17f), g.controlSheen)
        assertEquals(rgba(0xFFFFFF, 0.05f), g.controlSheenSoft)
        assertEquals(rgba(0xFFFFFF, 0.24f), g.controlEdge)
        assertEquals(Color.Black.copy(alpha = 0.40f), g.controlShade)
        assertEquals(Color.Black, g.shadow)
        assertEquals(GlassLift(offsetY = 14.dp, blur = 36.dp, alpha = 0.22f), g.lift)
        assertEquals(GlassLift(offsetY = 2.dp, blur = 10.dp, alpha = 0.12f), g.subLift)
        assertEquals(
            listOf(
                GlassLift(offsetY = 10.dp, blur = 24.dp, spread = (-8).dp, alpha = 0.50f),
                GlassLift(offsetY = 2.dp, blur = 8.dp, alpha = 0.24f),
            ),
            g.chromeLift,
        )
        assertEquals(rgba(0x7DAEEC, 0.141f), g.poolA)
        assertEquals(rgba(0x7DAEEC, 0.05f), g.poolB)
        assertEquals(Color.Black.copy(alpha = 0.45f), g.vignette)
        assertEquals(0.03f, g.noiseOpacity)
        assertEquals(Color(0xFF343434), g.controlOutline)
        assertEquals(Color(0xFF919191), g.controlOutlineOpaque)
    }

    @Test
    fun `oled glass tokens match ClyTrade v0-13-7`() {
        val g = glassColors(ThemeId.OLED)
        assertEquals(rgba(0x141414, 0.14f), g.panel)
        assertEquals(rgba(0x141414, 0.14f), g.sheet)
        assertEquals(rgba(0x141414, 0.68f), g.menu)
        assertEquals(Color.Black.copy(alpha = 0.68f), g.chrome)
        assertEquals(rgba(0x0A0A0A, 0.10f), g.panelSub)
        assertEquals(rgba(0xFFFFFF, 0.06f), g.tint)
        assertEquals(rgba(0xFFFFFF, 0.06f), g.tile)
        assertEquals(rgba(0x2D2D2D, 0.26f), g.hover)
        assertEquals(rgba(0xFFFFFF, 0.03f), g.sheen)
        assertEquals(rgba(0xFFFFFF, 0.025f), g.sheenSub)
        assertEquals(rgba(0xFFFFFF, 0.07f), g.edge)
        assertEquals(rgba(0xFFFFFF, 0.18f), g.controlSheen)
        assertEquals(rgba(0xFFFFFF, 0.055f), g.controlSheenSoft)
        assertEquals(rgba(0xFFFFFF, 0.25f), g.controlEdge)
        assertEquals(Color.Black.copy(alpha = 0.42f), g.controlShade)
        assertEquals(Color.Black, g.shadow)
        assertEquals(GlassLift(offsetY = 14.dp, blur = 36.dp, alpha = 0.22f), g.lift)
        assertEquals(GlassLift(offsetY = 2.dp, blur = 10.dp, alpha = 0.12f), g.subLift)
        assertEquals(
            listOf(
                GlassLift(offsetY = 8.dp, blur = 20.dp, spread = (-6).dp, alpha = 0.35f),
                GlassLift(offsetY = 2.dp, blur = 6.dp, alpha = 0.18f),
            ),
            g.chromeLift,
        )
        assertEquals(rgba(0x7DAEEC, 0.09f), g.poolA)
        assertEquals(rgba(0x7DAEEC, 0.032f), g.poolB)
        assertEquals(Color.Black.copy(alpha = 0.45f), g.vignette)
        assertEquals(0.03f, g.noiseOpacity)
        assertEquals(Color(0xFF232323), g.controlOutline)
        assertEquals(Color(0xFF6C6C6C), g.controlOutlineOpaque)
    }

    @Test
    fun `accent pools follow each accent's theme primary at the fixed alphas`() {
        ThemeId.entries.forEach { theme ->
            val (alphaA, alphaB) = when (theme) {
                ThemeId.LIGHT -> 0.32f to 0.15f
                ThemeId.DARK -> 0.141f to 0.05f
                ThemeId.OLED -> 0.09f to 0.032f
            }
            KumihoAccent.entries.forEach { accent ->
                val palette = PaletteMapping.fromJson(
                    fixture.getJSONObject(theme.id).getJSONObject(accent.id).toString(),
                    theme,
                    accent,
                )
                val g = glassColors(theme, accent)
                assertEquals(
                    "${theme.id}/${accent.id} poolA",
                    palette.primary.copy(alpha = alphaA),
                    g.poolA,
                )
                assertEquals(
                    "${theme.id}/${accent.id} poolB",
                    palette.primary.copy(alpha = alphaB),
                    g.poolB,
                )
            }
        }
    }

    @Test
    fun `control outlines agree with the palette and clear 3-1 on every opaque rung`() {
        val rungs = listOf(
            "surface-container-1",
            "surface-container-2",
            "surface-container-3",
            "surface-container-4",
            "surface-container-5",
        )
        ThemeId.entries.forEach { theme ->
            val roles = fixture.getJSONObject(theme.id).getJSONObject("blue")
            val g = glassColors(theme)
            assertEquals(roles.getString("outline-variant"), hex(g.controlOutline))
            assertEquals(roles.getString("outline"), hex(g.controlOutlineOpaque))
            rungs.forEach { rung ->
                val ratio = contrast(g.controlOutlineOpaque, PaletteMapping.parseHex(roles.getString(rung)))
                assertTrue(
                    "${theme.id} controlOutlineOpaque on $rung is $ratio, below 3:1",
                    ratio >= 3.0,
                )
            }
        }
    }

    @Test
    fun `body text clears 4-5-1 through every glass fill at the pool's worst point`() {
        ThemeId.entries.forEach { theme ->
            KumihoAccent.entries.forEach { accent ->
                val roles = fixture.getJSONObject(theme.id).getJSONObject(accent.id)
                val g = glassColors(theme, accent)
                val background = PaletteMapping.parseHex(roles.getString("background"))
                val text = roles.getString("on-surface")
                val worstField = composite(g.poolA, channels(background))
                val layeredMenu = g.menu.copy(
                    alpha = 1f - (1f - g.menu.alpha) * (1f - g.menu.alpha),
                )
                val fills = listOf(
                    "panel" to g.panel,
                    "sheet" to g.sheet,
                    "menu" to layeredMenu,
                    "chrome" to g.chrome,
                    "panelSub" to g.panelSub,
                    "tint" to g.tint,
                )
                fills.forEach { (name, fill) ->
                    val composite = composite(fill, worstField)
                    val ratio = contrastHexVsChannels(text, composite)
                    assertTrue(
                        "${theme.id}/${accent.id} $name on the worst pool point has text contrast $ratio, below 4.5",
                        ratio >= 4.5,
                    )
                }
            }
        }
    }

    private data class Rgb(val r: Float, val g: Float, val b: Float)

    private fun channels(color: Color): Rgb = Rgb(color.red, color.green, color.blue)

    private fun composite(overlay: Color, base: Rgb): Rgb {
        val a = overlay.alpha
        return Rgb(
            r = overlay.red * a + base.r * (1f - a),
            g = overlay.green * a + base.g * (1f - a),
            b = overlay.blue * a + base.b * (1f - a),
        )
    }

    private fun hex(color: Color): String {
        fun channel(value: Float): String =
            "%02x".format((value * 255f).roundToInt().coerceIn(0, 255))
        return "#${channel(color.red)}${channel(color.green)}${channel(color.blue)}"
    }

    private fun linear(channel: Float): Double {
        val v = channel.toDouble()
        return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(rgb: Rgb): Double =
        0.2126 * linear(rgb.r) + 0.7152 * linear(rgb.g) + 0.0722 * linear(rgb.b)

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(channels(a))
        val lb = luminance(channels(b))
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun contrastHexVsChannels(hex: String, b: Rgb): Double {
        val a = channels(PaletteMapping.parseHex(hex))
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }
}
