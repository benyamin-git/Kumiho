package dev.benyamin.kumiho.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.ui.theme.KumihoColors
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.ui.theme.ThemeId
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurDefaults
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource

/**
 * The approved phone-home glass recipe (docs/mockups/glass-home): one fixed
 * quiet field plus two glass summary panels. The accent deck, top bar, actions,
 * inputs, menus and dialogs stay opaque; glass never becomes a global surface.
 * The field is neutral and static, with no accent and no art.
 */
private data class FieldSpec(
    val poolA: Color,
    val poolB: Color,
    val vignette: Color,
)

private data class GlassSpec(
    val panel: Color,
    val sheen: Color,
    val edge: Color,
    val liftAlpha: Float,
)

private val GlassBlurRadius = 9.dp
private val GlassLift = 14.dp

private fun fieldSpec(theme: ThemeId): FieldSpec = when (theme) {
    ThemeId.LIGHT -> FieldSpec(
        poolA = Color(0xFF1C1B1F).copy(alpha = 0.055f),
        poolB = Color(0xFF1C1B1F).copy(alpha = 0.035f),
        vignette = Color(0xFF1C1B1F).copy(alpha = 0.10f),
    )
    ThemeId.DARK -> FieldSpec(
        poolA = Color.White.copy(alpha = 0.045f),
        poolB = Color.White.copy(alpha = 0.028f),
        vignette = Color.Black.copy(alpha = 0.35f),
    )
    ThemeId.OLED -> FieldSpec(
        poolA = Color.White.copy(alpha = 0.030f),
        poolB = Color.White.copy(alpha = 0.018f),
        vignette = Color.Black.copy(alpha = 0.50f),
    )
}

private fun glassSpec(theme: ThemeId): GlassSpec = when (theme) {
    ThemeId.LIGHT -> GlassSpec(
        panel = Color.White.copy(alpha = 0.60f),
        sheen = Color.White.copy(alpha = 0.30f),
        edge = Color.White.copy(alpha = 0.60f),
        liftAlpha = 0.07f,
    )
    ThemeId.DARK -> GlassSpec(
        panel = Color(0xFF17161B).copy(alpha = 0.14f),
        sheen = Color.White.copy(alpha = 0.03f),
        edge = Color.White.copy(alpha = 0.07f),
        liftAlpha = 0.22f,
    )
    ThemeId.OLED -> GlassSpec(
        panel = Color(0xFF060608).copy(alpha = 0.14f),
        sheen = Color.White.copy(alpha = 0.03f),
        edge = Color.White.copy(alpha = 0.07f),
        liftAlpha = 0.22f,
    )
}

/**
 * The quiet field: the page colour, one soft grey pool top-left, a second
 * softer pool bottom-right and a vignette. Static and grayscale, so the glass
 * panels always have something quiet to sample.
 */
@Composable
internal fun QuietField(
    colors: KumihoColors,
    modifier: Modifier = Modifier,
) {
    val spec = remember(colors.theme) { fieldSpec(colors.theme) }
    Canvas(modifier = modifier) {
        drawRect(colors.background)
        drawSoftPool(
            color = spec.poolA,
            center = Offset(size.width * 0.12f, size.height * 0.04f),
            rx = size.width * 0.90f,
            ry = size.height * 0.55f,
        )
        drawSoftPool(
            color = spec.poolB,
            center = Offset(size.width * 0.96f, size.height * 0.86f),
            rx = size.width * 0.70f,
            ry = size.height * 0.45f,
        )
        drawVignette(
            color = spec.vignette,
            center = Offset(size.width * 0.55f, 0f),
            rx = size.width * 1.25f,
            ry = size.height * 0.90f,
        )
    }
}

/** A radial pool that fades to transparent at the ellipse edge. */
private fun DrawScope.drawSoftPool(color: Color, center: Offset, rx: Float, ry: Float) {
    if (rx <= 0f || ry <= 0f) return
    val brush = Brush.radialGradient(
        colorStops = arrayOf(
            0f to color,
            1f to color.copy(alpha = 0f),
        ),
        center = center,
        radius = rx,
    )
    withTransform({ scale(1f, ry / rx, pivot = center) }) {
        drawCircle(brush = brush, radius = rx, center = center)
    }
}

/** The approved vignette: transparent through 46%, then the edge tint. */
private fun DrawScope.drawVignette(color: Color, center: Offset, rx: Float, ry: Float) {
    if (rx <= 0f || ry <= 0f) return
    val clear = color.copy(alpha = 0f)
    val brush = Brush.radialGradient(
        colorStops = arrayOf(
            0f to clear,
            0.46f to clear,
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
 * One glass summary panel: a 9dp blur tinted with the approved panel colour, a
 * faint diagonal sheen and a hairline. When blur is unavailable the panel falls
 * back to the solid rung-2 card, with no lift and no sheen, as approved.
 */
@Composable
internal fun GlassPanel(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val house = LocalKumihoColors.current
    val scheme = MaterialTheme.colorScheme
    val spec = remember(house.theme) { glassSpec(house.theme) }
    val blurAvailable = remember { HazeBlurDefaults.isBlurEnabledByDefault() }
    val shape = MaterialTheme.shapes.medium
    val sheen = remember(spec) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0f to spec.sheen,
                0.46f to Color.Transparent,
            ),
            start = Offset.Zero,
            end = Offset.Infinite,
        )
    }
    val edge = remember(spec, scheme.outlineVariant) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to spec.edge,
                0.08f to scheme.outlineVariant,
                1f to scheme.outlineVariant,
            ),
        )
    }
    val style = remember(spec) {
        HazeBlurStyle {
            blurRadius(GlassBlurRadius)
            backgroundColor(Color.Transparent)
            colorEffects(listOf(HazeColorEffect.tint(spec.panel)))
        }
    }
    val panel = if (blurAvailable) {
        Modifier
            .shadow(
                elevation = GlassLift,
                shape = shape,
                clip = false,
                ambientColor = Color.Transparent,
                spotColor = Color.Black.copy(alpha = spec.liftAlpha),
            )
            .hazeBlur(HazeInput.Sources(hazeState), style)
            .background(sheen, shape)
            .border(1.dp, edge, shape)
    } else {
        Modifier
            .background(scheme.surfaceContainerLow, shape)
            .border(1.dp, scheme.outlineVariant, shape)
    }
    Column(modifier = modifier.then(panel)) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}
