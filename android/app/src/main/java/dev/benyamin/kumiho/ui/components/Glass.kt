package dev.benyamin.kumiho.ui.components

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.GlassBlurRadius
import dev.benyamin.kumiho.ui.theme.GlassColors
import dev.benyamin.kumiho.ui.theme.GlassLift
import dev.benyamin.kumiho.ui.theme.GlassScrimAlpha
import dev.benyamin.kumiho.ui.theme.GlassState
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoSheetShape
import dev.benyamin.kumiho.ui.theme.LocalGlass
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.ui.theme.PillShape
import dev.benyamin.kumiho.ui.theme.ThemeId
import dev.benyamin.kumiho.ui.theme.glassColors
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurDefaults
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The glass treatments (glass skill, ClyTrade v0.13.7): one material, one
 * blur tier. Chrome and the panel tier blur; sub, tint, field and track are
 * fill, sheen and hairline only.
 */
enum class GlassTier { Panel, Sheet, Menu, Chrome, Sub, Tint, Field, Track, Tile }

/** Which captured source a blurred surface samples. */
enum class GlassSource { Auto, Panel, Chrome, Screen }

/** The side a chrome bar draws its single hairline on when glass is off. */
enum class ChromeEdge { None, Top, Bottom, End }

/** The shell chrome offsets that screen scroll areas consume. */
@Immutable
data class ShellInsets(val top: Dp = 0.dp, val bottom: Dp = 0.dp)

/** Chrome height prepared by the shell; zero outside it (previews, tests). */
val LocalShellInsets = staticCompositionLocalOf { ShellInsets() }

/**
 * The localized context, configuration and layout direction captured outside
 * an overlay window. Compose dialogs, sheets and popups compose in their own
 * window and reset these platform locals to the Activity's, so every overlay
 * must re-provide them inside its content. Otherwise Persian strings and RTL
 * layout reset to the OS language and LTR there.
 */
data class OverlayLocals(
    val context: Context,
    val configuration: Configuration,
    val layoutDirection: LayoutDirection,
)

/** Captures the app's localized platform locals before an overlay opens. */
@Composable
fun rememberOverlayLocals(): OverlayLocals {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val layoutDirection = LocalLayoutDirection.current
    return remember(context, configuration, layoutDirection) {
        OverlayLocals(context, configuration, layoutDirection)
    }
}

/** Re-provides [locals] inside an overlay window's content. */
@Composable
fun ProvideOverlayLocals(locals: OverlayLocals, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalContext provides locals.context,
        LocalConfiguration provides locals.configuration,
        LocalLayoutDirection provides locals.layoutDirection,
        content = content,
    )
}

/**
 * The single phone glass root. It owns the haze states and resolves the
 * stored toggle before the shell paints; each full-screen route mounts
 * [GlassBackdrop] inside the layer that samples it. It is never applied to
 * the TV shell.
 *
 * There are three sources:
 * - [GlassState.panelHazeState] is the quiet field, sampled by page cards.
 * - [GlassState.chromeHazeState] is the field plus the scrolling content,
 *   sampled by the floating chrome stack so content blurs beneath it.
 * - [GlassState.screenHazeState] is the whole screen, sampled across the
 *   window boundary by sheets, dialogs and menus.
 */
@Composable
fun GlassRoot(
    enabled: Boolean,
    theme: ThemeId,
    accent: KumihoAccent = KumihoAccent.Default,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val panelHazeState = rememberHazeState()
    val chromeHazeState = rememberHazeState()
    val screenHazeState = rememberHazeState()
    val colors = remember(theme, accent) { glassColors(theme, accent) }
    // A device without reliable backdrop blur keeps the field, the tint, the
    // sheen and the hairline, and drops only the blur pass.
    val blurAvailable = remember { HazeBlurDefaults.isBlurEnabledByDefault() }
    val state = remember(
        enabled,
        colors,
        panelHazeState,
        chromeHazeState,
        screenHazeState,
        blurAvailable,
    ) {
        GlassState(
            enabled = enabled,
            colors = colors,
            panelHazeState = panelHazeState,
            chromeHazeState = chromeHazeState,
            screenHazeState = screenHazeState,
            blur = blurAvailable,
            controlOutline = if (enabled) colors.controlOutline else colors.controlOutlineOpaque,
        )
    }
    val background = LocalKumihoColors.current.background
    CompositionLocalProvider(LocalGlass provides state) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .then(if (enabled) Modifier.hazeSource(screenHazeState) else Modifier)
                .background(background),
        ) {
            content()
        }
    }
}

/**
 * The quiet field: the page colour, one centered oversized accent pool, a
 * circular vignette and the ClyTrade grain tile. Mounted once per full-screen
 * route; attached to the panel haze source so cards sample it.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier) {
    val glass = LocalGlass.current
    if (glass == null || !glass.enabled) return
    QuietField(
        background = LocalKumihoColors.current.background,
        glass = glass.colors,
        modifier = modifier
            .fillMaxSize()
            .hazeSource(glass.panelHazeState),
    )
}

@Composable
fun QuietField(
    background: Color,
    glass: GlassColors,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val tilePx = with(density) { GrainTileSize.roundToPx() }.coerceAtLeast(1)
    val grain = remember(context, tilePx) { grainBrush(context, tilePx) }
    Canvas(modifier = modifier) {
        drawRect(background)
        val center = Offset(size.width * 0.50f, size.height * 0.46f)
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to glass.poolA,
                    0.52f to glass.poolB,
                    0.78f to Color.Transparent,
                ),
                center = center,
                // CSS: circle 62dvh at 50% 46%, 0% / 52% / 78%.
                radius = size.height * 0.62f,
            ),
        )
        val vignetteRadius = max(size.width, size.height) * 0.75f
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.55f to Color.Transparent,
                    1f to glass.vignette,
                ),
                center = center,
                // CSS: circle 75vmax at 50% 46%, transparent 55% -> 100%.
                radius = vignetteRadius,
            ),
        )
        if (grain != null) {
            drawRect(brush = grain, alpha = glass.noiseOpacity)
        }
    }
}

/** ClyTrade's `background-size: 160px 160px` grain tile, in dp. */
private val GrainTileSize: Dp = 160.dp

