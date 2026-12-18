package dev.benyamin.kumiho.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors

/**
 * A selectable chip, for filters and multi-choice rows. Unselected chips use
 * the control tint (glass-tint); selected chips keep the solid primary fill,
 * on-primary content and a check mark so the state is never colour-only. The
 * idle border is the control-outline role so glass-off keeps a 3:1 hairline.
 */
@Composable
fun KumihoChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.extraSmall
    val controlBorder = controlOutlineColor()
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label) },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
        // Selected chips are solid primary, never a glass tint; unselected
        // chips carry the control tint. The idle hairline is the control
        // outline role (outline-variant glass-on, theme outline glass-off).
        modifier = if (selected) modifier else modifier.glassTint(shape),
        shape = shape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = scheme.onSurface,
            iconColor = scheme.onSurface,
            selectedContainerColor = scheme.primary,
            selectedLabelColor = scheme.onPrimary,
            selectedLeadingIconColor = scheme.onPrimary,
            selectedTrailingIconColor = scheme.onPrimary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = controlBorder,
            selectedBorderColor = scheme.primary,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp,
        ),
    )
}

/** A status meaning that must never be carried by colour alone. */
enum class StatusTone { Profit, Loss, Warning, Neutral }

/**
 * A status chip: a 6dp control-tint chip with an icon and text, so meaning
 * survives without colour. Used for connectivity and diagnostics results.
 */
@Composable
fun KumihoStatusChip(
    tone: StatusTone,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKumihoColors.current
    val accent: Color = when (tone) {
        StatusTone.Profit -> colors.profit
        StatusTone.Loss -> colors.loss
        StatusTone.Warning -> colors.warning
        StatusTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val glyph: ImageVector = when (tone) {
        StatusTone.Profit -> Icons.Filled.CheckCircle
        StatusTone.Loss -> Icons.Filled.Clear
        StatusTone.Warning -> Icons.Filled.Warning
        StatusTone.Neutral -> Icons.Filled.Info
    }
    val shape = MaterialTheme.shapes.extraSmall
    Surface(
        modifier = modifier.glassTint(shape),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = Dimens.Space3, vertical = Dimens.Space1)
                .defaultMinSize(minHeight = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space1),
        ) {
            Icon(
                imageVector = glyph,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = accent)
        }
    }
}
