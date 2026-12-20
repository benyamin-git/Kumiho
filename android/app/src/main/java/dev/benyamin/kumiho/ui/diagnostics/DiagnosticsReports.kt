package dev.benyamin.kumiho.ui.diagnostics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.diagnostics.AndroidFacts
import dev.benyamin.kumiho.engine.DoctorCheck
import dev.benyamin.kumiho.engine.DoctorReport
import dev.benyamin.kumiho.engine.DoctorStatus
import dev.benyamin.kumiho.ui.components.CardLevel
import dev.benyamin.kumiho.ui.components.GlassTier
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.components.KumihoEyebrow
import dev.benyamin.kumiho.ui.components.KumihoStatusChip
import dev.benyamin.kumiho.ui.components.StatusTone
import dev.benyamin.kumiho.ui.components.glassTier
import dev.benyamin.kumiho.ui.components.glassTint
import dev.benyamin.kumiho.ui.i18n.PersianFormat
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.ui.theme.PillShape
import java.time.LocalDate
import java.time.ZoneId

/** At 1.2× and above the hero is still one column; check titles can wrap. */
private const val STACKED_SCALE = 1.2f

/**
 * The verdict-first accent panel: icon tile, All clear / Needs attention,
 * the passed-count support line, the report stamp and the one quiet Run again
 * action, plus the quiet copy icon action. No filled button sits in this panel.
 */
@Composable
internal fun ReportSummary(
    report: DoctorReport,
    checks: List<DoctorCheck>,
    facts: AndroidFacts?,
    state: DiagnosticsUiState,
    actions: DiagnosticsActions,
) {
    val groups = DiagnosticsReducer.groups(checks)
    val passed = groups.passed.size
    val attention = groups.attention.size
    val clear = attention == 0
    val language = LocalAppLanguage.current
    val verdict = if (clear) {
        stringResource(R.string.diagnostics_verdict_clear)
    } else {
        stringResource(R.string.diagnostics_group_attention)
    }
    val support = stringResource(
        R.string.diagnostics_support,
        PersianFormat.formatNumber(passed.toLong(), language),
        pluralStringResource(
            R.plurals.diagnostics_attention_count,
            attention,
            PersianFormat.formatNumber(attention.toLong(), language),
        ),
    )
    val zone = remember { ZoneId.systemDefault() }
    val reportInstant = remember(report.time) { DiagnosticsReducer.reportInstant(report.time) }
    val reportTime = if (reportInstant != null) {
        val today = reportInstant.atZone(zone).toLocalDate() == LocalDate.now(zone)
        if (today) {
            stringResource(
                R.string.diagnostics_report_today,
                DiagnosticsReducer.reportClock(reportInstant, zone, language),
            )
        } else {
            PersianFormat.formatDateTime(reportInstant.epochSecond, zone, language) ?: report.time
        }
    } else {
        report.time
    }
    val meta = stringResource(
        R.string.diagnostics_report_meta,
        reportTime,
        DiagnosticsReducer.shortVersion(report.version),
    )

    KumihoCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(DiagnosticsTags.HEADER),
        contentPadding = PaddingValues(Dimens.Space3),
        level = CardLevel.Accent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (clear) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = verdict,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(DiagnosticsTags.VERDICT),
                )
                Text(
                    text = support,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = { actions.onCopyReport(DiagnosticsReducer.reportText(report, facts)) },
                modifier = Modifier
                    .size(Dimens.TouchTarget)
                    .testTag(DiagnosticsTags.COPY_ALL),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_copy),
                    contentDescription = stringResource(R.string.diagnostics_copy_all),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Dimens.Space2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag(DiagnosticsTags.REPORT_META),
            )
            TextButton(
                onClick = actions.onRerun,
                enabled = !state.loading,
                modifier = Modifier
                    .heightIn(min = Dimens.TouchTarget)
                    .testTag(DiagnosticsTags.RERUN),
                contentPadding = PaddingValues(horizontal = Dimens.Space2),
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (state.loading) {
                        stringResource(R.string.diagnostics_rerunning)
                    } else {
                        stringResource(R.string.diagnostics_rerun)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

/**
 * The checks, split by outcome: attention cards (fail/warn/unknown), passed
 * checks as a compact two-column grouped panel, and skipped checks in their own
 * grouped panel. Every row keeps its status word/icon as well as its tone.
 */
@Composable
internal fun ChecksSection(
    checks: List<DoctorCheck>,
    actions: DiagnosticsActions,
    modifier: Modifier = Modifier,
) {
    val groups = DiagnosticsReducer.groups(checks)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(DiagnosticsTags.CHECKS),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space3),
    ) {
        if (groups.attention.isNotEmpty()) {
            SectionHeading(
                title = stringResource(R.string.diagnostics_group_attention),
                tag = DiagnosticsTags.GROUP_ATTENTION,
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                groups.attention.forEach { check ->
                    AttentionCard(check = check, actions = actions)
                }
            }
        }
        if (groups.passed.isNotEmpty()) {
            SectionHeading(
                title = stringResource(R.string.diagnostics_section_passed),
                tag = DiagnosticsTags.GROUP_PASSED,
            )
            CheckGrid(checks = groups.passed)
        }
        if (groups.skipped.isNotEmpty()) {
            SectionHeading(
                title = stringResource(R.string.diagnostics_group_not_checked),
                tag = DiagnosticsTags.GROUP_SKIPPED,
            )
            CheckGrid(checks = groups.skipped, skipped = true)
        }
    }
}

