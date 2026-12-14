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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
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
import kotlin.random.Random

/**
 * The four glass treatments (glass skill): one material, one blur tier.
 * Chrome and Panel blur; Sub and Control are tint only.
 */
enum class GlassTier { Panel, Sub, Control, Chrome }

/**
 * The single phone glass root. It mounts the one quiet field behind the whole
 * app shell, hands the haze sources to every panel tier through [LocalGlass],
 * and keeps the page colour painted when glass is off. It is never applied to
 * the TV shell.
 *
 * There are two sources. The field is the in-window source the chrome and the
 * page cards blur. The whole screen is a second source, because a modal sheet
 * opens in its own dialog window and cannot draw the field: Haze samples that
 * screen source across the window boundary, so the sheet blurs the real page
 * instead of asking the platform for a blur the device may not support.
 */
@Composable
fun GlassRoot(
    enabled: Boolean,
    theme: ThemeId,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val hazeState = rememberHazeState()
    val screenHazeState = rememberHazeState()
    val colors = remember(theme) { glassColors(theme) }
    // A device without reliable backdrop blur keeps the field, the tint, the
    // sheen and the hairline, and drops only the blur pass.
    val blurAvailable = remember { HazeBlurDefaults.isBlurEnabledByDefault() }
    val state = remember(enabled, colors, hazeState, screenHazeState, blurAvailable) {
        GlassState(enabled, colors, hazeState, screenHazeState, blurAvailable)
    }
    CompositionLocalProvider(LocalGlass provides state) {
        val root = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
        Box(
            modifier = if (enabled) root.hazeSource(screenHazeState) else root,
        ) {
            if (enabled) {
                QuietField(
                    background = LocalKumihoColors.current.background,
                    glass = colors,
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState),
                )
            }
            content()
        }
    }
}

/**
 * The quiet field: the page colour, one oversized soft pool in the upper left,
 * a paper scrim in Light and a theme-matched vignette. Static, grayscale, and
 * the only layer the panel tier samples.
 */
@Composable
fun QuietField(
    background: Color,
    glass: GlassColors,
    modifier: Modifier = Modifier,
) {
    val grain = remember { grainBrush() }
    Canvas(modifier = modifier) {
        drawRect(background)
        // The skill's own breakpoint: phones take the wide, flat pool in the
        // upper left; a tablet or landscape window takes the taller 70%x60%
        // pool centred further in.
        val narrow = size.width < 640.dp.toPx()
        drawPool(
            colorA = glass.poolA,
            colorB = glass.poolB,
            center = if (narrow) {
                Offset(size.width * 0.04f, size.height * 0.17f)
            } else {
                Offset(size.width * 0.09f, size.height * 0.25f)
            },
            rx = size.width * if (narrow) 0.96f else 0.70f,
            ry = size.height * if (narrow) 0.42f else 0.60f,
        )
        drawRect(
            brush = Brush.verticalGradient(
                0f to glass.scrimStart,
                0.38f to glass.scrimMid,
                0.68f to glass.scrimLow,
                1f to glass.scrimEnd,
            ),
        )
        drawVignette(
            color = glass.vignette,
            start = glass.vignetteStart,
            center = Offset(size.width * 0.54f, size.height * 0.26f),
            rx = size.width * 1.26f,
            ry = size.height * 0.98f,
        )
        drawRect(brush = grain, alpha = GrainAlpha)
    }
}

/** One device pixel of grain, tiled: the pool bands in 8-bit output. */
private const val GrainTile = 128
private const val GrainAlpha = 0.03f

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

private fun DrawScope.drawPool(
    colorA: Color,
    colorB: Color,
    center: Offset,
    rx: Float,
    ry: Float,
) {
    if (rx <= 0f || ry <= 0f) return
    val brush = Brush.radialGradient(
        colorStops = arrayOf(
            0f to colorA,
            0.40f to colorB,
            0.72f to Color.Transparent,
        ),
        center = center,
        radius = rx,
    )
    withTransform({ scale(1f, ry / rx, pivot = center) }) {
        drawCircle(brush = brush, radius = rx, center = center)
    }
}

private fun DrawScope.drawVignette(
    color: Color,
    start: Float,
    center: Offset,
    rx: Float,
    ry: Float,
) {
    if (rx <= 0f || ry <= 0f) return
    val clear = color.copy(alpha = 0f)
    val brush = Brush.radialGradient(
        colorStops = arrayOf(
            0f to clear,
            start to clear,
            1f to color,
        ),
        center = center,
        radius = rx,
    )
    withTransform({ scale(1f, ry / rx, pivot = center) }) {
        drawCircle(brush = brush, radius = rx, center = center)
    }
}

