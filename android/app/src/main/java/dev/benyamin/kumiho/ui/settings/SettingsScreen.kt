package dev.benyamin.kumiho.ui.settings

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.BuildConfig
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.data.AllowBypassState
import dev.benyamin.kumiho.data.BypassError
import dev.benyamin.kumiho.data.PaletteState
import dev.benyamin.kumiho.go.mobile.Mobile
import dev.benyamin.kumiho.permissions.PermissionController
import dev.benyamin.kumiho.ui.account.AccountSection
import dev.benyamin.kumiho.ui.account.AccountSectionDialogs
import dev.benyamin.kumiho.ui.account.AccountSectionUi
import dev.benyamin.kumiho.ui.account.AccountUiState
import dev.benyamin.kumiho.ui.account.rememberAccountSection
import dev.benyamin.kumiho.ui.components.GlassTier
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.components.KumihoErrorState
import dev.benyamin.kumiho.ui.components.KumihoLoadingState
import dev.benyamin.kumiho.ui.components.KumihoQuietButton
import dev.benyamin.kumiho.ui.components.KumihoSwitch
import dev.benyamin.kumiho.ui.components.KumihoTonalButton
import dev.benyamin.kumiho.ui.components.LocalShellInsets
import dev.benyamin.kumiho.ui.components.StatusTone
import dev.benyamin.kumiho.ui.components.glassNotice
import dev.benyamin.kumiho.ui.components.glassPageColor
import dev.benyamin.kumiho.ui.components.glassTier
import dev.benyamin.kumiho.ui.components.glassToast
import dev.benyamin.kumiho.ui.components.settingsGroupIcon
import dev.benyamin.kumiho.ui.shell.LocalShellTopBarController
import dev.benyamin.kumiho.ui.shell.ShellTopBarOverride
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoColors
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.ui.theme.LocalKumihoTvMode
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import dev.benyamin.kumiho.vpn.ServiceState
import dev.benyamin.kumiho.vpn.SplitMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Settings entry point. It waits for the app-scoped coordinator to start
 * the engine, then owns one rotation-safe [SettingsViewModel] keyed by that
 * engine, and reads the Android facts (theme, notifications, battery, OS VPN
 * policy) itself so the view model stays a plain JVM state machine.
 *
 * Every system-settings launch is caught: a missing activity can never crash
 * Settings, it becomes an inline message with a Dismiss.
 */
