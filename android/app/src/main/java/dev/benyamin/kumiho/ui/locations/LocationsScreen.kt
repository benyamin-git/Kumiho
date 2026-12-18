package dev.benyamin.kumiho.ui.locations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.engine.City
import dev.benyamin.kumiho.engine.Country
import dev.benyamin.kumiho.engine.Server
import dev.benyamin.kumiho.ui.components.GlassTier
import dev.benyamin.kumiho.ui.components.KumihoEmptyState
import dev.benyamin.kumiho.ui.components.KumihoTextField
import dev.benyamin.kumiho.ui.components.KumihoErrorState
import dev.benyamin.kumiho.ui.components.KumihoLoadingState
import dev.benyamin.kumiho.ui.components.LocalShellInsets
import dev.benyamin.kumiho.ui.components.glassNotice
import dev.benyamin.kumiho.ui.components.glassPageColor
import dev.benyamin.kumiho.ui.components.glassTier
import dev.benyamin.kumiho.ui.i18n.BidiText
import dev.benyamin.kumiho.ui.i18n.PersianFormat
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors

/**
 * The Locations entry point. It waits for the app-scoped coordinator to bind
 * the service and start the engine, then owns one rotation-safe
 * [LocationsViewModel] keyed by that engine. The route is the only Android-aware
 * part; the view model and [LocationsScreen] stay pure.
 */
@Composable
fun LocationsRoute(
    container: AppContainer,
    modifier: Modifier = Modifier,
    content: @Composable (LocationsState, LocationsActions) -> Unit = { state, actions ->
        LocationsScreen(state = state, actions = actions, modifier = modifier)
    },
) {
    val coordinator = container.vpnServiceCoordinator
    val serviceState by coordinator.state.collectAsStateWithLifecycle()
    val engine by coordinator.engine.collectAsStateWithLifecycle()
    val client = engine

    if (client == null) {
        LocationsWaitingSurface(error = serviceState.error, modifier = modifier)
        return
    }

    val gateway = remember(coordinator) { CoordinatorLocationsGateway(coordinator) }
    val key = remember(client) { "locations-${System.identityHashCode(client)}" }
    val locationsViewModel: LocationsViewModel = viewModel(key = key) {
        LocationsViewModel(gateway = gateway)
    }
    val state by locationsViewModel.state.collectAsStateWithLifecycle()

    // A tab switch leaves this composition and a fresh true resets speed order
    // for the new visit. Rotation restores the saved flag, so it does not.
    var entered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(locationsViewModel) {
        if (!entered) {
            locationsViewModel.beginVisit()
            entered = true
        }
    }

    val actions = LocationsActions(
        onQueryChange = locationsViewModel::onQueryChange,
        onClearQuery = locationsViewModel::clearQuery,
        onSelect = locationsViewModel::select,
        onRefresh = locationsViewModel::refresh,
        onRetryLoad = locationsViewModel::retryLoad,
        onPingAll = locationsViewModel::pingAll,
        onDismissNotice = locationsViewModel::dismissNotice,
        onRetryNotice = locationsViewModel::retryNotice,
        onSelectFastest = locationsViewModel::selectFastest,
        onToggleLocked = locationsViewModel::toggleLocked,
    )
    content(state, actions)
}

/** Every callback the stateless Locations screen needs; grouped to stay readable. */
data class LocationsActions(
    val onQueryChange: (String) -> Unit,
    val onClearQuery: () -> Unit,
    val onSelect: (Country, City, Server) -> Unit,
    val onRefresh: () -> Unit,
    val onRetryLoad: () -> Unit,
    val onPingAll: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onRetryNotice: () -> Unit,
    val onSelectFastest: () -> Unit = {},
    val onToggleLocked: () -> Unit = {},
)

/**
 * The stateless Locations screen: a pinned toolbar that expands into a search
 * field, the current selection, the notice banner and one flat server list of
 * house cards.
 *
 * It makes no engine, service or Android call, so a Compose test renders it
 * from fake state. A row tap is a request, and the check mark only follows the
 * service status.
 */