/**
 * The exact ClyTrade noise SVG (`feTurbulence fractalNoise baseFrequency=0.9
 * numOctaves=1 stitchTiles=stitch` + `feColorMatrix saturate=0`) rasterized
 * into a wrap-seamless 4x tile and scaled to 160dp. Its 160 user-unit filter
 * region (`0 0 160 160`, `userSpaceOnUse`) aligns `stitchTiles` with the tile
 * border, so the wrap edge stays as smooth as any interior pixel. It carries
 * per-pixel alpha and mean-neutral grey, so at 4%/3% opacity it dithers the
 * pool without shifting its tone. Loaded from `drawable-nodpi`; the tile
 * pixels match the CSS size.
 */
private fun grainBrush(context: Context, tilePx: Int): ShaderBrush? {
    val source = BitmapFactory.decodeResource(
        context.resources,
        R.drawable.glass_grain,
        BitmapFactory.Options().apply { inScaled = false },
    ) ?: return null
    val tile = if (source.width == tilePx && source.height == tilePx) {
        source
    } else {
        Bitmap.createScaledBitmap(source, tilePx, tilePx, true).also {
            if (it !== source) source.recycle()
        }
    }
    return ShaderBrush(
        ImageShader(
            image = tile.asImageBitmap(),
            tileModeX = TileMode.Repeated,
            tileModeY = TileMode.Repeated,
        ),
    )
}

/** One 160deg CSS linear-gradient sheen brush. */
private class SheenBrush(
    private val colors: List<Color>,
    private val stops: List<Float>,
    private val angleDegrees: Float = 160f,
) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val radians = angleDegrees * (PI / 180.0)
        val dx = sin(radians).toFloat()
        val dy = -cos(radians).toFloat()
        // CSS default length: abs(W*sin) + abs(H*cos), centered in the box.
        val half = (abs(size.width * dx) + abs(size.height * dy)) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        return LinearGradientShader(
            from = Offset(center.x - dx * half, center.y - dy * half),
            to = Offset(center.x + dx * half, center.y + dy * half),
            colors = colors,
            colorStops = stops,
            tileMode = TileMode.Clamp,
        )
    }

    override fun equals(other: Any?): Boolean =
        other is SheenBrush &&
            colors == other.colors &&
            stops == other.stops &&
            angleDegrees == other.angleDegrees

    override fun hashCode(): Int {
        var result = colors.hashCode()
        result = 31 * result + stops.hashCode()
        result = 31 * result + angleDegrees.hashCode()
        return result
    }
}

private fun sheenFor(colors: GlassColors, tier: GlassTier): ShaderBrush? = when (tier) {
    GlassTier.Panel, GlassTier.Sheet, GlassTier.Menu, GlassTier.Chrome -> SheenBrush(
        colors = listOf(colors.sheen, Color.Transparent, Color.Transparent),
        stops = listOf(0f, 0.46f, 1f),
    )
    GlassTier.Sub, GlassTier.Field, GlassTier.Track -> SheenBrush(
        colors = listOf(colors.sheenSub, Color.Transparent, Color.Transparent),
        stops = listOf(0f, 0.52f, 1f),
    )
    GlassTier.Tint -> SheenBrush(
        colors = listOf(
            colors.controlSheen,
            colors.controlSheenSoft,
            Color.Transparent,
            Color.Transparent,
        ),
        stops = listOf(0f, 0.42f, 0.72f, 1f),
    )
    GlassTier.Tile -> null
}

private fun fillFor(colors: GlassColors, tier: GlassTier): Color {
    val base = when (tier) {
        GlassTier.Panel -> colors.panel
        GlassTier.Sheet -> colors.sheet
        GlassTier.Menu -> colors.menu
        GlassTier.Chrome -> colors.chrome
        GlassTier.Sub, GlassTier.Field, GlassTier.Track -> colors.panelSub
        GlassTier.Tint -> colors.tint
        GlassTier.Tile -> colors.tile
    }
    // Menus and toasts float over dense text; one 68%/64% menu fill lets bright
    // content ghost through the popup, so layer the same fill twice.
    return if (tier == GlassTier.Menu) {
        base.copy(alpha = 1f - (1f - base.alpha) * (1f - base.alpha))
    } else {
        base
    }
}

@Composable
private fun fallbackFor(tier: GlassTier): Color {
    val scheme = MaterialTheme.colorScheme
    return when (tier) {
        GlassTier.Panel, GlassTier.Chrome, GlassTier.Sub -> scheme.surfaceContainerLow
        GlassTier.Sheet -> scheme.surfaceContainerHigh
        GlassTier.Menu, GlassTier.Tint, GlassTier.Track, GlassTier.Tile -> scheme.surfaceContainer
        GlassTier.Field -> scheme.surfaceContainerLowest
    }
}

/** The control border role: outline-variant in glass-on, theme outline off. */
@Composable
fun controlOutlineColor(): Color {
    val glass = LocalGlass.current
    return glass?.controlOutline ?: MaterialTheme.colorScheme.outline
}

/** The 50% modal scrim shared by sheets and dialogs (ClyTrade `bg-scrim/50`). */
@Composable
fun glassScrimColor(): Color = MaterialTheme.colorScheme.scrim.copy(alpha = GlassScrimAlpha)

