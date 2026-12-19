package dev.benyamin.kumiho.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/**
 * One CSS box-shadow lift layer: a `0 offset-y blur spread` black shadow at
 * [alpha], copied verbatim from ClyTrade v0.13.7's rules. The phone material
 * paints it only outside the surface outline, so translucent fills never
 * receive the shadow.
 */
@Immutable
data class GlassLift(
    val offsetY: Dp,
    val blur: Dp,
    val spread: Dp = 0.dp,
    val alpha: Float,
)

/**
 * The phone glass material for one theme and accent: the ClyTrade v0.13.7
 * Quill quiet-field recipe (glass skill, reference snapshot). Every value is
 * a semantic glass role, never a component literal. The fills are the house
 * pure-grey neutrals at alpha; the pool follows the active accent's theme
 * primary (Light uses the light primary, Dark and OLED the dark primary) at
 * the fixed per-theme alphas, with default blue reproducing ClyTrade's
 * original fixed-blue values exactly.
 */
@Immutable
data class GlassColors(
    // The neutral fill families, at alpha.
    val panel: Color,
    val sheet: Color,
    val menu: Color,
    val chrome: Color,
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
    // The CSS box-shadow lifts (offset-y, blur radius, spread and alpha).
    val lift: GlassLift,
    val subLift: GlassLift,
    val chromeLift: List<GlassLift>,
    // The quiet field: one centered accent pool, a circular vignette and grain.
    val poolA: Color,
    val poolB: Color,
    val vignette: Color,
    val noiseOpacity: Float,
    // Control borders: outline-variant in glass-on, the theme outline off.
    val controlOutline: Color,
    val controlOutlineOpaque: Color,
)

/** The one blur radius, shared by chrome and panels. */
val GlassBlurRadius: Dp = 9.dp

/** The shared modal scrim alpha: ClyTrade's `bg-scrim/50` for sheets and dialogs. */
const val GlassScrimAlpha: Float = 0.50f

/**
 * The ClyTrade v0.13.7 glass tokens mapped to the house greys. Light carries
 * thinner panel/sub fills over its bounded light field; Dark and OLED use
 * bounded dark fields, so their 14/10% fills are enough. The Light sheet,
 * menus and chrome carry denser fills because they cover scrolling or opaque
 * content. The 22 token values are copied from ClyTrade v0.13.7, including
 * the exact CSS shadow geometry (panel 0 14px 36px, sub 0 2px 10px, and the
 * two-layer chrome stack lift with its negative spread). The pool RGB follows
 * [accent]'s theme primary at the fixed per-theme alphas; blue reproduces the
 * original fixed-blue calibration exactly.
 */
