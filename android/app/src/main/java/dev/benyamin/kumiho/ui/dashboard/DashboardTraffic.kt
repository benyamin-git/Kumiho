package dev.benyamin.kumiho.ui.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage

/** One rate value in the current language, ready for a label or a tile. */
@Composable
internal fun rateValue(bytesPerSecond: Double): String = stringResource(
    R.string.dashboard_rate_value,
    DashboardFormat.humanBytes(
        bytesPerSecond.toLong(),
        LocalAppLanguage.current,
    ),
)
