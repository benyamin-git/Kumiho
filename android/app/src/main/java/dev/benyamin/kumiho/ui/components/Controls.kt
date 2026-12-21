package dev.benyamin.kumiho.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Switches stay solid in glass mode: primary when checked, the opaque highest
 * rung when unchecked, with the control-outline track border (outline-variant
 * on glass, theme outline off).
 */
@Composable
fun kumihoSwitchColors(): SwitchColors {
    val scheme = MaterialTheme.colorScheme
    val control = controlOutlineColor()
    return SwitchDefaults.colors(
        checkedThumbColor = scheme.onPrimary,
        checkedTrackColor = scheme.primary,
        checkedBorderColor = scheme.primary,
        uncheckedThumbColor = scheme.onSurface,
        uncheckedTrackColor = scheme.surfaceContainerHighest,
        uncheckedBorderColor = control,
    )
}

@Composable
fun KumihoSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = kumihoSwitchColors(),
    )
}

/**
 * The tonal alternative: a glass-tint control with the outline-variant
 * hairline and on-surface text, quiet against an accent feature panel.
 */
@Composable
fun KumihoTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.glassTint(shape),
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = Color.Transparent,
            contentColor = scheme.onSurface,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = scheme.onSurface.copy(alpha = 0.38f),
        ),
        elevation = null,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        content = content,
    )
}

/**
 * ClyTrade's danger button: the solid loss fill with on-error content, for
 * destructive actions only. Stays opaque in glass mode and lists.
 */
@Composable
fun KumihoDangerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val loss = scheme.error
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = loss,
            contentColor = scheme.onError,
            disabledContainerColor = loss.copy(alpha = 0.38f),
            disabledContentColor = scheme.onError.copy(alpha = 0.38f),
        ),
        elevation = null,
        content = content,
    )
}
