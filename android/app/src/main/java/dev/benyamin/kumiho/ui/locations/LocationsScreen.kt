package dev.benyamin.kumiho.ui.locations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import dev.benyamin.kumiho.ui.components.controlOutlineColor
import dev.benyamin.kumiho.ui.components.glassNotice
import dev.benyamin.kumiho.ui.components.glassPageColor
import dev.benyamin.kumiho.ui.components.glassTier
import dev.benyamin.kumiho.ui.components.glassTint
import dev.benyamin.kumiho.ui.i18n.BidiText
import dev.benyamin.kumiho.ui.i18n.PersianFormat
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.ui.theme.LocalKumihoTvMode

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
        Toolbar(state = state, actions = actions)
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
            label = stringResource(R.string.locations_search_label),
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
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = Dimens.Space4,
            ),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolButton(
            label = stringResource(R.string.locations_refresh_action),
            icon = {
                if (state.refreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            onClick = actions.onRefresh,
            enabled = !state.refreshing,
            tag = LocationsTags.REFRESH,
            modifier = Modifier.weight(1f),
        )
        val pingLabel = if (state.pingingAll && state.pingAllCount > 0) {
            stringResource(
                R.string.locations_pinging_progress,
                state.pingAllAnswered.coerceAtMost(state.pingAllCount),
                state.pingAllCount,
            )
        } else {
            stringResource(R.string.locations_ping_all)
        }
        ToolButton(
            label = pingLabel,
            icon = {
                if (state.pingingAll) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_activity),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            onClick = actions.onPingAll,
            enabled = state.canPingAll,
            tag = LocationsTags.PING_ALL,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ToolButton(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    enabled: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.small
    val outline = controlOutlineColor()
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
            .testTag(tag)
            .glassTint(shape),
        shape = shape,
        border = BorderStroke(
            1.dp,
            if (enabled) outline else outline.copy(alpha = 0.38f),
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        ),
        contentPadding = PaddingValues(horizontal = 10.dp),
    ) {
        icon()
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Dimens.Space2),
        )
    }
}

/**
 * The selection the engine reports in the one accent panel: the country/city
 * title and the host/protocol detail. An unresolved host stays raw rather than
 * being guessed; no selection is an honest sentence.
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
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
        ) {
            Text(
                text = stringResource(R.string.locations_summary_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (selection == null) {
                Text(
                    text = stringResource(R.string.locations_selection_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = house.primary,
                )
                return@Column
            }
            val separator = stringResource(R.string.locations_selection_separator)
            val dot = separator.trim()
            val gluedSeparator = "\u00A0$dot\u00A0"
            val titleParts = if (selection.recommended) {
                listOf(stringResource(R.string.locations_recommended))
            } else {
                listOfNotNull(selection.countryName, selection.cityName)
            }
            val title = titleParts.joinToString(gluedSeparator) { part ->
                part.replace(' ', '\u00A0')
            }
            val detailParts = buildList {
                selection.serverAddress?.let { add(BidiText.isolateLtr(it)) }
                if (selection.protocolNames.isNotEmpty()) {
                    add(BidiText.isolateLtr(selection.protocolNames.joinToString(", ")))
                }
            }
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CountryFlags.Flag(
                    code = selection.countryCode,
                    recommended = selection.recommended,
                    width = 24.dp,
                    height = 18.dp,
                    modifier = Modifier.padding(top = 1.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title.ifEmpty { selectionText(selection) },
                        style = MaterialTheme.typography.labelLarge,
                        color = house.primary,
                    )
                    if (detailParts.isNotEmpty()) {
                        Text(
                            text = detailParts.joinToString(separator),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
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
            .padding(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = Dimens.Space1,
                bottom = Dimens.Space1,
            )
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
                Column(
                    modifier = Modifier
                        .width(280.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = Dimens.Space2),
                ) {
                    SelectionSummary(selection = state.selection)
                }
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
                SelectionSummary(
                    selection = state.selection,
                    modifier = Modifier.padding(
                        start = Dimens.ScreenPadding,
                        end = Dimens.ScreenPadding,
                        top = Dimens.Space1,
                    ),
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

private val WIDE_BREAKPOINT = 720.dp

// ---- sections and server cards ------------------------------------------

@Composable
private fun ServerList(
    state: LocationsState,
    actions: LocationsActions,
    listState: LazyListState,
    horizontalPadding: Dp = Dimens.ScreenPadding,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(LocationsTags.LIST),
        contentPadding = PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = Dimens.Space1,
            bottom = Dimens.Space4,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        items(items = state.rows, key = { "row_${it.key}" }) { row ->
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

@Composable
private fun LockedFooter(
    allowLocked: Boolean,
    saving: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Dimens.Space2),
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
            } else {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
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
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassTier(
                tier = GlassTier.Sub,
                shape = shape,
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
                    horizontal = Dimens.Space4,
                    vertical = Dimens.Space2,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            Box(modifier = Modifier.size(width = 24.dp, height = 18.dp)) {
                if (row.recommended) {
                    Icon(
                        painter = painterResource(R.drawable.ic_recommended_star),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(21.dp),
                    )
                } else {
                    CountryFlags.Flag(
                        code = row.country.code,
                        recommended = false,
                        width = 24.dp,
                        height = 18.dp,
                    )
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 7.dp, y = (-6).dp)
                            .size(16.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(10.dp),
                        )
                    }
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = if (LocalKumihoTvMode.current) {
                        null
                    } else {
                        TextAutoSize.StepBased(
                            minFontSize = 10.sp,
                            maxFontSize = 12.sp,
                            stepSize = 0.5.sp,
                        )
                    },
                )
                if (row.country.locked) {
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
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
                            style = MaterialTheme.typography.labelMedium,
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
            } else if (latency is LatencyState.Timeout) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space1),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = LocalKumihoColors.current.warning,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = latencyText(latency),
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalKumihoColors.current.warning,
                        maxLines = 1,
                    )
                }
            } else {
                Text(
                    text = latencyText(latency),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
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
