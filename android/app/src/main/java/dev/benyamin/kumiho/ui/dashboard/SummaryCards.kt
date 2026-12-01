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
 * The live dashboard tiles: Download, Upload, Session, Exit IP, DNS and IPv6.
 * A tile appears only when its phase can fill it; a missing sub-value uses the
 * em dash, never a fake zero. Values never split mid-number, so the phone grid
 * is two equal columns and a wider screen fits four. The phone deck can own the
 * two traffic tiles; the Session, Exit IP, DNS and IPv6 tiles then stay below
 * it.
 */
@Composable
fun SummaryCards(
    state: DashboardState,
    modifier: Modifier = Modifier,
    includeTrafficCards: Boolean = true,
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
    if (includeTrafficCards && showTraffic) {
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
    if (state.phase.active) {
        tiles += Tile(
            title = stringResource(R.string.dashboard_dns_title),
            value = status?.dns?.takeIf { it.isNotBlank() } ?: DashboardFormat.DASH,
            note = null,
            tag = DashboardTags.CARD_DNS,
        )
        val ipv6 = when (val display = ipv6Display(status?.ipv6)) {
            Ipv6Display.Blackholed -> stringResource(R.string.dashboard_ipv6_blackholed)
            is Ipv6Display.Value -> display.text
            Ipv6Display.Missing -> DashboardFormat.DASH
        }
        tiles += Tile(
            title = stringResource(R.string.dashboard_ipv6_title),
            value = ipv6,
            note = null,
            tag = DashboardTags.CARD_IPV6,
        )
    }
    if (tiles.isEmpty()) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= WIDE_BREAKPOINT) minOf(4, tiles.size) else minOf(2, tiles.size)
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space4)) {
            tiles.chunked(columns).forEach { rowTiles ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space4),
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

/** The shell's rail breakpoint; below it the tiles stay two per row. */
private val WIDE_BREAKPOINT = 600.dp