@Composable
private fun SectionHeading(title: String, tag: String) {
    KumihoEyebrow(
        text = title,
        modifier = Modifier
            .padding(start = 2.dp, top = Dimens.Space1)
            .semantics { heading() }
            .testTag(tag),
    )
}

@Composable
private fun AttentionCard(
    check: DoctorCheck,
    actions: DiagnosticsActions,
) {
    val loss = LocalKumihoColors.current.loss
    val warning = LocalKumihoColors.current.warning
    val tone = when (check.status) {
        DoctorStatus.FAIL -> loss
        DoctorStatus.WARN, DoctorStatus.UNKNOWN -> warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val shape = MaterialTheme.shapes.medium
    val fix: Pair<() -> Unit, String>? = when (check.name) {
        "notifications" -> actions.onOpenNotificationSettings to
            stringResource(R.string.diagnostics_open_notification_settings)
        "battery-optimization" -> actions.onOpenBatterySettings to
            stringResource(R.string.diagnostics_open_battery_settings)
        "vpn-permission", "always-on", "lockdown", "network", "dns", "local-ports" ->
            actions.onOpenVpnSettings to
                stringResource(R.string.diagnostics_open_vpn_settings)
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(DiagnosticsTags.check(check.name))
            .glassTier(
                tier = GlassTier.Sub,
                shape = shape,
                borderColor = tone.copy(alpha = 0.45f),
            )
            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space3),
        verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(tone.copy(alpha = 0.14f), MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                when (check.status) {
                    DoctorStatus.FAIL -> Icon(
                        painter = painterResource(R.drawable.ic_error_circle),
                        contentDescription = null,
                        tint = tone,
                        modifier = Modifier.size(18.dp),
                    )
                    DoctorStatus.WARN, DoctorStatus.UNKNOWN -> Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = tone,
                        modifier = Modifier.size(18.dp),
                    )
                    else -> Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = tone,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = checkTitle(check.name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
        if (fix != null) {
            FixButton(
                label = stringResource(R.string.diagnostics_fix_action, fix.second),
                onClick = fix.first,
                modifier = Modifier.testTag(DiagnosticsTags.fix(check.name)),
            )
        }
    }
}

@Composable
private fun FixButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
            .glassTint(PillShape),
        shape = PillShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        contentPadding = PaddingValues(horizontal = Dimens.Space3),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_wrench),
            contentDescription = null,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/** A compact two-column grouped grid of single-line check rows. */
@Composable
private fun CheckGrid(
    checks: List<DoctorCheck>,
    skipped: Boolean = false,
) {
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassTier(GlassTier.Sub, shape),
    ) {
        checks.chunked(2).forEachIndexed { rowIndex, rowChecks ->
            if (rowIndex > 0) {
                HorizontalDivider(color = LocalKumihoColors.current.outlineSoft)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                rowChecks.forEachIndexed { cellIndex, check ->
                    if (cellIndex > 0) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(LocalKumihoColors.current.outlineSoft),
                        )
                    }
                    CheckCell(
                        check = check,
                        skipped = skipped,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowChecks.size == 1) {
                    // Keep the single trailing cell at half width so the grid
                    // never stretches one check across the whole panel.
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CheckCell(
    check: DoctorCheck,
    skipped: Boolean,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(check.name) { mutableStateOf(false) }
    val expandLabel = stringResource(
        if (expanded) R.string.settings_collapse else R.string.settings_expand,
    )
    Column(
        modifier = modifier
            .testTag(DiagnosticsTags.check(check.name))
            .clickable(role = Role.Button, onClickLabel = expandLabel) {
                expanded = !expanded
            }
            .padding(horizontal = Dimens.Space2, vertical = Dimens.Space1),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.TouchTarget),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (skipped) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = LocalKumihoColors.current.profit,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = checkTitle(check.name),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) {
                    Icons.Filled.KeyboardArrowDown
                } else {
                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
        if (expanded) {
            Text(
                text = check.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = 22.dp,
                    end = Dimens.Space1,
                    bottom = Dimens.Space2,
                ),
            )
            if (!skipped && !check.remediation.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.diagnostics_remediation, check.remediation),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        start = 22.dp,
                        end = Dimens.Space1,
                        bottom = Dimens.Space2,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun ResetAction(
    state: DiagnosticsUiState,
    actions: DiagnosticsActions,
    modifier: Modifier = Modifier,
) {
    val loss = LocalKumihoColors.current.loss
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space4),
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
