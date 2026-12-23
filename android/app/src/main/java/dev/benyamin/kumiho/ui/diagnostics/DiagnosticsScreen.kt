package dev.benyamin.kumiho.ui.diagnostics

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.engine.DoctorReport
import dev.benyamin.kumiho.engine.DoctorStatus
import dev.benyamin.kumiho.permissions.PermissionController
import dev.benyamin.kumiho.ui.components.KumihoAlertDialog
import dev.benyamin.kumiho.ui.components.KumihoDangerButton
import dev.benyamin.kumiho.ui.components.KumihoErrorState
import dev.benyamin.kumiho.ui.components.KumihoLoadingState
import dev.benyamin.kumiho.ui.components.KumihoQuietButton
import dev.benyamin.kumiho.ui.components.LocalShellInsets
import dev.benyamin.kumiho.ui.components.glassPageColor
import dev.benyamin.kumiho.ui.components.glassToast
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.vpn.SplitMode
import kotlinx.coroutines.delay

/** How long transient copy/reset feedback stays before dismissing itself. */
private const val MESSAGE_TIMEOUT_MS = 4_000L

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
    content: @Composable (
        DiagnosticsUiState,
        Boolean,
        SplitMode,
        Int,
        DiagnosticsActions,
        String?,
    ) -> Unit = { state, _, _, _, actions, launchError ->
        DiagnosticsScreen(
            state = state,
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

/** The stateless Diagnostics screen: report header, checks, reset. */
@Composable
fun DiagnosticsScreen(
    state: DiagnosticsUiState,
    actions: DiagnosticsActions,
    modifier: Modifier = Modifier,
    launchError: String? = null,
    factsSlot: (@Composable () -> Unit)? = null,
) {
    val report = state.report
    val message = diagnosticsMessageText(state.message)
    val transientFeedback = state.message == DiagnosticsMessage.COPIED ||
        state.message == DiagnosticsMessage.RESET_DONE
    val insets = LocalShellInsets.current
    val hasBanner = message != null || launchError != null || (report != null && state.error != null)
    val rootTopInset = hasBanner || report == null
    val rootBottomInset = report == null

    LaunchedEffect(state.message, state.messageGeneration) {
        if (transientFeedback) {
            delay(MESSAGE_TIMEOUT_MS)
            actions.onDismissMessage()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (rootTopInset) Modifier.padding(top = insets.top) else Modifier)
            .then(if (rootBottomInset) Modifier.padding(bottom = insets.bottom) else Modifier)
            .testTag(DiagnosticsTags.SCREEN),
    ) {
        if (hasBanner) {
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
                state = state,
                actions = actions,
                topInset = if (hasBanner) 0.dp else insets.top,
                bottomInset = insets.bottom,
                factsSlot = factsSlot,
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
    state: DiagnosticsUiState,
    actions: DiagnosticsActions,
    topInset: Dp,
    bottomInset: Dp,
    factsSlot: (@Composable () -> Unit)? = null,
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
                    checks = state.checks,
                    facts = state.facts,
                    state = state,
                    actions = actions,
                )
            }
        }
        if (factsSlot != null) {
            item(key = "facts") {
                Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                    factsSlot()
                }
            }
        }
        item(key = "checks") {
            ChecksSection(
                checks = state.checks,
                actions = actions,
                modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
            )
        }
        item(key = "actions") {
            ResetAction(state = state, actions = actions)
        }
    }
}

@Composable
private fun ResetDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    KumihoAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(DiagnosticsTags.RESET_DIALOG),
        title = { Text(stringResource(R.string.diagnostics_reset_title)) },
        text = { Text(stringResource(R.string.diagnostics_reset_text)) },
        confirmButton = {
            KumihoDangerButton(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = Dimens.TouchTarget)
                    .testTag(DiagnosticsTags.RESET_CONFIRM),
            ) {
                Text(stringResource(R.string.diagnostics_reset_confirm))
            }
        },
        dismissButton = {
            KumihoQuietButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = Dimens.TouchTarget)
                    .testTag(DiagnosticsTags.RESET_CANCEL),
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
            .glassToast(warning),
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
            KumihoQuietButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = Dimens.TouchTarget)
                    .testTag(DiagnosticsTags.MESSAGE_DISMISS),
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

internal fun DoctorStatus.labelRes(): Int = when (this) {
    DoctorStatus.OK -> R.string.diagnostics_status_ok
    DoctorStatus.WARN -> R.string.diagnostics_status_warn
    DoctorStatus.FAIL -> R.string.diagnostics_status_fail
    DoctorStatus.SKIP -> R.string.diagnostics_status_skip
    DoctorStatus.UNKNOWN -> R.string.diagnostics_status_unknown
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
)
