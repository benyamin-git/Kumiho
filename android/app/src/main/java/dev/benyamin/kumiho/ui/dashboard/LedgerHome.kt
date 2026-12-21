package dev.benyamin.kumiho.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.CardLevel
import dev.benyamin.kumiho.ui.components.GlassPanel
import dev.benyamin.kumiho.ui.components.GlassTier
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.components.KumihoEyebrow
import dev.benyamin.kumiho.ui.components.KumihoStatusChip
import dev.benyamin.kumiho.ui.components.StatusTone
import dev.benyamin.kumiho.ui.components.controlOutlineColor
import dev.benyamin.kumiho.ui.components.glassTier
import dev.benyamin.kumiho.ui.i18n.BidiText
import dev.benyamin.kumiho.ui.locations.CountryFlags
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors

/**
 * The Home screen's primary object: the one accent status panel. It carries
 * the phase word, the live uptime, the selected server's flag and place, and
 * never a second power control (the single primary action is pinned above the
 * bottom navigation bar).
 */
@Composable
internal fun LedgerHeader(
    state: DashboardState,
    modifier: Modifier = Modifier,
) {
    val status = state.status
    val phase = state.phase
    val activeish = phase.active ||
        phase == DashboardPhase.CONNECTING ||
        phase == DashboardPhase.RECONNECTING ||
        phase == DashboardPhase.WAITING
    val uptime = if (phase.active && (status?.since ?: 0L) > 0L) {
        DashboardFormat.uptimeClock(
            since = status?.since ?: 0L,
            nowSeconds = System.currentTimeMillis() / 1000,
            language = LocalAppLanguage.current,
        )
    } else {
        null
    }

    KumihoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(DashboardTags.CARD_LOCATION),
        contentPadding = PaddingValues(
            horizontal = Dimens.Space4,
            vertical = Dimens.Space3,
        ),
        level = CardLevel.Accent,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space3)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                ) {
                    PhaseDot(phase)
                    Text(
                        text = phaseLabel(phase),
                        style = MaterialTheme.typography.headlineLarge,
                        color = if (activeish) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.testTag(DashboardTags.STATE_WORD),
                    )
                }
                if (uptime != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        KumihoEyebrow(stringResource(R.string.dashboard_uptime_label))
                        Text(
                            text = uptime,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (status != null) {
                HeroLocation(state)
            }
            if (phase == DashboardPhase.PROXY_ONLY) {
                KumihoStatusChip(
                    tone = StatusTone.Neutral,
                    label = stringResource(R.string.dashboard_proxy_only_chip),
                )
            }
        }
    }
}

@Composable
private fun PhaseDot(phase: DashboardPhase) {
    val color = statusDotColor(phase)
    val outline = phase == DashboardPhase.OFF || phase == DashboardPhase.LOADING
    Box(
        modifier = Modifier
            .size(if (outline) 10.dp else 8.dp)
            .then(
                if (outline) {
                    Modifier.border(2.dp, color, CircleShape)
                } else {
                    Modifier.background(color, CircleShape)
                },
            ),
    )
}

/**
 * The selected server's place: flag, city, and country. When the engine has
 * no named tree entry, the existing Recommended fallback is shown honestly.
 */
