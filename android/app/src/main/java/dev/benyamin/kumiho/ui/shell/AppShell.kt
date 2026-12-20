package dev.benyamin.kumiho.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.ChromeEdge
import dev.benyamin.kumiho.ui.components.GlassBackdrop
import dev.benyamin.kumiho.ui.components.GlassSource
import dev.benyamin.kumiho.ui.components.LocalShellInsets
import dev.benyamin.kumiho.ui.components.ShellInsets
import dev.benyamin.kumiho.ui.components.destinationIcon
import dev.benyamin.kumiho.ui.components.glassChrome
import dev.benyamin.kumiho.ui.components.glassPageColor
import dev.benyamin.kumiho.ui.components.moreRouteIcon
import dev.benyamin.kumiho.ui.screens.HomePlaceholder
import dev.benyamin.kumiho.ui.screens.PlaceholderScreen
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalGlass
import dev.chrisbanes.haze.hazeSource

/** Stable tags for the shell surfaces and their navigation order. */
object ShellTags {
    const val BOTTOM_BAR = "shell_bottom_bar"
    const val RAIL = "shell_rail"
    const val TOP_BAR = "shell_top_bar"

    fun tab(id: String): String = "shell_tab_$id"
    fun railTab(id: String): String = "shell_rail_$id"
}

private val BottomBarHeight = 80.dp
private val RailWidth = 80.dp

/** A screen-owned override for the shell's single top bar (e.g. nested Split tunneling). */
data class ShellTopBarOverride(
    val title: String,
    val onBack: (() -> Unit)? = null,
)

/** Holds the active top-bar override; cleared when the nested screen leaves. */
class ShellTopBarController {
    var override by mutableStateOf<ShellTopBarOverride?>(null)
        private set

    fun set(value: ShellTopBarOverride) {
        override = value
    }

    fun clear() {
        override = null
    }
}

/** Non-null inside the phone shell, null in standalone previews and tests. */
val LocalShellTopBarController = staticCompositionLocalOf<ShellTopBarController?> { null }

/**
 * The shell. It owns the 64dp top bar and navigation: a bottom bar under
 * 600dp, a navigation rail at or above it. Settings stays in the More sheet
 * on the phone bar; the rail shows all four items.
 *
 * The top bar and rail are floating chrome: the background field and the
 * scrolling content live in one haze source, the chrome bars sit outside it
 * and sample it, and the screen scroll areas are offset by the chrome height
 * (LocalShellInsets) so content scrolls and blurs beneath. The system-bar
 * insets are applied once; the keyboard inset is left to the screens'
 * `imePadding()`, so the bars stay under the keyboard instead of counting it
 * twice.
 */
@Composable
fun AppShell(
    nav: ShellNavigation,
    modifier: Modifier = Modifier,
    home: @Composable () -> Unit = { HomePlaceholder() },
    locations: @Composable () -> Unit = { LocationsPlaceholder() },
    settings: @Composable () -> Unit = { SettingsPlaceholder() },
    logs: @Composable () -> Unit = { MoreRoutePlaceholder(MoreRoute.Logs) },
    diagnostics: @Composable () -> Unit = { MoreRoutePlaceholder(MoreRoute.Diagnostics) },
) {
    val state by nav.state.collectAsStateWithLifecycle()
    AppShell(
        state = state,
        onSelectTab = nav::selectTab,
        onOpenMoreRoute = nav::openMoreRoute,
        onBack = nav::back,
        modifier = modifier,
        home = home,
        locations = locations,
        settings = settings,
        logs = logs,
        diagnostics = diagnostics,
    )
}

/**
 * The stateless shell, so the navigation holder can be faked in tests. Every
 * destination is a slot: [home], [locations], [settings] and the two More
 * routes, [logs] and [diagnostics]. All default to placeholders so the shell
 * stays renderable on its own; the app passes the real screens.
 */
