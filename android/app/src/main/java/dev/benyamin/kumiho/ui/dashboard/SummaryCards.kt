package dev.benyamin.kumiho.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.CardLevel
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage

/**
 * The four live dashboard tiles: Download, Upload, Session and Exit IP. A
 * tile exists only when the engine reports its data; there is never a fake
 * zero. Values never split mid-number, so the phone grid is two equal columns
 * and a wider screen fits four.
 */
@Composable
fun SummaryCards(
    state: DashboardState,
    modifier: Modifier = Modifier,
) {
    val status = state.status
    val language = LocalAppLanguage.current
    val rates = status?.rates
    val totals = status?.totals
    val showTraffic = state.showTrafficCards
    val uptime = if (state.phase.active) {
        DashboardFormat.uptimeLabel(
            since = status?.since ?: 0L,
            nowSeconds = System.currentTimeMillis() / 1000,
            language = language,
        )
    } else {
        null
    }
    val totalsLabel = DashboardFormat.totalsLabel(totals, language)
    val tiles = mutableListOf<Tile>()
    if (showTraffic) {
        tiles += Tile(
            title = stringResource(R.string.dashboard_download_title),
            value = rateValue(rates?.down ?: 0.0),
            note = totals?.let {
                stringResource(
                    R.string.dashboard_tile_total,
                    DashboardFormat.humanBytes(it.down, language),
                )
            },
            tag = DashboardTags.CARD_DOWNLOAD,
        )
        tiles += Tile(
            title = stringResource(R.string.dashboard_upload_title),
            value = rateValue(rates?.up ?: 0.0),
            note = totals?.let {
                stringResource(
                    R.string.dashboard_tile_total,
                    DashboardFormat.humanBytes(it.up, language),
                )
            },
            tag = DashboardTags.CARD_UPLOAD,
        )
    }
    if (uptime != null || totalsLabel != null) {
        tiles += Tile(
            title = stringResource(R.string.dashboard_session_title),
            value = uptime ?: totalsLabel.orEmpty(),
            note = if (uptime != null) totalsLabel else null,
            tag = DashboardTags.CARD_SESSION,
        )
    }
    if (state.showExitCard) {
        tiles += Tile(
            title = stringResource(R.string.dashboard_exit_title),
            value = status?.exitIp.orEmpty(),
            note = status?.exitCountry?.takeIf { it.isNotBlank() },
            tag = DashboardTags.CARD_EXIT,
        )
    }
    if (tiles.isEmpty()) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= WIDE_BREAKPOINT) minOf(4, tiles.size) else minOf(2, tiles.size)
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space3)) {
            tiles.chunked(columns).forEach { rowTiles ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
                ) {
                    rowTiles.forEach { tile ->
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            TileCard(tile, Modifier.fillMaxWidth().fillMaxHeight())
                        }
                    }
                    repeat(columns - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private data class Tile(
    val title: String,
    val value: String,
    val note: String?,
    val tag: String,
)

@Composable
private fun TileCard(tile: Tile, modifier: Modifier = Modifier) {
    KumihoCard(
        modifier = modifier.testTag(tile.tag),
        level = CardLevel.Low,
    ) {
        Text(
            text = tile.title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = tile.value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Dimens.Space1),
        )
        if (tile.note != null) {
            Text(
                text = tile.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun rateValue(bytesPerSecond: Double): String = stringResource(
    R.string.dashboard_rate_value,
    DashboardFormat.humanBytes(
        bytesPerSecond.toLong(),
        LocalAppLanguage.current,
    ),
)

/** The shell's rail breakpoint; below it the tiles stay two per row. */
private val WIDE_BREAKPOINT = 600.dp