@Composable
private fun HeroLocation(state: DashboardState) {
    val status = state.status
    val recommended = state.locationIsRecommended
    val code = status?.location?.trim()?.takeIf { it.isNotEmpty() }
    val recommendedLabel = stringResource(R.string.dashboard_location_recommended)
    val country = when {
        recommended -> recommendedLabel
        else -> state.countryName(code) ?: code?.uppercase() ?: recommendedLabel
    }
    val city = if (!recommended) {
        state.cityNameForServer(status?.server)
            ?.takeUnless { it.equals(country, ignoreCase = true) }
    } else {
        null
    }
    val saved = !state.phase.active &&
        state.phase != DashboardPhase.LOADING &&
        state.phase != DashboardPhase.CONNECTING &&
        !recommended &&
        (code != null || status?.server != null)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
    ) {
        CountryFlags.Flag(
            code = code,
            recommended = recommended,
            width = 32.dp,
            height = 24.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = city ?: country,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (city != null) {
                Text(
                    text = country,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (saved) {
                Text(
                    text = stringResource(R.string.dashboard_saved_location),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Live traffic: one panel-tier glass surface with the two current rates, the
 * session total, and honest em-dash placeholders while disconnected.
 */
@Composable
internal fun LedgerRates(
    state: DashboardState,
    modifier: Modifier = Modifier,
) {
    val status = state.status
    val active = state.phase.active
    val rates = status?.rates?.takeIf { state.showTrafficCards }
    val live = active && rates != null
    val totals = status?.totals?.takeIf { active }

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag(DashboardTags.GLASS_RATES),
        contentPadding = PaddingValues(
            horizontal = Dimens.Space4,
            vertical = Dimens.Space3,
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space3)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                KumihoEyebrow(
                    text = stringResource(R.string.dashboard_traffic_title),
                    modifier = Modifier.weight(1f),
                )
                if (!active || live) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val liveColor = if (live) {
                            LocalKumihoColors.current.profit
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                        Box(
                            modifier = if (live) {
                                Modifier
                                    .size(6.dp)
                                    .background(liveColor, CircleShape)
                            } else {
                                Modifier
                                    .size(7.dp)
                                    .border(1.5.dp, liveColor, CircleShape)
                            },
                        )
                        Text(
                            text = stringResource(
                                if (live) {
                                    R.string.dashboard_traffic_live
                                } else {
                                    R.string.dashboard_traffic_offline
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space4),
            ) {
                LedgerRate(
                    label = stringResource(R.string.dashboard_down),
                    value = if (rates != null) rateValue(rates.down) else null,
                    icon = R.drawable.ic_arrow_down,
                    tag = DashboardTags.CARD_DOWNLOAD,
                    modifier = Modifier.weight(1f),
                )
                LedgerRate(
                    label = stringResource(R.string.dashboard_up),
                    value = if (rates != null) rateValue(rates.up) else null,
                    icon = R.drawable.ic_arrow_up,
                    tag = DashboardTags.CARD_UPLOAD,
                    modifier = Modifier.weight(1f),
                )
            }
            if (!active) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.dashboard_traffic_waiting),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(DashboardTags.CARD_SESSION),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                Text(
                    text = stringResource(R.string.dashboard_session_total),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (totals != null) {
                    SessionTotal(totals)
                } else {
                    Text(
                        text = DashboardFormat.DASH,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** One rate column: arrow + label, then the 32sp number with its unit. */
@Composable
private fun LedgerRate(
    label: String,
    value: String?,
    icon: Int,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.testTag(tag)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (value == null) {
            Text(
                text = DashboardFormat.DASH,
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        } else {
            val split = value.lastIndexOf(' ')
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (split > 0) {
                    Text(
                        text = value.substring(0, split),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = value.substring(split + 1),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                    )
                } else {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionTotal(totals: dev.benyamin.kumiho.engine.ByteCounters) {
    val language = LocalAppLanguage.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_up),
                contentDescription = stringResource(R.string.dashboard_up),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = DashboardFormat.humanBytes(totals.up, language),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = "·",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_down),
                contentDescription = stringResource(R.string.dashboard_down),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = DashboardFormat.humanBytes(totals.down, language),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Connection details: the server row and three glass-tile facts (Exit IP,
 * DNS, IPv6). Each value comes from the live status, or the em dash before
 * there is one; the panel keeps its shape while disconnected instead of
 * leaving a dead gap.
 */
@Composable
internal fun LedgerFacts(
    state: DashboardState,
    modifier: Modifier = Modifier,
) {
    val status = state.status
    val active = state.phase.active
    val server = status?.server?.trim()?.takeIf { active && it.isNotEmpty() }
    val exitIp = status?.exitIp?.trim()?.takeIf { active && it.isNotEmpty() }
    val dns = status?.dns?.trim()?.takeIf { active && it.isNotEmpty() }
    val ipv6 = when (val display = ipv6Display(if (active) status?.ipv6 else null)) {
        Ipv6Display.Blackholed -> stringResource(R.string.dashboard_ipv6_blackholed)
        is Ipv6Display.Value -> display.text
        Ipv6Display.Missing -> null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(DashboardTags.LEDGER)
            .glassTier(GlassTier.Sub, MaterialTheme.shapes.medium)
            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        KumihoEyebrow(stringResource(R.string.dashboard_connection_title))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(DashboardTags.CARD_SERVER),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            Text(
                text = stringResource(R.string.dashboard_server_title),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = server?.let { BidiText.isolateLtr(it) } ?: DashboardFormat.DASH,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (server != null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
        HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
            FactTile(
                label = stringResource(R.string.dashboard_exit_title),
                value = exitIp,
                isolate = true,
                tag = DashboardTags.CARD_EXIT,
                modifier = Modifier.fillMaxWidth(),
            )
            FactTile(
                label = stringResource(R.string.dashboard_dns_title),
                value = dns,
                isolate = true,
                tag = DashboardTags.CARD_DNS,
                modifier = Modifier.fillMaxWidth(),
            )
            FactTile(
                label = stringResource(R.string.dashboard_ipv6_title),
                value = ipv6,
                isolate = false,
                tag = DashboardTags.CARD_IPV6,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FactTile(
    label: String,
    value: String?,
    isolate: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.small
    Column(
        modifier = modifier
            .testTag(tag)
            .glassTier(GlassTier.Tile, shape)
            .border(1.dp, controlOutlineColor(), shape)
            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space1),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value?.let { if (isolate) BidiText.isolateLtr(it) else it }
                ?: DashboardFormat.DASH,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (value != null) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun statusDotColor(phase: DashboardPhase) = when (phase) {
    DashboardPhase.CONNECTED -> LocalKumihoColors.current.profit
    DashboardPhase.PROXY_ONLY,
    DashboardPhase.CONNECTING,
    DashboardPhase.RECONNECTING,
    DashboardPhase.WAITING,
    -> LocalKumihoColors.current.warning
    DashboardPhase.ERROR,
    DashboardPhase.NOT_SIGNED_IN,
    DashboardPhase.SERVICE_UNAVAILABLE,
    DashboardPhase.PERMISSION_NEEDED,
    -> LocalKumihoColors.current.loss
    DashboardPhase.LOADING,
    DashboardPhase.OFF,
    -> MaterialTheme.colorScheme.outline
}
