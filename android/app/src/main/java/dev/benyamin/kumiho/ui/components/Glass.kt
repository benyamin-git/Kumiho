package dev.benyamin.kumiho.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.GlassBlurRadius
import dev.benyamin.kumiho.ui.theme.GlassColors
import dev.benyamin.kumiho.ui.theme.GlassState
import dev.benyamin.kumiho.ui.theme.KumihoSheetShape
import dev.benyamin.kumiho.ui.theme.LocalGlass
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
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
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * The glass treatments (glass skill, ClyTrade v0.13.3): one material, one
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
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val panelHazeState = rememberHazeState()
    val chromeHazeState = rememberHazeState()
    val screenHazeState = rememberHazeState()
    val colors = remember(theme) { glassColors(theme) }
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
 * The quiet field: the page colour, one centered oversized cool pool, a
 * circular vignette and a static grain tile. Mounted once per full-screen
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
    val grain = remember { grainBrush() }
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
        drawRect(brush = grain, alpha = glass.noiseOpacity)
    }
}

/** One device pixel of grain, tiled: dithers the pool's 8-bit bands. */
private const val GrainTile = 160

private fun grainBrush(): ShaderBrush {
    val random = Random(1)
    val pixels = IntArray(GrainTile * GrainTile) {
        val value = random.nextInt(256)
        (0xFF shl 24) or (value shl 16) or (value shl 8) or value
    }
    val bitmap = android.graphics.Bitmap.createBitmap(
        GrainTile,
        GrainTile,
        android.graphics.Bitmap.Config.ARGB_8888,
    )
    bitmap.setPixels(pixels, 0, GrainTile, 0, 0, GrainTile, GrainTile)
    return ShaderBrush(
        ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated),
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

private fun fillFor(colors: GlassColors, tier: GlassTier): Color = when (tier) {
    GlassTier.Panel -> colors.panel
    GlassTier.Sheet -> colors.sheet
    GlassTier.Menu -> colors.menu
    GlassTier.Chrome -> colors.chrome
    GlassTier.Sub, GlassTier.Field, GlassTier.Track -> colors.panelSub
    GlassTier.Tint -> colors.tint
    GlassTier.Tile -> colors.tile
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
private fun blurStyle(fill: Color, fallbackTint: Color): HazeBlurStyle {
    val saturation = remember { ColorMatrix().apply { setToSaturation(1.15f) } }
    val filter = remember(saturation) { ColorFilter.colorMatrix(saturation) }
    return remember(fill, fallbackTint, filter) {
        HazeBlurStyle {
            blurRadius(GlassBlurRadius)
            noiseFactor(0f)
            backgroundColor(Color.Transparent)
            colorEffects(
                listOf(
                    HazeColorEffect.colorFilter(filter),
                    HazeColorEffect.tint(fill),
                ),
            )
            fallbackColorEffect(HazeColorEffect.tint(fallbackTint))
        }
    }
}

/**
 * The glass treatment for one surface. Reads [LocalGlass]:
 *
 * - Not in glass scope, or glass off: the opaque rung named by [fallback],
 *   with the usual hairline on panel/sub tiers. No blur, sheen or lift.
 * - Glass on: the 9dp blur (panel tier only) with the tier's fill, the top
 *   sheen, the hairline and one lift; sub/control/track/field are tint only.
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
): Modifier {
    val glass = LocalGlass.current?.takeIf { it.enabled }
    val colors = glass?.colors
    val active = glass != null
    val outlineSoft = LocalKumihoColors.current.outlineSoft
    val layoutDirection = LocalLayoutDirection.current
    val trackBorder = controlOutlineColor()

    var result = this
    if (glass != null) {
        val lift = when (tier) {
            GlassTier.Panel, GlassTier.Sheet, GlassTier.Menu -> glass.colors.lift to glass.colors.liftAlpha
            GlassTier.Sub, GlassTier.Field, GlassTier.Track ->
                glass.colors.subLift to glass.colors.subLiftAlpha
            GlassTier.Chrome -> if (stackLift) {
                glass.colors.chromeLift to glass.colors.chromeLiftAlpha
            } else {
                null
            }
            GlassTier.Tint, GlassTier.Tile -> null
        }
        if (lift != null) {
            result = result.shadow(
                elevation = lift.first,
                shape = shape,
                clip = false,
                ambientColor = Color.Transparent,
                spotColor = glass.colors.shadow.copy(alpha = lift.second),
            )
        }
    }
    result = result.clip(shape)

    val blurTier = tier == GlassTier.Panel ||
        tier == GlassTier.Sheet ||
        tier == GlassTier.Menu ||
        tier == GlassTier.Chrome
    val blurred = glass != null && glass.blur && blurTier
    if (blurred && glass != null) {
        val fill = fillFor(glass.colors, tier)
        val style = blurStyle(
            fill = fill,
            fallbackTint = fallback.copy(alpha = 0.96f),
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
        if (topEdge != Color.Transparent) {
            drawLine(
                color = topEdge,
                start = Offset(0f, stroke / 2f),
                end = Offset(size.width, stroke / 2f),
                strokeWidth = stroke,
            )
        }
        if (tier == GlassTier.Tint) {
            drawLine(
                color = paintColors.controlShade,
                start = Offset(0f, size.height - stroke / 2f),
                end = Offset(size.width, size.height - stroke / 2f),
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
 * The body of a modal sheet. Material's ModalBottomSheet opens its own dialog
 * window, so the quiet field is not drawable there; the plate samples the
 * whole-screen source across the window boundary at the same 9dp tier, with
 * the denser sheet fill. With glass off it is the opaque rung-4 fill.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
        BottomSheetDefaults.DragHandle(
            modifier = Modifier.align(Alignment.CenterHorizontally),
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
 * draws the panel sheen and one stack lift, and keeps no per-bar edge or
 * top-edge highlight. In glass-on only the divider between stacked bars (a
 * non-end bar on its bottom edge) shows; the last bar has no border. Off it
 * is the opaque rung with its per-bar hairline and no lift.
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

/** A glass prompt dialog: a sheet-tier plate over the app's modal scrim. */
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
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.glassTier(
            tier = GlassTier.Sheet,
            shape = shape,
            fallback = MaterialTheme.colorScheme.surfaceContainerHigh,
            source = GlassSource.Screen,
        ),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        properties = properties,
    )
}

/** A menu popover: the panel blur with the denser glass-menu fill. */
@Composable
fun KumihoDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.glassTier(
            tier = GlassTier.Menu,
            shape = shape,
            fallback = MaterialTheme.colorScheme.surfaceContainer,
            source = GlassSource.Screen,
        ),
        offset = offset,
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        content = content,
    )
}
