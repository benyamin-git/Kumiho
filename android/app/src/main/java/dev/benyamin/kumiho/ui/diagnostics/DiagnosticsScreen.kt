package dev.benyamin.kumiho.ui.diagnostics

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.diagnostics.AndroidFacts
import dev.benyamin.kumiho.engine.DoctorCheck
import dev.benyamin.kumiho.engine.DoctorReport
import dev.benyamin.kumiho.engine.DoctorStatus
import dev.benyamin.kumiho.permissions.PermissionController
import dev.benyamin.kumiho.ui.components.GlassTier
import dev.benyamin.kumiho.ui.components.KumihoAlertDialog
import dev.benyamin.kumiho.ui.components.LocalShellInsets
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.components.KumihoEmptyState
import dev.benyamin.kumiho.ui.components.KumihoErrorState
import dev.benyamin.kumiho.ui.components.KumihoEyebrow
import dev.benyamin.kumiho.ui.components.KumihoLoadingState
import dev.benyamin.kumiho.ui.components.KumihoStatusChip
import dev.benyamin.kumiho.ui.components.StatusTone
import dev.benyamin.kumiho.ui.components.glassNotice
import dev.benyamin.kumiho.ui.components.glassPageColor
import dev.benyamin.kumiho.ui.components.glassTier
import dev.benyamin.kumiho.ui.components.glassTint
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.vpn.SplitMode

/** Test tags for the diagnostics screen. */
object DiagnosticsTags {
    const val SCREEN = "diagnostics_screen"
    const val LIST = "diagnostics_list"
    const val LOADING = "diagnostics_loading"
    const val ERROR = "diagnostics_error"
    const val HEADER = "diagnostics_header"
    const val VERDICT = "diagnostics_verdict"
    const val REPORT_META = "diagnostics_report_meta"
    const val SUMMARY_FAILED = "diagnostics_summary_failed"
    const val SUMMARY_WARNED = "diagnostics_summary_warned"
    const val SUMMARY_PASSED = "diagnostics_summary_passed"
    const val SUMMARY_SKIPPED = "diagnostics_summary_skipped"
    const val GROUP_ATTENTION = "diagnostics_group_attention"
    const val GROUP_SKIPPED = "diagnostics_group_skipped"
    const val GROUP_PASSED = "diagnostics_group_passed"
    const val SERVICE_CARD = "diagnostics_service_card"
    const val SPLIT_CARD = "diagnostics_split_card"
    const val CHECKS = "diagnostics_checks"
    const val MESSAGE = "diagnostics_message"
    const val MESSAGE_DISMISS = "diagnostics_message_dismiss"
    const val RERUN = "diagnostics_rerun"
    const val COPY_ALL = "diagnostics_copy_all"
    const val RESET = "diagnostics_reset"
    const val RESET_DIALOG = "diagnostics_reset_dialog"
    const val RESET_CONFIRM = "diagnostics_reset_confirm"
    const val RESET_CANCEL = "diagnostics_reset_cancel"
    const val OPEN_VPN_SETTINGS = "diagnostics_open_vpn_settings"
    const val OPEN_NOTIFICATION_SETTINGS = "diagnostics_open_notification_settings"
    const val OPEN_BATTERY_SETTINGS = "diagnostics_open_battery_settings"
    const val OPEN_LOGS = "diagnostics_open_logs"
    const val OPEN_SPLIT_TUNNELING = "diagnostics_open_split_tunneling"

    fun check(name: String): String = "diagnostics_check_$name"

    fun fix(name: String): String = "diagnostics_fix_$name"
}

/**
 * The Diagnostics entry point. It mirrors Settings' engine gate: the route
 * waits for the app-scoped coordinator, owns one rotation-safe view model per
 * engine, and reads the split selection from DataStore. The view model collects
 * facts and calls the doctor once per visit; there is no polling.
 */
