package dev.benyamin.kumiho.ui.tv.locations

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.locations.LocationsRoute
import dev.benyamin.kumiho.ui.locations.LocationsScreen
import dev.benyamin.kumiho.ui.tv.TvScreenFrame

/**
 * The TV Locations entry: the same [LocationsScreen] as the phone inside the
 * TV page frame, with the remote focus ring supplied by the TV theme.
 */
@Composable
fun TvLocationsRoute(container: AppContainer, modifier: Modifier = Modifier) {
    LocationsRoute(container = container, modifier = modifier) { state, actions ->
        TvScreenFrame(
            title = stringResource(R.string.tv_locations_title),
            modifier = modifier,
        ) {
            LocationsScreen(state = state, actions = actions)
        }
    }
}
