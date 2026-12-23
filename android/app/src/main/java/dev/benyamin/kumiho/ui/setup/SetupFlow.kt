package dev.benyamin.kumiho.ui.setup

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.permissions.PermissionController
import dev.benyamin.kumiho.ui.account.MozillaAccountBrowserDialog
import dev.benyamin.kumiho.ui.account.openBrowserSignIn
import dev.benyamin.kumiho.ui.components.GlassBackdrop
import dev.benyamin.kumiho.ui.components.KumihoLoadingState
import dev.benyamin.kumiho.ui.components.glassPageColor
import dev.benyamin.kumiho.vpn.ConnectRequest

/**
 * The setup entry point. It waits for the app-scoped coordinator to hand over a
 * started engine, then owns one rotation-safe [SetupViewModel] keyed by that
 * engine. A service that never starts gets a themed error, never a blank setup
 * screen and never a fake "ready" state.
 */
@Composable
fun SetupRoute(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val serviceState by container.vpnServiceCoordinator.state.collectAsStateWithLifecycle()
    val engine by container.vpnServiceCoordinator.engine.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val appContext = context.applicationContext
    val languagePreference by container.languageRepository.preference.collectAsStateWithLifecycle()
    val client = engine

    if (client == null) {
        SetupWaitingSurface(error = serviceState.error, modifier = modifier)
        return
    }

    val permissions = remember(container) {
        AndroidSetupPermissions(context, container.vpnServiceCoordinator)
    }
    val key = remember(client) { "setup-${System.identityHashCode(client)}" }
    val setupViewModel: SetupViewModel = viewModel(key = key) {
        SetupViewModel(
            engine = EngineSetupEngine(client),
            permissions = permissions,
            persistSetupComplete = { container.appPrefs.setSetupComplete(true) },
            connectNow = { container.vpnServiceCoordinator.connect(ConnectRequest()) },
            openExternalBrowser = { url -> openBrowserSignIn(appContext, url) },
            onRegionBlocked = container.guide::open,
            initialLanguagePreference = container.languageRepository.preference.value,
            initialEffectiveLanguage = container.languageRepository.effective.value,
        )
    }
    SetupFlow(
        viewModel = setupViewModel,
        onLanguageSelected = { value ->
            container.languageRepository.setPreference(value)
            setupViewModel.setLanguage(value)
        },
        onRetryLanguage = { setupViewModel.setLanguage(languagePreference) },
        modifier = modifier,
    )
}

/** Themed loading before the engine is ready; a themed error if it never is. */
@Composable
internal fun SetupWaitingSurface(error: String?, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = glassPageColor(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GlassBackdrop()
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (error == null) {
                    KumihoLoadingState(label = stringResource(R.string.setup_loading))
                } else {
                    Column(
                        modifier = Modifier.padding(dev.benyamin.kumiho.ui.theme.Dimens.Space5),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(dev.benyamin.kumiho.ui.theme.Dimens.Space3),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = stringResource(R.string.setup_engine_unavailable_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.setup_engine_unavailable),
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
}

/**
 * The phone setup host. It owns the ActivityResult launchers (VPN consent,
 * POST_NOTIFICATIONS), the resume polling and the in-app browser window, and
 * renders the shared [SetupScreen]. The TV flow uses [SetupHost] for the same
 * host duties over the same presentation.
 */
@Composable
fun SetupFlow(
    viewModel: SetupViewModel,
    onLanguageSelected: (String) -> Unit = {},
    onRetryLanguage: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        // The result code is not the permission: re-read VpnService.prepare.
        viewModel.onVpnConsentResult()
    }
    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        // The same rule for notifications: ask the system, not a callback value.
        viewModel.onNotificationResult()
    }

    val requestVpn: () -> Unit = {
        val intent = PermissionController.vpnPrepareIntent(context)
        if (intent == null) {
            viewModel.onVpnConsentResult()
        } else {
            try {
                vpnLauncher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                viewModel.onVpnConsentResult()
            }
        }
    }
    val openNotificationSettings: () -> Unit = {
        try {
            context.startActivity(PermissionController.notificationSettingsIntent(context))
        } catch (_: ActivityNotFoundException) {
            viewModel.onNotificationResult()
        }
    }
    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openNotificationSettings()
        }
    }
    val openVpnSettings: () -> Unit = {
        try {
            context.startActivity(PermissionController.vpnSettingsIntent())
        } catch (_: ActivityNotFoundException) {
            viewModel.refreshPermissions()
        }
    }

    // Polling only runs while the screen is resumed; a return from Android's
    // VPN settings is a resume, which is when the OS policy is re-read (R16).
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.setScreenResumed(true)
                    viewModel.refreshPermissions()
                }
                Lifecycle.Event.ON_PAUSE -> viewModel.setScreenResumed(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Back is one step at a time; at the first step the system exits the app.
    BackHandler(enabled = state.step != SetupStep.CONSENT) { viewModel.back() }

    val actions = SetupActions(
        onBack = viewModel::back,
        onContinue = viewModel::next,
        onFinish = { viewModel.finish(connectNow = false) },
        onFinishAndConnect = { viewModel.finish(connectNow = true) },
        onSetConsent = viewModel::setConsentAccepted,
        onStartBrowser = viewModel::startBrowser,
        onOpenBrowser = viewModel::openBrowser,
        onToggleBrowserPaste = viewModel::toggleBrowserPaste,
        onBrowserPasteChange = viewModel::setBrowserPasteValue,
        onSubmitBrowserPaste = viewModel::submitBrowserPaste,
        onSubmitBrowserRedirect = viewModel::submitBrowserRedirect,
        onCancelBrowser = viewModel::cancelBrowser,
        onCloseBrowserWebView = viewModel::closeBrowserWebView,
        onBrowserUnavailable = viewModel::browserUnavailable,
        onSubmitEmail = viewModel::submitEmail,
        onSubmitPassword = viewModel::submitPassword,
        onSubmitCode = viewModel::submitCode,
        onSubmitCaptcha = viewModel::submitCaptcha,
        onCaptchaBrowser = viewModel::submitCaptchaBrowser,
        onRecheckEmailLink = viewModel::recheckEmailLink,
        onResendCode = viewModel::resendCode,
        onRequestVpn = requestVpn,
        onRequestNotifications = requestNotifications,
        onOpenNotificationSettings = openNotificationSettings,
        onOpenVpnSettings = openVpnSettings,
        onLanguageSelected = onLanguageSelected,
        onRetryLanguage = onRetryLanguage,
    )

    SetupScreen(state = state, actions = actions, modifier = modifier)

    val browser = state.browser
    val browserURL = state.browserLaunchURL ?: browser?.url
    if (state.step == SetupStep.SIGN_IN &&
        state.browserWebViewOpen &&
        browser != null &&
        browserURL != null
    ) {
        MozillaAccountBrowserDialog(
            loginId = browser.id,
            url = browserURL,
            onRedirect = viewModel::submitBrowserRedirect,
            onClose = viewModel::closeBrowserWebView,
            onUnavailable = viewModel::browserUnavailable,
        )
    }
}