@Composable
fun LocationsScreen(
    state: LocationsState,
    actions: LocationsActions,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val searchVisible = searchOpen || state.query.isNotEmpty()
    LaunchedEffect(searchOpen) {
        if (searchOpen) searchFocus.requestFocus()
    }
    LaunchedEffect(state.query) {
        if (state.query.isNotEmpty()) searchOpen = true
    }
    LaunchedEffect(state.listResetToken) {
        if (state.rows.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    val insets = LocalShellInsets.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = insets.top, bottom = insets.bottom)
            .imePadding()
            .testTag(LocationsTags.SCREEN),
    ) {
        if (searchVisible) {
            SearchField(
                query = state.query,
                onQueryChange = actions.onQueryChange,
                onClear = actions.onClearQuery,
                focusRequester = searchFocus,
                modifier = Modifier.padding(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = Dimens.Space4,
                ),
            )
        }
        Toolbar(
            state = state,
            actions = actions,
            showSearch = !searchVisible,
            onSearch = { searchOpen = true },
        )
        CountLine(state = state)
        state.notice?.let { notice ->
            NoticeBanner(
                notice = notice,
                onAction = actions.onRetryNotice,
                onDismiss = actions.onDismissNotice,
                modifier = Modifier.padding(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = Dimens.Space2,
                ),
            )
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when {
                state.showLoading -> LoadingContent()
                state.showError -> ErrorContent(error = state.loadError.orEmpty(), onRetry = actions.onRetryLoad)
                state.showEmpty -> EmptyContent(onRefresh = actions.onRefresh)
                state.showNoMatch -> NoMatchContent(query = state.query, onClear = actions.onClearQuery)
                else -> LoadedLocations(
                    state = state,
                    actions = actions,
                    listState = listState,
                )
            }
        }
    }
}

// ---- pinned header ------------------------------------------------------

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    // The caller's layout padding wraps the label and field together; the
    // field-only modifiers stay on the text input so its test tag keeps the
    // text semantics.
    Column(modifier = modifier.fillMaxWidth()) {
        KumihoTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .testTag(LocationsTags.SEARCH),
            label = { Text(stringResource(R.string.locations_search_label)) },
            placeholder = { Text(stringResource(R.string.locations_search_placeholder)) },
            singleLine = true,
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.testTag(LocationsTags.SEARCH_CLEAR),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.locations_search_clear),
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        )
    }
}

