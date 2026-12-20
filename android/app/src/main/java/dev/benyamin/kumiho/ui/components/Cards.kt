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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.ui.theme.kumihoSectionLabelStyle

/** The house card levels: an ordinary rung-2 card or the one accent panel. */
enum class CardLevel { Base, Low, Accent }

/**
 * A house card: a glass panel (top-level card) or sub panel (a grouped card
 * inside a page) when glass is on, and the pre-glass rung-2 card with its
 * outline-variant hairline when off. [CardLevel.Accent] is the one accent
 * feature panel per screen, for the primary object or action; it stays solid
 * in every mode.
 */
@Composable
fun KumihoCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(Dimens.Space4),
    level: CardLevel = CardLevel.Base,
    tier: GlassTier = GlassTier.Panel,
    content: @Composable ColumnScope.() -> Unit,
) {
    val house = LocalKumihoColors.current
    val shape = MaterialTheme.shapes.medium
    if (level == CardLevel.Accent) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = house.primarySurface,
            border = BorderStroke(1.dp, house.primaryLine),
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
        return
    }
    Column(
        modifier = modifier
            .glassTier(tier = tier, shape = shape)
            .padding(contentPadding),
        content = content,
    )
}

/** A quiet uppercase Latin eyebrow (plain label in Persian, never tracked). */
@Composable
fun KumihoEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val persian = LocalAppLanguage.current == AppLanguage.PERSIAN
    Text(
        text = if (persian) text else text.uppercase(),
        style = if (persian) {
            MaterialTheme.typography.labelMedium
        } else {
            kumihoSectionLabelStyle()
        },
        color = color,
        modifier = modifier,
    )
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