@Composable
fun AppShell(
    state: ShellNavState,
    onSelectTab: (Destination) -> Unit,
    onOpenMoreRoute: (MoreRoute) -> Unit,
    onBack: () -> Boolean,
    modifier: Modifier = Modifier,
    home: @Composable () -> Unit = { HomePlaceholder() },
    locations: @Composable () -> Unit = { LocationsPlaceholder() },
    settings: @Composable () -> Unit = { SettingsPlaceholder() },
    logs: @Composable () -> Unit = { MoreRoutePlaceholder(MoreRoute.Logs) },
    diagnostics: @Composable () -> Unit = { MoreRoutePlaceholder(MoreRoute.Diagnostics) },
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize().background(glassPageColor())) {
        val mode = navMode(maxWidth.value)
        val glass = LocalGlass.current
        val density = LocalDensity.current
        val barInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
        val topSafe = with(density) { barInsets.getTop(this).toDp() }
        val bottomSafe = with(density) { barInsets.getBottom(this).toDp() }
        val topInset = topSafe + Dimens.TopBarHeight
        val bottomInset = if (mode == NavMode.BottomBar) {
            bottomSafe + BottomBarHeight
        } else {
            bottomSafe
        }
        val insets = remember(topInset, bottomInset) {
            ShellInsets(top = topInset, bottom = bottomInset)
        }
        // Settings stays in the More sheet on the phone bar at every width;
        // the rail keeps all four items.
        val barTabs = if (mode == NavMode.Rail) {
            Destination.tabs
        } else {
            Destination.phoneTabs
        }
        val overflow = Destination.tabs - barTabs.toSet()
        var moreSheetOpen by remember { mutableStateOf(false) }
        val topBarController = remember { ShellTopBarController() }
        val topBarOverride = topBarController.override
        val back = rememberUpdatedState(onBack)
        val onNavClick: (Destination) -> Unit = { destination ->
            if (destination == Destination.More) moreSheetOpen = true else onSelectTab(destination)
        }

        BackHandler(enabled = moreSheetOpen || state.moreRoute != null) {
            if (moreSheetOpen) moreSheetOpen = false else back.value()
        }

        // Field + scrolling content share one source so the floating chrome
        // blurs real content as it passes beneath. The chrome bars are
        // siblings outside this source (Haze forbids a consumer from drawing
        // its ancestor source).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (glass?.enabled == true) {
                        Modifier.hazeSource(glass.chromeHazeState)
                    } else {
                        Modifier
                    },
                ),
        ) {
            GlassBackdrop()
            CompositionLocalProvider(
                LocalShellInsets provides insets,
                LocalShellTopBarController provides topBarController,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(
                            barInsets.only(WindowInsetsSides.Start + WindowInsetsSides.End),
                        )
                        .then(
                            if (mode == NavMode.Rail) {
                                Modifier.padding(start = RailWidth)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    ScreenHost(state, home, locations, settings, logs, diagnostics)
                }
            }
        }

        KumihoTopBar(
            title = topBarOverride?.title ?: state.screenTitle(),
            onBack = if (topBarOverride != null) {
                topBarOverride.onBack
            } else if (state.moreRoute != null) {
                { back.value() }
            } else {
                null
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        )

        if (mode == NavMode.BottomBar) {
            BottomBar(
                selected = state.selectedTab,
                tabs = barTabs,
                onSelect = onNavClick,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            )
        } else {
            NavRail(
                selected = state.selectedTab,
                onSelect = onNavClick,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(barInsets.only(WindowInsetsSides.Start))
                    .padding(top = topInset)
                    .width(RailWidth)
                    .fillMaxHeight(),
            )
        }

        if (moreSheetOpen) {
            MoreSheet(
                overflow = overflow,
                onSelectTab = { destination ->
                    moreSheetOpen = false
                    onSelectTab(destination)
                },
                onDismiss = { moreSheetOpen = false },
                onOpen = { route ->
                    moreSheetOpen = false
                    onOpenMoreRoute(route)
                },
            )
        }
    }
}

@Composable
private fun BottomBar(
    selected: Destination,
    tabs: List<Destination>,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A page that has moved into the More sheet keeps More marked.
    val marked = if (selected in tabs) selected else Destination.More
    val barInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
    NavigationBar(
        modifier = modifier
            .glassChrome(
                edge = ChromeEdge.Top,
                end = true,
                stackLift = true,
                source = GlassSource.Chrome,
                fallback = MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .windowInsetsPadding(
                barInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            )
            .testTag(ShellTags.BOTTOM_BAR),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        tabs.forEach { destination ->
            NavigationBarItem(
                selected = destination == marked,
                onClick = { onSelect(destination) },
                icon = { Icon(painter = destinationIcon(destination), contentDescription = null) },
                label = { Text(stringResource(destination.labelRes)) },
                alwaysShowLabel = true,
                modifier = Modifier.testTag(ShellTags.tab(destination.route.ifEmpty { "more" })),
            )
        }
    }
}

@Composable
private fun NavRail(
    selected: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
    Box(
        modifier = modifier
            .glassChrome(
                edge = ChromeEdge.End,
                end = true,
                stackLift = true,
                source = GlassSource.Chrome,
                fallback = MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom))
            .testTag(ShellTags.RAIL),
    ) {
        NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            windowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            Destination.tabs.forEach { destination ->
                NavigationRailItem(
                    selected = destination == selected,
                    onClick = { onSelect(destination) },
                    icon = { Icon(painter = destinationIcon(destination), contentDescription = null) },
                    label = { Text(stringResource(destination.labelRes)) },
                    alwaysShowLabel = true,
                    modifier = Modifier.testTag(ShellTags.railTab(destination.route.ifEmpty { "more" })),
                )
            }
        }
    }
}

@Composable
private fun ScreenHost(
    state: ShellNavState,
    home: @Composable () -> Unit,
    locations: @Composable () -> Unit,
    settings: @Composable () -> Unit,
    logs: @Composable () -> Unit,
    diagnostics: @Composable () -> Unit,
) {
    val more = state.moreRoute
    if (more != null) {
        when (more) {
            MoreRoute.Logs -> logs()
            MoreRoute.Diagnostics -> diagnostics()
        }
        return
    }
    when (state.tab) {
        Destination.Home -> home()
        Destination.Locations -> locations()
        Destination.Settings -> settings()
        Destination.More -> Unit
    }
}

/** The pre-T15 More-route placeholder; the app passes the real screens. */
@Composable
private fun MoreRoutePlaceholder(route: MoreRoute) {
    PlaceholderScreen(
        title = stringResource(route.labelRes),
        message = stringResource(R.string.placeholder_route_waiting),
        icon = moreRouteIcon(route),
    )
}

/** The pre-T13 Locations placeholder; the app passes the real screen. */
@Composable
private fun LocationsPlaceholder() {
    PlaceholderScreen(
        title = stringResource(Destination.Locations.labelRes),
        message = stringResource(R.string.placeholder_locations_waiting),
        icon = destinationIcon(Destination.Locations),
    )
}

/** The pre-T13 Settings placeholder; the app passes the real screen. */
@Composable
private fun SettingsPlaceholder() {
    PlaceholderScreen(
        title = stringResource(Destination.Settings.labelRes),
        message = stringResource(R.string.placeholder_settings_waiting),
        icon = destinationIcon(Destination.Settings),
    )
}
