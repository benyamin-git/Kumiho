package dev.benyamin.kumiho.ui.components

import android.content.Context
import android.os.Build
import android.view.View
import android.view.ViewParent
import android.view.Window
import android.view.WindowManager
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.GlassBlurRadius
import dev.benyamin.kumiho.ui.theme.GlassColors
import dev.benyamin.kumiho.ui.theme.GlassState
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

/**
 * The four glass treatments (glass skill): one material, one blur tier.
 * Chrome and Panel blur; Sub and Control are tint only.
 */
enum class GlassTier { Panel, Sub, Control, Chrome }

/**
 * The single phone glass root. It mounts the one quiet field behind the whole
 * app shell, hands the haze source to every panel tier through [LocalGlass],
 * and keeps the page colour painted when glass is off. It is never applied to
 * the TV shell.
 */
@Composable
fun GlassRoot(
    enabled: Boolean,
    theme: ThemeId,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val hazeState = rememberHazeState()
    val colors = remember(theme) { glassColors(theme) }
    // A device without reliable backdrop blur keeps the field, the tint, the
    // sheen and the hairline, and drops only the blur pass.
    val blurAvailable = remember { HazeBlurDefaults.isBlurEnabledByDefault() }
    val state = remember(enabled, colors, hazeState, blurAvailable) {
        GlassState(enabled, colors, hazeState, blurAvailable)
    }
    CompositionLocalProvider(LocalGlass provides state) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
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
    }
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
    return glassSurface(glass, tier, shape, lift, borderColor)
}

@Composable
private fun Modifier.glassSurface(
    glass: GlassState,
    tier: GlassTier,
    shape: Shape,
    lift: Boolean,
    borderColor: Color,
): Modifier {
    val colors = glass.colors
    val style = remember(glass, tier) {
        HazeBlurStyle {
            blurRadius(GlassBlurRadius)
            backgroundColor(Color.Transparent)
            colorEffects(listOf(HazeColorEffect.tint(glass.colors.panel)))
        }
    }
    val sheen = remember(colors, tier) { sheenBrush(colors, tier) }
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
    if (glass.blur && (tier == GlassTier.Panel || tier == GlassTier.Chrome)) {
        result = result.hazeBlur(HazeInput.Sources(glass.hazeState), style)
    } else {
        // No blur, or a tier that never blurs: the fill alone, same family.
        result = result.background(
            when (tier) {
                GlassTier.Panel, GlassTier.Chrome -> colors.panel
                GlassTier.Sub -> colors.panelSub
                GlassTier.Control -> colors.tint
            },
            shape,
        )
    }
    result = result.background(sheen, shape)
    if (tier == GlassTier.Panel || tier == GlassTier.Sub) {
        result = result.border(1.dp, borderColor, shape)
    }
    return result.drawWithContent {
        drawContent()
        val stroke = 1.dp.toPx()
        drawLine(
            color = edge,
            start = Offset(0f, stroke / 2f),
            end = Offset(size.width, stroke / 2f),
            strokeWidth = stroke,
        )
        if (tier == GlassTier.Control) {
            drawLine(
                color = shade,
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
 * The sheet fill: the thin glass fill over the platform blur behind the sheet
 * window; the opaque rung-4 fill when glass is off or the device cannot blur
 * across windows.
 */
@Composable
fun glassSheetColor(): Color {
    val glass = LocalGlass.current
    val context = LocalContext.current
    return if (glass?.enabled == true && crossWindowBlurEnabled(context)) {
        glass.colors.sheet
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
}

/**
 * The dialog fill: the solid rung-4 fill. A dialog is its own window and cannot
 * sample the quiet field, so it never trades contrast for a translucent fill.
 */
@Composable
fun glassDialogColor(): Color = MaterialTheme.colorScheme.surfaceContainerHigh

/**
 * The body of a modal sheet. Material's ModalBottomSheet opens its own dialog
 * window, so Haze cannot sample the quiet field there; the body asks the
 * platform to blur the app behind that window at the same 9dp tier, which
 * lights up the thin fill [glassSheetColor] already chose. If that window
 * cannot take the blur the body paints the opaque rung-4 fill over it, so the
 * sheet is never see-through.
 */
@Composable
fun GlassSheetBody(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glassOn = LocalGlass.current?.enabled == true
    val blurred = rememberSheetBlurBehind(glassOn)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (glassOn && !blurred) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    Color.Transparent
                },
            )
            .navigationBarsPadding()
            .padding(bottom = Dimens.Space3)
            .then(modifier),
        content = content,
    )
}

/**
 * Blurs the screen behind the dialog window this composable is placed in, and
 * reports whether the blur is active. A sheet or dialog composes in its own
 * window, where the app's Haze source is not available; the platform blur is
 * the same idea one window down. Nothing happens outside a Compose dialog.
 */
@Composable
private fun rememberSheetBlurBehind(enabled: Boolean): Boolean {
    val view = LocalView.current
    val context = LocalContext.current
    // Resolve every composition: the parent chain is already in place when the
    // sheet content composes, and a cached null would pin the opaque fallback.
    val window = view.dialogWindow()
    val radiusPx = with(LocalDensity.current) { GlassBlurRadius.roundToPx() }
    val blurred = enabled && window != null && crossWindowBlurEnabled(context)
    DisposableEffect(window, blurred, radiusPx) {
        if (window != null) {
            if (blurred) window.applyBlurBehind(radiusPx) else window.clearBlurBehind()
        }
        onDispose { window?.clearBlurBehind() }
    }
    return blurred
}

/**
 * The provider window Compose dialogs expose from inside their own view tree.
 * Material's modal sheet is forked from the same dialog layout, so the sheet's
 * view is the provider itself.
 */
private fun View.dialogWindow(): Window? {
    if (this is DialogWindowProvider) return window
    var parent: ViewParent? = this.parent
    while (parent != null) {
        if (parent is DialogWindowProvider) return parent.window
        parent = parent.parent
    }
    return null
}

/** The platform contract shared by the sheet fill and its blur behind. */
private fun crossWindowBlurEnabled(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return context.getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled()
    }
    return false
}

private fun Window.applyBlurBehind(radiusPx: Int) {
    addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        attributes = attributes.also { it.blurBehindRadius = radiusPx }
    }
}

private fun Window.clearBlurBehind() {
    clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        attributes = attributes.also { it.blurBehindRadius = 0 }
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
 * Chrome that is not a card: the top bar and the navigation bars keep the
 * panel fill, sheen, edge and blur but no lift and no rounded corners.
 */
@Composable
fun Modifier.glassChrome(fallback: Color = MaterialTheme.colorScheme.background): Modifier =
    glassTier(
        tier = GlassTier.Chrome,
        shape = RectangleShape,
        lift = false,
        fallback = fallback,
    )