@Composable
fun SettingsRoute(
    container: AppContainer,
    modifier: Modifier = Modifier,
    content: @Composable (
        SettingsState,
        SettingsAppState,
        SettingsActions,
        AccountSectionUi,
    ) -> Unit = { state, appState, actions, account ->
        SettingsScreen(
            state = state,
            appState = appState,
            actions = actions,
            account = account,
            modifier = modifier,
        )
    },
    splitContent: @Composable (onBack: () -> Unit) -> Unit = { onBack ->
        SplitTunnelRoute(
            container = container,
            onBack = onBack,
            modifier = modifier,
            showHeader = LocalShellTopBarController.current == null,
        )
    },
) {
    val coordinator = container.vpnServiceCoordinator
    val serviceState by coordinator.state.collectAsStateWithLifecycle()
    val engine by coordinator.engine.collectAsStateWithLifecycle()
    val paletteState by container.themeRepository.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Re-entering Settings restarts a failed read; start() is idempotent.
    LaunchedEffect(Unit) { container.allowBypassRepository.start() }

    // Split tunneling is a nested page inside Settings: it keeps the shell's
    // single top bar and bottom navigation; inside the phone shell the top bar
    // is overridden to Back + Split tunneling and the screen omits its local
    // header. Rotation survives through rememberSaveable.
    var splitOpen by rememberSaveable { mutableStateOf(false) }
    val shellTopBar = LocalShellTopBarController.current
    val splitTitle = stringResource(R.string.settings_split_title)
    DisposableEffect(shellTopBar, splitOpen, splitTitle) {
        if (splitOpen && shellTopBar != null) {
            shellTopBar.set(
                ShellTopBarOverride(
                    title = splitTitle,
                    onBack = { splitOpen = false },
                ),
            )
        }
        onDispose {
            if (splitOpen) shellTopBar?.clear()
        }
    }
    if (splitOpen) {
        splitContent { splitOpen = false }
        return
    }

    val client = engine

    if (client == null) {
        SettingsWaitingSurface(error = serviceState.error, modifier = modifier)
        return
    }

    val gateway = remember(coordinator) { CoordinatorSettingsGateway(coordinator) }
    val engineVersion = remember(client) { Mobile.version() }
    val key = remember(client) { "settings-${System.identityHashCode(client)}" }
    val settingsViewModel: SettingsViewModel = viewModel(key = key) {
        SettingsViewModel(
            gateway = gateway,
            appVersion = BuildConfig.VERSION_NAME,
            engineVersion = engineVersion,
        )
    }
    val state by settingsViewModel.state.collectAsStateWithLifecycle()
    val updateState by container.updateManager.state.collectAsStateWithLifecycle()
    val languagePreference by container.languageRepository.preference.collectAsStateWithLifecycle()
    val effectiveLanguage by container.languageRepository.effective.collectAsStateWithLifecycle()
    val font by container.fontRepository.preference.collectAsStateWithLifecycle()
    val splitState by container.splitTunnelRepository.state.collectAsStateWithLifecycle()
    val bypassState by container.allowBypassRepository.state
        .collectAsStateWithLifecycle()
    val bypassReconnect = remember(serviceState, bypassState) {
        bypassReconnectRequired(serviceState, bypassState)
    }

    val colors = (paletteState as? PaletteState.Ready)?.colors
    val theme = colors?.theme ?: ThemeId.LIGHT
    val accent = colors?.accent ?: KumihoAccent.Default
    val glassEnabled by container.glassRepository.enabled.collectAsStateWithLifecycle()
    val previews by produceState(
        initialValue = PalettePreviews(),
        theme,
        accent,
    ) {
        value = withContext(Dispatchers.Default) {
            val themePreviews = ThemeId.entries.mapNotNull { candidate ->
                runCatching {
                    PaletteMapping.fromJson(
                        Mobile.palette(candidate.id, accent.id),
                        candidate,
                        accent,
                    )
                }.getOrNull()?.let { candidate to it }
            }.toMap()
            val accentPalettes = KumihoAccent.entries.mapNotNull { candidate ->
                runCatching {
                    PaletteMapping.fromJson(
                        Mobile.palette(theme.id, candidate.id),
                        theme,
                        candidate,
                    )
                }.getOrNull()?.let { candidate to it }
            }.toMap()
            PalettePreviews(themePreviews = themePreviews, accentPalettes = accentPalettes)
        }
    }

    var notificationsAllowed by remember {
        mutableStateOf(PermissionController.hasNotificationPermission(context))
    }
    var battery by remember { mutableStateOf(context.batteryOptimization()) }
    var launchError by remember { mutableStateOf<String?>(null) }

    // A return from any system settings page is a resume: re-read the facts the
    // user may have changed there, and ask the service for the fresh OS policy.
    LifecycleResumeEffect(coordinator, context) {
        coordinator.refreshPolicy()
        notificationsAllowed = PermissionController.hasNotificationPermission(context)
        battery = context.batteryOptimization()
        onPauseOrDispose { }
    }

    val launchFailed = stringResource(R.string.settings_launch_failed)
    val open: (Intent) -> Unit = { intent ->
        try {
            context.startActivity(intent)
        } catch (error: RuntimeException) {
            launchError = error.message?.takeIf { it.isNotBlank() } ?: launchFailed
        }
    }

    val appState = SettingsAppState(
        theme = theme,
        accent = accent,
        font = font,
        glassEnabled = glassEnabled ?: true,
        themePreviews = previews.themePreviews,
        accentPalettes = previews.accentPalettes,
        accentPreviews = previews.accentPalettes.mapValues { (_, palette) -> palette.primary },
        alwaysOn = serviceState.alwaysOn,
        lockdown = serviceState.lockdown,
        notificationsAllowed = notificationsAllowed,
        battery = battery,
        launchError = launchError,
        splitMode = splitState.settings.mode,
        splitAppCount = splitState.settings.packages.size,
        bypassEnabled = bypassState.enabled,
        bypassLoaded = !bypassState.loading,
        bypassNeedsReconnect = bypassReconnect,
        bypassError = bypassState.error,
        languagePreference = languagePreference,
        effectiveLanguage = effectiveLanguage,
    )
    val actions = SettingsActions(
        onToggleAdvanced = settingsViewModel::toggleAdvanced,
        onToggleGroup = settingsViewModel::toggleGroup,
        onToggle = settingsViewModel::toggle,
        onApply = settingsViewModel::apply,
        onReset = settingsViewModel::reset,
        onClearError = settingsViewModel::clearError,
        onRetryLoad = settingsViewModel::retryLoad,
        onRetryNotice = settingsViewModel::retryNotice,
        onDismissNotice = settingsViewModel::dismissNotice,
        onThemeSelected = container.themeRepository::setTheme,
        onAccentSelected = container.themeRepository::setAccent,
        onFontSelected = container.fontRepository::setFont,
        onGlassChanged = container.glassRepository::setEnabled,
        onCheckForUpdates = container.updateManager::check,
        onTestRelay = settingsViewModel::testRelay,
        onLanguageSelected = { value ->
            // The UI switches immediately; the engine write is confirmed by a
            // fresh snapshot and can be retried from the row on failure.
            container.languageRepository.setPreference(value)
            settingsViewModel.setLanguage(value)
        },
        onRetryLanguage = { settingsViewModel.setLanguage(languagePreference) },
        onOpenRelease = { url ->
            if (url.startsWith("https://")) {
                open(Intent(Intent.ACTION_VIEW, url.toUri()))
            }
        },
        onOpenNotificationSettings = {
            open(PermissionController.notificationSettingsIntent(context))
        },
        onOpenBatterySettings = {
            open(PermissionController.batterySettingsIntent())
        },
        onOpenVpnSettings = { open(PermissionController.vpnSettingsIntent()) },
        onDismissLaunchError = { launchError = null },
        onToggleBypass = container.allowBypassRepository::setEnabled,
        onOpenSplitTunneling = { splitOpen = true },
        onOpenGuide = container.guide::open,
        onInstallUpdate = container.updateManager::install,
    )
    val account = rememberAccountSection(container)
    content(state.copy(update = updateState), appState, actions, account)
}

/**
 * A live full tunnel built with a different allow-bypass value. Reuse the
 * split screen's full-tunnel states; proxy-only and idle sessions never warn.
 */
internal fun bypassReconnectRequired(
    state: ServiceState,
    bypass: AllowBypassState,
): Boolean = !bypass.loading &&
    bypass.enabled != bypass.applied &&
    splitReconnectRequired(state)

private fun Context.batteryOptimization(): BatteryOptimization {
    val power = getSystemService(Context.POWER_SERVICE) as? PowerManager
        ?: return BatteryOptimization.UNKNOWN
    val ignoring = power.isIgnoringBatteryOptimizations(packageName)
    val restricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        (getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isBackgroundRestricted
    } else {
        null
    }
    return batteryOptimizationState(ignoring, restricted)
}

