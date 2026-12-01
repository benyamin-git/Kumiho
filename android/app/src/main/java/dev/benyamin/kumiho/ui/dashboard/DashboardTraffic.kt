package dev.benyamin.kumiho.ui.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage

/** One rate value in the current language, ready for a label or a tile. */
@Composable
internal fun rateValue(bytesPerSecond: Double): String = stringResource(
    R.string.dashboard_rate_value,
    DashboardFormat.humanBytes(
        bytesPerSecond.toLong(),
        LocalAppLanguage.current,
    ),
)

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