@Suppress("DEPRECATION") // LocalClipboardManager is the non-suspend API this screen needs.
@Composable
fun DiagnosticsRoute(
    container: AppContainer,
    modifier: Modifier = Modifier,
    onOpenLogs: (() -> Unit)? = null,
    onOpenSplitTunneling: (() -> Unit)? = null,
    content: @Composable (
        DiagnosticsUiState,
        Boolean,
        SplitMode,
        Int,
        DiagnosticsActions,
        String?,
    ) -> Unit = { state, serviceBound, splitMode, splitAppCount, actions, launchError ->
        DiagnosticsScreen(
            state = state,
            serviceBound = serviceBound,
            splitMode = splitMode,
            splitAppCount = splitAppCount,
            actions = actions,
            modifier = modifier,
            launchError = launchError,
        )
    },
) {
    val coordinator = container.vpnServiceCoordinator
    val serviceState by coordinator.state.collectAsStateWithLifecycle()
    val engine by coordinator.engine.collectAsStateWithLifecycle()
    val splitState by container.splitTunnelRepository.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val client = engine
    if (client == null) {
        DiagnosticsWaitingSurface(error = serviceState.error, modifier = modifier)
        return
    }

    val gateway = remember(coordinator, context) {
        CoordinatorDiagnosticsGateway(context, coordinator)
    }
    val key = remember(client) { "diagnostics-${System.identityHashCode(client)}" }
    val viewModel: DiagnosticsViewModel = viewModel(key = key) {
        DiagnosticsViewModel(gateway)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    var launchError by remember { mutableStateOf<String?>(null) }
    val launchFailed = stringResource(R.string.diagnostics_launch_failed)
    val open: (Intent) -> Unit = { intent ->
        try {
            context.startActivity(intent)
        } catch (error: RuntimeException) {
            launchError = error.message?.takeIf { it.isNotBlank() } ?: launchFailed
        }
    }

    val actions = DiagnosticsActions(
        onRerun = viewModel::rerun,
        onCopyReport = { report ->
            clipboard.setText(AnnotatedString(report))
            viewModel.notifyCopied()
        },
        onDismissMessage = {
            launchError = null
            viewModel.dismissMessage()
        },
        onOpenVpnSettings = { open(PermissionController.vpnSettingsIntent()) },
        onOpenNotificationSettings = {
            open(PermissionController.notificationSettingsIntent(context))
        },
        onOpenBatterySettings = { open(PermissionController.batterySettingsIntent()) },
        onRequestReset = viewModel::requestReset,
        onDismissReset = viewModel::dismissReset,
        onConfirmReset = viewModel::confirmReset,
        onOpenLogs = onOpenLogs,
        onOpenSplitTunneling = onOpenSplitTunneling,
    )
    content(
        state,
        serviceState.binding,
        splitState.settings.mode,
        splitState.settings.packages.size,
        actions,
        launchError,
    )
}

/** The stateless Diagnostics screen: report header, service card, checks, actions. */
@Composable
fun DiagnosticsScreen(
    state: DiagnosticsUiState,
    serviceBound: Boolean,
    splitMode: SplitMode,
    splitAppCount: Int,
    actions: DiagnosticsActions,
    modifier: Modifier = Modifier,
    launchError: String? = null,
) {
    val report = state.report
    val checks = state.checks
    val message = diagnosticsMessageText(state.message)
    val insets = LocalShellInsets.current
    val hasBanner = message != null || launchError != null || (report != null && state.error != null)
    val rootTopInset = hasBanner || report == null
    val rootBottomInset = report == null

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (rootTopInset) Modifier.padding(top = insets.top) else Modifier)
            .then(if (rootBottomInset) Modifier.padding(bottom = insets.bottom) else Modifier)
            .testTag(DiagnosticsTags.SCREEN),
    ) {
        if (message != null || launchError != null || (report != null && state.error != null)) {
            DiagnosticsBanner(
                title = message.orEmpty(),
                detail = launchError ?: state.error,
                onDismiss = actions.onDismissMessage,
                modifier = Modifier.padding(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = Dimens.Space3,
                ),
            )
        }
        when {
            report == null && state.loading -> KumihoLoadingState(
                label = stringResource(R.string.diagnostics_loading),
                modifier = Modifier.testTag(DiagnosticsTags.LOADING),
            )
            report == null && state.error != null -> KumihoErrorState(
                message = state.error,
                title = stringResource(R.string.diagnostics_load_failed_title),
                onRetry = actions.onRerun,
                modifier = Modifier
                    .padding(Dimens.ScreenPadding)
                    .testTag(DiagnosticsTags.ERROR),
            )
            report != null -> DiagnosticsList(
                report = report,
                facts = state.facts,
                serviceBound = serviceBound,
                splitMode = splitMode,
                splitAppCount = splitAppCount,
                state = state,
                checks = checks,
                actions = actions,
                topInset = if (hasBanner) 0.dp else insets.top,
                bottomInset = insets.bottom,
            )
            else -> KumihoLoadingState(label = stringResource(R.string.diagnostics_loading))
        }
    }

    if (state.resetDialog) {
        ResetDialog(
            onConfirm = actions.onConfirmReset,
            onDismiss = actions.onDismissReset,
        )
    }
}