/**
 * The stateless Settings screen: notices, a compact engine status when there is
 * no snapshot, then one grouped list. The Account group comes first and stays
 * usable without an engine snapshot; every engine key is reachable exactly
 * once, Advanced starts collapsed, and the kill-switch/autoconnect rows show
 * Android's own state.
 *
 * The app section, the Account group and those Android-owned rows do not read
 * the engine snapshot, so they stay usable while the engine settings load or
 * fail; only the engine groups wait for a snapshot. A Compose test renders it
 * from fake state and asserts callbacks instead.
 */
@Composable
fun SettingsScreen(
    state: SettingsState,
    appState: SettingsAppState,
    actions: SettingsActions,
    account: AccountSectionUi = AccountSectionUi(),
    modifier: Modifier = Modifier,
) {
    var editing by remember { mutableStateOf<SettingSpec?>(null) }
    val insets = LocalShellInsets.current
    val headerVisible = state.notice != null ||
        appState.launchError != null ||
        state.showLoading ||
        state.showError

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (headerVisible) Modifier.padding(top = insets.top) else Modifier)
            .testTag(SettingsTags.SCREEN),
    ) {
        state.notice?.let { notice ->
            NoticeBanner(
                notice = notice,
                onRetry = actions.onRetryNotice,
                onDismiss = actions.onDismissNotice,
                modifier = Modifier.padding(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = Dimens.Space3,
                ),
            )
        }
        appState.launchError?.let { detail ->
            LaunchErrorBanner(
                detail = detail,
                onDismiss = actions.onDismissLaunchError,
                modifier = Modifier.padding(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = Dimens.Space3,
                ),
            )
        }
        if (state.showLoading) {
            LoadingContent()
        }
        if (state.showError) {
            ErrorContent(
                error = state.loadError.orEmpty(),
                onRetry = actions.onRetryLoad,
            )
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            SettingsList(
                state = state,
                appState = appState,
                actions = actions,
                account = account,
                contentPadding = PaddingValues(
                    top = if (headerVisible) Dimens.Space4 else insets.top + Dimens.Space4,
                    bottom = insets.bottom + Dimens.Space6,
                ),
                onEdit = { spec ->
                    actions.onClearError(spec.key)
                    editing = spec
                },
            )
        }
    }

    AccountSectionDialogs(state = account.state, actions = account.actions)

    editing?.let { spec ->
        SettingEditorDialog(
            spec = spec,
            // A relay token is write-only: it is never read back into the editor.
            initialValue = if (spec.kind == SettingKind.SECRET) "" else state.valueOf(spec.key),
            locked = state.applying,
            onApply = { value ->
                actions.onApply(spec.key, value)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

// ---- the list ------------------------------------------------------------

@Composable
private fun SettingsList(
    state: SettingsState,
    appState: SettingsAppState,
    actions: SettingsActions,
    account: AccountSectionUi,
    contentPadding: PaddingValues,
    onEdit: (SettingSpec) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(SettingsTags.LIST),
        contentPadding = contentPadding,
    ) {
        item(key = "account_section") {
            val expanded = state.isGroupExpanded(SettingsGroup.ACCOUNT)
            SettingsSection(
                tag = SettingsTags.GROUP_ACCOUNT,
                titleRes = R.string.settings_group_account,
                expanded = expanded,
                summary = accountSummary(account.state),
                toggleTag = SettingsTags.groupToggle(SettingsGroup.ACCOUNT),
                summaryTag = SettingsTags.groupSummary(SettingsGroup.ACCOUNT),
                onToggle = { actions.onToggleGroup(SettingsGroup.ACCOUNT) },
            ) {
                SettingsCard {
                    AccountSection(
                        state = account.state,
                        actions = account.actions,
                        modifier = Modifier.padding(
                            start = Dimens.Space4,
                            end = Dimens.Space4,
                            top = Dimens.Space3,
                            bottom = Dimens.Space4,
                        ),
                    )
                }
            }
        }
        item(key = "appearance_section") {
            val expanded = state.isGroupExpanded(SettingsGroup.APPEARANCE)
            SettingsSection(
                tag = SettingsTags.GROUP_APPEARANCE,
                titleRes = R.string.settings_appearance_title,
                expanded = expanded,
                summary = groupSummary(SettingsGroup.APPEARANCE, state, appState),
                toggleTag = SettingsTags.groupToggle(SettingsGroup.APPEARANCE),
                summaryTag = SettingsTags.groupSummary(SettingsGroup.APPEARANCE),
                onToggle = { actions.onToggleGroup(SettingsGroup.APPEARANCE) },
            ) {
                AppearanceSettings(state = appState, actions = actions)
            }
        }
        item(key = "app_section") {
            val expanded = state.isGroupExpanded(SettingsGroup.APP)
            SettingsSection(
                tag = SettingsTags.GROUP_APP,
                titleRes = R.string.settings_group_app,
                expanded = expanded,
                summary = groupSummary(SettingsGroup.APP, state, appState),
                toggleTag = SettingsTags.groupToggle(SettingsGroup.APP),
                summaryTag = SettingsTags.groupSummary(SettingsGroup.APP),
                onToggle = { actions.onToggleGroup(SettingsGroup.APP) },
            ) {
                SettingsCard {
                    LanguageSetting(
                        preference = appState.languagePreference,
                        effective = appState.effectiveLanguage,
                        applying = state.applyingKey == "language",
                        rawError = state.errorFor("language")?.text,
                        onSelected = actions.onLanguageSelected,
                        onRetry = actions.onRetryLanguage,
                    )
                }
                SettingsCard { VersionBlock(state) }
                SettingsCard { UpdateBlock(state, actions) }
                SettingsCard {
                    NotificationStateRow(
                        allowed = appState.notificationsAllowed,
                        onOpenSettings = actions.onOpenNotificationSettings,
                    )
                }
                SettingsCard {
                    BatteryStateRow(
                        state = appState.battery,
                        onOpenSettings = actions.onOpenBatterySettings,
                    )
                }
                SettingsCard {
                    AlwaysOnStateRow(
                        alwaysOn = appState.alwaysOn,
                        onOpenSettings = actions.onOpenVpnSettings,
                    )
                }
                // App-level and deliberately outside the engine snapshot: the split
                // selection and the allow-bypass choice live in DataStore and stay
                // reachable while engine settings load or fail.
                SettingsCard {
                    SplitTunnelRow(
                        appState = appState,
                        onClick = actions.onOpenSplitTunneling,
                    )
                }
                SettingsCard {
                    BypassSettingRow(
                        appState = appState,
                        onToggle = actions.onToggleBypass,
                    )
                }
            }
        }

        if (state.hasSnapshot) {
            item(key = "connection_section") {
                val expanded = state.isGroupExpanded(SettingsGroup.CONNECTION)
                SettingsSection(
                    tag = SettingsTags.GROUP_CONNECTION,
                    titleRes = R.string.settings_group_connection,
                    expanded = expanded,
                    summary = groupSummary(SettingsGroup.CONNECTION, state, appState),
                    toggleTag = SettingsTags.groupToggle(SettingsGroup.CONNECTION),
                    summaryTag = SettingsTags.groupSummary(SettingsGroup.CONNECTION),
                    onToggle = { actions.onToggleGroup(SettingsGroup.CONNECTION) },
                ) {
                    if (expanded) {
                        SettingsCatalog.specsIn(SettingsGroup.CONNECTION).forEach { spec ->
                            SettingsCard {
                                EngineRow(
                                    spec = spec,
                                    state = state,
                                    actions = actions,
                                    onEdit = onEdit,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "region_section") {
                val expanded = state.isGroupExpanded(SettingsGroup.REGION)
                SettingsSection(
                    tag = SettingsTags.GROUP_REGION,
                    titleRes = R.string.settings_group_region,
                    expanded = expanded,
                    summary = groupSummary(SettingsGroup.REGION, state, appState),
                    toggleTag = SettingsTags.groupToggle(SettingsGroup.REGION),
                    summaryTag = SettingsTags.groupSummary(SettingsGroup.REGION),
                    onToggle = { actions.onToggleGroup(SettingsGroup.REGION) },
                ) {
                    if (expanded) {
                        SettingsCard { GuideActionRow(onOpen = actions.onOpenGuide) }
                        SettingsCatalog.specsIn(SettingsGroup.REGION).forEach { spec ->
                            SettingsCard {
                                RegionRow(
                                    spec = spec,
                                    state = state,
                                    actions = actions,
                                    onEdit = onEdit,
                                    onReset = {
                                        actions.onClearError(spec.key)
                                        actions.onReset(spec.key)
                                    },
                                    onTestRelay = actions.onTestRelay,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "android_section") {
            val expanded = state.isGroupExpanded(SettingsGroup.ANDROID_VPN)
            SettingsSection(
                tag = SettingsTags.GROUP_ANDROID_VPN,
                titleRes = R.string.settings_group_android_vpn,
                expanded = expanded,
                summary = groupSummary(SettingsGroup.ANDROID_VPN, state, appState),
                toggleTag = SettingsTags.groupToggle(SettingsGroup.ANDROID_VPN),
                summaryTag = SettingsTags.groupSummary(SettingsGroup.ANDROID_VPN),
                onToggle = { actions.onToggleGroup(SettingsGroup.ANDROID_VPN) },
            ) {
                if (expanded) {
                    Text(
                        text = stringResource(R.string.settings_android_vpn_explanation),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.ScreenPadding)
                            .testTag(SettingsTags.VPN_EXPLANATION),
                    )
                    SettingsCatalog.specsIn(SettingsGroup.ANDROID_VPN).forEach { spec ->
                        SettingsCard {
                            AndroidVpnRow(spec = spec, appState = appState, actions = actions)
                        }
                    }
                }
            }
        }

        if (state.hasSnapshot) {
            item(key = "advanced_section") {
                val expanded = state.isGroupExpanded(SettingsGroup.ADVANCED)
                SettingsSection(
                    tag = SettingsTags.GROUP_ADVANCED,
                    titleRes = R.string.settings_group_advanced,
                    expanded = expanded,
                    summary = groupSummary(SettingsGroup.ADVANCED, state, appState),
                    toggleTag = SettingsTags.ADVANCED_TOGGLE,
                    summaryTag = SettingsTags.groupSummary(SettingsGroup.ADVANCED),
                    onToggle = { actions.onToggleAdvanced() },
                ) {
                    if (expanded) {
                        SettingsCatalog.specsIn(SettingsGroup.ADVANCED).forEach { spec ->
                            SettingsCard {
                                EngineRow(
                                    spec = spec,
                                    state = state,
                                    actions = actions,
                                    onEdit = onEdit,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One collapsible Settings section: the header sits directly on the quiet
 * field (56dp tap row, icon, title, summary and chevron), and when expanded
 * its rows become separate glass-sub cards below it with the theme cards'
 * spacing. The header is the collapse toggle.
 */
@Composable
private fun SettingsSection(
    tag: String,
    titleRes: Int,
    expanded: Boolean,
    summary: String? = null,
    toggleTag: String,
    summaryTag: String? = null,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Dimens.Space1),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.ScreenPadding)
                .defaultMinSize(minHeight = Dimens.RowHeight)
                .clickable(role = Role.Button, onClick = onToggle)
                .testTag(toggleTag)
                .padding(horizontal = 2.dp, vertical = Dimens.Space1),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            Icon(
                painter = sectionIcon(tag),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .semantics { heading() }
                        .testTag(tag),
                )
                if (!summary.isNullOrBlank()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (summaryTag != null) {
                            Modifier.testTag(summaryTag)
                        } else {
                            Modifier
                        },
                    )
                }
            }
            Icon(
                imageVector = if (expanded) {
                    Icons.Filled.KeyboardArrowDown
                } else {
                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                },
                contentDescription = stringResource(
                    if (expanded) R.string.settings_collapse else R.string.settings_expand,
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.Space2, bottom = Dimens.Space1),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space3),
                content = content,
            )
        }
    }
}

/**
 * One setting's separated card inside an expanded section: the same
 * glass-sub surface, 12dp radius and outline as the theme cards, inset by the
 * screen gutter. Rows keep their own inner padding.
 */
@Composable
private fun SettingsCard(
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding)
            .glassTier(GlassTier.Sub, MaterialTheme.shapes.medium),
        content = content,
    )
}

@Composable
private fun sectionIcon(tag: String) = if (tag == SettingsTags.GROUP_APP) {
    painterResource(R.drawable.ic_sliders)
} else {
    settingsGroupIcon(tag)
}

/**
 * The Split tunneling shortcut: mode and app count at a glance, and a chevron
 * that opens the nested screen. It is App-level state from DataStore, so it
 * renders even while the engine snapshot is loading or missing.
 */
@Composable
private fun SplitTunnelRow(
    appState: SettingsAppState,
    onClick: (() -> Unit)?,
) {
    val summary = when (appState.splitMode) {
        SplitMode.OFF -> stringResource(R.string.settings_split_summary_off)
        SplitMode.EXCLUDE -> pluralStringResource(
            R.plurals.settings_split_summary_exclude,
            appState.splitAppCount,
            appState.splitAppCount,
        )
        SplitMode.INCLUDE -> pluralStringResource(
            R.plurals.settings_split_summary_include,
            appState.splitAppCount,
            appState.splitAppCount,
        )
    }
    Surface(color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Dimens.TouchTarget)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .testTag(SettingsTags.SPLIT_ROW)
                .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_split_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(SettingsTags.SPLIT_SUMMARY),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * The app-owned allow-bypass choice. It renders from DataStore state, not the
 * engine snapshot, so it stays usable while engine settings load or fail.
 *
 * The On/Off word stays visible in every state; the warnings and the error are
 * words with an icon, never colour alone.
 */
@Composable
private fun BypassSettingRow(
    appState: SettingsAppState,
    onToggle: (Boolean) -> Unit,
) {
    val title = stringResource(R.string.settings_bypass_title)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SettingsTags.BYPASS_ROW)
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space2),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.settings_bypass_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(
                    if (appState.bypassEnabled) R.string.settings_on else R.string.settings_off,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(SettingsTags.BYPASS_VALUE),
            )
            KumihoSwitch(
                checked = appState.bypassEnabled,
                onCheckedChange = onToggle,
                enabled = appState.bypassLoaded,
                modifier = Modifier
                    .testTag(SettingsTags.BYPASS_SWITCH)
                    .semantics { contentDescription = title },
            )
        }
        if (appState.bypassNeedsReconnect) {
            BypassNotice(
                text = stringResource(R.string.settings_bypass_reconnect),
                tint = MaterialTheme.colorScheme.primary,
                icon = Icons.Filled.Info,
                tag = SettingsTags.BYPASS_RECONNECT,
            )
        }
        if (appState.lockdown) {
            BypassNotice(
                text = stringResource(R.string.settings_bypass_lockdown),
                tint = LocalKumihoColors.current.warning,
                icon = Icons.Filled.Warning,
                tag = SettingsTags.BYPASS_LOCKDOWN,
            )
        }
        appState.bypassError?.let { error ->
            BypassNotice(
                text = stringResource(
                    when (error) {
                        BypassError.LOAD -> R.string.settings_bypass_load_failed
                        BypassError.SAVE -> R.string.settings_bypass_save_failed
                    },
                ),
                tint = LocalKumihoColors.current.loss,
                icon = Icons.Filled.Warning,
                tag = SettingsTags.BYPASS_ERROR,
            )
        }
    }
}

/** One fixed warning or error line under the allow-bypass row. */
@Composable
private fun BypassNotice(
    text: String,
    tint: Color,
    icon: ImageVector,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Dimens.Space1)
            .testTag(tag),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun GroupHeader(
    titleRes: Int,
    tag: String,
    expanded: Boolean? = null,
    summary: String? = null,
    toggleTag: String? = null,
    summaryTag: String? = null,
    onToggle: (() -> Unit)? = null,
) {
    val clickableModifier = if (onToggle != null) {
        Modifier
            .defaultMinSize(minHeight = Dimens.TouchTarget)
            .clickable(role = Role.Button, onClick = onToggle)
            .then(if (toggleTag != null) Modifier.testTag(toggleTag) else Modifier)
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickableModifier)
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        Icon(
            painter = settingsGroupIcon(tag),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .semantics { heading() }
                    .testTag(tag),
            )
            if (!summary.isNullOrBlank()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (summaryTag != null) Modifier.testTag(summaryTag) else Modifier,
                )
            }
        }
        if (onToggle != null) {
            Icon(
                imageVector = if (expanded == true) {
                    Icons.Filled.KeyboardArrowDown
                } else {
                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                },
                contentDescription = stringResource(
                    if (expanded == true) R.string.settings_collapse else R.string.settings_expand,
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun accountSummary(state: AccountUiState): String {
    val active = state.activeAccount ?: state.accounts?.accounts?.firstOrNull()
    val email = active?.email?.takeIf { it.isNotBlank() }
        ?: active?.label?.takeIf { it.isNotBlank() }
        ?: state.account?.email?.takeIf { it.isNotBlank() }
    return email ?: when {
        state.loading && state.account == null && state.accounts == null ->
            stringResource(R.string.account_loading)
        state.signedIn || state.hasAccounts ->
            stringResource(R.string.settings_group_summary_account_signed_in)
        else -> stringResource(R.string.account_signed_out_title)
    }
}

/** One group's one-line live summary; null hides the line. */
@Composable
private fun groupSummary(
    group: SettingsGroup,
    state: SettingsState,
    appState: SettingsAppState,
): String? = when (group) {
    SettingsGroup.APP -> {
        val update = state.update
        val version = state.appVersion.ifBlank { state.engineVersion }
        when {
            update is UpdateState.Available ->
                stringResource(R.string.settings_group_summary_update, update.version)
            version.isNotBlank() -> stringResource(R.string.settings_group_summary_app, version)
            else -> null
        }
    }
    SettingsGroup.ACCOUNT -> null
    SettingsGroup.APPEARANCE -> if (LocalKumihoTvMode.current) {
        stringResource(
            R.string.settings_group_summary_appearance_tv,
            themeLabel(appState.theme),
            accentLabel(appState.accent),
        )
    } else {
        stringResource(
            R.string.settings_group_summary_appearance,
            themeLabel(appState.theme),
            accentLabel(appState.accent),
            onOffWord(appState.glassEnabled),
        )
    }
    SettingsGroup.CONNECTION -> state.snapshot?.let {
        stringResource(
            R.string.settings_group_summary_connection,
            onOffWord(it.killSwitchEffective),
            onOffWord(it.autoconnectEffective),
        )
    }
    SettingsGroup.REGION -> state.snapshot?.let {
        val relay = !it.relayUrl.isNullOrBlank() || it.relayTokenSet
        stringResource(
            R.string.settings_group_summary_region,
            stringResource(
                if (relay) {
                    R.string.settings_summary_configured
                } else {
                    R.string.settings_summary_not_configured
                },
            ),
            onOffWord(it.allowLocked),
        )
    }
    SettingsGroup.ANDROID_VPN -> stringResource(
        R.string.settings_group_summary_android,
        onOffWord(appState.alwaysOn),
        onOffWord(appState.lockdown),
    )
    SettingsGroup.ADVANCED -> stringResource(R.string.settings_advanced_hint)
}

@Composable
private fun onOffWord(value: Boolean): String = stringResource(
    if (value) R.string.settings_on else R.string.settings_off,
)

@Composable
private fun EngineRow(
    spec: SettingSpec,
    state: SettingsState,
    actions: SettingsActions,
    onEdit: (SettingSpec) -> Unit,
) {
    val dependencyOff = spec.dependsOn?.let { state.valueOf(it) != "on" } ?: false
    EngineSettingRow(
        spec = spec,
        value = state.valueOf(spec.key),
        overridden = state.isOverridden(spec.key),
        locked = state.applying,
        applying = state.applyingKey == spec.key,
        error = state.errorFor(spec.key),
        enabled = !dependencyOff,
        onToggle = { checked ->
            actions.onClearError(spec.key)
            actions.onToggle(spec.key, checked)
        },
        onEdit = { onEdit(spec) },
        onReset = {
            actions.onClearError(spec.key)
            actions.onReset(spec.key)
        },
    )
}

/** The Region group's guide entry: the same screen the first run opens. */
@Composable
private fun GuideActionRow(onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space2)
            .testTag(SettingsTags.REGION_GUIDE),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_label_blocked_region),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_hint_blocked_region),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        KumihoTonalButton(
            onClick = onOpen,
            modifier = Modifier.heightIn(min = Dimens.TouchTarget),
        ) {
            Text(stringResource(R.string.settings_open_guide))
        }
    }
}

@Composable
private fun RegionRow(    spec: SettingSpec,
    state: SettingsState,
    actions: SettingsActions,
    onEdit: (SettingSpec) -> Unit,
    onReset: () -> Unit,
    onTestRelay: () -> Unit,
) {
    when (spec.kind) {
        SettingKind.SECRET -> SecretRelayRow(
            spec = spec,
            state = state,
            onEdit = { onEdit(spec) },
            onReset = onReset,
        )
        SettingKind.ACTION -> RelayTestRow(
            spec = spec,
            state = state,
            onTest = onTestRelay,
        )
        else -> EngineRow(spec = spec, state = state, actions = actions, onEdit = onEdit)
    }
}

/**
 * The write-only relay token row. The stored value is never shown; Set opens
 * the editor, Replace appears once a token exists, and Clear drops it.
 */
@Composable
private fun SecretRelayRow(
    spec: SettingSpec,
    state: SettingsState,
    onEdit: () -> Unit,
    onReset: () -> Unit,
) {
    val set = state.valueOf(spec.key).isNotBlank()
    val applying = state.applyingKey == spec.key
    val error = state.errorFor(spec.key)
    Surface(
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SettingsTags.row(spec.key)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space2),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Dimens.TouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space1),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(spec.labelRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(spec.hintRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (applying) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(18.dp)
                            .testTag(SettingsTags.value(spec.key)),
                        strokeWidth = 2.dp,
                    )
                }
            }
            if (!applying) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Dimens.Space2),
                    horizontalArrangement = Arrangement.spacedBy(
                        Dimens.Space2,
                        Alignment.End,
                    ),
                ) {
                    if (set) {
                        KumihoTonalButton(
                            onClick = onReset,
                            enabled = !state.applying,
                            modifier = Modifier
                                .heightIn(min = Dimens.TouchTarget)
                                .testTag(SettingsTags.RELAY_TOKEN_CLEAR),
                        ) {
                            Text(stringResource(R.string.settings_clear))
                        }
                    }
                    KumihoTonalButton(
                        onClick = onEdit,
                        enabled = !state.applying,
                        modifier = Modifier
                            .heightIn(min = Dimens.TouchTarget)
                            .testTag(SettingsTags.RELAY_TOKEN_SET),
                    ) {
                        Text(
                            stringResource(
                                if (set) {
                                    R.string.settings_relay_token_replace_action
                                } else {
                                    R.string.settings_relay_token_set_action
                                },
                            ),
                        )
                    }
                }
            }
            if (error != null) {
                Text(
                    text = if (error.validation != null) {
                        settingValidationText(error.validation)
                    } else {
                        error.text ?: stringResource(R.string.settings_validation_apply_failed)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalKumihoColors.current.loss,
                    modifier = Modifier.testTag(SettingsTags.error(spec.key)),
                )
            }
        }
    }
}

/** The Test relay action and its inline result; never a setting write. */
@Composable
private fun RelayTestRow(
    spec: SettingSpec,
    state: SettingsState,
    onTest: () -> Unit,
) {
    val running = state.relayTest is RelayTestState.Running
    Surface(
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SettingsTags.row(spec.key)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space2),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Dimens.TouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(spec.labelRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(spec.hintRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                KumihoTonalButton(
                    onClick = onTest,
                    enabled = !running,
                    modifier = Modifier
                        .heightIn(min = Dimens.TouchTarget)
                        .testTag(SettingsTags.RELAY_TEST),
                ) {
                    if (running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(stringResource(R.string.settings_relay_test_action))
                    }
                }
            }
            relayTestText(state.relayTest)?.let { result ->
                Text(
                    text = result,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (state.relayTest) {
                        is RelayTestState.Rejected, is RelayTestState.Unreachable ->
                            LocalKumihoColors.current.loss
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .padding(top = Dimens.Space1)
                        .testTag(SettingsTags.RELAY_RESULT),
                )
            }
        }
    }
}

@Composable
private fun relayTestText(result: RelayTestState): String? = when (result) {
    RelayTestState.Idle -> null
    RelayTestState.Running -> stringResource(R.string.settings_relay_testing)
    is RelayTestState.Ok -> result.latencyMs?.let { latency ->
        stringResource(R.string.settings_relay_ok_latency, latency)
    } ?: stringResource(R.string.settings_relay_ok)
    RelayTestState.Rejected -> stringResource(R.string.settings_relay_rejected)
    is RelayTestState.Unreachable -> if (result.detail.isBlank()) {
        stringResource(R.string.settings_relay_unreachable)
    } else {
        stringResource(R.string.settings_relay_unreachable_detail, result.detail)
    }
}

/**
 * A read-only Android VPN row. The value is Always-on/lockdown from the OS, not
 * the engine's `kill_switch`/`autoconnect`; the action opens Android's VPN
 * settings, where those flags actually live.
 */
@Composable
private fun AndroidVpnRow(
    spec: SettingSpec,
    appState: SettingsAppState,
    actions: SettingsActions,
) {
    val labelRes = when (spec.key) {
        "kill_switch" -> killSwitchDisplay(appState.alwaysOn, appState.lockdown).labelRes
        else -> autoconnectDisplay(appState.alwaysOn).labelRes
    }
    AndroidStateRow(
        titleRes = spec.labelRes,
        hintRes = spec.hintRes,
        value = stringResource(labelRes),
        valueTag = SettingsTags.value(spec.key),
        actionLabelRes = R.string.settings_open_vpn_settings,
        actionTag = SettingsTags.vpnSettings(spec.key),
        onAction = actions.onOpenVpnSettings,
        modifier = Modifier.testTag(SettingsTags.row(spec.key)),
        tone = if (spec.key == "kill_switch" && appState.lockdown) {
            StatusTone.Warning
        } else {
            StatusTone.Neutral
        },
    )
}

// ---- app blocks ----------------------------------------------------------

@Composable
private fun VersionBlock(state: SettingsState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space2),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        Text(
            text = stringResource(R.string.settings_version_title),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.settings_version_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.settings_version_app, state.appVersion),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag(SettingsTags.VERSION_APP),
        )
        Text(
            text = stringResource(R.string.settings_version_engine, state.engineVersion),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(SettingsTags.VERSION_ENGINE),
        )
    }
}

