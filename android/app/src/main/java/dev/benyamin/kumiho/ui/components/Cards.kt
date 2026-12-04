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
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors

/** The house card levels: an ordinary rung-2 card or the one accent panel. */
enum class CardLevel { Base, Low, Accent }

/**
 * A house card: surface-container-low (rung 2), 12dp radius, separated by an
 * outline-variant hairline instead of a shadow. [CardLevel.Accent] is the one
 * accent feature panel per screen, for the primary object or action.
 */
@Composable
fun KumihoCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(Dimens.Space4),
    level: CardLevel = CardLevel.Base,
    content: @Composable ColumnScope.() -> Unit,
) {
    val house = LocalKumihoColors.current
    val color = when (level) {
        CardLevel.Base, CardLevel.Low -> MaterialTheme.colorScheme.surfaceContainerLow
        CardLevel.Accent -> house.primarySurface
    }
    val border = when (level) {
        CardLevel.Accent -> house.primaryLine
        CardLevel.Base, CardLevel.Low -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = color,
        border = BorderStroke(1.dp, border),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/** A quiet panel or sheet title above a group of rows. */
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