@Composable
private fun DiagnosticsList(
    report: DoctorReport,
    facts: AndroidFacts?,
    serviceBound: Boolean,
    splitMode: SplitMode,
    splitAppCount: Int,
    state: DiagnosticsUiState,
    checks: List<DoctorCheck>,
    actions: DiagnosticsActions,
    topInset: Dp,
    bottomInset: Dp,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(DiagnosticsTags.LIST),
        contentPadding = PaddingValues(
            top = topInset + Dimens.Space4,
            bottom = bottomInset + Dimens.Space6,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space4),
    ) {
        item(key = "header") {
            Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                ReportSummary(
                    report = report,
                    checks = checks,
                    facts = facts,
                    state = state,
                    actions = actions,
                )
            }
        }
        item(key = "checks") {
            ChecksSection(
                checks = checks,
                actions = actions,
                modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
            )
        }
        item(key = "service") {
            ServiceCard(
                facts = facts,
                report = report,
                bound = serviceBound,
                modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
            )
        }
        item(key = "shortcuts") {
            ShortcutSection(
                actions = actions,
                splitMode = splitMode,
                splitAppCount = splitAppCount,
                modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
            )
        }
        item(key = "system") {
            SystemShortcuts(actions = actions)
        }
        item(key = "actions") {
            ResetAction(state = state, actions = actions)
        }
    }
}

@Composable
private fun ReportHeader(report: DoctorReport, checks: List<DoctorCheck>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Dimens.ScreenPadding)
            .testTag(DiagnosticsTags.HEADER),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        Text(
            text = stringResource(R.string.diagnostics_summary_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(
                R.string.diagnostics_report_meta,
                report.version,
                report.os,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.diagnostics_report_host, report.host, report.time),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val counts = DiagnosticsReducer.statusCounts(checks)
        Text(
            text = stringResource(
                R.string.diagnostics_summary,
                counts[DoctorStatus.FAIL] ?: 0,
                counts[DoctorStatus.WARN] ?: 0,
                counts[DoctorStatus.SKIP] ?: 0,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = Dimens.Space2),
        )
    }
}

@Composable
private fun ServiceCard(
    facts: AndroidFacts?,
    report: DoctorReport,
    bound: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.medium
    val device = facts?.let { "${it.device} · SDK ${it.sdk}" }
        ?: stringResource(R.string.diagnostics_not_reported)
    val running = facts?.serviceRunning
    val notificationsAllowed = facts?.notifications
    val batteryOptimized = facts?.batteryOptimized
    val dns = facts?.dnsServers?.takeIf { it.isNotEmpty() }?.joinToString(", ")
        ?: stringResource(R.string.diagnostics_not_reported)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(DiagnosticsTags.SERVICE_CARD),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        KumihoEyebrow(
            text = stringResource(R.string.diagnostics_section_device),
            modifier = Modifier.padding(start = 2.dp, bottom = Dimens.Space1),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassTier(GlassTier.Sub, shape),
        ) {
            FactRow(label = stringResource(R.string.diagnostics_row_device), value = device)
            HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
            FactChipRow(
                label = stringResource(R.string.diagnostics_row_service),
                labelText = stringResource(
                    when (running) {
                        null -> R.string.diagnostics_not_reported
                        true -> R.string.diagnostics_running
                        false -> R.string.diagnostics_not_running
                    },
                ),
                tone = when (running) {
                    null -> StatusTone.Neutral
                    true -> StatusTone.Profit
                    false -> StatusTone.Neutral
                },
            )
            HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
            FactChipRow(
                label = stringResource(R.string.diagnostics_row_notifications),
                labelText = stringResource(
                    when (notificationsAllowed) {
                        null -> R.string.diagnostics_not_reported
                        true -> R.string.settings_notifications_allowed
                        false -> R.string.settings_notifications_missing
                    },
                ),
                tone = when (notificationsAllowed) {
                    null -> StatusTone.Neutral
                    true -> StatusTone.Profit
                    false -> StatusTone.Warning
                },
            )
            HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
            FactChipRow(
                label = stringResource(R.string.diagnostics_row_battery),
                labelText = stringResource(
                    when (batteryOptimized) {
                        null -> R.string.diagnostics_not_reported
                        true -> R.string.diagnostics_battery_optimized
                        false -> R.string.diagnostics_battery_unrestricted
                    },
                ),
                tone = when (batteryOptimized) {
                    null -> StatusTone.Neutral
                    true -> StatusTone.Warning
                    false -> StatusTone.Profit
                },
            )
            HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
            FactRow(label = stringResource(R.string.diagnostics_tunnel_dns), value = dns)
        }
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    val stacked = LocalDensity.current.fontScale >= STACKED_FACT_SCALE
    if (stacked) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(0.8f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.2f),
            )
        }
    }
}