/**
 * The shared update state. The launch prompt lives at the app root; this block
 * starts a manual check, offers a consented install and keeps the release page
 * as the fallback when no APK asset is published.
 */
@Composable
private fun UpdateBlock(state: SettingsState, actions: SettingsActions) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space2),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
        ) {
            Text(
                text = stringResource(R.string.settings_update_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_update_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            KumihoTonalButton(
                onClick = actions.onCheckForUpdates,
                enabled = state.update !is UpdateState.Checking,
                modifier = Modifier
                    .heightIn(min = Dimens.TouchTarget)
                    .testTag(SettingsTags.UPDATE_CHECK),
            ) {
                Text(stringResource(R.string.settings_update_check))
            }
        }
        when (val update = state.update) {
            UpdateState.Idle -> Unit
            UpdateState.Checking -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.settings_update_checking),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(SettingsTags.UPDATE_STATUS),
                )
            }
            UpdateState.UpToDate -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = LocalKumihoColors.current.profit,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.settings_update_up_to_date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(SettingsTags.UPDATE_STATUS),
                )
            }
            is UpdateState.Available -> Column(
                verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
            ) {
                Text(
                    text = stringResource(R.string.settings_update_available, update.version),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(SettingsTags.UPDATE_STATUS),
                )
                update.installError?.let { failure ->
                    Text(
                        text = updateFailureText(failure),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalKumihoColors.current.loss,
                    )
                }
                if (update.installable) {
                    Button(
                        onClick = actions.onInstallUpdate,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .heightIn(min = Dimens.TouchTarget)
                            .testTag(SettingsTags.UPDATE_INSTALL),
                    ) {
                        Text(stringResource(R.string.settings_update_install))
                    }
                }
                KumihoTonalButton(
                    onClick = { actions.onOpenRelease(update.url) },
                    modifier = Modifier
                        .heightIn(min = Dimens.TouchTarget)
                        .testTag(SettingsTags.UPDATE_OPEN),
                ) {
                    Text(
                        stringResource(
                            if (update.installable) {
                                R.string.settings_update_release
                            } else {
                                R.string.settings_update_open
                            },
                        ),
                    )
                }
            }
            is UpdateState.Downloading -> Text(
                text = stringResource(R.string.settings_update_downloading, update.progress),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(SettingsTags.UPDATE_STATUS),
            )
            is UpdateState.ReadyToInstall -> Column(
                verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
            ) {
                Text(
                    text = stringResource(R.string.settings_update_ready),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(SettingsTags.UPDATE_STATUS),
                )
                Button(
                    onClick = actions.onInstallUpdate,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .heightIn(min = Dimens.TouchTarget)
                        .testTag(SettingsTags.UPDATE_INSTALL),
                ) {
                    Text(stringResource(R.string.settings_update_install_ready))
                }
            }
            is UpdateState.Installing -> Text(
                text = stringResource(R.string.settings_update_installing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(SettingsTags.UPDATE_STATUS),
            )
            is UpdateState.Installed -> Text(
                text = stringResource(R.string.settings_update_installed, update.version),
                style = MaterialTheme.typography.bodyMedium,
                color = LocalKumihoColors.current.profit,
                modifier = Modifier.testTag(SettingsTags.UPDATE_STATUS),
            )
            is UpdateState.Failed -> Column(
                verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
            ) {
                Text(
                    text = stringResource(R.string.settings_update_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalKumihoColors.current.loss,
                    modifier = Modifier.testTag(SettingsTags.UPDATE_STATUS),
                )
                Text(
                    text = updateFailureText(update.failure),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                KumihoTonalButton(
                    onClick = actions.onCheckForUpdates,
                    modifier = Modifier
                        .heightIn(min = Dimens.TouchTarget)
                        .testTag(SettingsTags.UPDATE_RETRY),
                ) {
                    Text(stringResource(R.string.settings_update_retry))
                }
            }
        }
    }
}

