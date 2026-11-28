package dev.benyamin.kumiho.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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

/**
 * The connection deck: state word, location and real facts on the leading
 * side, the power control on the trailing side. The state word and the icon
 * carry the state; colour is never the only signal.
 */
@Composable
fun PowerHero(
    state: DashboardState,
    onPower: () -> Unit,
    onOpenOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = phaseLabel(state.phase)
    val status = state.status
    val location = when {
        status == null -> null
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
    val server = if (state.phase.active) DashboardFormat.hostOf(status?.server) else null
    val uptime = if (state.phase.active) {
        DashboardFormat.uptimeLabel(
            since = status?.since ?: 0L,
            nowSeconds = System.currentTimeMillis() / 1000,
            language = LocalAppLanguage.current,
        )
    } else {
        null
    }

    KumihoCard(
        modifier = modifier.fillMaxWidth(),
        level = CardLevel.Raised,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space4),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(DashboardTags.STATE_WORD),
                )
                if (state.phase == DashboardPhase.PROXY_ONLY) {
                    KumihoStatusChip(
                        tone = StatusTone.Neutral,
                        label = stringResource(R.string.dashboard_proxy_only_chip),
                    )
                }
                if (location != null) {
                    Text(
                        text = location,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag(DashboardTags.CARD_LOCATION),
                    )
                }
                if (server != null) {
                    Text(
                        text = BidiText.isolateLtr(server),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (uptime != null) {
                    Text(
                        text = stringResource(R.string.dashboard_uptime, uptime),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space1),
                ) {
                    if (state.phase == DashboardPhase.CONNECTING) {
                        TextButton(
                            onClick = onPower,
                            enabled = state.powerEnabled,
                            modifier = Modifier
                                .heightIn(min = Dimens.TouchTarget)
                                .testTag(DashboardTags.CANCEL_CONNECT),
                        ) {
                            Text(
                                text = stringResource(R.string.dashboard_cancel_connect),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    TextButton(
                        onClick = onOpenOptions,
                        modifier = Modifier
                            .heightIn(min = Dimens.TouchTarget)
                            .testTag(DashboardTags.CONNECT_OPTIONS),
                    ) {
                        Text(
                            text = stringResource(R.string.dashboard_connect_options),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            KumihoPowerButton(
                stateLabel = label,
                connected = state.powerConnected,
                onToggle = onPower,
                busy = state.powerBusy,
                enabled = state.powerEnabled,
                size = 112.dp,
                modifier = Modifier.testTag(DashboardTags.POWER),
            )
        }
    }
}

/** The one visible state word per dashboard phase. */
@Composable
fun phaseLabel(phase: DashboardPhase): String = stringResource(
    when (phase) {
        DashboardPhase.LOADING -> R.string.dashboard_state_loading
        DashboardPhase.OFF -> R.string.dashboard_state_off
        DashboardPhase.CONNECTED -> R.string.dashboard_state_connected
        DashboardPhase.PROXY_ONLY -> R.string.dashboard_state_proxy_only
        DashboardPhase.CONNECTING -> R.string.dashboard_state_connecting
        DashboardPhase.RECONNECTING -> R.string.dashboard_state_reconnecting
        DashboardPhase.WAITING -> R.string.dashboard_state_waiting
        DashboardPhase.NOT_SIGNED_IN -> R.string.dashboard_state_not_signed_in
        DashboardPhase.ERROR -> R.string.dashboard_state_error
        DashboardPhase.SERVICE_UNAVAILABLE -> R.string.dashboard_state_unavailable
        DashboardPhase.PERMISSION_NEEDED -> R.string.dashboard_state_permission_needed
    },
)