fun glassColors(
    theme: ThemeId,
    accent: KumihoAccent = KumihoAccent.Default,
): GlassColors = when (theme) {
    ThemeId.LIGHT -> GlassColors(
        panel = Color.White.copy(alpha = 0.36f),
        sheet = Color.White.copy(alpha = 0.74f),
        menu = Color.White.copy(alpha = 0.64f),
        chrome = Color.White.copy(alpha = 0.64f),
        panelSub = Color.White.copy(alpha = 0.24f),
        tint = Color.White.copy(alpha = 0.18f),
        tile = Color(0xFF1C1C1C).copy(alpha = 0.045f),
        hover = Color(0xFFE2E2E2).copy(alpha = 0.68f),
        sheen = Color.White.copy(alpha = 0.16f),
        sheenSub = Color.White.copy(alpha = 0.14f),
        edge = Color.White.copy(alpha = 0.45f),
        controlSheen = Color.White.copy(alpha = 0.44f),
        controlSheenSoft = Color.White.copy(alpha = 0.12f),
        controlEdge = Color.White.copy(alpha = 0.80f),
        controlShade = Color.Black.copy(alpha = 0.05f),
        shadow = Color.Black,
        lift = GlassLift(offsetY = 14.dp, blur = 36.dp, alpha = 0.07f),
        subLift = GlassLift(offsetY = 2.dp, blur = 10.dp, alpha = 0.12f),
        chromeLift = listOf(
            GlassLift(offsetY = 8.dp, blur = 20.dp, spread = (-6).dp, alpha = 0.16f),
            GlassLift(offsetY = 2.dp, blur = 6.dp, alpha = 0.04f),
        ),
        poolA = accentPrimary(theme, accent).copy(alpha = 0.32f),
        poolB = accentPrimary(theme, accent).copy(alpha = 0.15f),
        vignette = Color(0xFF1C1C1C).copy(alpha = 0.16f),
        noiseOpacity = 0.04f,
        controlOutline = Color(0xFFC7C7C7),
        controlOutlineOpaque = Color(0xFF767676),
    )
    ThemeId.DARK -> GlassColors(
        panel = Color(0xFF141414).copy(alpha = 0.14f),
        sheet = Color(0xFF141414).copy(alpha = 0.14f),
        menu = Color(0xFF141414).copy(alpha = 0.68f),
        chrome = Color(0xFF141414).copy(alpha = 0.68f),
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
        lift = GlassLift(offsetY = 14.dp, blur = 36.dp, alpha = 0.22f),
        subLift = GlassLift(offsetY = 2.dp, blur = 10.dp, alpha = 0.12f),
        chromeLift = listOf(
            GlassLift(offsetY = 10.dp, blur = 24.dp, spread = (-8).dp, alpha = 0.50f),
            GlassLift(offsetY = 2.dp, blur = 8.dp, alpha = 0.24f),
        ),
        poolA = accentPrimary(theme, accent).copy(alpha = 0.141f),
        poolB = accentPrimary(theme, accent).copy(alpha = 0.05f),
        vignette = Color.Black.copy(alpha = 0.45f),
        noiseOpacity = 0.03f,
        controlOutline = Color(0xFF343434),
        controlOutlineOpaque = Color(0xFF919191),
    )
    ThemeId.OLED -> GlassColors(
        panel = Color(0xFF141414).copy(alpha = 0.14f),
        sheet = Color(0xFF141414).copy(alpha = 0.14f),
        menu = Color(0xFF141414).copy(alpha = 0.68f),
        chrome = Color.Black.copy(alpha = 0.68f),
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
        lift = GlassLift(offsetY = 14.dp, blur = 36.dp, alpha = 0.22f),
        subLift = GlassLift(offsetY = 2.dp, blur = 10.dp, alpha = 0.12f),
        chromeLift = listOf(
            GlassLift(offsetY = 8.dp, blur = 20.dp, spread = (-6).dp, alpha = 0.35f),
            GlassLift(offsetY = 2.dp, blur = 6.dp, alpha = 0.18f),
        ),
        poolA = accentPrimary(theme, accent).copy(alpha = 0.09f),
        poolB = accentPrimary(theme, accent).copy(alpha = 0.032f),
        vignette = Color.Black.copy(alpha = 0.45f),
        noiseOpacity = 0.03f,
        controlOutline = Color(0xFF232323),
        controlOutlineOpaque = Color(0xFF6C6C6C),
    )
}

/**
 * The accent's theme primary from the Go house palette (pinned against the
 * palette fixture by GlassTokensTest): Light uses the light primary, Dark and
 * OLED the dark primary.
 */
private fun accentPrimary(theme: ThemeId, accent: KumihoAccent): Color {
    val light = theme == ThemeId.LIGHT
    return when (accent) {
        KumihoAccent.BLUE -> if (light) Color(0xFF35639C) else Color(0xFF7DAEEC)
        KumihoAccent.TEAL -> if (light) Color(0xFF127070) else Color(0xFF69BBBA)
        KumihoAccent.GREEN -> if (light) Color(0xFF3C703F) else Color(0xFF4BC957)
        KumihoAccent.ORANGE -> if (light) Color(0xFF924C2B) else Color(0xFFE29572)
        KumihoAccent.ROSE -> if (light) Color(0xFF94464E) else Color(0xFFE58F95)
        KumihoAccent.VIOLET -> if (light) Color(0xFF7638C0) else Color(0xFFB49CE1)
    }
}

/**
 * The resolved glass mode for the current composition. [enabled] turns the
 * quiet field, blur, fills, sheen and lift on or off; [panelHazeState] is the
 * field source page cards sample, [chromeHazeState] is the field-plus-content
 * source the floating chrome stack samples, and [screenHazeState] is the
 * whole-screen source sheets, dialogs and menus sample across their window.
 * The value is null outside the phone glass root, so shared components fall
 * back to the opaque rungs (TV never opts in).
 */
@Immutable
class GlassState(
    val enabled: Boolean,
    val colors: GlassColors,
    val panelHazeState: HazeState,
    val chromeHazeState: HazeState,
    val screenHazeState: HazeState,
    /** False on a device where Haze cannot blur; the tint tier still applies. */
    val blur: Boolean,
    /** Control borders: outline-variant when glass is on, theme outline off. */
    val controlOutline: Color,
)

/** The phone glass mode; null means "not in glass scope" (TV, previews, tests). */
val LocalGlass = staticCompositionLocalOf<GlassState?> { null }