// ---- banners and content states -----------------------------------------

/** The one refresh notice, its words and its one retry. */
@Composable
private fun NoticeBanner(
    notice: SettingsNotice,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = when (notice.tone) {
        SettingsNoticeTone.WARNING -> LocalKumihoColors.current.warning
        SettingsNoticeTone.ERROR -> LocalKumihoColors.current.loss
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(SettingsTags.NOTICE)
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
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(noticeMessage(notice.message)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (notice.detail.isNotBlank()) {
                        Text(
                            text = notice.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2, Alignment.End),
            ) {
                if (notice.retry) {
                    KumihoTonalButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = Dimens.TouchTarget)
                            .testTag(SettingsTags.NOTICE_RETRY),
                    ) {
                        Text(stringResource(R.string.settings_retry))
                    }
                }
                KumihoQuietButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = Dimens.TouchTarget)
                        .testTag(SettingsTags.NOTICE_DISMISS),
                ) {
                    Text(stringResource(R.string.settings_dismiss))
                }
            }
        }
    }
}

/** A failed system-settings launch, shown inline instead of crashing. */
@Composable
private fun LaunchErrorBanner(
    detail: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = LocalKumihoColors.current.loss
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(SettingsTags.LAUNCH_ERROR)
            .glassToast(tint),
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
    ) {
        Column(modifier = Modifier.padding(Dimens.Space3)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_launch_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            KumihoQuietButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = Dimens.TouchTarget)
                    .testTag(SettingsTags.LAUNCH_ERROR_DISMISS),
            ) {
                Text(stringResource(R.string.settings_launch_failed_dismiss))
            }
        }
    }
}