@Composable
private fun FactChipRow(
    label: String,
    labelText: String,
    tone: StatusTone,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        KumihoStatusChip(tone = tone, label = labelText)
    }
}

/** At 1.2× and above a label/value row stacks; a shared row squeezes the value. */
private const val STACKED_FACT_SCALE = 1.2f

@Composable
private fun ShortcutSection(
    actions: DiagnosticsActions,
    splitMode: SplitMode,
    splitAppCount: Int,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.medium
    val splitSummary = when (splitMode) {
        SplitMode.OFF -> stringResource(R.string.settings_split_summary_off)
        SplitMode.EXCLUDE -> stringResource(R.string.diagnostics_split_excluding, splitAppCount)
        SplitMode.INCLUDE -> stringResource(R.string.diagnostics_split_including, splitAppCount)
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        KumihoEyebrow(
            text = stringResource(R.string.diagnostics_section_shortcuts),
            modifier = Modifier.padding(start = 2.dp, bottom = Dimens.Space1),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassTier(GlassTier.Sub, shape),
        ) {
            ShortcutRow(
                title = stringResource(R.string.nav_logs),
                meta = null,
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                },
                tag = DiagnosticsTags.OPEN_LOGS,
                onClick = actions.onOpenLogs,
            )
            HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
            Box(modifier = Modifier.testTag(DiagnosticsTags.SPLIT_CARD)) {
                ShortcutRow(
                    title = stringResource(R.string.settings_split_title),
                    meta = splitSummary,
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_split),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    tag = DiagnosticsTags.OPEN_SPLIT_TUNNELING,
                    onClick = actions.onOpenSplitTunneling,
                )
            }
        }
    }
}

@Composable
private fun ShortcutRow(
    title: String,
    meta: String?,
    icon: @Composable () -> Unit,
    tag: String,
    onClick: (() -> Unit)?,
) {
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.TouchTarget)
            .then(clickableModifier)
            .testTag(tag)
            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .glassTint(MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (!meta.isNullOrBlank()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SplitCard(mode: SplitMode, count: Int, modifier: Modifier = Modifier) {
    val summary = when (mode) {
        SplitMode.OFF -> stringResource(R.string.settings_split_summary_off)
        SplitMode.EXCLUDE -> stringResource(R.string.diagnostics_split_excluding, count)
        SplitMode.INCLUDE -> stringResource(R.string.diagnostics_split_including, count)
    }
    KumihoCard(modifier = modifier.fillMaxWidth().testTag(DiagnosticsTags.SPLIT_CARD)) {
        Text(
            text = stringResource(R.string.settings_split_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = Dimens.Space1),
        )
        Text(
            text = stringResource(R.string.diagnostics_split_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Dimens.Space1),
        )
    }
}

@Composable
private fun SystemShortcuts(actions: DiagnosticsActions) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space3),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        ShortcutButton(
            label = stringResource(R.string.diagnostics_open_vpn_settings),
            onClick = actions.onOpenVpnSettings,
            tag = DiagnosticsTags.OPEN_VPN_SETTINGS,
        )
        ShortcutButton(
            label = stringResource(R.string.diagnostics_open_notification_settings),
            onClick = actions.onOpenNotificationSettings,
            tag = DiagnosticsTags.OPEN_NOTIFICATION_SETTINGS,
        )
        ShortcutButton(
            label = stringResource(R.string.diagnostics_open_battery_settings),
            onClick = actions.onOpenBatterySettings,
            tag = DiagnosticsTags.OPEN_BATTERY_SETTINGS,
        )
    }
}

