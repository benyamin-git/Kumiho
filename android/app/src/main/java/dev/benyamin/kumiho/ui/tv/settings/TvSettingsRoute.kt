package dev.benyamin.kumiho.ui.tv.settings

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.settings.SettingsRoute
import dev.benyamin.kumiho.ui.settings.SettingsScreen
import dev.benyamin.kumiho.ui.settings.SettingsTags
import dev.benyamin.kumiho.ui.tv.TvScreenFrame
import dev.benyamin.kumiho.ui.tv.components.TvButton
import dev.benyamin.kumiho.ui.tv.theme.TvDimens

/**
 * The TV Settings entry: the phone Settings screen, its collapsible groups,
 * account section and split-tunnel page, inside the TV page frame. TV adds only
 * the in-app release page browser because a television may have no browser.
 */
@Composable
fun TvSettingsRoute(container: AppContainer, modifier: Modifier = Modifier) {
    var releaseUrl by remember { mutableStateOf<String?>(null) }
    SettingsRoute(
        container = container,
        modifier = modifier,
        content = { state, appState, actions, account ->
            TvScreenFrame(
                title = stringResource(R.string.tv_settings_title),
                modifier = modifier,
            ) {
                SettingsScreen(
                    state = state,
                    appState = appState,
                    actions = actions.copy(onOpenRelease = { releaseUrl = it }),
                    account = account,
                )
            }
        },
    )
    releaseUrl?.let { url ->
        ReleaseBrowser(url = url, onClose = { releaseUrl = null })
    }
}

/** A full-screen in-app browser for the update release page, so TV never needs another browser. */
@Composable
private fun ReleaseBrowser(url: String, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(TvDimens.Space2),
            verticalArrangement = Arrangement.spacedBy(TvDimens.Space1),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TvDimens.Space1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvButton(
                    label = stringResource(R.string.tv_back),
                    onClick = onClose,
                    modifier = Modifier.testTag(SettingsTags.UPDATE_OPEN),
                )
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        webViewClient = WebViewClient()
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        loadUrl(url)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
    }
}