private fun resolvedSource(glass: GlassState, tier: GlassTier, source: GlassSource) =
    when (source) {
        GlassSource.Auto -> when (tier) {
            GlassTier.Sheet, GlassTier.Menu -> glass.screenHazeState
            GlassTier.Chrome -> glass.chromeHazeState
            else -> glass.panelHazeState
        }
        GlassSource.Panel -> glass.panelHazeState
        GlassSource.Chrome -> glass.chromeHazeState
        GlassSource.Screen -> glass.screenHazeState
    }

@Composable
private fun blurStyle(fill: Color, fallbackTint: Color, dimBackdrop: Boolean): HazeBlurStyle {
    val saturation = remember { ColorMatrix().apply { setToSaturation(1.15f) } }
    val filter = remember(saturation) { ColorFilter.colorMatrix(saturation) }
    return remember(fill, fallbackTint, dimBackdrop, filter) {
        val effects = buildList {
            add(HazeColorEffect.colorFilter(filter))
            // Modal sheets sit over the same 50% scrim sibling as ClyTrade,
            // but their Haze source is the un-scrimmed Activity window, so
            // darken the blurred page before the sheet fill composites.
            if (dimBackdrop) {
                add(HazeColorEffect.tint(Color.Black.copy(alpha = GlassScrimAlpha)))
            }
            add(HazeColorEffect.tint(fill))
        }
        HazeBlurStyle {
            blurRadius(GlassBlurRadius)
            noiseFactor(0f)
            backgroundColor(Color.Transparent)
            colorEffects(effects)
            fallbackColorEffect(HazeColorEffect.tint(fallbackTint))
        }
    }
}

/**
 * The outline path inset by half a stroke so a border drawn inside a clipped
 * shape keeps its full width instead of losing the outer half. The optional
 * top/bottom flags leave those edges open for adjoining grouped rows.
 */
internal fun Shape.insetBorderPath(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
    inset: Float,
    includeTop: Boolean = true,
    includeBottom: Boolean = true,
): Path {
    val outline = createOutline(size, layoutDirection, density)
    val path = Path()
    if (outline is Outline.Rectangle) {
        val rect = outline.rect
        val left = rect.left + inset
        val top = rect.top + inset
        val right = max(left, rect.right - inset)
        val bottom = max(top, rect.bottom - inset)
        if (includeTop && includeBottom) {
            path.addRect(Rect(left, top, right, bottom))
        } else {
            if (includeTop) {
                path.moveTo(left, bottom)
                path.lineTo(left, top)
                path.lineTo(right, top)
                path.lineTo(right, bottom)
            } else if (includeBottom) {
                path.moveTo(left, top)
                path.lineTo(left, bottom)
                path.lineTo(right, bottom)
                path.lineTo(right, top)
            } else {
                path.moveTo(left, top)
                path.lineTo(left, bottom)
                path.moveTo(right, top)
                path.lineTo(right, bottom)
            }
        }
        return path
    }
    if (outline is Outline.Generic) {
        path.addPath(outline.path)
        return path
    }
    val round = (outline as Outline.Rounded).roundRect
    val left = round.left + inset
    val top = round.top + inset
    val right = max(left, round.right - inset)
    val bottom = max(top, round.bottom - inset)
    fun radius(corner: CornerRadius) = CornerRadius(
        (corner.x - inset).coerceAtLeast(0f),
        (corner.y - inset).coerceAtLeast(0f),
    )
    val tl = radius(round.topLeftCornerRadius)
    val tr = radius(round.topRightCornerRadius)
    val br = radius(round.bottomRightCornerRadius)
    val bl = radius(round.bottomLeftCornerRadius)
    if (!includeTop && !includeBottom) {
        path.moveTo(left, top)
        path.lineTo(left, bottom)
        path.moveTo(right, top)
        path.lineTo(right, bottom)
        return path
    }
    if (includeTop && includeBottom) {
        path.moveTo(left + tl.x, top)
        path.lineTo(right - tr.x, top)
        if (tr.x > 0f && tr.y > 0f) {
            path.arcTo(Rect(right - 2 * tr.x, top, right, top + 2 * tr.y), 270f, 90f, false)
        }
        path.lineTo(right, bottom - br.y)
        if (br.x > 0f && br.y > 0f) {
            path.arcTo(Rect(right - 2 * br.x, bottom - 2 * br.y, right, bottom), 0f, 90f, false)
        }
        path.lineTo(left + bl.x, bottom)
        if (bl.x > 0f && bl.y > 0f) {
            path.arcTo(Rect(left, bottom - 2 * bl.y, left + 2 * bl.x, bottom), 90f, 90f, false)
        }
        path.lineTo(left, top + tl.y)
        if (tl.x > 0f && tl.y > 0f) {
            path.arcTo(Rect(left, top, left + 2 * tl.x, top + 2 * tl.y), 180f, 90f, false)
        }
        path.close()
        return path
    }
    if (includeTop) {
        path.moveTo(left, bottom)
        path.lineTo(left, top + tl.y)
        if (tl.x > 0f && tl.y > 0f) {
            path.arcTo(Rect(left, top, left + 2 * tl.x, top + 2 * tl.y), 180f, 90f, false)
        }
        path.lineTo(right - tr.x, top)
        if (tr.x > 0f && tr.y > 0f) {
            path.arcTo(Rect(right - 2 * tr.x, top, right, top + 2 * tr.y), 270f, 90f, false)
        }
        path.lineTo(right, bottom)
    } else {
        path.moveTo(left, top)
        path.lineTo(left, bottom - bl.y)
        if (bl.x > 0f && bl.y > 0f) {
            path.arcTo(Rect(left, bottom - 2 * bl.y, left + 2 * bl.x, bottom), 180f, -90f, false)
        }
        path.lineTo(right - br.x, bottom)
        if (br.x > 0f && br.y > 0f) {
            path.arcTo(Rect(right - 2 * br.x, bottom - 2 * br.y, right, bottom), 90f, -90f, false)
        }
        path.lineTo(right, top)
    }
    return path
}

