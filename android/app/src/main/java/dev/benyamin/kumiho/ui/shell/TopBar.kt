package dev.benyamin.kumiho.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.ChromeEdge
import dev.benyamin.kumiho.ui.components.GlassSource
import dev.benyamin.kumiho.ui.components.glassChrome
import dev.benyamin.kumiho.ui.theme.Dimens

/**
 * The shell top bar: 64dp tall, a title, an optional back affordance and an
 * actions slot. It is floating chrome over the scrolling page: the
 * glass-chrome fill and blur cover the status-bar inset too, content is
 * offset by the total chrome height, and the last bar carries no border in
 * glass-on. The safe-area insets are applied here; the rest is the shell's.
 */
@Composable
fun KumihoTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val barInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
    Box(
        modifier = modifier
            .glassChrome(
                edge = ChromeEdge.Bottom,
                end = true,
                stackLift = true,
                source = GlassSource.Chrome,
                fallback = MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .windowInsetsPadding(
                barInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .testTag(ShellTags.TOP_BAR),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.TopBarHeight)
                .padding(horizontal = Dimens.Space2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.size(Dimens.TouchTarget)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (onBack != null) Dimens.Space1 else Dimens.Space2),
            )
            actions()
        }
    }
}
