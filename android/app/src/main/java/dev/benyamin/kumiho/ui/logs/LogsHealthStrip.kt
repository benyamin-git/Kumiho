package dev.benyamin.kumiho.ui.logs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.CardLevel
import dev.benyamin.kumiho.ui.components.KumihoCard
import dev.benyamin.kumiho.ui.components.KumihoChip
import dev.benyamin.kumiho.ui.i18n.PersianFormat
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors

/** At 1.2× and above the Problems-only and Share pair stacks. */
private const val STACKED_SCALE = 1.2f

/**
 * The retained-buffer health strip: live/follow state, exact counts, the
 * Problems-only shortcut and Share. Counts describe the buffer before the
 * level and search filters, because that is what the user can still export.
 */
@Composable
internal fun LogsHealthStrip(state: LogsUiState, actions: LogsActions) {
    KumihoCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Dimens.ScreenPadding, end = Dimens.ScreenPadding, top = Dimens.Space3)
            .testTag(LogsTags.HEALTH),
        contentPadding = PaddingValues(Dimens.Space3),
        level = CardLevel.Accent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.logs_health_live),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        if (state.follow) {
                            R.string.logs_health_following
                        } else {
                            R.string.logs_health_paused
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.follow) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag(LogsTags.FOLLOW_STATE),
                )
            }
            state.health.latest?.let { latest ->
                Text(
                    text = stringResource(R.string.logs_health_latest, LogFormat.clock(latest)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Dimens.Space2),
        ) {
            HealthCount(
                count = state.health.errors,
                label = pluralStringResource(
                    R.plurals.logs_health_errors,
                    state.health.errors,
                ),
                tag = LogsTags.HEALTH_ERRORS,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            HealthCount(
                count = state.health.warnings,
                label = pluralStringResource(
                    R.plurals.logs_health_warnings,
                    state.health.warnings,
                ),
                tag = LogsTags.HEALTH_WARNINGS,
                color = LocalKumihoColors.current.warning,
                modifier = Modifier.weight(1f),
            )
            HealthCount(
                count = state.health.entries,
                label = pluralStringResource(
                    R.plurals.logs_health_entries,
                    state.health.entries,
                ),
                tag = LogsTags.HEALTH_ENTRIES,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        if (LocalDensity.current.fontScale >= STACKED_SCALE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.Space2),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                ProblemsOnlyChip(state, actions, Modifier.fillMaxWidth())
                ShareButton(state, actions, Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.Space2),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
            ) {
                ProblemsOnlyChip(state, actions, Modifier.weight(1f))
                ShareButton(state, actions, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProblemsOnlyChip(state: LogsUiState, actions: LogsActions, modifier: Modifier) {
    KumihoChip(
        label = stringResource(R.string.logs_problems_only),
        selected = state.level == LogFilterLevel.WARN,
        onClick = { actions.onLevelSelected(LogFilterLevel.WARN) },
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
            .testTag(LogsTags.PROBLEMS_ONLY),
    )
}

@Composable
private fun ShareButton(state: LogsUiState, actions: LogsActions, modifier: Modifier) {
    OutlinedButton(
        shape = MaterialTheme.shapes.small,
        onClick = actions.onShare,
        enabled = state.health.entries > 0,
        modifier = modifier
            .heightIn(min = Dimens.TouchTarget)
            .testTag(LogsTags.SHARE),
    ) {
        Text(stringResource(R.string.logs_share))
    }
}

@Composable
private fun HealthCount(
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