/**
 * Shapes one CSS box-shadow layer. CSS adjusts the shadow box and its corner
 * radii by the spread: negative spread insets them (the chrome stack lift's
 * negative spread) and positive spread expands them.
 */
private data class SpreadGlassShape(
    private val base: Shape,
    private val spread: Dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val spreadPx = with(density) { spread.toPx() }
        if (spreadPx == 0f) return base.createOutline(size, layoutDirection, density)
        return when (val outline = base.createOutline(size, layoutDirection, density)) {
            is Outline.Rectangle -> {
                val rect = outline.rect
                val left = rect.left - spreadPx
                val top = rect.top - spreadPx
                val right = max(left, rect.right + spreadPx)
                val bottom = max(top, rect.bottom + spreadPx)
                Outline.Rectangle(Rect(left, top, right, bottom))
            }
            is Outline.Rounded -> {
                val round = outline.roundRect
                val left = round.left - spreadPx
                val top = round.top - spreadPx
                val right = max(left, round.right + spreadPx)
                val bottom = max(top, round.bottom + spreadPx)
                fun spreadCorner(corner: CornerRadius) = CornerRadius(
                    (corner.x + spreadPx).coerceAtLeast(0f),
                    (corner.y + spreadPx).coerceAtLeast(0f),
                )
                Outline.Rounded(
                    RoundRect(
                        left = left,
                        top = top,
                        right = right,
                        bottom = bottom,
                        topLeftCornerRadius = spreadCorner(round.topLeftCornerRadius),
                        topRightCornerRadius = spreadCorner(round.topRightCornerRadius),
                        bottomRightCornerRadius = spreadCorner(round.bottomRightCornerRadius),
                        bottomLeftCornerRadius = spreadCorner(round.bottomLeftCornerRadius),
                    ),
                )
            }
            is Outline.Generic -> outline
        }
    }
}

/**
 * CSS blur radius is `2 * sigma`, while Android's `BlurMaskFilter` maps the
 * mask radius `r` to `sigma = 0.57735 * r + 0.5` px. Convert the CSS blur
 * radius to the mask radius that renders the same Gaussian at the current
 * density. The result is in pixels.
 */
private fun cssShadowMaskRadiusPx(blur: Dp, density: Density): Float {
    if (blur.value <= 0f) return 0f
    val blurPx = with(density) { blur.toPx() }
    return ((blurPx / 2f - 0.5f) / 0.57735026f).coerceAtLeast(0f)
}

private fun Outline.toAndroidPath(): android.graphics.Path = when (this) {
    is Outline.Rectangle -> android.graphics.Path().apply {
        addRect(rect.left, rect.top, rect.right, rect.bottom, android.graphics.Path.Direction.CW)
    }
    is Outline.Rounded -> android.graphics.Path().apply {
        val round = roundRect
        addRoundRect(
            android.graphics.RectF(round.left, round.top, round.right, round.bottom),
            floatArrayOf(
                round.topLeftCornerRadius.x,
                round.topLeftCornerRadius.y,
                round.topRightCornerRadius.x,
                round.topRightCornerRadius.y,
                round.bottomRightCornerRadius.x,
                round.bottomRightCornerRadius.y,
                round.bottomLeftCornerRadius.x,
                round.bottomLeftCornerRadius.y,
            ),
            android.graphics.Path.Direction.CW,
        )
    }
    is Outline.Generic -> android.graphics.Path(path.asAndroidPath())
}

private data class GlassShadowLayer(
    val image: ImageBitmap,
    val left: Int,
    val top: Int,
    val alpha: Float,
)

/**
 * Builds one CSS lift as an exterior-only shadow bitmap. The shadow path is
 * the surface shape adjusted by the spread, moved down by the lift offset,
 * blurred with `BlurMaskFilter` and drawn into an alpha-only bitmap. The
 * surface's own outline is then cleared from that bitmap, so the shadow can
 * never bleed under a translucent fill (Sub, Field or Track); only the
 * exterior shadow remains, matching CSS `box-shadow` clipping to outside the
 * border box. The bitmap is padded for the blur tail and drawn at its
 * possibly negative offset so nothing is clipped to the layout bounds.
 */
private fun buildGlassShadowLayer(
    shape: Shape,
    surfacePath: android.graphics.Path,
    lift: GlassLift,
    shadowAlpha: Float,
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): GlassShadowLayer? {
    val alpha = (lift.alpha * shadowAlpha).coerceIn(0f, 1f)
    if (alpha <= 0f || size.width <= 0f || size.height <= 0f) return null
    val outline = SpreadGlassShape(shape, lift.spread)
        .createOutline(size, layoutDirection, density)
    val maskRadiusPx = cssShadowMaskRadiusPx(lift.blur, density)
    val blurPad = if (maskRadiusPx > 0f) maskRadiusPx * 2f + 1f else 1f
    val offsetYPx = with(density) { lift.offsetY.toPx() }
    val bounds = outline.bounds
    val left = floor(bounds.left - blurPad).toInt()
    val top = floor(bounds.top + offsetYPx - blurPad).toInt()
    val right = ceil(bounds.right + blurPad).toInt()
    val bottom = ceil(bounds.bottom + offsetYPx + blurPad).toInt()
    val width = right - left
    val height = bottom - top
    if (width <= 0 || height <= 0) return null

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
    val canvas = android.graphics.Canvas(bitmap)
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.FILL
        if (maskRadiusPx > 0f) {
            maskFilter = BlurMaskFilter(maskRadiusPx, BlurMaskFilter.Blur.NORMAL)
        }
    }
    val shadowPath = outline.toAndroidPath()
    canvas.save()
    canvas.translate(-left.toFloat(), -top.toFloat() + offsetYPx)
    canvas.drawPath(shadowPath, shadowPaint)
    canvas.restore()

    val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    canvas.save()
    canvas.translate(-left.toFloat(), -top.toFloat())
    canvas.drawPath(surfacePath, clearPaint)
    canvas.restore()
    return GlassShadowLayer(
        image = bitmap.asImageBitmap(),
        left = left,
        top = top,
        alpha = alpha,
    )
}