@Composable
private fun ShortcutButton(label: String, onClick: () -> Unit, tag: String) {
    OutlinedButton(
        shape = MaterialTheme.shapes.small,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.ControlHeight)
            .testTag(tag),
    ) {
        Text(label)
    }
}

@Composable
private fun CheckRow(check: DoctorCheck, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassTier(GlassTier.Sub, MaterialTheme.shapes.medium)
            .padding(Dimens.Space3),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Text(
                text = checkTitle(check.name),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            KumihoStatusChip(
                tone = check.status.tone(),
                label = stringResource(check.status.labelRes()),
            )
        }
        Text(
            text = check.detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (!check.remediation.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.diagnostics_remediation, check.remediation),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DiagnosticsButtons(
    state: DiagnosticsUiState,
    report: DoctorReport,
    facts: AndroidFacts?,
    actions: DiagnosticsActions,
) {
    val loss = LocalKumihoColors.current.loss
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        Button(
            shape = MaterialTheme.shapes.small,
            onClick = actions.onRerun,
            enabled = !state.loading,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.ControlHeight)
                .testTag(DiagnosticsTags.RERUN),
        ) {
            Text(
                if (state.loading) {
                    stringResource(R.string.diagnostics_rerunning)
                } else {
                    stringResource(R.string.diagnostics_rerun)
                },
            )
        }
        OutlinedButton(
            shape = MaterialTheme.shapes.small,
            onClick = {
                actions.onCopyReport(DiagnosticsReducer.reportText(report, facts))
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.ControlHeight)
                .testTag(DiagnosticsTags.COPY_ALL),
        ) {
            Text(stringResource(R.string.diagnostics_copy_all))
        }
        TextButton(
            onClick = actions.onRequestReset,
            enabled = !state.resetting,
            colors = ButtonDefaults.textButtonColors(contentColor = loss),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.ControlHeight)
                .testTag(DiagnosticsTags.RESET),
        ) {
            Text(
                if (state.resetting) {
                    stringResource(R.string.diagnostics_resetting)
                } else {
                    stringResource(R.string.diagnostics_reset)
                },
            )
        }
    }
}

@Composable
private fun ResetDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val loss = LocalKumihoColors.current.loss
    KumihoAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(DiagnosticsTags.RESET_DIALOG),
        title = { Text(stringResource(R.string.diagnostics_reset_title)) },
        text = { Text(stringResource(R.string.diagnostics_reset_text)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = loss),
                modifier = Modifier.testTag(DiagnosticsTags.RESET_CONFIRM),
            ) {
                Text(stringResource(R.string.diagnostics_reset_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(DiagnosticsTags.RESET_CANCEL),
            ) {
                Text(stringResource(R.string.diagnostics_reset_cancel))
            }
        },
    )
}

@Composable
private fun DiagnosticsBanner(
    title: String,
    detail: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val warning = LocalKumihoColors.current.warning
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .glassNotice(warning),
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(Dimens.Space3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = warning,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = warning,
                    )
                }
                if (detail != null) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(DiagnosticsTags.MESSAGE_DISMISS),
            ) {
                Text(stringResource(R.string.diagnostics_dismiss))
            }
        }
    }
}

