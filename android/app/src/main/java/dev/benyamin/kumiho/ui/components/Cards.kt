package dev.benyamin.kumiho.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.ui.theme.Dimens

/** The house card levels: one surface step up or down from the page card. */
enum class CardLevel { Base, Raised, Low }

/**
 * A house card: a surface-container step, 12dp radius, separated by a hairline
 * outline instead of a shadow.
 */
@Composable
fun KumihoCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(Dimens.Space4),
    level: CardLevel = CardLevel.Base,
    content: @Composable ColumnScope.() -> Unit,
) {
    val color = when (level) {
        CardLevel.Base -> MaterialTheme.colorScheme.surfaceContainer
        CardLevel.Raised -> MaterialTheme.colorScheme.surfaceContainerHigh
        CardLevel.Low -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = color,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/** A small all-caps-style section label above a group of rows. */
@Composable
fun KumihoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.Space4, vertical = Dimens.Space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}