/**
 * Applies the CSS lift layers as exterior-only shadows. The reversed list is
 * drawn in CSS order (first-listed shadow on top), and the caller's clip and
 * fill resolve after the shadow has already painted behind them.
 */
private fun Modifier.exteriorGlassLift(
    shape: Shape,
    lifts: List<GlassLift>,
    shadowColor: Color,
): Modifier {
    if (lifts.isEmpty()) return this
    return drawWithCache {
        if (size.width <= 0f || size.height <= 0f) {
            return@drawWithCache onDrawBehind {}
        }
        val density: Density = this
        val surfacePath = shape
            .createOutline(size, layoutDirection, density)
            .toAndroidPath()
        val tint = ColorFilter.tint(shadowColor.copy(alpha = 1f))
        val layers = lifts.asReversed().mapNotNull { lift ->
            buildGlassShadowLayer(
                shape = shape,
                surfacePath = surfacePath,
                lift = lift,
                shadowAlpha = shadowColor.alpha,
                size = size,
                layoutDirection = layoutDirection,
                density = density,
            )
        }
        onDrawBehind {
            layers.forEach { layer ->
                drawImage(
                    image = layer.image,
                    topLeft = Offset(layer.left.toFloat(), layer.top.toFloat()),
                    alpha = layer.alpha,
                    colorFilter = tint,
                )
            }
        }
    }
}

/**
 * The glass treatment for one surface. Reads [LocalGlass]:
 *
 * - Not in glass scope, or glass off: the opaque rung named by [fallback],
 *   with the usual hairline on panel/sub tiers. No blur, sheen or lift.
 * - Glass on: the 9dp blur (panel tier only) with the tier's fill, the top
 *   sheen inset one border inside the hairline, and the CSS box-shadow
 *   lift(s) painted only outside the surface outline; sub/control/track/field
 *   are tint, sheen, inset edge and sub lift only.
 * - A device without backdrop blur keeps the glass fill, sheen and lift and
 *   drops only the blur pass ("glass without blur").
 */
@Composable
private fun Modifier.glassSurface(
    tier: GlassTier,
    shape: Shape,
    borderColor: Color,
    fallback: Color,
    source: GlassSource,
    drawBorder: Boolean,
    chromeEdge: ChromeEdge = ChromeEdge.None,
    chromeEnd: Boolean = true,
    stackLift: Boolean = true,
    allowBlur: Boolean = true,
): Modifier {
    val glass = LocalGlass.current?.takeIf { it.enabled }
    val colors = glass?.colors
    val active = glass != null
    val outlineSoft = LocalKumihoColors.current.outlineSoft
    val layoutDirection = LocalLayoutDirection.current
    val trackBorder = controlOutlineColor()

    val liftModifier = remember(shape, tier, stackLift, glass?.colors) {
        val liftColors = glass?.colors
        if (liftColors == null) {
            Modifier
        } else {
            val lifts = when (tier) {
                GlassTier.Panel, GlassTier.Sheet, GlassTier.Menu -> listOf(liftColors.lift)
                GlassTier.Sub, GlassTier.Field, GlassTier.Track -> listOf(liftColors.subLift)
                GlassTier.Chrome -> if (stackLift) liftColors.chromeLift else emptyList()
                GlassTier.Tint, GlassTier.Tile -> emptyList()
            }
            Modifier.exteriorGlassLift(shape, lifts, liftColors.shadow)
        }
    }
    var result = this.then(liftModifier).clip(shape)

    val blurTier = tier == GlassTier.Panel ||
        tier == GlassTier.Sheet ||
        tier == GlassTier.Menu ||
        tier == GlassTier.Chrome
    val blurred = glass != null && glass.blur && blurTier && allowBlur
    if (blurred && glass != null) {
        val fill = fillFor(glass.colors, tier)
        val style = blurStyle(
            fill = fill,
            fallbackTint = fallback.copy(alpha = 0.96f),
            dimBackdrop = tier == GlassTier.Sheet,
        )
        result = result.hazeBlur(
            input = HazeInput.Sources(resolvedSource(glass, tier, source)),
            style = style,
        )
    } else {
        result = result.background(if (colors != null) fillFor(colors, tier) else fallback, shape)
    }
    if (colors != null) {
        val sheen = remember(colors, tier) { sheenFor(colors, tier) }
        if (sheen != null) {
            result = result.background(sheen, shape)
        }
    }
    if (drawBorder) {
        val color = if (tier == GlassTier.Track) trackBorder else borderColor
        result = result.border(1.dp, color, shape)
    }

    val chromeLine = tier == GlassTier.Chrome &&
        chromeEdge != ChromeEdge.None &&
        if (active) {
            !chromeEnd && chromeEdge == ChromeEdge.Bottom
        } else {
            true
        }
    return result.drawWithContent {
        drawContent()
        val paintColors = colors
        if (paintColors == null) {
            if (tier == GlassTier.Chrome && chromeEdge != ChromeEdge.None) {
                drawChromeEdge(chromeEdge, outlineSoft, 1.dp.toPx(), layoutDirection)
            }
            return@drawWithContent
        }
        if (chromeLine) {
            drawChromeEdge(
                edge = chromeEdge,
                color = outlineSoft,
                stroke = 1.dp.toPx(),
                layoutDirection = layoutDirection,
            )
        }
        val topEdge = when (tier) {
            GlassTier.Panel, GlassTier.Sheet, GlassTier.Menu, GlassTier.Sub,
            GlassTier.Field, GlassTier.Track,
            -> paintColors.edge
            GlassTier.Tint -> paintColors.controlEdge
            GlassTier.Chrome, GlassTier.Tile -> Color.Transparent
        }
        val stroke = 1.dp.toPx()
        // One full 1dp border inside the outer hairline, matching CSS
        // `inset 0 1px 0` below the 1px border.
        val edgeInset = stroke + stroke / 2f
        if (topEdge != Color.Transparent) {
            drawLine(
                color = topEdge,
                start = Offset(0f, edgeInset),
                end = Offset(size.width, edgeInset),
                strokeWidth = stroke,
            )
        }
        if (tier == GlassTier.Tint) {
            drawLine(
                color = paintColors.controlShade,
                start = Offset(0f, size.height - edgeInset),
                end = Offset(size.width, size.height - edgeInset),
                strokeWidth = stroke,
            )
        }
    }
}

