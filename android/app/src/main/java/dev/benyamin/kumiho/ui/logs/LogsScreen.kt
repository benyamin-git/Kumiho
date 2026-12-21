package dev.benyamin.kumiho.ui.logs

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.data.LogExporter
import dev.benyamin.kumiho.engine.EngineClient
import dev.benyamin.kumiho.engine.LogEntry
import dev.benyamin.kumiho.engine.LogLevel
import dev.benyamin.kumiho.ui.components.KumihoDropdownMenu
import dev.benyamin.kumiho.ui.components.KumihoEmptyState
import dev.benyamin.kumiho.ui.components.KumihoErrorState
import dev.benyamin.kumiho.ui.components.KumihoLoadingState
import dev.benyamin.kumiho.ui.components.KumihoTextField
import dev.benyamin.kumiho.ui.components.LocalShellInsets
import dev.benyamin.kumiho.ui.components.controlOutlineColor
import dev.benyamin.kumiho.ui.components.glassField
import dev.benyamin.kumiho.ui.components.glassPageColor
import dev.benyamin.kumiho.ui.components.glassToast
import dev.benyamin.kumiho.ui.components.insetBorderPath
import dev.benyamin.kumiho.ui.i18n.PersianFormat
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.ui.theme.PillShape
import java.time.Instant
import kotlinx.coroutines.delay

/** How long transient copy/clear confirmation stays before dismissing itself. */
private const val MESSAGE_TIMEOUT_MS = 4_000L

/** Test tags for the logs console. */
object LogsTags {
    const val SCREEN = "logs_screen"
    const val LIST = "logs_list"
    const val SEARCH = "logs_search"
    const val SEARCH_CLEAR = "logs_search_clear"
    const val FOLLOW = "logs_follow"
    const val CLEAR = "logs_clear"
    const val SHARE = "logs_share"
    const val HEALTH = "logs_health"
    const val HEALTH_ERRORS = "logs_health_errors"
    const val HEALTH_WARNINGS = "logs_health_warnings"
    const val HEALTH_ENTRIES = "logs_health_entries"
    const val PROBLEMS_ONLY = "logs_problems_only"
    const val FOLLOW_STATE = "logs_follow_state"
    const val LOADING = "logs_loading"
    const val ERROR = "logs_error"
    const val EMPTY = "logs_empty"
    const val MESSAGE = "logs_message"
    const val MESSAGE_DISMISS = "logs_message_dismiss"
    const val FILTER_PREFIX = "logs_filter_"
    const val LEVEL = "logs_level_trigger"
    const val SEARCH_TOGGLE = "logs_search_toggle"
    const val OVERFLOW = "logs_overflow"

    fun filter(level: LogFilterLevel): String = FILTER_PREFIX + level.name.lowercase()
    fun levelOption(level: LogFilterLevel): String = FILTER_PREFIX + "option_" + level.name.lowercase()
    fun copy(index: Int): String = "logs_copy_$index"
}

/** The production gateway over the already-bound engine client. */
class EngineLogsGateway(private val engine: EngineClient) : LogsGateway {
    override suspend fun subscribe(level: String?) = engine.logsSubscribe(level)

    override suspend fun snapshot(level: String?): List<LogEntry> = engine.logsSnapshot(level)

    override suspend fun unsubscribe() = engine.logsUnsubscribe()

    override suspend fun clear() = engine.logsClear()

    override val stream = engine.logs
}

/**
 * The Logs entry point. The console subscribes while it is visible and
 * unsubscribes when its composition is disposed; the engine snapshot opens the
 * screen with the retained ring, and the share sheet gets a private cache file
 * through a FileProvider URI.
 */
