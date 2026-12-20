package dev.benyamin.kumiho.ui.update

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.ui.components.KumihoAlertDialog
import dev.benyamin.kumiho.ui.settings.UpdateState
import dev.benyamin.kumiho.ui.settings.updateFailureText
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.update.UpdateInstaller

/**
 * The one launch-time consent dialog, shared by phone and TV. Settings owns
 * its own update row; this overlay only appears when the app-scoped manager
 * says a newer release was found or the user started an install there.
 *
 * The phone presentation (the approved redesign) is the icon-tile header,
 * version chip and filled primary action inside the same 16dp glass dialog;
 * TV keeps the plain alert layout.
 */
@Composable
fun UpdatePromptHost(container: AppContainer, phone: Boolean = true) {
    val manager = container.updateManager
    val state by manager.state.collectAsStateWithLifecycle()
    val prompt by manager.prompt.collectAsStateWithLifecycle()
    if (!prompt) return
    if (state is UpdateState.Idle ||
        state is UpdateState.Checking ||
        state is UpdateState.UpToDate
    ) {
        return
    }

    val context = LocalContext.current
    val launchFailed = stringResource(R.string.update_prompt_launch_failed)
    var canInstall by remember { mutableStateOf(UpdateInstaller.canInstall(context)) }
    var launchError by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val current = state
    val currentVersion = remember(context) { installedVersion(context) }

    LifecycleResumeEffect(Unit) {
        canInstall = UpdateInstaller.canInstall(context)
        manager.onResume(installedVersion(context))
        onPauseOrDispose { }
    }
    LaunchedEffect(current, prompt) {
        runCatching { focus.requestFocus() }
    }

    val openRelease: (String) -> Unit = { url ->
        if (url.startsWith("https://")) {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                launchError = null
            } catch (_: Exception) {
                launchError = launchFailed
            }
        }
    }
    val allowInstalls: () -> Unit = {
        try {
            context.startActivity(
                UpdateInstaller.permissionIntent(context)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            launchError = null
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_SECURITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                launchError = null
            } catch (_: Exception) {
                launchError = launchFailed
            }
        }
    }
    val install: () -> Unit = {
        val file = manager.readyFile()
        if (file == null) {
            launchError = null
            manager.install()
        } else {
            try {
                UpdateInstaller.install(context, file)
                manager.onInstallerLaunched()
                launchError = null
            } catch (_: Exception) {
                launchError = launchFailed
            }
        }
    }

    val dismiss = { manager.dismissPrompt() }
    val dismissible = current !is UpdateState.Installing
    val failure = (current as? UpdateState.Available)?.installError

    KumihoAlertDialog(
        onDismissRequest = { if (dismissible) dismiss() },
        modifier = Modifier.testTag("update_prompt"),
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = false,
        ),
        title = {
            if (phone) {
                UpdateHeader(current = current, currentVersion = currentVersion)
            } else {
                Text(
                    when (current) {
                        is UpdateState.ReadyToInstall ->
                            stringResource(R.string.update_prompt_ready_title)
                        is UpdateState.Installing ->
                            stringResource(R.string.update_prompt_installing_title)
                        is UpdateState.Installed ->
                            stringResource(R.string.update_prompt_installed_title)
                        is UpdateState.Failed ->
                            stringResource(R.string.settings_update_failed)
                        else -> stringResource(
                            R.string.update_prompt_title,
                            versionOf(current),
                        )
                    },
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (current) {
                    is UpdateState.Available -> {
                        Text(
                            stringResource(
                                if (current.installable) {
                                    R.string.update_prompt_body
                                } else {
                                    R.string.update_prompt_release_body
                                },
                            ),
                        )
                        failure?.let {
                            Text(
                                text = updateFailureText(it),
                                color = LocalKumihoColors.current.loss,
                            )
                        }
                    }
                    is UpdateState.Downloading -> {
                        LinearProgressIndicator(
                            progress = { current.progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_prompt_progress"),
                        )
                        Text(stringResource(R.string.update_prompt_downloading, current.progress))
                    }
                    is UpdateState.ReadyToInstall -> Text(
                        stringResource(
                            if (canInstall) {
                                R.string.update_prompt_ready_body
                            } else {
                                R.string.update_prompt_allow_body
                            },
                        ),
                    )
                    is UpdateState.Installing ->
                        Text(stringResource(R.string.update_prompt_installing_body))
                    is UpdateState.Installed -> Text(
                        stringResource(R.string.update_prompt_installed_body, current.version),
                    )
                    is UpdateState.Failed -> Text(updateFailureText(current.failure))
                    else -> Unit
                }
                launchError?.let { error ->
                    Text(
                        text = error,
                        color = LocalKumihoColors.current.loss,
                    )
                }
            }
        },
        confirmButton = {
            when (current) {
                is UpdateState.Available -> {
                    val enabled = true
                    if (current.installable) {
                        UpdateConfirmButton(
                            phone = phone,
                            primary = phone,
                            label = stringResource(
                                if (phone) R.string.update_prompt_download else R.string.update_prompt_update,
                            ),
                            icon = if (phone) R.drawable.ic_download else null,
                            onClick = manager::install,
                            enabled = enabled,
                            modifier = Modifier
                                .focusRequester(focus)
                                .testTag("update_prompt_confirm"),
                        )
                    } else {
                        UpdateConfirmButton(
                            phone = phone,
                            primary = phone,
                            label = stringResource(R.string.update_prompt_open),
                            icon = if (phone) R.drawable.ic_download else null,
                            onClick = { openRelease(current.url) },
                            modifier = Modifier
                                .focusRequester(focus)
                                .testTag("update_prompt_confirm"),
                        )
                    }
                }
                is UpdateState.Downloading -> UpdateConfirmButton(
                    phone = phone,
                    primary = false,
                    label = stringResource(R.string.update_prompt_cancel),
                    onClick = dismiss,
                    modifier = Modifier
                        .focusRequester(focus)
                        .testTag("update_prompt_confirm"),
                )
                is UpdateState.ReadyToInstall -> UpdateConfirmButton(
                    phone = phone,
                    primary = phone,
                    label = stringResource(
                        if (canInstall) {
                            R.string.update_prompt_install
                        } else {
                            R.string.update_prompt_allow
                        },
                    ),
                    onClick = if (canInstall) install else allowInstalls,
                    modifier = Modifier
                        .focusRequester(focus)
                        .testTag("update_prompt_confirm"),
                )
                is UpdateState.Installing -> UpdateConfirmButton(
                    phone = phone,
                    primary = false,
                    label = stringResource(R.string.update_prompt_close),
                    onClick = dismiss,
                    modifier = Modifier
                        .focusRequester(focus)
                        .testTag("update_prompt_confirm"),
                )
                is UpdateState.Installed -> UpdateConfirmButton(
                    phone = phone,
                    primary = false,
                    label = stringResource(R.string.update_prompt_close),
                    onClick = dismiss,
                    modifier = Modifier
                        .focusRequester(focus)
                        .testTag("update_prompt_confirm"),
                )
                is UpdateState.Failed -> UpdateConfirmButton(
                    phone = phone,
                    primary = false,
                    label = stringResource(R.string.update_prompt_close),
                    onClick = dismiss,
                    modifier = Modifier
                        .focusRequester(focus)
                        .testTag("update_prompt_confirm"),
                )
                else -> Unit
            }
        },
        dismissButton = {
            if (current is UpdateState.Available ||
                current is UpdateState.ReadyToInstall
            ) {
                TextButton(
                    onClick = dismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("update_prompt_dismiss"),
                ) {
                    Text(stringResource(R.string.update_prompt_later))
                }
            }
        },
    )
}