private fun DrawScope.drawChromeEdge(
    edge: ChromeEdge,
    color: Color,
    stroke: Float,
    layoutDirection: LayoutDirection,
) {
    when (edge) {
        ChromeEdge.None -> Unit
        ChromeEdge.Top -> drawLine(
            color = color,
            start = Offset(0f, stroke / 2f),
            end = Offset(size.width, stroke / 2f),
            strokeWidth = stroke,
        )
        ChromeEdge.Bottom -> drawLine(
            color = color,
            start = Offset(0f, size.height - stroke / 2f),
            end = Offset(size.width, size.height - stroke / 2f),
            strokeWidth = stroke,
        )
        ChromeEdge.End -> {
            val x = if (layoutDirection == LayoutDirection.Rtl) stroke / 2f else size.width - stroke / 2f
            drawLine(
                color = color,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = stroke,
            )
        }
    }
}

@Composable
fun Modifier.glassTier(
    tier: GlassTier,
    shape: Shape = MaterialTheme.shapes.medium,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    fallback: Color? = null,
    source: GlassSource = GlassSource.Auto,
    allowBlur: Boolean = true,
): Modifier = glassSurface(
    tier = tier,
    shape = shape,
    borderColor = borderColor,
    fallback = fallback ?: fallbackFor(tier),
    source = source,
    drawBorder = tier == GlassTier.Panel ||
        tier == GlassTier.Sheet ||
        tier == GlassTier.Menu ||
        tier == GlassTier.Sub,
    allowBlur = allowBlur,
)

/** Control-tier surfaces: chips, badges, tonal buttons, icon tiles. */
@Composable
fun Modifier.glassTint(
    shape: Shape = MaterialTheme.shapes.extraSmall,
    fallback: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier = glassSurface(
    tier = GlassTier.Tint,
    shape = shape,
    borderColor = MaterialTheme.colorScheme.outlineVariant,
    fallback = fallback,
    source = GlassSource.Panel,
    drawBorder = false,
)

/** Fields: the sub fill and sheen with no blur; the field draws its border. */
@Composable
fun Modifier.glassField(
    shape: Shape = MaterialTheme.shapes.extraSmall,
    fallback: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
): Modifier = glassSurface(
    tier = GlassTier.Field,
    shape = shape,
    borderColor = controlOutlineColor(),
    fallback = fallback,
    source = GlassSource.Panel,
    drawBorder = false,
)

/** Segmented tracks: the field/sub fill with the control-outline hairline. */
@Composable
fun Modifier.glassTrack(
    shape: Shape = MaterialTheme.shapes.small,
    fallback: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier = glassSurface(
    tier = GlassTier.Track,
    shape = shape,
    borderColor = controlOutlineColor(),
    fallback = fallback,
    source = GlassSource.Panel,
    drawBorder = true,
)

/** One panel-tier glass surface for content that is not a house card. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .glassTier(GlassTier.Panel, shape)
            .padding(contentPadding),
        content = content,
    )
}

/** A status notice: a sub surface with its semantic hairline. */
@Composable
fun Modifier.glassNotice(
    tone: Color,
    shape: Shape = MaterialTheme.shapes.medium,
): Modifier = glassTier(
    tier = GlassTier.Sub,
    shape = shape,
    borderColor = tone.copy(alpha = 0.5f),
    fallback = MaterialTheme.colorScheme.surfaceContainerLow,
)

/**
 * A floating toast: the same dense glass-menu fill, sheen, border and lift as
 * the overflow menus, without backdrop blur because the toast lives inside the
 * shell's own haze source.
 */
@Composable
fun Modifier.glassToast(
    tone: Color,
    shape: Shape = MaterialTheme.shapes.medium,
): Modifier = glassTier(
    tier = GlassTier.Menu,
    shape = shape,
    borderColor = tone.copy(alpha = 0.5f),
    fallback = MaterialTheme.colorScheme.surfaceContainer,
    allowBlur = false,
)

/**
 * The body of a modal sheet. Material's ModalBottomSheet opens its own dialog
 * window, so the quiet field is not drawable there; the plate samples the
 * whole-screen source across the window boundary, with the 50% modal scrim
 * baked into the sample before the denser sheet fill (matching ClyTrade's
 * scrim sibling under the sheet). With glass off it is the opaque rung-4 fill.
 */
@Composable
fun GlassSheetBody(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassTier(
                tier = GlassTier.Sheet,
                shape = KumihoSheetShape,
                fallback = MaterialTheme.colorScheme.surfaceContainerHigh,
                source = GlassSource.Screen,
            ),
    ) {
        // ClyTrade's sheet pill: h-1 w-9 rounded-full bg-outline-variant,
        // with Material's 22dp vertical spacing preserved and a localized
        // drag-handle description for accessibility.
        val handleDescription = stringResource(R.string.sheet_drag_handle)
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = 22.dp)
                .size(width = 36.dp, height = 4.dp)
                .clip(PillShape)
                .background(MaterialTheme.colorScheme.outlineVariant)
                .semantics { contentDescription = handleDescription },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = Dimens.Space3)
                .then(modifier),
            content = content,
        )
    }
}