private fun noticeMessage(message: SettingsMessage): Int = when (message) {
    SettingsMessage.REFRESH_FAILED -> R.string.settings_message_refresh_failed
    SettingsMessage.REFRESH_AFTER_SAVE_FAILED -> R.string.settings_message_refresh_after_save_failed
}
@Composable
private fun LoadingContent() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space3),
        contentAlignment = Alignment.Center,
    ) {
        KumihoLoadingState(
            label = stringResource(R.string.settings_loading),
            modifier = Modifier.testTag(SettingsTags.LOADING),
        )
    }
}

@Composable
private fun ErrorContent(error: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space3),
        contentAlignment = Alignment.TopCenter,
    ) {
        KumihoErrorState(
            title = stringResource(R.string.settings_load_failed_title),
            message = error,
            onRetry = onRetry,
            modifier = Modifier.testTag(SettingsTags.ERROR),
        )
    }
}

/** Themed loading while the service binds, or the engine error it reported. */
@Composable
private fun SettingsWaitingSurface(error: String?, modifier: Modifier = Modifier) {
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
                    label = stringResource(R.string.settings_loading),
                    modifier = Modifier.testTag(SettingsTags.LOADING),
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
                        text = stringResource(R.string.settings_engine_unavailable_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_engine_unavailable),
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

/** The two palette projections the appearance cards draw. */
private data class PalettePreviews(
    val themePreviews: Map<ThemeId, KumihoColors> = emptyMap(),
    val accentPalettes: Map<KumihoAccent, KumihoColors> = emptyMap(),
)
