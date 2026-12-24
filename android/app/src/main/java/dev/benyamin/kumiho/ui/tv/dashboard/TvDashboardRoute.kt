package dev.benyamin.kumiho.ui.tv.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.ui.dashboard.DashboardPhase
import dev.benyamin.kumiho.ui.dashboard.DashboardRoute
import dev.benyamin.kumiho.ui.dashboard.DashboardScreen

/**
 * The TV dashboard entry: the phone [DashboardRoute] owns the view model,
 * service binding, VPN consent and events, and [DashboardScreen] is the same
 * Ledger screen the phone draws. TV only consumes the launcher's one-shot
 * Connect request here.
 */
@Composable
fun TvDashboardRoute(
    container: AppContainer,
    modifier: Modifier = Modifier,
    connectRequested: Boolean = false,
    onConnectConsumed: () -> Unit = {},
) {
    DashboardRoute(container = container, modifier = modifier) { state, actions ->
        var connectHandled by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(connectRequested) {
            if (!connectRequested) connectHandled = false
        }
        LaunchedEffect(connectRequested, state.phase) {
            if (connectRequested &&
                !connectHandled &&
                state.phase != DashboardPhase.LOADING &&
                state.phase != DashboardPhase.CONNECTING
            ) {
                connectHandled = true
                if (!state.phase.active) actions.onPower()
                onConnectConsumed()
            }
        }
        DashboardScreen(state = state, actions = actions, modifier = modifier)
    }
}
