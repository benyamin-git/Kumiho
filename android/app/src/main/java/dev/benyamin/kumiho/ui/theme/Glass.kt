package dev.benyamin.kumiho.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/**
 * The glass material for one theme: the ClyTrade v0.10.3 recipe retinted to
 * the house pure greys (glass skill, reference table). Every value is a
 * semantic glass role, never a component literal. The fills are the design
 * neutrals at alpha; the rung system stays authoritative for opaque surfaces.
 */
@Immutable
data class GlassColors(
    // The two neutral fill families, at alpha.
    val panel: Color,
    val sheet: Color,
    val panelSub: Color,
    val tint: Color,
    val tile: Color,
    val hover: Color,
    // Sheen, edge and shade.
    val sheen: Color,
    val sheenSub: Color,
    val edge: Color,
    val controlSheen: Color,
    val controlSheenSoft: Color,
    val controlEdge: Color,
    val controlShade: Color,
    val shadow: Color,
    val liftAlpha: Float,
    val subLiftAlpha: Float,
    val lift: Dp,
    val subLift: Dp,
    // The quiet field: one pool, an optional paper scrim and a vignette.
    val poolA: Color,
    val poolB: Color,
    val scrimStart: Color,
    val scrimMid: Color,
    val scrimLow: Color,
    val scrimEnd: Color,
    val vignette: Color,
    val vignetteStart: Float,
)

/** The one blur radius, shared by chrome and panels. */
val GlassBlurRadius: Dp = 9.dp

/**
 * The ClyTrade glass values retinted to the house greys. Light glass stays
 * light with opaque fills; Dark and OLED fields are bounded dark, so the thin
 * 14/10% fills are enough. A sheet opens in its own dialog window, so its
 * plate samples the whole-screen source across that window instead of the
 * field; without backdrop blur it falls back to the opaque rung.
 */
fun glassColors(theme: ThemeId): GlassColors = when (theme) {
    ThemeId.LIGHT -> GlassColors(
        panel = Color.White.copy(alpha = 0.60f),
        sheet = Color.White.copy(alpha = 0.80f),
        panelSub = Color.White.copy(alpha = 0.48f),
        tint = Color.White.copy(alpha = 0.30f),
        tile = Color(0xFF1C1C1C).copy(alpha = 0.045f),
        hover = Color(0xFFE2E2E2).copy(alpha = 0.68f),
        sheen = Color.White.copy(alpha = 0.30f),
        sheenSub = Color.White.copy(alpha = 0.30f),
        edge = Color.White.copy(alpha = 0.60f),
        controlSheen = Color.White.copy(alpha = 0.50f),
        controlSheenSoft = Color.White.copy(alpha = 0.15f),
        controlEdge = Color.White.copy(alpha = 0.85f),
        controlShade = Color.Black.copy(alpha = 0.05f),
        shadow = Color.Black,
        liftAlpha = 0.07f,
        subLiftAlpha = 0.12f,
        lift = 14.dp,
        subLift = 2.dp,
        poolA = Color(0xFF1C1C1C).copy(alpha = 0.11f),
        poolB = Color(0xFF1C1C1C).copy(alpha = 0.055f),
        scrimStart = Color.White.copy(alpha = 0f),
        scrimMid = Color(0xFFF3F3F3).copy(alpha = 0.04f),
        scrimLow = Color(0xFFEEEEEE).copy(alpha = 0.06f),
        scrimEnd = Color(0xFFF8F8F8).copy(alpha = 0.01f),
        vignette = Color(0xFF1C1C1C).copy(alpha = 0.10f),
        vignetteStart = 0.58f,
    )
    ThemeId.DARK -> GlassColors(
        panel = Color(0xFF141414).copy(alpha = 0.14f),
        sheet = Color(0xFF141414).copy(alpha = 0.14f),
        panelSub = Color(0xFF0A0A0A).copy(alpha = 0.10f),
        tint = Color.White.copy(alpha = 0.055f),
        tile = Color.White.copy(alpha = 0.045f),
        hover = Color(0xFF2D2D2D).copy(alpha = 0.26f),
        sheen = Color.White.copy(alpha = 0.03f),
        sheenSub = Color.White.copy(alpha = 0.025f),
        edge = Color.White.copy(alpha = 0.07f),
        controlSheen = Color.White.copy(alpha = 0.17f),
        controlSheenSoft = Color.White.copy(alpha = 0.05f),
        controlEdge = Color.White.copy(alpha = 0.24f),
        controlShade = Color.Black.copy(alpha = 0.40f),
        shadow = Color.Black,
        liftAlpha = 0.22f,
        subLiftAlpha = 0.12f,
        lift = 14.dp,
        subLift = 2.dp,
        poolA = Color.White.copy(alpha = 0.075f),
        poolB = Color.White.copy(alpha = 0.037f),
        scrimStart = Color.Transparent,
        scrimMid = Color.Transparent,
        scrimLow = Color.Transparent,
        scrimEnd = Color.Transparent,
        vignette = Color(0xFF070707).copy(alpha = 0.50f),
        vignetteStart = 0.40f,
    )
    ThemeId.OLED -> GlassColors(
        panel = Color(0xFF141414).copy(alpha = 0.14f),
        sheet = Color(0xFF141414).copy(alpha = 0.14f),
        panelSub = Color(0xFF0A0A0A).copy(alpha = 0.10f),
        tint = Color.White.copy(alpha = 0.06f),
        tile = Color.White.copy(alpha = 0.06f),
        hover = Color(0xFF2D2D2D).copy(alpha = 0.26f),
        sheen = Color.White.copy(alpha = 0.03f),
        sheenSub = Color.White.copy(alpha = 0.025f),
        edge = Color.White.copy(alpha = 0.07f),
        controlSheen = Color.White.copy(alpha = 0.18f),
        controlSheenSoft = Color.White.copy(alpha = 0.055f),
        controlEdge = Color.White.copy(alpha = 0.25f),
        controlShade = Color.Black.copy(alpha = 0.42f),
        shadow = Color.Black,
        liftAlpha = 0.22f,
        subLiftAlpha = 0.12f,
        lift = 14.dp,
        subLift = 2.dp,
        poolA = Color.White.copy(alpha = 0.16f),
        poolB = Color.White.copy(alpha = 0.07f),
        scrimStart = Color.Transparent,
        scrimMid = Color.Transparent,
        scrimLow = Color.Transparent,
        scrimEnd = Color.Transparent,
        vignette = Color.Black.copy(alpha = 0.82f),
        vignetteStart = 0.26f,
    )
}

/**
 * The resolved glass mode for the current composition. [enabled] turns the
 * backdrop, blur, sheen and lift on or off; [hazeState] is the quiet-field
 * source the chrome and cards sample in their own window, and
 * [screenHazeState] is the whole-screen source a sheet samples across its
 * dialog window. The value is null outside the phone glass root, so the
 * shared components fall back to the opaque rungs (TV never opts in).
 */
@Immutable
class GlassState(
    val enabled: Boolean,
    val colors: GlassColors,
    val hazeState: HazeState,
    val screenHazeState: HazeState,
    /** False on a device where Haze cannot blur; the tint tier still applies. */
    val blur: Boolean,
)

/** The phone glass mode; null means "not in glass scope" (TV, previews, tests). */
val LocalGlass = staticCompositionLocalOf<GlassState?> { null }
