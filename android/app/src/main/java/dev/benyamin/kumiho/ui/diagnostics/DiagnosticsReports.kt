package dev.benyamin.kumiho.ui.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.diagnostics.AndroidFacts
import dev.benyamin.kumiho.engine.DoctorCheck
import dev.benyamin.kumiho.engine.DoctorReport
import dev.benyamin.kumiho.engine.DoctorStatus
import dev.benyamin.kumiho.ui.components.CardLevel
import dev.benyamin.kumiho.ui.components.GlassTier
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.components.KumihoStatusChip
import dev.benyamin.kumiho.ui.components.StatusTone
import dev.benyamin.kumiho.ui.components.glassTier
import dev.benyamin.kumiho.ui.i18n.PersianFormat
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors

/** At 1.2× and above the two summary actions stack instead of squeezing their labels. */
private const val STACKED_SCALE = 1.2f

/** The raised last-run strip: timestamp, totals, triage counts and the two safe actions. */
@Composable
internal fun ReportSummary(
    report: DoctorReport,
    checks: List<DoctorCheck>,
    facts: AndroidFacts?,
    state: DiagnosticsUiState,
    actions: DiagnosticsActions,
) {
    val counts = DiagnosticsReducer.statusCounts(checks)
    val failed = counts[DoctorStatus.FAIL] ?: 0
    val warned = counts[DoctorStatus.WARN] ?: 0
    val passed = counts[DoctorStatus.OK] ?: 0
    val skipped = counts[DoctorStatus.SKIP] ?: 0

    KumihoCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Dimens.ScreenPadding)
            .testTag(DiagnosticsTags.HEADER),
        level = CardLevel.Accent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.diagnostics_health_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.diagnostics_last_run, report.time),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = pluralStringResource(
                    R.plurals.diagnostics_check_count,
                    checks.size,
                    PersianFormat.formatNumber(checks.size.toLong(), LocalAppLanguage.current),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Dimens.Space3),
        ) {
            SummaryCount(
                count = failed,
                label = stringResource(R.string.diagnostics_count_failed),
                tag = DiagnosticsTags.SUMMARY_FAILED,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            SummaryCount(
                count = warned,
                label = stringResource(R.string.diagnostics_count_warnings),
                tag = DiagnosticsTags.SUMMARY_WARNED,
                color = LocalKumihoColors.current.warning,
                modifier = Modifier.weight(1f),
            )
            SummaryCount(
                count = passed,
                label = stringResource(R.string.diagnostics_count_passed),
                tag = DiagnosticsTags.SUMMARY_PASSED,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            SummaryCount(
                count = skipped,
                label = stringResource(R.string.diagnostics_count_skipped),
                tag = DiagnosticsTags.SUMMARY_SKIPPED,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        if (LocalDensity.current.fontScale >= STACKED_SCALE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.Space3),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                RerunButton(state, actions, Modifier.fillMaxWidth())
                CopyButton(report, facts, actions, Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.Space3),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                RerunButton(state, actions, Modifier.weight(1f))
                CopyButton(report, facts, actions, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RerunButton(state: DiagnosticsUiState, actions: DiagnosticsActions, modifier: Modifier) {
    OutlinedButton(
        shape = MaterialTheme.shapes.small,
        onClick = actions.onRerun,
        enabled = !state.loading,
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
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
}

@Composable
private fun CopyButton(
    report: DoctorReport,
    facts: AndroidFacts?,
    actions: DiagnosticsActions,
    modifier: Modifier,
) {
    OutlinedButton(
        shape = MaterialTheme.shapes.small,
        onClick = { actions.onCopyReport(DiagnosticsReducer.reportText(report, facts)) },
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
            .testTag(DiagnosticsTags.COPY_ALL),
    ) {
        Text(stringResource(R.string.diagnostics_copy_all))
    }
}

@Composable
private fun SummaryCount(
    count: Int,
    label: String,
    tag: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Dimens.Space1),
    ) {
        Text(
            text = PersianFormat.formatNumber(count.toLong(), LocalAppLanguage.current),
            style = MaterialTheme.typography.titleMedium,
            color = color,
            modifier = Modifier.testTag(tag),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Fail then Warn, then Skip, then compact Passed rows. */
@Composable
internal fun ChecksSection(checks: List<DoctorCheck>) {
    val groups = DiagnosticsReducer.groups(checks)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space3)
            .testTag(DiagnosticsTags.CHECKS),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        if (groups.attention.isNotEmpty()) {
            CheckGroupHeader(
                title = stringResource(R.string.diagnostics_group_attention),
                tag = DiagnosticsTags.GROUP_ATTENTION,
            )
            groups.attention.forEach { check ->
                GroupedCheckRow(check = check, attention = true)
            }
        }
        if (groups.skipped.isNotEmpty()) {
            CheckGroupHeader(
                title = stringResource(R.string.diagnostics_group_not_checked),
                tag = DiagnosticsTags.GROUP_SKIPPED,
            )
            groups.skipped.forEach { check ->
                GroupedCheckRow(check = check, attention = false)
            }
        }
        if (groups.passed.isNotEmpty()) {
            CheckGroupHeader(
                title = stringResource(R.string.diagnostics_group_passed),
                tag = DiagnosticsTags.GROUP_PASSED,
            )
            groups.passed.forEach { check ->
                GroupedCheckRow(check = check, attention = false)
            }
        }
    }
}

@Composable
private fun CheckGroupHeader(title: String, tag: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(top = Dimens.Space2)
            .semantics { heading() }
            .testTag(tag),
    )
}

@Composable
private fun GroupedCheckRow(check: DoctorCheck, attention: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassTier(
                tier = GlassTier.Sub,
                shape = MaterialTheme.shapes.medium,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                fallback = if (attention) {
                    MaterialTheme.colorScheme.surfaceContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
            )
            .testTag(DiagnosticsTags.check(check.name)),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = Dimens.Space3,
                vertical = if (attention) Dimens.Space3 else Dimens.Space2,
            ),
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
                style = if (attention) {
                    MaterialTheme.typography.bodyMedium
                } else {
                    MaterialTheme.typography.bodySmall
                },
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (attention && !check.remediation.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.diagnostics_remediation, check.remediation),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun ResetAction(state: DiagnosticsUiState, actions: DiagnosticsActions) {
    val loss = LocalKumihoColors.current.loss
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Dimens.ScreenPadding),
    ) {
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

private fun DoctorStatus.tone(): StatusTone = when (this) {
    DoctorStatus.OK -> StatusTone.Profit
    DoctorStatus.WARN -> StatusTone.Warning
    DoctorStatus.FAIL -> StatusTone.Loss
    DoctorStatus.SKIP, DoctorStatus.UNKNOWN -> StatusTone.Neutral
}
