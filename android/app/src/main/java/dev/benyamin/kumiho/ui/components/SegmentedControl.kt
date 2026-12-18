package dev.benyamin.kumiho.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * The house segmented choice: a glass-track pill with the control-outline
 * hairline, transparent inactive options and a solid primary active option
 * with on-primary text and Material's check mark. In glass-off the track maps
 * to the opaque rung and the border to the theme outline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun kumihoSegmentColors(): SegmentedButtonColors {
    val scheme = MaterialTheme.colorScheme
    return SegmentedButtonDefaults.colors(
        activeContainerColor = scheme.primary,
        activeContentColor = scheme.onPrimary,
        activeBorderColor = scheme.primary,
        inactiveContainerColor = Color.Transparent,
        inactiveContentColor = scheme.onSurfaceVariant,
        inactiveBorderColor = Color.Transparent,
        disabledActiveContainerColor = scheme.primary.copy(alpha = 0.38f),
        disabledActiveContentColor = scheme.onPrimary.copy(alpha = 0.38f),
        disabledActiveBorderColor = scheme.primary.copy(alpha = 0.38f),
        disabledInactiveContainerColor = Color.Transparent,
        disabledInactiveContentColor = scheme.onSurfaceVariant.copy(alpha = 0.38f),
        disabledInactiveBorderColor = Color.Transparent,
    )
}

@Composable
private fun segmentShape(index: Int, count: Int): Shape =
    if (count <= 1 || index == 0 || index == count - 1) {
        MaterialTheme.shapes.small
    } else {
        MaterialTheme.shapes.extraSmall
    }

/** A single-choice segmented control, used for small option sets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> KumihoSegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable (T) -> String = { it.toString() },
    optionModifier: (T) -> Modifier = { Modifier },
) {
    val trackShape = MaterialTheme.shapes.small
    Box(modifier = modifier.glassTrack(trackShape)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == selected,
                    enabled = enabled,
                    onClick = { onSelect(option) },
                    shape = segmentShape(index, options.size),
                    colors = kumihoSegmentColors(),
                    label = { Text(label(option)) },
                    modifier = optionModifier(option),
                )
            }
        }
    }
}