@Composable
private fun UpdateHeader(current: UpdateState, currentVersion: String) {
    val version = versionOf(current)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.size(42.dp),
            shape = RoundedCornerShape(10.dp),
            color = LocalKumihoColors.current.primarySurface,
            border = BorderStroke(1.dp, LocalKumihoColors.current.primaryLine),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_download),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(
                    when (current) {
                        is UpdateState.Available, is UpdateState.Downloading ->
                            R.string.update_prompt_available_title
                        is UpdateState.ReadyToInstall -> R.string.update_prompt_ready_title
                        is UpdateState.Installing -> R.string.update_prompt_installing_title
                        is UpdateState.Installed -> R.string.update_prompt_installed_title
                        is UpdateState.Failed -> R.string.settings_update_failed
                        else -> R.string.update_prompt_available_title
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (version.isNotBlank()) {
                val targetVersion = versionLabel(version)
                val installed = versionLabel(currentVersion)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = LocalKumihoColors.current.primarySurface,
                        border = BorderStroke(
                            1.dp,
                            LocalKumihoColors.current.primaryLine,
                        ),
                    ) {
                        Text(
                            text = targetVersion,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(
                                horizontal = 8.dp,
                                vertical = 2.dp,
                            ),
                        )
                    }
                    if (installed.isNotBlank() && installed != targetVersion) {
                        Text(
                            text = stringResource(R.string.update_prompt_from, installed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateConfirmButton(
    phone: Boolean,
    primary: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Int? = null,
) {
    if (phone && primary) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            modifier = modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            if (icon != null) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = if (icon != null) 8.dp else 0.dp),
            )
        }
    } else {
        TextButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
        ) {
            Text(label)
        }
    }
}

private fun versionOf(state: UpdateState): String = when (state) {
    is UpdateState.Available -> state.version
    is UpdateState.Downloading -> state.version
    is UpdateState.ReadyToInstall -> state.version
    is UpdateState.Installing -> state.version
    is UpdateState.Installed -> state.version
    else -> ""
}

private fun installedVersion(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
} catch (_: Exception) {
    ""
}

private fun versionLabel(version: String): String {
    val trimmed = version.trim()
    return when {
        trimmed.isEmpty() -> trimmed
        trimmed.startsWith("v") -> trimmed
        else -> "v$trimmed"
    }
}
