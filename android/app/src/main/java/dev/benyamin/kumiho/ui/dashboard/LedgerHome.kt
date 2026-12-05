package dev.benyamin.kumiho.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.CardLevel
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.components.KumihoPowerButton
import dev.benyamin.kumiho.ui.components.KumihoStatusChip
import dev.benyamin.kumiho.ui.components.StatusTone
import dev.benyamin.kumiho.ui.i18n.BidiText
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors

/**
 * The Ledger home: a status header with the compact power control, the live
 * rates, one panel of connection facts, and the two bottom actions. The screen
 * only composes values the engine actually reported; missing sub-values use the
 * em dash rather than a fake zero.
 */
@Composable
internal fun LedgerHeader(
    state: DashboardState,
    onPower: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = state.status
    val country = when {
        state.locationIsRecommended -> stringResource(R.string.dashboard_location_recommended)
        else -> status?.location?.let { state.countryName(it) ?: it }
    }
    val city = if (!state.locationIsRecommended && country != null) {
        state.cityNameForServer(status?.server)
            ?.takeUnless { it.equals(country, ignoreCase = true) }
    } else {
        null
    }
    val uptime = if (state.phase.active) {
        DashboardFormat.uptimeLabel(
            since = status?.since ?: 0L,
            nowSeconds = System.currentTimeMillis() / 1000,
            language = LocalAppLanguage.current,
        )
    } else {
        null
    }
    val uptimeText = uptime?.let { stringResource(R.string.dashboard_uptime, it) }
    val tagSessionOnMeta = state.showSessionCard && status?.totals == null

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KumihoCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(Dimens.Space4),
            level = CardLevel.Accent,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(StatusDotSize)
                        .background(statusDotColor(state.phase), CircleShape),
                )
                Text(
                    text = phaseLabel(state.phase),
                    style = MaterialTheme.typography.headlineLarge,
                    color = LocalKumihoColors.current.primary,
                    modifier = Modifier.testTag(DashboardTags.STATE_WORD),
                )
            }
            if (uptimeText != null || country != null) {
                Column(
                    modifier = Modifier
                        .padding(top = Dimens.Space1)
                        .then(
                            if (tagSessionOnMeta) {
                                Modifier.testTag(DashboardTags.CARD_SESSION)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (uptimeText != null) {
                        Text(
                            text = uptimeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (country != null) {
                        Text(
                            text = country,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    if (city != null) {
                        Text(
                            text = city,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (state.phase == DashboardPhase.PROXY_ONLY) {
                Spacer(modifier = Modifier.height(Dimens.Space2))
                KumihoStatusChip(
                    tone = StatusTone.Neutral,
                    label = stringResource(R.string.dashboard_proxy_only_chip),
                )
            }
        }
        KumihoPowerButton(
            stateLabel = phaseLabel(state.phase),
            connected = state.powerConnected,
            onToggle = onPower,
            busy = state.powerBusy,
            enabled = state.powerEnabled,
            size = LedgerPowerSize,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.testTag(DashboardTags.POWER),
        )
    }
}

/** The live rates and the session total, framed by hairlines instead of a card. */
@Composable
internal fun LedgerRates(
    state: DashboardState,
    modifier: Modifier = Modifier,
) {
    val status = state.status
    val rates = status?.rates
    val totalsLabel = DashboardFormat.totalsLabel(status?.totals, LocalAppLanguage.current)

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier.padding(vertical = Dimens.Space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            if (state.showTrafficCards && rates != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space5),
                ) {
                    LedgerRate(
                        label = stringResource(R.string.dashboard_down),
                        value = rateValue(rates.down),
                        tag = DashboardTags.CARD_DOWNLOAD,
                        modifier = Modifier.weight(1f),
                    )
                    LedgerRate(
                        label = stringResource(R.string.dashboard_up),
                        value = rateValue(rates.up),
                        tag = DashboardTags.CARD_UPLOAD,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (totalsLabel != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(DashboardTags.CARD_SESSION),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_session_total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = totalsLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** One rate column; the tag is on the column so a copy change cannot break it. */
@Composable
private fun LedgerRate(
    label: String,
    value: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.testTag(tag)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.padding(top = Dimens.Space1),
            verticalAlignment = Alignment.Bottom,
        ) {
            val split = value.lastIndexOf(' ')
            if (split > 0) {
                Text(
                    text = value.substring(0, split),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = " " + value.substring(split + 1),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            } else {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** The dense fact panel: only rows the reported status can support. */
@Composable
internal fun LedgerFacts(
    state: DashboardState,
    modifier: Modifier = Modifier,
) {
    val status = state.status ?: return
    val location = ledgerLocation(state) ?: DashboardFormat.DASH
    val locationTitle = stringResource(R.string.dashboard_location_title)
    val serverTitle = stringResource(R.string.dashboard_server_title)
    val exitTitle = stringResource(R.string.dashboard_exit_title)
    val dnsTitle = stringResource(R.string.dashboard_dns_title)
    val ipv6Title = stringResource(R.string.dashboard_ipv6_title)
    val dnsValue = status.dns?.trim()?.takeIf { it.isNotEmpty() } ?: DashboardFormat.DASH
    val ipv6 = when (val display = ipv6Display(status.ipv6)) {
        Ipv6Display.Blackholed -> LedgerValue(
            text = stringResource(R.string.dashboard_ipv6_blackholed),
            ltr = false,
        )
        is Ipv6Display.Value -> LedgerValue(text = display.text, ltr = true)
        Ipv6Display.Missing -> LedgerValue(text = DashboardFormat.DASH, ltr = false)
    }
    val facts = buildList {
        add(LedgerFact(locationTitle, location, DashboardTags.CARD_LOCATION))
        if (state.phase.active) {
            status.server?.trim()?.takeIf { it.isNotEmpty() }?.let { server ->
                add(
                    LedgerFact(
                        label = serverTitle,
                        value = server,
                        tag = DashboardTags.CARD_SERVER,
                        valueIsLtr = true,
                    ),
                )
            }
            if (state.showExitCard) {
                status.exitIp?.trim()?.takeIf { it.isNotEmpty() }?.let { exitIp ->
                    add(
                        LedgerFact(
                            label = exitTitle,
                            value = exitIp,
                            tag = DashboardTags.CARD_EXIT,
                            note = status.exitCountry?.trim()?.takeIf { it.isNotEmpty() },
                            valueIsLtr = true,
                        ),
                    )
                }
            }
            add(
                LedgerFact(
                    label = dnsTitle,
                    value = dnsValue,
                    tag = DashboardTags.CARD_DNS,
                    valueIsLtr = dnsValue != DashboardFormat.DASH,
                ),
            )
            add(
                LedgerFact(
                    label = ipv6Title,
                    value = ipv6.text,
                    tag = DashboardTags.CARD_IPV6,
                    valueIsLtr = ipv6.ltr,
                ),
            )
        }
    }

    KumihoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(DashboardTags.LEDGER),
        contentPadding = PaddingValues(0.dp),
        level = CardLevel.Low,
    ) {
        facts.forEachIndexed { index, fact ->
            if (index > 0) {
                HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
            }
            LedgerRow(fact)
        }
    }
}

@Composable
private fun LedgerRow(fact: LedgerFact) {
    val stacked = LocalDensity.current.fontScale >= STACKED_SCALE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.TouchTarget)
            .padding(horizontal = Dimens.Space4, vertical = Dimens.Space3)
            .testTag(fact.tag),
        horizontalArrangement = if (stacked) Arrangement.Start else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (stacked) {
            Column(modifier = Modifier.weight(1f)) {
                FactLabel(fact)
                FactValue(fact, Alignment.Start, Modifier.fillMaxWidth())
            }
        } else {
            Text(
                text = fact.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = Dimens.Space4),
            )
            FactValue(fact, Alignment.End, Modifier.weight(1f))
        }
    }
}

@Composable
private fun FactLabel(fact: LedgerFact) {
    Text(
        text = fact.label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun FactValue(
    fact: LedgerFact,
    alignment: Alignment.Horizontal,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
    ) {
        Text(
            text = if (fact.valueIsLtr) BidiText.isolateLtr(fact.value) else fact.value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = if (alignment == Alignment.End) TextAlign.End else TextAlign.Start,
        )
        if (fact.note != null) {
            Text(
                text = fact.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = if (alignment == Alignment.End) TextAlign.End else TextAlign.Start,
            )
        }
    }
}

/** The bottom actions: the options entry point plus the current state action. */
@Composable
internal fun LedgerActions(
    state: DashboardState,
    onPower: () -> Unit,
    onOpenOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cancel = state.phase == DashboardPhase.CONNECTING
    val stateAction = !cancel && state.powerEnabled && when (state.powerAction) {
        PowerAction.CONNECT, PowerAction.REQUEST_PERMISSION, PowerAction.DISCONNECT -> true
        else -> false
    }
    val stateActionLabel = if (state.powerAction == PowerAction.DISCONNECT) {
        stringResource(R.string.dashboard_disconnect_action)
    } else {
        stringResource(R.string.dashboard_connect_action)
    }

    val stacked = LocalDensity.current.fontScale >= STACKED_SCALE
    if (stacked) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            LocationAction(onOpenOptions, Modifier.fillMaxWidth())
            if (cancel) {
                CancelAction(onPower, state.powerEnabled, Modifier.fillMaxWidth())
            } else if (stateAction) {
                PrimaryAction(onPower, state.powerEnabled, stateActionLabel, Modifier.fillMaxWidth())
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            LocationAction(onOpenOptions, Modifier.weight(1.2f))
            if (cancel) {
                CancelAction(onPower, state.powerEnabled, Modifier.weight(1f))
            } else if (stateAction) {
                PrimaryAction(onPower, state.powerEnabled, stateActionLabel, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LocationAction(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
            .testTag(DashboardTags.CONNECT_OPTIONS),
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = Dimens.Space2),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Text(stringResource(R.string.dashboard_change_location), maxLines = 1)
    }
}

@Composable
private fun CancelAction(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
            .testTag(DashboardTags.CANCEL_CONNECT),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Text(stringResource(R.string.dashboard_cancel_connect), maxLines = 1)
    }
}

@Composable
private fun PrimaryAction(
    onClick: () -> Unit,
    enabled: Boolean,
    label: String,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
            .testTag(DashboardTags.STATE_ACTION),
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = Dimens.Space2),
    ) {
        Text(label, maxLines = 1)
    }
}

@Composable
private fun ledgerLocation(state: DashboardState): String? {
    val status = state.status ?: return null
    return when {
        state.locationIsRecommended -> stringResource(R.string.dashboard_location_recommended)
        else -> {
            val country = state.countryName(status.location) ?: status.location
            val city = state.cityNameForServer(status.server)
                ?.takeUnless { it.equals(country, ignoreCase = true) }
            if (country != null && city != null) {
                stringResource(R.string.dashboard_location_country_city, country, city)
            } else {
                country
            }
        }
    }
}

@Composable
private fun statusDotColor(phase: DashboardPhase): Color {
    val colors = LocalKumihoColors.current
    return when (phase) {
        DashboardPhase.CONNECTED -> colors.profit
        DashboardPhase.PROXY_ONLY,
        DashboardPhase.CONNECTING,
        DashboardPhase.RECONNECTING,
        DashboardPhase.WAITING,
        -> colors.warning
        DashboardPhase.ERROR,
        DashboardPhase.NOT_SIGNED_IN,
        DashboardPhase.SERVICE_UNAVAILABLE,
        DashboardPhase.PERMISSION_NEEDED,
        -> colors.loss
        DashboardPhase.LOADING,
        DashboardPhase.OFF,
        -> MaterialTheme.colorScheme.outline
    }
}

private data class LedgerFact(
    val label: String,
    val value: String,
    val tag: String,
    val note: String? = null,
    val valueIsLtr: Boolean = false,
)

private data class LedgerValue(val text: String, val ltr: Boolean)

/** At 1.2× and above label/value rows and the action pair stack instead of squeezing. */
private const val STACKED_SCALE = 1.2f

private val LedgerPowerSize = 56.dp
private val StatusDotSize = 8.dp