/**
 * The page paint: transparent inside the glass root so the quiet field shows,
 * and the normal background everywhere else (TV, tests, glass off).
 */
@Composable
fun glassPageColor(): Color {
    val glass = LocalGlass.current
    return if (glass?.enabled == true) Color.Transparent else MaterialTheme.colorScheme.background
}

/**
 * A floating chrome bar: fills with glass-chrome, blurs its captured source,
 * draws the panel sheen and the two-layer stack lift, and keeps no per-bar
 * edge or top-edge highlight. In glass-on only the divider between stacked
 * bars (a non-end bar on its bottom edge) shows; the last bar has no border.
 * Off it is the opaque rung with its per-bar hairline and no lift.
 */
@Composable
fun Modifier.glassChrome(
    edge: ChromeEdge = ChromeEdge.None,
    end: Boolean = true,
    stackLift: Boolean = true,
    source: GlassSource = GlassSource.Chrome,
    fallback: Color = MaterialTheme.colorScheme.surfaceContainerLow,
): Modifier = glassSurface(
    tier = GlassTier.Chrome,
    shape = RectangleShape,
    borderColor = MaterialTheme.colorScheme.outlineVariant,
    fallback = fallback,
    source = source,
    drawBorder = false,
    chromeEdge = edge,
    chromeEnd = end,
    stackLift = stackLift,
)

/**
 * A glass prompt dialog: a sheet-tier plate over the app's 50% modal scrim.
 * The dialog window re-provides the caller's localized context,
 * configuration and layout direction, so Persian strings and RTL survive the
 * new window; the window dim uses the same 50% scrim as the sheets.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KumihoAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large,
    properties: DialogProperties = DialogProperties(),
    initialFocus: FocusRequester? = null,
) {
    val overlayLocals = rememberOverlayLocals()
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier.glassTier(
            tier = GlassTier.Sheet,
            shape = shape,
            fallback = MaterialTheme.colorScheme.surfaceContainerHigh,
            source = GlassSource.Screen,
        ),
        properties = properties,
    ) {
        ProvideOverlayLocals(overlayLocals) {
            if (initialFocus != null) {
                LaunchedEffect(initialFocus) {
                    runCatching { initialFocus.requestFocus() }
                }
            }
            AlertDialogPlate(
                confirmButton = confirmButton,
                dismissButton = dismissButton,
                icon = icon,
                title = title,
                text = text,
                shape = shape,
            )
        }
    }
}

/**
 * Sets the dialog window's dim to the 50% modal scrim. Compose's
 * `DialogProperties` on this Compose line does not expose the dim amount, but
 * the dialog window itself is reachable through [DialogWindowProvider].
 */
@Composable
private fun DialogScrim() {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(GlassScrimAlpha)
    }
}

/**
 * Mirrors Material 3's AlertDialogContent layout with house tokens: 24dp
 * padding, headline title, bodyMedium supporting text and a wrapped action
 * row that keeps confirm first while mirroring in RTL.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertDialogPlate(
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)?,
    icon: (@Composable () -> Unit)?,
    title: (@Composable () -> Unit)?,
    text: (@Composable () -> Unit)?,
    shape: Shape,
) {
    val scheme = MaterialTheme.colorScheme
    DialogScrim()
    Surface(shape = shape, color = Color.Transparent, tonalElevation = 0.dp) {
        Column(modifier = Modifier.padding(24.dp)) {
            if (icon != null) {
                CompositionLocalProvider(LocalContentColor provides scheme.secondary) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 16.dp)
                            .align(Alignment.CenterHorizontally),
                    ) {
                        icon()
                    }
                }
            }
            if (title != null) {
                CompositionLocalProvider(
                    LocalContentColor provides scheme.onSurface,
                    LocalTextStyle provides MaterialTheme.typography.headlineSmall,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 16.dp)
                            .align(
                                if (icon == null) {
                                    Alignment.Start
                                } else {
                                    Alignment.CenterHorizontally
                                },
                            ),
                    ) {
                        title()
                    }
                }
            }
            if (text != null) {
                CompositionLocalProvider(
                    LocalContentColor provides scheme.onSurfaceVariant,
                    LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(bottom = 24.dp)
                            .align(Alignment.Start),
                    ) {
                        text()
                    }
                }
            }
            Box(modifier = Modifier.align(Alignment.End)) {
                CompositionLocalProvider(
                    LocalContentColor provides scheme.primary,
                    LocalTextStyle provides MaterialTheme.typography.labelLarge,
                ) {
                    AlertDialogButtons(
                        confirmButton = confirmButton,
                        dismissButton = dismissButton,
                    )
                }
            }
        }
    }
}

/** Material's FlowRow flip: confirm ends on the trailing side horizontally. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertDialogButtons(
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)?,
) {
    val direction = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides direction.flip()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                confirmButton()
                dismissButton?.invoke()
            }
        }
    }
}

private fun LayoutDirection.flip(): LayoutDirection = when (this) {
    LayoutDirection.Ltr -> LayoutDirection.Rtl
    LayoutDirection.Rtl -> LayoutDirection.Ltr
}

private val MenuAnchorGap = 8.dp
private val MenuWindowMargin = 8.dp

/**
 * A menu popover: the panel blur with the denser glass-menu fill. The popup
 * window re-provides the caller's locale and layout direction for its labels.
 * It uses its own popup instead of Material's DropdownMenu so the surface has
 * no vertical inset (selected rows reach the top and bottom edges) and floats
 * one anchor gap below the trigger instead of touching the toolbar.
 */
