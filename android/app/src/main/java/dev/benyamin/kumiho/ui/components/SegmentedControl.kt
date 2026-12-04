package dev.benyamin.kumiho.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors

/**
 * The house selected state for a segmented choice: rung 2 with the
 * `primary-line` outline and primary text, never a filled primary pill. The
 * check mark Material adds carries the state without colour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun kumihoSegmentColors(): SegmentedButtonColors {
    val colors = MaterialTheme.colorScheme
    val house = LocalKumihoColors.current
    return SegmentedButtonDefaults.colors(
        activeContainerColor = colors.surfaceContainerLow,
        activeContentColor = colors.primary,
        activeBorderColor = house.primaryLine,
        inactiveContainerColor = colors.surface,
        inactiveContentColor = colors.onSurface,
        inactiveBorderColor = colors.outlineVariant,
    )
}

/**
 * A single-choice segmented control, used for small option sets such as the
 * three themes or the split-tunnel modes. Selection is adequately marked by
 * Material, not by colour alone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> KumihoSegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: (T) -> String = { it.toString() },
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                colors = kumihoSegmentColors(),
                label = { Text(label(option)) },
            )
        }
    }
}
