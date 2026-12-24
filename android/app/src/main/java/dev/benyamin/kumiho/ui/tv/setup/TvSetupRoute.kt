package dev.benyamin.kumiho.ui.tv.setup

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.ui.setup.SetupHost
import dev.benyamin.kumiho.ui.setup.SetupScreen
import dev.benyamin.kumiho.ui.setup.SetupWaitingSurface

/**
 * The TV setup entry: the shared [SetupHost] over the same [SetupScreen] the
 * phone draws, so setup content and language switching have one implementation.
 * The TV shell adds the overscan frame and the TV theme supplies focus rings.
 */
@Composable
fun TvSetupRoute(container: AppContainer, modifier: Modifier = Modifier) {
    SetupHost(
        container = container,
        modifier = modifier,
        waiting = { error -> SetupWaitingSurface(error = error, modifier = Modifier) },
    ) { state, actions ->
        SetupScreen(state = state, actions = actions, modifier = modifier)
    }
}