@Composable
private fun DiagnosticsWaitingSurface(error: String?, modifier: Modifier = Modifier) {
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
                    label = stringResource(R.string.diagnostics_loading),
                    modifier = Modifier.testTag(DiagnosticsTags.LOADING),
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
                        text = stringResource(R.string.diagnostics_engine_unavailable_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.diagnostics_engine_unavailable),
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
internal fun diagnosticsMessageText(message: DiagnosticsMessage?): String? = when (message) {
    null -> null
    DiagnosticsMessage.RESET_DONE -> stringResource(R.string.diagnostics_reset_done)
    DiagnosticsMessage.RESET_FAILED -> stringResource(R.string.diagnostics_reset_failed)
    DiagnosticsMessage.LOAD_FAILED -> stringResource(R.string.diagnostics_load_failed_title)
    DiagnosticsMessage.COPIED -> stringResource(R.string.diagnostics_copied)
}

@Composable
internal fun checkTitle(name: String): String {
    val res = when (name) {
        "vpn-permission" -> R.string.diagnostics_check_vpn_permission
        "always-on" -> R.string.diagnostics_row_always_on
        "lockdown" -> R.string.diagnostics_row_lockdown
        "notifications" -> R.string.diagnostics_row_notifications
        "battery-optimization" -> R.string.diagnostics_row_battery
        "network" -> R.string.diagnostics_row_network
        "dns" -> R.string.diagnostics_row_dns
        "local-ports" -> R.string.diagnostics_row_ports
        "engine-state" -> R.string.diagnostics_row_engine
        "clock-skew" -> R.string.diagnostics_row_clock
        "endpoints" -> R.string.diagnostics_row_endpoints
        else -> null
    }
    return if (res != null) stringResource(res) else name
}

@Composable
private fun yesNo(value: Boolean): String = stringResource(
    if (value) R.string.diagnostics_yes else R.string.diagnostics_no,
)

@Composable
private fun onOff(value: Boolean): String = stringResource(
    if (value) R.string.diagnostics_on else R.string.diagnostics_off,
)

@Composable
private fun allowedState(value: Boolean): String = stringResource(
    if (value) R.string.diagnostics_allowed else R.string.diagnostics_not_allowed,
)

@Composable
private fun availableState(value: Boolean): String = stringResource(
    if (value) R.string.diagnostics_available else R.string.diagnostics_unavailable,
)

@Composable
private fun listening(value: Boolean): String = stringResource(
    if (value) R.string.diagnostics_listening else R.string.diagnostics_not_listening,
)

@Composable
private fun privateDns(mode: String?): String = when (mode) {
    AndroidFacts.PRIVATE_DNS_HOSTNAME -> stringResource(R.string.diagnostics_private_dns_hostname)
    AndroidFacts.PRIVATE_DNS_OPPORTUNISTIC ->
        stringResource(R.string.diagnostics_private_dns_opportunistic)
    AndroidFacts.PRIVATE_DNS_OFF -> stringResource(R.string.diagnostics_private_dns_off)
    else -> stringResource(R.string.diagnostics_not_reported)
}

internal fun DoctorStatus.labelRes(): Int = when (this) {
    DoctorStatus.OK -> R.string.diagnostics_status_ok
    DoctorStatus.WARN -> R.string.diagnostics_status_warn
    DoctorStatus.FAIL -> R.string.diagnostics_status_fail
    DoctorStatus.SKIP -> R.string.diagnostics_status_skip
    DoctorStatus.UNKNOWN -> R.string.diagnostics_status_unknown
}

private fun DoctorStatus.tone(): StatusTone = when (this) {
    DoctorStatus.OK -> StatusTone.Profit
    DoctorStatus.WARN -> StatusTone.Warning
    DoctorStatus.FAIL -> StatusTone.Loss
    DoctorStatus.SKIP, DoctorStatus.UNKNOWN -> StatusTone.Neutral
}

/** The callbacks the stateless screen needs. */
data class DiagnosticsActions(
    val onRerun: () -> Unit,
    val onCopyReport: (String) -> Unit,
    val onDismissMessage: () -> Unit,
    val onOpenVpnSettings: () -> Unit,
    val onOpenNotificationSettings: () -> Unit,
    val onOpenBatterySettings: () -> Unit,
    val onRequestReset: () -> Unit,
    val onDismissReset: () -> Unit,
    val onConfirmReset: () -> Unit,
    val onOpenLogs: (() -> Unit)? = null,
    val onOpenSplitTunneling: (() -> Unit)? = null,
)