@Composable
fun KumihoDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val shape = MaterialTheme.shapes.medium
    val overlayLocals = rememberOverlayLocals()
    val density = LocalDensity.current
    val positionProvider = remember(offset, density) {
        KumihoMenuPositionProvider(offset, density)
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        ProvideOverlayLocals(overlayLocals) {
            Surface(
                modifier = modifier.glassTier(
                    tier = GlassTier.Menu,
                    shape = shape,
                    fallback = MaterialTheme.colorScheme.surfaceContainer,
                    source = GlassSource.Screen,
                ),
                shape = shape,
                color = Color.Transparent,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .verticalScroll(rememberScrollState()),
                    content = content,
                )
            }
        }
    }
}

private class KumihoMenuPositionProvider(
    private val offset: DpOffset,
    private val density: Density,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = with(density) {
        menuPopupPosition(
            anchor = anchorBounds,
            window = windowSize,
            content = popupContentSize,
            layoutDirection = layoutDirection,
            xOffset = offset.x.roundToPx(),
            yOffset = offset.y.roundToPx(),
            gap = MenuAnchorGap.roundToPx(),
            margin = MenuWindowMargin.roundToPx(),
        )
    }
}

/**
 * Places a popover under its anchor, start-aligned and mirrored for RTL; falls
 * back to end-alignment near a screen edge, then to opening above and window
 * clamping when the menu cannot fit below.
 */
internal fun menuPopupPosition(
    anchor: IntRect,
    window: IntSize,
    content: IntSize,
    layoutDirection: LayoutDirection,
    xOffset: Int = 0,
    yOffset: Int = 0,
    gap: Int = 0,
    margin: Int = 0,
): IntOffset {
    val maxX = (window.width - content.width - margin).coerceAtLeast(0)
    val startX = if (layoutDirection == LayoutDirection.Ltr) {
        anchor.left + xOffset
    } else {
        anchor.right - content.width - xOffset
    }
    val endX = if (layoutDirection == LayoutDirection.Ltr) {
        anchor.right - content.width + xOffset
    } else {
        anchor.left + xOffset
    }
    val x = when {
        startX in 0..maxX -> startX
        endX in 0..maxX -> endX
        layoutDirection == LayoutDirection.Ltr ->
            if (anchor.center.x < window.width / 2) 0 else maxX
        else ->
            if (anchor.center.x >= window.width / 2) maxX else 0
    }
    val maxY = (window.height - content.height).coerceAtLeast(0)
    val minY = margin.coerceAtMost(maxY)
    val below = anchor.bottom + gap + yOffset
    val above = anchor.top - gap - content.height - yOffset
    val y = when {
        below + content.height <= window.height - margin -> below
        above >= margin -> above
        else -> below.coerceIn(minY, maxY)
    }
    return IntOffset(x, y)
}

/**
 * One row of a grouped glass-sub panel whose rows are lazy siblings (the
 * split-tunnel app list). It keeps the single panel fill/sheen and outer
 * rounded corners without giving every row its own lift: the first row rounds
 * its top corners, the last rounds its bottom corners, side hairlines run down
 * every row, and non-last rows draw the soft divider at their bottom edge.
 */
@Composable
fun Modifier.glassSubGroupRow(
    isFirst: Boolean,
    isLast: Boolean,
    drawDivider: Boolean = true,
): Modifier {
    val shape = when {
        isFirst && isLast -> MaterialTheme.shapes.medium
        isFirst -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
        isLast -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
        else -> RectangleShape
    }
    val glass = LocalGlass.current?.takeIf { it.enabled }
    val fill = if (glass != null) {
        fillFor(glass.colors, GlassTier.Sub)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val sheen = glass?.let { sheenFor(it.colors, GlassTier.Sub) }
    val border = MaterialTheme.colorScheme.outlineVariant
    val divider = LocalKumihoColors.current.outlineSoft
    var result = this
        .fillMaxWidth()
        .clip(shape)
        .background(fill, shape)
    if (sheen != null) {
        result = result.background(sheen, shape)
    }
    return result.drawWithCache {
        val stroke = 1.dp.toPx()
        val outlinePath = if (isFirst || isLast) {
            shape.insetBorderPath(
                size = size,
                layoutDirection = layoutDirection,
                density = this,
                inset = stroke / 2f,
                includeTop = isFirst,
                includeBottom = isLast,
            )
        } else {
            null
        }
        onDrawWithContent {
            drawContent()
            if (outlinePath != null) {
                drawPath(outlinePath, border, style = Stroke(width = stroke))
            } else {
                drawLine(border, Offset(stroke / 2f, 0f), Offset(stroke / 2f, size.height), stroke)
                drawLine(
                    border,
                    Offset(size.width - stroke / 2f, 0f),
                    Offset(size.width - stroke / 2f, size.height),
                    stroke,
                )
            }
            if (!isLast && drawDivider) {
                drawLine(
                    divider,
                    Offset(0f, size.height - stroke / 2f),
                    Offset(size.width, size.height - stroke / 2f),
                    stroke,
                )
            }
        }
    }
}