/**
 * The glass treatment for one surface. Reads [LocalGlass]:
 *
 * - Not in glass scope, or glass off: the opaque rung named by [fallback],
 *   with the usual hairline. No sheen or lift.
 * - Glass on: chrome and panels get the 9dp blur, the thin tint, the sheen and
 *   one lift; sub panels and controls get the tint and sheen only. A device
 *   without backdrop blur keeps the field, tint, sheen and hairline minus the
 *   blur pass.
 *
 * Components call this with their own shape and fallback rung; no raw glass
 * colour ever appears in a screen.
 */
@Composable
fun Modifier.glassTier(
    tier: GlassTier,
    shape: Shape = RoundedCornerShape(12.dp),
    lift: Boolean = tier == GlassTier.Panel,
    fallback: Color = when (tier) {
        GlassTier.Panel, GlassTier.Chrome, GlassTier.Sub ->
            MaterialTheme.colorScheme.surfaceContainerLow
        GlassTier.Control -> MaterialTheme.colorScheme.surfaceContainer
    },
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    dividerTop: Boolean = false,
    dividerBottom: Boolean = false,
): Modifier {
    val glass = LocalGlass.current
    if (glass == null || !glass.enabled) {
        val bordered = tier == GlassTier.Panel || tier == GlassTier.Sub
        val base = background(fallback, shape)
        return if (bordered) {
            base.border(1.dp, borderColor, shape)
        } else {
            base
        }
    }
    return glassSurface(glass, tier, shape, lift, borderColor, dividerTop, dividerBottom)
}

@Composable
private fun Modifier.glassSurface(
    glass: GlassState,
    tier: GlassTier,
    shape: Shape,
    lift: Boolean,
    borderColor: Color,
    dividerTop: Boolean,
    dividerBottom: Boolean,
): Modifier {
    val colors = glass.colors
    // Frosted chrome is the field itself: blur only, no fill, no sheen, and one
    // divider where the chrome ends. Without backdrop blur it keeps the tint.
    val chrome = tier == GlassTier.Chrome && glass.blur
    val style = remember(glass, tier) {
        HazeBlurStyle {
            blurRadius(GlassBlurRadius)
            backgroundColor(Color.Transparent)
            colorEffects(
                if (tier == GlassTier.Chrome) {
                    emptyList()
                } else {
                    listOf(HazeColorEffect.tint(colors.panel))
                },
            )
        }
    }
    val fill = SolidColor(
        when (tier) {
            GlassTier.Panel, GlassTier.Chrome -> colors.panel
            GlassTier.Sub -> colors.panelSub
            GlassTier.Control -> colors.tint
        },
    )
    val sheen = remember(colors, tier) { sheenBrush(colors, tier) }
    val dividerColor = LocalKumihoColors.current.outlineSoft
    val edge = if (tier == GlassTier.Control) colors.controlEdge else colors.edge
    val shade = colors.controlShade
    var result = this
    if (lift) {
        result = result.shadow(
            elevation = colors.lift,
            shape = shape,
            clip = false,
            ambientColor = Color.Transparent,
            spotColor = colors.shadow.copy(alpha = colors.liftAlpha),
        )
    } else if (tier == GlassTier.Sub) {
        result = result.shadow(
            elevation = colors.subLift,
            shape = shape,
            clip = false,
            ambientColor = Color.Transparent,
            spotColor = colors.shadow.copy(alpha = colors.subLiftAlpha),
        )
    }
    result = result.clip(shape)
    val blurred = glass.blur && (tier == GlassTier.Panel || tier == GlassTier.Chrome)
    if (blurred) {
        result = result.hazeBlur(HazeInput.Sources(glass.hazeState), style)
    }
    if (!chrome) {
        // No blur, or a tier that never blurs: the fill alone, same family.
        if (!blurred) {
            result = result.background(fill, shape)
        }
        result = result.background(sheen, shape)
    }
    if (tier == GlassTier.Panel || tier == GlassTier.Sub) {
        result = result.border(1.dp, borderColor, shape)
    }
    return result.drawWithContent {
        drawContent()
        val stroke = 1.dp.toPx()
        if (!chrome) {
            drawLine(
                color = edge,
                start = Offset(0f, stroke / 2f),
                end = Offset(size.width, stroke / 2f),
                strokeWidth = stroke,
            )
        }
        if (tier == GlassTier.Control) {
            drawLine(
                color = shade,
                start = Offset(0f, size.height - stroke / 2f),
                end = Offset(size.width, size.height - stroke / 2f),
                strokeWidth = stroke,
            )
        }
        if (dividerTop) {
            drawLine(
                color = dividerColor,
                start = Offset(0f, stroke / 2f),
                end = Offset(size.width, stroke / 2f),
                strokeWidth = stroke,
            )
        }
        if (dividerBottom) {
            drawLine(
                color = dividerColor,
                start = Offset(0f, size.height - stroke / 2f),
                end = Offset(size.width, size.height - stroke / 2f),
                strokeWidth = stroke,
            )
        }
    }
}

