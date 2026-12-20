package dev.benyamin.kumiho.ui

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.benyamin.kumiho.AppContainer
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.data.PaletteState
import dev.benyamin.kumiho.ui.components.GlassRoot
import dev.benyamin.kumiho.ui.components.KumihoLoadingState
import dev.benyamin.kumiho.ui.dashboard.DashboardRoute
import dev.benyamin.kumiho.ui.diagnostics.DiagnosticsRoute
import dev.benyamin.kumiho.ui.guide.BlockedRegionGuide
import dev.benyamin.kumiho.ui.locations.LocationsRoute
import dev.benyamin.kumiho.ui.logs.LogsRoute
import dev.benyamin.kumiho.ui.settings.SettingsRoute
import dev.benyamin.kumiho.ui.setup.SetupRoute
import dev.benyamin.kumiho.ui.shell.AppShell
import dev.benyamin.kumiho.ui.shell.Destination
import dev.benyamin.kumiho.ui.shell.MoreRoute
import dev.benyamin.kumiho.ui.shell.ShellNavigation
import dev.benyamin.kumiho.ui.theme.Dimens
import dev.benyamin.kumiho.ui.theme.KumihoShapes
import dev.benyamin.kumiho.ui.theme.KumihoTheme
import dev.benyamin.kumiho.ui.theme.kumihoTypography
import dev.benyamin.kumiho.ui.tv.TvRoot
import dev.benyamin.kumiho.ui.tv.theme.TvKumihoTheme
import dev.benyamin.kumiho.ui.update.UpdatePromptHost

/**
 * The app root. It renders nothing themed until the stored palette has loaded,
 * so a dark or OLED choice never flashes light; a palette failure gets its own
 * explicit surface rather than a raw-colour fallback.
 *
 * [isTv] picks the ten-foot presentation; both branches share the container,
 * the engine and every view model.
 */
