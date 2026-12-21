package dev.benyamin.kumiho.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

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
 * The frosted tonal button: the glass-tint fill and sheen with on-surface
 * text and no outline.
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
        content = content,
    )
}

/**
 * The quiet action: on-surface text with no fill or outline, never the old
 * primary-blue text-link treatment.
 */
@Composable
fun KumihoQuietButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.textButtonColors(
            contentColor = scheme.onSurface,
            disabledContentColor = scheme.onSurface.copy(alpha = 0.38f),
        ),
        content = content,
    )
}

/**
 * The frosted danger button: a soft loss wash with loss text and no outline,
 * for destructive actions. It stays visible in glass mode and lists.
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
    val fill = loss.copy(alpha = 0.14f)
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = fill,
            contentColor = loss,
            disabledContainerColor = fill.copy(alpha = 0.14f * 0.38f),
            disabledContentColor = loss.copy(alpha = 0.38f),
        ),
        elevation = null,
        content = content,
    )
}