private fun sheenBrush(colors: GlassColors, tier: GlassTier): Brush = when (tier) {
    GlassTier.Panel, GlassTier.Chrome -> Brush.linearGradient(
        0f to colors.sheen,
        0.46f to Color.Transparent,
    )
    GlassTier.Sub -> Brush.linearGradient(
        0f to colors.sheenSub,
        0.52f to Color.Transparent,
    )
    GlassTier.Control -> Brush.linearGradient(
        0f to colors.controlSheen,
        0.42f to colors.controlSheenSoft,
        0.72f to Color.Transparent,
    )
}

/**
 * One panel-tier glass surface for content that is not a house card: a 9dp
 * blur, the thin fill, a faint diagonal sheen, a hairline and the top edge.
 * With glass off it is the pre-glass rung-2 card, no blur, sheen or lift.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .glassTier(GlassTier.Panel, shape, lift = true)
            .padding(contentPadding),
        content = content,
    )
}

/**
 * The dialog fill: the solid rung-4 fill. A dialog is a small window and stays
 * opaque so its text never trades contrast for a translucent plate.
 */
@Composable
fun glassDialogColor(): Color = MaterialTheme.colorScheme.surfaceContainerHigh

/**
 * The body of a modal sheet. Material's ModalBottomSheet opens its own dialog
 * window, so the quiet field is not drawable there; the body samples the
 * whole-screen source across the window boundary at the same 9dp tier, which
 * turns the thin [GlassColors.sheet] fill into frosted glass over the real
 * page. Without backdrop blur it paints the opaque rung-4 fill instead, so the
 * sheet is never see-through. It paints the whole plate, including the visual
 * drag handle, because the sheet call site gives the Material surface a
 * transparent container.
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
            .glassSheetSurface(KumihoSheetShape),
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
 * The sheet plate: one 9dp blur of the screen behind the dialog window, the
 * thin sheet tint, a faint sheen, the hairline and the top edge. With glass
 * off, or on a device that cannot blur, it is the opaque rung-4 fill.
 */
@Composable
private fun Modifier.glassSheetSurface(shape: Shape): Modifier {
    val glass = LocalGlass.current
    if (glass == null || !glass.enabled) {
        return background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
    }
    val style = remember(glass) {
        HazeBlurStyle {
            blurRadius(GlassBlurRadius)
            backgroundColor(Color.Transparent)
            colorEffects(listOf(HazeColorEffect.tint(glass.colors.sheet)))
        }
    }
    val sheen = remember(glass) { sheenBrush(glass.colors, GlassTier.Panel) }
    // The opaque rung sits under the blur. It is invisible while the blur
    // draws, and becomes the fallback plate if a device fails the blur pass at
    // runtime, so the sheet never turns into bare text on the page.
    var result = background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
    if (glass.blur) {
        // Haze resolves screen coordinates because the source lives in the
        // window behind the dialog.
        result = result
            .clip(shape)
            .hazeBlur(HazeInput.Sources(glass.screenHazeState), style)
    }
    result = result
        .background(sheen, shape)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    return result.drawWithContent {
        drawContent()
        val stroke = 1.dp.toPx()
        drawLine(
            color = glass.colors.edge,
            start = Offset(0f, stroke / 2f),
            end = Offset(size.width, stroke / 2f),
            strokeWidth = stroke,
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
 * Chrome that is not a card: the top bar, bottom bars and the rail are the
 * field itself, frosted by the blur with no fill, sheen, lift or rounded
 * corners. [dividerTop] and [dividerBottom] draw the 1px line that states
 * where the chrome ends: the top bar ends at its bottom, a bottom bar or
 * action bar at its top.
 */
@Composable
fun Modifier.glassChrome(
    fallback: Color = MaterialTheme.colorScheme.background,
    dividerTop: Boolean = false,
    dividerBottom: Boolean = false,
): Modifier =
    glassTier(
        tier = GlassTier.Chrome,
        shape = RectangleShape,
        lift = false,
        fallback = fallback,
        dividerTop = dividerTop,
        dividerBottom = dividerBottom,
    )


