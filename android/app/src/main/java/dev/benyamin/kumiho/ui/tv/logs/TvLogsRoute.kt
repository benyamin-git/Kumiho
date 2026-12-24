package dev.benyamin.kumiho.ui.tv.logs

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.logs.LogsRoute
import dev.benyamin.kumiho.ui.logs.LogsScreen
import dev.benyamin.kumiho.ui.tv.TvScreenFrame

/**
 * The TV Logs entry: the same [LogsScreen] console as the phone inside the TV
 * page frame, with the remote focus ring supplied by the TV theme.
 */
@Composable
fun TvLogsRoute(container: AppContainer, modifier: Modifier = Modifier) {
    LogsRoute(container = container, modifier = modifier) { state, actions, launchError ->
        TvScreenFrame(
            title = stringResource(R.string.tv_logs_title),
            modifier = modifier,
        ) {
            LogsScreen(
                state = state,
                actions = actions,
                launchError = launchError,
            )
        }
    }
}