@Composable
fun KumihoApp(
    container: AppContainer,
    isTv: Boolean,
    tvConnectRequested: Boolean = false,
    onTvConnectConsumed: () -> Unit = {},
) {
    val paletteState by container.themeRepository.state.collectAsStateWithLifecycle()
    val language by container.languageRepository.effective.collectAsStateWithLifecycle()
    val font by container.fontRepository.preference.collectAsStateWithLifecycle()
    val baseContext = LocalContext.current
    // LocalContext is replaced below with a configuration context. Capture the
    // activity's result registry first: ActivityResultRegistryOwner's default
    // is derived from LocalContext, and a plain context would hide the launchers.
    val activityResultRegistryOwner = checkNotNull(LocalActivityResultRegistryOwner.current) {
        "KumihoApp needs an ActivityResultRegistryOwner"
    }
    val localizedContext = remember(language, baseContext) {
        container.languageRepository.localizedContext(baseContext)
    }
    // null means "not read yet": a returning user must never see the setup
    // screen flash before the stored completion arrives.
    val setupComplete by container.appPrefs.setupComplete
        .collectAsStateWithLifecycle(initialValue = null)
    val nav = remember { ShellNavigation() }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalActivityResultRegistryOwner provides activityResultRegistryOwner,
        LocalConfiguration provides localizedContext.resources.configuration,
        LocalLayoutDirection provides if (language == AppLanguage.PERSIAN) {
            LayoutDirection.Rtl
        } else {
            LayoutDirection.Ltr
        },
    ) {
        when (val state = paletteState) {
            PaletteState.Loading -> KumihoLoadingSurface()
            is PaletteState.Error -> PaletteErrorSurface(
                message = state.message,
                language = language,
                onRetry = container.themeRepository::retry,
            )
            is PaletteState.Ready -> {
                val guideOpen by container.guide.visible.collectAsStateWithLifecycle()
                // The phone glass material is app-wide and must resolve before
                // the first paint, so a stored `off` never flashes the field.
                val glass by container.glassRepository.enabled.collectAsStateWithLifecycle()
                if (isTv) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        TvKumihoTheme(colors = state.colors, language = language, font = font) {
                            TvRoot(
                                container = container,
                                tvConnectRequested = tvConnectRequested,
                                onConnectConsumed = onTvConnectConsumed,
                            )
                        }
                        // The guide covers the shell; it is reached from setup,
                        // Settings → Region and the dashboard notice.
                        if (guideOpen) {
                            TvKumihoTheme(colors = state.colors, language = language, font = font) {
                                BlockedRegionGuide(
                                    container = container,
                                    onClose = container.guide::close,
                                )
                            }
                        }
                        if (setupComplete == true) {
                            TvKumihoTheme(colors = state.colors, language = language, font = font) {
                                UpdatePromptHost(container, phone = false)
                            }
                        }
                    }
                } else {
                    KumihoTheme(colors = state.colors, language = language, font = font) {
                        if (setupComplete == null || glass == null) {
                            SetupGateLoading()
                        } else {
                            // One quiet field per full-screen route: the field
                            // and app shell share one chrome haze source, and
                            // the guide/update prompt reuse the glass root.
                            GlassRoot(
                                enabled = glass == true,
                                theme = state.colors.theme,
                                accent = state.colors.accent,
                            ) {
                                if (guideOpen) {
                                    BlockedRegionGuide(
                                        container = container,
                                        onClose = container.guide::close,
                                        phoneSheet = true,
                                    )
                                } else {
                                    when (setupComplete) {
                                        false -> SetupRoute(container)
                                        true -> {
                                            var splitRequest by rememberSaveable { mutableStateOf(0) }
                                            AppShell(
                                                nav = nav,
                                                home = { DashboardRoute(container) },
                                                locations = { LocationsRoute(container) },
                                                settings = {
                                                    SettingsRoute(
                                                        container = container,
                                                        openSplitRequest = splitRequest,
                                                        onOpenSplitRequestConsumed = {
                                                            splitRequest = 0
                                                        },
                                                    )
                                                },
                                                logs = { LogsRoute(container) },
                                                diagnostics = {
                                                    DiagnosticsRoute(
                                                        container = container,
                                                        onOpenLogs = {
                                                            nav.openMoreRoute(MoreRoute.Logs)
                                                        },
                                                        onOpenSplitTunneling = {
                                                            splitRequest += 1
                                                            nav.selectTab(Destination.Settings)
                                                        },
                                                    )
                                                },
                                            )
                                        }
                                        null -> Unit
                                    }
                                    if (setupComplete == true) {
                                        UpdatePromptHost(container)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The themed wait while the stored setup state is read from DataStore. */
@Composable
private fun SetupGateLoading() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            KumihoLoadingState(label = stringResource(R.string.setup_loading))
        }
    }
}

/** The frame or two before the palette; the splash theme is still painted. */
@Composable
private fun KumihoLoadingSurface() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorResource(R.color.kumiho_background),
    ) {}
}

/**
 * The explicit palette-error surface. It uses the qualified neutral resource
 * colours (never a raw accent) and a border-only retry control, so no Material
 * default purple is ever visible.
 */
@Composable
private fun PaletteErrorSurface(
    message: String,
    language: AppLanguage,
    onRetry: () -> Unit,
) {
    val background = colorResource(R.color.kumiho_background)
    val foreground = colorResource(R.color.kumiho_on_surface)
    MaterialTheme(typography = kumihoTypography(language), shapes = KumihoShapes) {
        Surface(modifier = Modifier.fillMaxSize(), color = background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(Dimens.Space5),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.Space3, Alignment.CenterVertically),
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    text = stringResource(R.string.theme_unavailable),
                    style = MaterialTheme.typography.titleLarge,
                    color = foreground,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = foreground,
                    textAlign = TextAlign.Center,
                )
                Surface(
                    onClick = onRetry,
                    shape = MaterialTheme.shapes.small,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, foreground.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = stringResource(R.string.common_retry),
                        style = MaterialTheme.typography.labelLarge,
                        color = foreground,
                        modifier = Modifier.padding(horizontal = Dimens.Space4, vertical = Dimens.Space2),
                    )
                }
            }
        }
    }
}