@Suppress("DEPRECATION") // LocalClipboardManager is the non-suspend API this screen needs.
@Composable
fun LogsRoute(
    container: AppContainer,
    modifier: Modifier = Modifier,
    content: @Composable (LogsUiState, LogsActions, String?) -> Unit = { state, actions, launchError ->
        LogsScreen(state = state, actions = actions, modifier = modifier, launchError = launchError)
    },
) {
    val coordinator = container.vpnServiceCoordinator
    val serviceState by coordinator.state.collectAsStateWithLifecycle()
    val engine by coordinator.engine.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val client = engine
    if (client == null) {
        LogsWaitingSurface(error = serviceState.error, modifier = modifier)
        return
    }

    val gateway = remember(client) { EngineLogsGateway(client) }
    val key = remember(client) { "logs-${System.identityHashCode(client)}" }
    val viewModel: LogsViewModel = viewModel(key = key) {
        LogsViewModel(gateway)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    DisposableEffect(viewModel) {
        viewModel.onVisible()
        onDispose { viewModel.onHidden() }
    }

    var launchError by remember { mutableStateOf<String?>(null) }
    val exportFailed = stringResource(R.string.logs_export_failed)
    val shareTitle = stringResource(R.string.logs_share_title)

    val actions = LogsActions(
        onLevelSelected = viewModel::setLevel,
        onSearchChange = viewModel::setSearch,
        onClearSearch = viewModel::clearSearch,
        onFollowChange = viewModel::setFollow,
        onClear = viewModel::clear,
        onCopyLine = { entry ->
            clipboard.setText(AnnotatedString(LogFormat.copyLine(entry)))
            viewModel.notifyCopied()
        },
        onShare = {
            try {
                val file = LogExporter.writeTo(
                    LogExporter.exportsDir(context.cacheDir),
                    state.entries,
                    Instant.now(),
                )
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.startActivity(Intent.createChooser(send, shareTitle))
                launchError = null
            } catch (error: RuntimeException) {
                launchError = error.message?.takeIf { it.isNotBlank() } ?: exportFailed
                viewModel.notifyExportFailed()
            }
        },
        onDismissMessage = {
            launchError = null
            viewModel.dismissMessage()
        },
        onRetry = viewModel::retry,
    )
    content(state, actions, launchError)
}

/** The stateless logs console. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogsScreen(
    state: LogsUiState,
    actions: LogsActions,
    modifier: Modifier = Modifier,
    launchError: String? = null,
) {
    val listState = rememberLazyListState()
    var levelMenuOpen by remember { mutableStateOf(false) }
    var overflowOpen by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(state.search.isNotEmpty()) }
    val searchFocus = remember { FocusRequester() }
    val latestActions = rememberUpdatedState(actions)
    val showSearch = searchOpen
    val message = logsMessageText(state.message)
    val transientFeedback = state.message == LogsMessage.CLEARED ||
        state.message == LogsMessage.COPIED
    val messageIsWarning = state.message == LogsMessage.CLEAR_FAILED ||
        state.message == LogsMessage.LOAD_FAILED ||
        state.message == LogsMessage.EXPORT_FAILED

    LaunchedEffect(state.search) {
        if (state.search.isNotEmpty()) searchOpen = true
    }
    LaunchedEffect(state.message, state.messageGeneration) {
        if (transientFeedback) {
            delay(MESSAGE_TIMEOUT_MS)
            actions.onDismissMessage()
        }
    }
    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            runCatching { searchFocus.requestFocus() }
        }
    }

    val headerItems = 2 + if (showSearch) 1 else 0
    LaunchedEffect(state.follow, state.entries.size) {
        if (!state.follow || state.entries.isEmpty() || showSearch || state.search.isNotEmpty()) {
            return@LaunchedEffect
        }
        val layout = listState.layoutInfo
        val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: return@LaunchedEffect
        if (lastVisible < layout.totalItemsCount - 2) return@LaunchedEffect
        listState.animateScrollToItem(headerItems + state.entries.lastIndex)
    }

    val insets = LocalShellInsets.current
    val entryCount = state.entries.size
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(LogsTags.SCREEN),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, _ ->
                        latestActions.value.onFollowChange(false)
                    }
                }
                .testTag(LogsTags.LIST),
            contentPadding = PaddingValues(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = insets.top + Dimens.Space4,
                bottom = insets.bottom + Dimens.Space4,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "toolbar") {
                LogsToolbar(
                    state = state,
                    actions = actions,
                    levelMenuOpen = levelMenuOpen,
                    onLevelMenuOpen = { levelMenuOpen = it },
                    overflowOpen = overflowOpen,
                    onOverflowOpen = { overflowOpen = it },
                    searchOpen = showSearch,
                    onSearchToggle = {
                        if (showSearch) {
                            searchOpen = false
                            if (state.search.isNotEmpty()) actions.onClearSearch()
                        } else {
                            searchOpen = true
                        }
                    },
                    modifier = Modifier.padding(bottom = Dimens.Space2),
                )
            }
            if (showSearch) {
                item(key = "search") {
                    KumihoTextField(
                        value = state.search,
                        onValueChange = actions.onSearchChange,
                        label = stringResource(R.string.logs_search_label),
                        singleLine = true,
                        trailingIcon = {
                            if (state.search.isNotEmpty()) {
                                TextButton(
                                    onClick = actions.onClearSearch,
                                    modifier = Modifier.testTag(LogsTags.SEARCH_CLEAR),
                                ) {
                                    Text(stringResource(R.string.logs_search_clear))
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocus)
                            .testTag(LogsTags.SEARCH)
                            .padding(bottom = Dimens.Space2),
                    )
                }
            }
            item(key = "health") {
                HealthLine(
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(LogsTags.HEALTH)
                        .padding(bottom = Dimens.Space2),
                )
            }
            when {
                state.loading && state.entries.isEmpty() -> item(key = "loading") {
                    KumihoLoadingState(
                        label = stringResource(R.string.logs_loading),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(LogsTags.LOADING),
                    )
                }
                state.error != null && state.entries.isEmpty() -> item(key = "error") {
                    KumihoErrorState(
                        message = state.error,
                        title = stringResource(R.string.logs_load_failed_title),
                        onRetry = actions.onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(LogsTags.ERROR),
                    )
                }
                state.isEmpty -> item(key = "empty") {
                    KumihoEmptyState(
                        title = stringResource(R.string.logs_empty_title),
                        message = if (state.search.isNotBlank()) {
                            stringResource(R.string.logs_no_match, state.search)
                        } else {
                            stringResource(R.string.logs_empty_message)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(LogsTags.EMPTY),
                    )
                }
                else -> {
                    itemsIndexed(
                        items = state.entries,
                        key = { index, entry -> "$index-${entry.time}-${entry.tag}" },
                    ) { index, entry ->
                        val first = index == 0
                        val last = index == entryCount - 1
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            LogRow(
                                entry = entry,
                                index = index,
                                onCopy = actions.onCopyLine,
                                modifier = Modifier.logConsoleRow(
                                    isFirst = first,
                                    isLast = last,
                                    drawDivider = !last,
                                ),
                            )
                        }
                    }
                    if (entryCount >= LogFilter.MAX_ENTRIES) {
                        item(key = "cap") {
                            Text(
                                text = stringResource(R.string.logs_cap, LogFilter.MAX_ENTRIES),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(Dimens.Space3),
                            )
                        }
                    }
                }
            }
        }

        if (message != null || launchError != null) {
            LogsBanner(
                title = message.orEmpty(),
                detail = launchError ?: state.error,
                warning = messageIsWarning,
                onDismiss = actions.onDismissMessage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = Dimens.ScreenPadding,
                        end = Dimens.ScreenPadding,
                        bottom = insets.bottom + Dimens.Space3,
                    ),
            )
        }
    }
}

@Composable
private fun LogsToolbar(
    state: LogsUiState,
    actions: LogsActions,
    levelMenuOpen: Boolean,
    onLevelMenuOpen: (Boolean) -> Unit,
    overflowOpen: Boolean,
    onOverflowOpen: (Boolean) -> Unit,
    searchOpen: Boolean,
    onSearchToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        // The left group flexes as one unit, so a long localized level label
        // ellipsizes instead of pushing the Follow pill or icon buttons out.
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Box(modifier = Modifier.weight(1f, fill = false)) {
                LevelTrigger(
                    label = stringResource(filterLabel(state.level)),
                    expanded = levelMenuOpen,
                    onClick = { onLevelMenuOpen(true) },
                )
                KumihoDropdownMenu(
                    expanded = levelMenuOpen,
                    onDismissRequest = { onLevelMenuOpen(false) },
                    modifier = Modifier.width(200.dp),
                ) {
                    LogFilterLevel.entries.forEach { level ->
                        val selected = level == state.level
                        Surface(
                            onClick = {
                                onLevelMenuOpen(false)
                                actions.onLevelSelected(level)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = Dimens.TouchTarget)
                                .testTag(LogsTags.levelOption(level)),
                            shape = RectangleShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = Dimens.Space3),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                            ) {
                                Text(
                                    text = stringResource(filterLabel(level)),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            FollowButton(state = state, actions = actions)
        }
        LogIconButton(
            imageVector = Icons.Filled.Search,
            contentDescription = stringResource(R.string.logs_search_label),
            onClick = onSearchToggle,
            tag = LogsTags.SEARCH_TOGGLE,
            active = searchOpen,
        )
        Box {
            LogIconButton(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.logs_more_actions),
                onClick = { onOverflowOpen(true) },
                tag = LogsTags.OVERFLOW,
            )
            KumihoDropdownMenu(
                expanded = overflowOpen,
                onDismissRequest = { onOverflowOpen(false) },
                modifier = Modifier.width(200.dp),
            ) {
                MenuAction(
                    label = stringResource(R.string.logs_share_title),
                    tag = LogsTags.SHARE,
                    enabled = state.health.entries > 0,
                    onClick = {
                        onOverflowOpen(false)
                        actions.onShare()
                    },
                )
                MenuAction(
                    label = stringResource(R.string.logs_clear_log),
                    tag = LogsTags.CLEAR,
                    enabled = !state.clearing,
                    onClick = {
                        onOverflowOpen(false)
                        actions.onClear()
                    },
                )
            }
        }
    }
}

@Composable
private fun LevelTrigger(
    label: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.small
    val outline = controlOutlineColor()
    val description = stringResource(R.string.logs_level_label)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
            .glassField(shape)
            .testTag(LogsTags.LEVEL)
            .semantics { contentDescription = "$description: $label" },
        shape = shape,
        border = BorderStroke(1.dp, if (expanded) MaterialTheme.colorScheme.primary else outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(start = 12.dp, end = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = Dimens.Space1)
                .size(18.dp),
        )
    }
}

@Composable
private fun LogIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String,
    active: Boolean = false,
) {
    val shape = MaterialTheme.shapes.small
    val outline = controlOutlineColor()
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .size(Dimens.TouchTarget)
            .glassField(shape)
            .testTag(tag),
        shape = shape,
        border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        ),
        contentPadding = PaddingValues(0.dp),
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun FollowButton(state: LogsUiState, actions: LogsActions) {
    val shape = PillShape
    val outline = controlOutlineColor()
    OutlinedButton(
        onClick = { actions.onFollowChange(!state.follow) },
        modifier = Modifier
            .heightIn(min = Dimens.TouchTarget)
            .then(if (state.follow) Modifier else Modifier.glassField(shape))
            .testTag(LogsTags.FOLLOW),
        shape = shape,
        border = BorderStroke(
            1.dp,
            if (state.follow) MaterialTheme.colorScheme.primary else outline,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (state.follow) {
                MaterialTheme.colorScheme.primary
            } else {
                Color.Transparent
            },
            contentColor = if (state.follow) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        ),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        if (state.follow) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_pause),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = stringResource(
                if (state.follow) R.string.logs_health_following else R.string.logs_health_paused,
            ),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier
                .padding(start = 6.dp)
                .testTag(LogsTags.FOLLOW_STATE),
        )
    }
}

@Composable
private fun MenuAction(
    label: String,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.TouchTarget)
            .testTag(tag),
        shape = RectangleShape,
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.Space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HealthLine(
    state: LogsUiState,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val errorUnit = pluralStringResource(
        R.plurals.logs_health_errors,
        state.health.errors,
        state.health.errors,
    )
    val warningUnit = pluralStringResource(
        R.plurals.logs_health_warnings,
        state.health.warnings,
        state.health.warnings,
    )
    val entryUnit = pluralStringResource(
        R.plurals.logs_health_entries,
        state.health.entries,
        state.health.entries,
    )
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = PersianFormat.formatNumber(state.health.errors.toLong(), language) + " " + errorUnit,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(LogsTags.HEALTH_ERRORS),
            )
            Text("·", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = PersianFormat.formatNumber(state.health.warnings.toLong(), language) + " " + warningUnit,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = LocalKumihoColors.current.warning,
                modifier = Modifier.testTag(LogsTags.HEALTH_WARNINGS),
            )
            Text("·", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = PersianFormat.formatNumber(state.health.entries.toLong(), language) + " " + entryUnit,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(LogsTags.HEALTH_ENTRIES),
        )
        state.health.latest?.let { latest ->
            Text(
                text = stringResource(R.string.logs_health_latest, LogFormat.clock(latest)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun filterLabel(level: LogFilterLevel): Int = when (level) {
    LogFilterLevel.ALL -> R.string.logs_filter_all
    LogFilterLevel.DEBUG -> R.string.logs_filter_debug
    LogFilterLevel.INFO -> R.string.logs_filter_info
    LogFilterLevel.WARN -> R.string.logs_filter_warn
    LogFilterLevel.ERROR -> R.string.logs_filter_error
}

/** One log line inside the solid rung-1 console; long messages wrap in place. */
@Composable
private fun LogRow(
    entry: LogEntry,
    index: Int,
    onCopy: (LogEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val copyLabel = stringResource(R.string.logs_copy)
    val levelColor = when (entry.level) {
        LogLevel.DEBUG, LogLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
        LogLevel.WARN -> LocalKumihoColors.current.warning
        LogLevel.ERROR -> LocalKumihoColors.current.loss
    }
    Column(
        modifier = modifier
            .clickable(
                role = Role.Button,
                onClickLabel = copyLabel,
                onClick = { onCopy(entry) },
            )
            .testTag(LogsTags.copy(index))
            .padding(horizontal = Dimens.Space3, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Text(
                text = LogFormat.clock(entry.time),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                when (entry.level) {
                    LogLevel.ERROR -> Icon(
                        painter = painterResource(R.drawable.ic_error_circle),
                        contentDescription = null,
                        tint = levelColor,
                        modifier = Modifier.size(12.dp),
                    )
                    LogLevel.WARN -> Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = levelColor,
                        modifier = Modifier.size(12.dp),
                    )
                    else -> Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = levelColor,
                        modifier = Modifier.size(12.dp),
                    )
                }
                Text(
                    text = entry.level.wire.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = levelColor,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = entry.tag,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = entry.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * One lazy row of the solid rung-1 console: the first and last rows carry the
 * rounded outline while the middle rows keep side hairlines and soft dividers,
 * so the whole page can scroll as one list without a nested scroller.
 */
@Composable
private fun Modifier.logConsoleRow(
    isFirst: Boolean,
    isLast: Boolean,
    drawDivider: Boolean,
): Modifier {
    val shape = when {
        isFirst && isLast -> MaterialTheme.shapes.medium
        isFirst -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
        isLast -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
        else -> RectangleShape
    }
    val fill = MaterialTheme.colorScheme.surfaceContainerLowest
    val border = MaterialTheme.colorScheme.outlineVariant
    val divider = LocalKumihoColors.current.outlineSoft
    return this
        .fillMaxWidth()
        .clip(shape)
        .background(fill)
        .drawWithCache {
            val stroke = 1.dp.toPx()
            val outlinePath = if (isFirst || isLast) {
                shape.insetBorderPath(
                    size = size,
                    layoutDirection = layoutDirection,
                    density = this,
                    inset = stroke / 2f,
                    includeTop = isFirst,
                    includeBottom = isLast,
                )
            } else {
                null
            }
            onDrawWithContent {
                drawContent()
                if (outlinePath != null) {
                    drawPath(outlinePath, border, style = Stroke(width = stroke))
                } else {
                    drawLine(border, Offset(stroke / 2f, 0f), Offset(stroke / 2f, size.height), stroke)
                    drawLine(
                        border,
                        Offset(size.width - stroke / 2f, 0f),
                        Offset(size.width - stroke / 2f, size.height),
                        stroke,
                    )
                }
                if (drawDivider) {
                    drawLine(
                        divider,
                        Offset(0f, size.height - stroke / 2f),
                        Offset(size.width, size.height - stroke / 2f),
                        stroke,
                    )
                }
            }
        }
}

@Composable
private fun LogsBanner(
    title: String,
    detail: String?,
    warning: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val role = if (warning) LocalKumihoColors.current.warning else MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .glassToast(role),
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(Dimens.Space3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            if (warning) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = role,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = role,
                    )
                }
                if (!detail.isNullOrBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(LogsTags.MESSAGE_DISMISS),
            ) {
                Text(stringResource(R.string.logs_dismiss))
            }
        }
    }
}

@Composable
private fun LogsWaitingSurface(error: String?, modifier: Modifier = Modifier) {
    val insets = LocalShellInsets.current
    Surface(modifier = modifier.fillMaxSize(), color = glassPageColor()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = insets.top, bottom = insets.bottom),
            contentAlignment = Alignment.Center,
        ) {
            if (error == null) {
                KumihoLoadingState(
                    label = stringResource(R.string.logs_loading),
                    modifier = Modifier.testTag(LogsTags.LOADING),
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
                        text = stringResource(R.string.logs_engine_unavailable_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.logs_engine_unavailable),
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

@Composable
internal fun logsMessageText(message: LogsMessage?): String? = when (message) {
    null -> null
    LogsMessage.CLEARED -> stringResource(R.string.logs_cleared)
    LogsMessage.COPIED -> stringResource(R.string.logs_copied)
    LogsMessage.CLEAR_FAILED -> stringResource(R.string.logs_clear_failed)
    LogsMessage.LOAD_FAILED -> stringResource(R.string.logs_load_failed_title)
    LogsMessage.EXPORT_FAILED -> stringResource(R.string.logs_export_failed)
}

/** The callbacks the stateless console needs. */
data class LogsActions(
    val onLevelSelected: (LogFilterLevel) -> Unit,
    val onSearchChange: (String) -> Unit,
    val onClearSearch: () -> Unit,
    val onFollowChange: (Boolean) -> Unit,
    val onClear: () -> Unit,
    val onCopyLine: (LogEntry) -> Unit,
    val onShare: () -> Unit,
    val onDismissMessage: () -> Unit,
    val onRetry: () -> Unit,
)