@Composable
private fun Toolbar(
    state: LocationsState,
    actions: LocationsActions,
    showSearch: Boolean,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = if (showSearch) Dimens.Space4 else Dimens.Space1,
                bottom = Dimens.Space1,
            ),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showSearch) {
            OutlinedIconButton(
                onClick = onSearch,
                modifier = Modifier
                    .size(Dimens.TouchTarget)
                    .testTag(LocationsTags.SEARCH_TOGGLE),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.locations_search_label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        OutlinedIconButton(
            onClick = actions.onRefresh,
            enabled = !state.refreshing,
            modifier = Modifier
                .size(Dimens.TouchTarget)
                .testTag(LocationsTags.REFRESH),
        ) {
            if (state.refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.locations_refresh),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        OutlinedButton(
            shape = MaterialTheme.shapes.small,
            onClick = actions.onPingAll,
            enabled = state.canPingAll,
            modifier = Modifier
                .heightIn(min = Dimens.TouchTarget)
                .testTag(LocationsTags.PING_ALL),
        ) {
            if (state.pingingAll) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.size(Dimens.Space1))
            }
            Text(
                text = if (state.pingingAll) {
                    stringResource(R.string.locations_pinging_all, state.pingAllCount)
                } else {
                    stringResource(R.string.locations_ping_all)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The selection the engine reports. Names come from the tree; an unresolved
 * host or code stays a raw value rather than a guess.
 */
@Composable
private fun SelectionSummary(
    selection: LocationSelection?,
    modifier: Modifier = Modifier,
) {
    val house = LocalKumihoColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(LocationsTags.SUMMARY),
        shape = MaterialTheme.shapes.medium,
        color = house.primarySurface,
        border = BorderStroke(1.dp, house.primaryLine),
    ) {
        Column(modifier = Modifier.padding(horizontal = Dimens.Space4, vertical = Dimens.Space3)) {
            Text(
                text = stringResource(R.string.locations_summary_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                if (selection != null) {
                    CountryFlags.Flag(
                        code = selection.countryCode,
                        recommended = selection.recommended,
                        width = 24.dp,
                        height = 18.dp,
                    )
                }
                Text(
                    text = selectionText(selection),
                    style = MaterialTheme.typography.bodyMedium,
                    color = house.primary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * `Recommended`, or `Country · City · host:port · protocols`; the raw address
 * when unresolved. City and protocols are omitted when they add nothing. Only
 * the Latin technical parts are isolated, so the Persian names keep their
 * right-to-left flow instead of being forced into one LTR line.
 */
@Composable
internal fun selectionText(selection: LocationSelection?): String {
    if (selection == null) return stringResource(R.string.locations_selection_none)
    val separator = stringResource(R.string.locations_selection_separator)
    val parts = mutableListOf<String>()
    if (selection.recommended) {
        parts += stringResource(R.string.locations_recommended)
    } else {
        selection.countryName?.let(parts::add)
        selection.cityName?.let(parts::add)
    }
    selection.serverAddress?.let { parts += BidiText.isolateLtr(it) }
    if (selection.protocolNames.isNotEmpty()) {
        parts += BidiText.isolateLtr(selection.protocolNames.joinToString(", "))
    }
    // Keep the dot with the word before it: a wrapped line never starts with a
    // dangling separator in either direction.
    val gluedSeparator = "\u00A0" + separator.trimStart()
    return parts.joinToString(gluedSeparator)
}

// ---- sidecar and count line ---------------------------------------------

@Composable
private fun CountLine(state: LocationsState) {
    if (!state.hasTree && !state.loaded) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space1)
            .testTag(LocationsTags.COUNTS),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val countries = pluralStringResource(
            R.plurals.locations_country_count,
            state.countryCount,
            state.countryCount,
        )
        val servers = pluralStringResource(
            R.plurals.locations_server_count,
            state.serverCount,
            state.serverCount,
        )
        Text(
            text = countries + stringResource(R.string.locations_selection_separator) + servers,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LoadedLocations(
    state: LocationsState,
    actions: LocationsActions,
    listState: LazyListState,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WIDE_BREAKPOINT
        if (wide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.ScreenPadding),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space4),
            ) {
                LocationSidecar(
                    state = state,
                    actions = actions,
                    modifier = Modifier
                        .width(280.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = Dimens.Space2),
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    ServerList(
                        state = state,
                        actions = actions,
                        listState = listState,
                        horizontalPadding = 0.dp,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                LocationSidecar(
                    state = state,
                    actions = actions,
                    modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
                )
                Box(modifier = Modifier.weight(1f)) {
                    ServerList(
                        state = state,
                        actions = actions,
                        listState = listState,
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationSidecar(
    state: LocationsState,
    actions: LocationsActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        SelectionSummary(selection = state.selection)
        FastestRow(
            fastest = state.fastest,
            saving = state.savingFastest,
            enabled = state.canSelectFastest,
            onSelect = actions.onSelectFastest,
        )
    }
}

private val WIDE_BREAKPOINT = 720.dp

// ---- sections and server cards ------------------------------------------

@Composable
private fun ServerList(
    state: LocationsState,
    actions: LocationsActions,
    listState: LazyListState,
    horizontalPadding: Dp = Dimens.ScreenPadding,
) {
    val sections = state.sections
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(LocationsTags.LIST),
        contentPadding = PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = Dimens.Space2,
            bottom = Dimens.Space4,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        items(items = sections.rows, key = { "row_${it.key}" }) { row ->
            ServerRow(
                row = row,
                latency = state.latencyOf(row),
                selected = state.isSelected(row.country, row.city, row.server),
                saved = state.isSaving(row.server),
                onSelect = actions.onSelect,
            )
        }
        item(key = "locked_footer") {
            LockedFooter(
                allowLocked = state.allowLocked,
                saving = state.savingLocked,
                onToggle = actions.onToggleLocked,
            )
        }
    }
}

/**
 * The pinned Fastest shortcut: the lowest fresh finite RTT, or an honest
 * disabled hint until a Ping all has produced one.
 */
@Composable
private fun FastestRow(
    fastest: FastestLocation?,
    saving: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.RowHeight)
            .glassTier(GlassTier.Sub, shape)
            .then(
                if (enabled) {
                    Modifier.clickable(role = Role.Button, onClick = onSelect)
                } else {
                    Modifier
                },
            )
            .semantics { if (!enabled) disabled() }
            .testTag(LocationsTags.FASTEST),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.Space4, vertical = Dimens.Space2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            if (fastest != null) {
                CountryFlags.Flag(
                    code = fastest.row.country.code,
                    recommended = LocationTree.isRecommended(fastest.row.country),
                )
            } else {
                Spacer(modifier = Modifier.size(40.dp, 30.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.locations_fastest),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (fastest != null) {
                        locationTitle(fastest.row)
                    } else {
                        stringResource(R.string.locations_fastest_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (fastest != null) {
                    Text(
                        text = BidiText.isolateLtr(fastest.row.address),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            when {
                saving -> CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                fastest != null -> Text(
                    text = rttText(fastest.milliseconds),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LockedFooter(
    allowLocked: Boolean,
    saving: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Dimens.Space3),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onToggle,
            enabled = !saving,
            modifier = Modifier
                .heightIn(min = Dimens.TouchTarget)
                .testTag(LocationsTags.LOCKED_TOGGLE),
        ) {
            if (saving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.size(Dimens.Space1))
            }
            Text(
                stringResource(
                    if (allowLocked) {
                        R.string.locations_hide_locked
                    } else {
                        R.string.locations_show_locked
                    },
                ),
            )
        }
    }
}

/**
 * One server card: the flag, the full `Country · City`, the second line
 * `hostname:port · protocols`, the locked badge and the latency/check trailing.
 * The whole card is a single tap target.
 */
@Composable
private fun ServerRow(
    row: LocationRow,
    latency: LatencyState,
    selected: Boolean,
    saved: Boolean,
    onSelect: (Country, City, Server) -> Unit,
) {
    val server = row.server
    val house = LocalKumihoColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassTier(
                tier = GlassTier.Sub,
                shape = MaterialTheme.shapes.medium,
                borderColor = if (selected) {
                    house.primaryLine
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Dimens.RowHeight)
                .semantics(mergeDescendants = true) { this.selected = selected }
                .then(
                    if (!saved) {
                        Modifier.clickable(role = Role.Button) {
                            onSelect(row.country, row.city, server)
                        }
                    } else {
                        Modifier
                    },
                )
                .testTag(serverRowTag(row.country.code, row.city.code, row.address))
                .padding(
                    start = Dimens.Space4,
                    end = Dimens.Space4,
                    top = Dimens.Space2,
                    bottom = Dimens.Space2,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            Box {
                CountryFlags.Flag(
                    code = row.country.code,
                    recommended = LocationTree.isRecommended(row.country),
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(14.dp)
                            .background(MaterialTheme.colorScheme.background, CircleShape),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.wrapTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = row.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (row.country.locked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Space1),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.locations_locked),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (saved) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Text(
                    text = latencyText(latency),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun latencyText(latency: LatencyState): String = when (latency) {
    LatencyState.Untested -> stringResource(R.string.locations_latency_none)
    LatencyState.Timeout -> stringResource(R.string.locations_latency_timeout)
    is LatencyState.Measured -> rttText(latency.milliseconds)
}

/** A measured RTT keeps Persian digits and units, or the English resource. */
@Composable
internal fun rttText(milliseconds: Long): String =
    if (LocalAppLanguage.current == AppLanguage.PERSIAN) {
        PersianFormat.formatRtt(milliseconds)
    } else {
        stringResource(R.string.locations_latency, milliseconds)
    }

// ---- notices and content states ----------------------------------------

/** The one notice with its tone, words, detail and the one retry it offers. */
@Composable
private fun NoticeBanner(
    notice: LocationsNotice,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKumihoColors.current
    val tint = when (notice.tone) {
        LocationsNoticeTone.WARNING -> colors.warning
        LocationsNoticeTone.ERROR -> colors.loss
    }
    val glyph = when (notice.tone) {
        LocationsNoticeTone.WARNING -> Icons.Filled.Warning
        LocationsNoticeTone.ERROR -> Icons.Filled.Clear
    }
    val detail = (notice.text as? LocationsNoticeText.Local)?.detail
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(LocationsTags.NOTICE)
            .glassNotice(tint),
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
    ) {
        Column(modifier = Modifier.padding(Dimens.Space3)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = glyph,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = noticeText(notice.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!detail.isNullOrBlank()) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                if (notice.action != LocationsNoticeAction.NONE) {
                    TextButton(
                        onClick = onAction,
                        modifier = Modifier
                            .heightIn(min = Dimens.TouchTarget)
                            .testTag(LocationsTags.NOTICE_ACTION),
                    ) {
                        Text(stringResource(R.string.locations_retry))
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = Dimens.TouchTarget)
                        .testTag(LocationsTags.NOTICE_DISMISS),
                ) {
                    Text(stringResource(R.string.locations_dismiss))
                }
            }
        }
    }
}

@Composable
internal fun noticeText(text: LocationsNoticeText): String = when (text) {
    is LocationsNoticeText.Raw -> text.text
    is LocationsNoticeText.Local -> stringResource(messageResource(text.message))
}

private fun messageResource(message: LocationsMessage): Int = when (message) {
    LocationsMessage.REFRESH_FAILED -> R.string.locations_message_refresh_failed
    LocationsMessage.SELECT_FAILED -> R.string.locations_message_select_failed
    LocationsMessage.PING_ALL_FAILED -> R.string.locations_message_ping_all_failed
    LocationsMessage.PING_ALL_NO_RESULTS -> R.string.locations_message_ping_all_no_results
}

@Composable
private fun LoadingContent() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        KumihoLoadingState(
            label = stringResource(R.string.locations_loading),
            modifier = Modifier.testTag(LocationsTags.LOADING),
        )
    }
}

@Composable
private fun ErrorContent(error: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(Dimens.ScreenPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        KumihoErrorState(
            title = stringResource(R.string.locations_load_failed_title),
            message = error,
            onRetry = onRetry,
            modifier = Modifier.testTag(LocationsTags.ERROR),
        )
    }
}

@Composable
private fun EmptyContent(onRefresh: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(LocationsTags.EMPTY),
        verticalArrangement = Arrangement.Center,
    ) {
        KumihoEmptyState(
            title = stringResource(R.string.locations_empty_title),
            message = stringResource(R.string.locations_empty_message),
            icon = painterResource(R.drawable.ic_globe),
            action = {
                TextButton(
                    onClick = onRefresh,
                    modifier = Modifier.heightIn(min = Dimens.TouchTarget),
                ) {
                    Text(stringResource(R.string.locations_refresh_action))
                }
            },
        )
    }
}

@Composable
private fun NoMatchContent(query: String, onClear: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(LocationsTags.NO_MATCH),
        verticalArrangement = Arrangement.Center,
    ) {
        KumihoEmptyState(
            title = stringResource(R.string.locations_no_match_title),
            message = stringResource(R.string.locations_no_match_message, query.trim()),
            icon = rememberVectorPainter(Icons.Filled.Search),
            action = {
                TextButton(
                    onClick = onClear,
                    modifier = Modifier
                        .heightIn(min = Dimens.TouchTarget)
                        .testTag(LocationsTags.NO_MATCH_CLEAR),
                ) {
                    Text(stringResource(R.string.locations_search_clear))
                }
            },
        )
    }
}

/** Themed loading while the service binds, or the engine error it reported. */
@Composable
private fun LocationsWaitingSurface(error: String?, modifier: Modifier = Modifier) {
    val insets = LocalShellInsets.current
    Surface(
        modifier = modifier.fillMaxSize(),
        color = glassPageColor(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = insets.top, bottom = insets.bottom),
            contentAlignment = Alignment.Center,
        ) {
            if (error == null) {
                KumihoLoadingState(
                    label = stringResource(R.string.locations_loading),
                    modifier = Modifier.testTag(LocationsTags.LOADING),
                )
            } else {
                Column(
                    modifier = Modifier.padding(Dimens.Space5),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.Space3),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = stringResource(R.string.locations_engine_unavailable_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.locations_engine_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
