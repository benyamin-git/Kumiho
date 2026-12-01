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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.engine.ByteRates
import dev.benyamin.kumiho.ui.components.CardLevel
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.components.KumihoPowerButton
import dev.benyamin.kumiho.ui.components.KumihoStatusChip
import dev.benyamin.kumiho.ui.components.StatusTone
import dev.benyamin.kumiho.ui.i18n.BidiText
import dev.benyamin.kumiho.ui.locations.CountryFlags
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage

/**
 * The connection deck: live rates, the power control on the screen centreline,
 * then the state word, location and the actions. The raised surface makes the
 * control the first thing the eye lands on without an artificial top lift.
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
    val rates = if (state.showTrafficCards) status?.rates else null

    KumihoCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(DeckPadding),
        level = CardLevel.Raised,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (rates != null) {
                HeroTraffic(rates)
            } else {
                // Keep the control at the same height while the engine has no
                // rates sample yet; an empty slot is honest, a fake zero is not.
                Spacer(modifier = Modifier.height(HeroTrafficHeight))
            }
            Spacer(modifier = Modifier.height(DeckGap))

            KumihoPowerButton(
                stateLabel = label,
                connected = state.powerConnected,
                onToggle = onPower,
                busy = state.powerBusy,
                enabled = state.powerEnabled,
                size = HeroButtonSize,
                modifier = Modifier.testTag(DashboardTags.POWER),
            )

            Spacer(modifier = Modifier.height(DeckGap))

            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag(DashboardTags.STATE_WORD),
            )
            if (state.phase == DashboardPhase.PROXY_ONLY) {
                Spacer(modifier = Modifier.height(Dimens.Space2))
                KumihoStatusChip(
                    tone = StatusTone.Neutral,
                    label = stringResource(R.string.dashboard_proxy_only_chip),
                )
            }
            if (location != null) {
                Spacer(modifier = Modifier.height(Dimens.Space2))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CountryFlags.Flag(
                        code = status?.location,
                        recommended = state.locationIsRecommended,
                        width = 24.dp,
                        height = 18.dp,
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space2))
                    Text(
                        text = location,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag(DashboardTags.CARD_LOCATION),
                    )
                }
            }
            if (server != null) {
                Text(
                    text = BidiText.isolateLtr(server),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Dimens.Space1),
                )
            }
            if (uptime != null) {
                Text(
                    text = stringResource(R.string.dashboard_uptime, uptime),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Dimens.Space1),
                )
            }
            Spacer(modifier = Modifier.height(DeckActionGap))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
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
    }
}

/** Download and upload rates above the control, split by a hairline. */
@Composable
private fun HeroTraffic(rates: ByteRates) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HeroTrafficHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeroTrafficMetric(
            label = stringResource(R.string.dashboard_download_title),
            value = rateValue(rates.down),
            modifier = Modifier
                .weight(1f)
                .testTag(DashboardTags.CARD_DOWNLOAD),
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(36.dp)
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
        HeroTrafficMetric(
            label = stringResource(R.string.dashboard_upload_title),
            value = rateValue(rates.up),
            modifier = Modifier
                .weight(1f)
                .testTag(DashboardTags.CARD_UPLOAD),
        )
    }
}

@Composable
private fun HeroTrafficMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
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

// The approved deck: a 144 dp control on the centreline, generous 20 dp
// internal padding, and no artificial top lift. The connected deck and four
// cards stay inside the 700 dp content viewport at 412 x 844.
private val HeroButtonSize = 144.dp
private val HeroTrafficHeight = 56.dp
private val DeckPadding = 20.dp
private val DeckGap = 20.dp
private val DeckActionGap = 16.dp
