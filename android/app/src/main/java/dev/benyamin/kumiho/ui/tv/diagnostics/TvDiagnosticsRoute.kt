package dev.benyamin.kumiho.ui.tv.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.diagnostics.AndroidFacts
import dev.benyamin.kumiho.engine.DoctorReport
import dev.benyamin.kumiho.ui.diagnostics.DiagnosticsRoute
import dev.benyamin.kumiho.ui.diagnostics.DiagnosticsScreen
import dev.benyamin.kumiho.ui.diagnostics.DiagnosticsTags
import dev.benyamin.kumiho.ui.diagnostics.DiagnosticsUiState
import dev.benyamin.kumiho.ui.tv.TvScreenFrame
import dev.benyamin.kumiho.ui.tv.theme.TvDimens
import dev.benyamin.kumiho.vpn.SplitMode

/**
 * The TV Diagnostics entry: the same [DiagnosticsScreen] as the phone inside
 * the TV page frame, with the Android facts card TV keeps (phones show the
 * facts inline in the verdict and grouped checks).
 */
@Composable
fun TvDiagnosticsRoute(container: AppContainer, modifier: Modifier = Modifier) {
    DiagnosticsRoute(container = container, modifier = modifier) {
            state,
            serviceBound,
            splitMode,
            splitAppCount,
            actions,
            launchError,
        ->
        TvScreenFrame(
            title = stringResource(R.string.tv_diagnostics_title),
            modifier = modifier,
        ) {
            DiagnosticsScreen(
                state = state,
                actions = actions,
                launchError = launchError,
                factsSlot = {
                    FactsCard(
                        state = state,
                        serviceBound = serviceBound,
                        splitMode = splitMode,
                        splitAppCount = splitAppCount,
                    )
                },
            )
        }
    }
}

@Composable
private fun FactsCard(
    state: DiagnosticsUiState,
    serviceBound: Boolean,
    splitMode: SplitMode,
    splitAppCount: Int,
) {
    val facts = state.facts
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.medium)
            .padding(TvDimens.Space2)
            .testTag(DiagnosticsTags.SERVICE_CARD),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(R.string.tv_diagnostics_facts),
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
        )
        if (facts != null) {
            FactRow(stringResource(R.string.diagnostics_row_device), facts.device)
            FactRow(stringResource(R.string.diagnostics_row_sdk), facts.sdk.toString())
            FactRow(
                stringResource(R.string.diagnostics_row_vpn_permission),
                yesNo(facts.vpnPermission),
            )
            FactRow(
                stringResource(R.string.diagnostics_row_engine),
                facts.engineState.ifBlank { "—" },
            )
            FactRow(
                stringResource(R.string.diagnostics_row_service),
                stringResource(
                    if (serviceBound) {
                        R.string.diagnostics_service_bound
                    } else {
                        R.string.diagnostics_service_not_bound
                    },
                ),
            )
            FactRow(stringResource(R.string.diagnostics_row_always_on), yesNo(facts.alwaysOn))
            FactRow(stringResource(R.string.diagnostics_row_lockdown), yesNo(facts.lockdown))
            FactRow(
                stringResource(R.string.diagnostics_row_notifications),
                yesNo(facts.notifications),
            )
            FactRow(
                stringResource(R.string.diagnostics_row_battery),
                stringResource(
                    if (facts.batteryOptimized) {
                        R.string.diagnostics_battery_optimized
                    } else {
                        R.string.diagnostics_battery_unrestricted
                    },
                ),
            )
            FactRow(stringResource(R.string.diagnostics_row_network), yesNo(facts.network))
            FactRow(
                stringResource(R.string.diagnostics_row_dns),
                facts.dnsServers.joinToString(", ").ifBlank { "—" },
            )
            FactRow(
                stringResource(R.string.diagnostics_row_private_dns),
                privateDns(facts.privateDnsMode),
            )
            FactRow(
                stringResource(R.string.diagnostics_row_ports),
                stringResource(
                    R.string.diagnostics_ports_value,
                    yesNo(facts.socksPortListening),
                    yesNo(facts.httpProxyPortListening),
                ),
            )
        }
        FactRow(
            label = stringResource(R.string.settings_split_title),
            value = splitLabel(splitMode, splitAppCount),
            modifier = Modifier.testTag(DiagnosticsTags.SPLIT_CARD),
        )
    }
}

@Composable
private fun FactRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(TvDimens.Space1),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.32f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.68f),
        )
    }
}

@Composable
private fun yesNo(value: Boolean): String = stringResource(
    if (value) R.string.diagnostics_yes else R.string.diagnostics_no,
)

@Composable
private fun privateDns(mode: String?): String = when (mode) {
    AndroidFacts.PRIVATE_DNS_HOSTNAME -> stringResource(R.string.diagnostics_private_dns_hostname)
    AndroidFacts.PRIVATE_DNS_OPPORTUNISTIC ->
        stringResource(R.string.diagnostics_private_dns_opportunistic)
    AndroidFacts.PRIVATE_DNS_OFF -> stringResource(R.string.diagnostics_private_dns_off)
    else -> stringResource(R.string.diagnostics_not_reported)
}

@Composable
private fun splitLabel(mode: SplitMode, count: Int): String = when (mode) {
    SplitMode.OFF -> stringResource(R.string.diagnostics_split_off)
    SplitMode.EXCLUDE -> stringResource(R.string.diagnostics_split_excluding, count)
    SplitMode.INCLUDE -> stringResource(R.string.diagnostics_split_including, count)
}
