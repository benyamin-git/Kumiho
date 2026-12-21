package dev.benyamin.kumiho.ui.settings

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import dev.benyamin.kumiho.BuildConfig
import dev.benyamin.kumiho.engine.Account
import dev.benyamin.kumiho.engine.AccountSummary
import dev.benyamin.kumiho.engine.Accounts
import dev.benyamin.kumiho.engine.Settings
import dev.benyamin.kumiho.ui.account.AccountSectionUi
import dev.benyamin.kumiho.ui.account.AccountUiState
import dev.benyamin.kumiho.ui.components.GlassRoot
import dev.benyamin.kumiho.ui.shell.AppShell
import dev.benyamin.kumiho.ui.shell.Destination
import dev.benyamin.kumiho.ui.shell.ShellNavState
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoTheme
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Renders the Settings screen in the three house themes and writes one PNG per
 * (scene, theme) pair to the app's external files directory, so the design
 * self-check looks at what the emulator actually drew.
 *
 * Scenes: the account and app sections with a loaded sample account and an
 * available update, the Android rows with Advanced open and an overridden row,
 * and the numeric editor holding an inline validation error. This is an extra;
 * it asserts no behaviour. Pull the files with:
 * `adb pull /sdcard/Android/data/dev.benyamin.kumiho.debug/files/settings-screenshots`
 */
class SettingsScreenshotsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val releaseVersion = BuildConfig.VERSION_NAME.removeSuffix("-debug")
    private var theme by mutableStateOf(ThemeId.LIGHT)
    private var state by mutableStateOf(sceneState())
    private var app by mutableStateOf(appState(ThemeId.LIGHT))
    private var glass by mutableStateOf(true)

    @Test
    fun captureTheSettingsScreensInEveryTheme() {
        rule.setContent {
            KumihoTheme(
                colors = PaletteMapping.fromJson(
                    dev.benyamin.kumiho.go.mobile.Mobile.palette(theme.id, KumihoAccent.BLUE.id),
                    theme,
                    KumihoAccent.BLUE,
                ),
            ) {
                // The real glass root and shell, so the capture shows the
                // quiet field, the chrome and the same bars the app draws.
                GlassRoot(enabled = glass, theme = theme) {
                    AppShell(
                        state = ShellNavState(tab = Destination.Settings),
                        onSelectTab = {},
                        onOpenMoreRoute = {},
                        onBack = { false },
                        settings = {
                            SettingsScreen(
                                state = state,
                                appState = app,
                                actions = noOpActions(),
                                account = accountSection(),
                            )
                        },
                    )
                }
            }
        }
        val output = InstrumentationRegistry.getInstrumentation()
            .targetContext
            .getExternalFilesDir("settings-screenshots")
            ?: error("the app has no external files directory")
        output.mkdirs()

        // 1. The top of the list: theme, accent, versions, update, system state.
        rule.runOnIdle {
            state = sceneState()
            app = appState(theme)
        }
        rule.waitForIdle()
        capture(output, "app")
        // The same top of the list with the material turned off.
        rule.runOnIdle { glass = false }
        rule.waitForIdle()
        capture(output, "app-flat")
        rule.runOnIdle { glass = true }
        rule.waitForIdle()

        // 2. The Android rows, the Advanced header and its overridden first row.
        rule.runOnIdle {
            state = sceneState(
                expandedGroups = setOf(SettingsGroup.ANDROID_VPN, SettingsGroup.ADVANCED),
            ).copy(
                snapshot = SETTINGS.copy(overridden = listOf("edge_address")),
            )
        }
        rule.waitForIdle()
        rule.onNodeWithTag(SettingsTags.LIST)
            .performScrollToNode(hasTestTag(SettingsTags.row("kill_switch")))
        rule.waitForIdle()
        capture(output, "advanced")

        // 3. The MTU editor, kept open by a client validation error.
        rule.runOnIdle { state = sceneState(expandedGroups = setOf(SettingsGroup.CONNECTION)) }
        rule.waitForIdle()
        // The previous scene left the lazy list near the bottom; start from
        // the top so the Connection card is composed on the way to MTU.
        rule.onNodeWithTag(SettingsTags.LIST).performScrollToIndex(0)
        rule.waitForIdle()
        // The floating bottom bar sits over the list viewport, so bring the
        // rows after MTU into view: that leaves the MTU row clear of the bar
        // before the tap.
        rule.onNodeWithTag(SettingsTags.LIST)
            .performScrollToNode(hasTestTag(SettingsTags.row("exit_check")))
        rule.waitForIdle()
        rule.onNodeWithTag(SettingsTags.row("mtu")).performClick()
        rule.onNodeWithTag(SettingsTags.DIALOG_FIELD).performTextReplacement("abc")
        rule.onNodeWithTag(SettingsTags.DIALOG_APPLY).performClick()
        rule.waitForIdle()
        capture(output, "editor")
        // The same editor dialog with the material off: opaque dialog rung
        // plus the 50% scrim and the same localized layout.
        rule.runOnIdle { glass = false }
        rule.waitForIdle()
        capture(output, "editor-flat")
        rule.runOnIdle { glass = true }
        rule.waitForIdle()
    }

    private fun capture(output: File, scene: String) {
        for (entry in ThemeId.entries) {
            rule.runOnIdle {
                theme = entry
                app = appState(entry)
            }
            rule.waitForIdle()
            val file = File(output, "t13-$scene-${entry.id}.png")
            file.outputStream().use { stream ->
                rule.onRoot().captureToImage().asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            assertTrue("a screenshot must not be empty: ${file.absolutePath}", file.length() > 0)
        }
    }

    private fun sceneState(
        expandedGroups: Set<SettingsGroup> = setOf(
            SettingsGroup.ACCOUNT,
            SettingsGroup.APP,
            SettingsGroup.APPEARANCE,
            SettingsGroup.ANDROID_VPN,
        ),
    ) = SettingsState(
        loading = false,
        loaded = true,
        snapshot = SETTINGS,
        // A release install shows the tag; the debug suffix and the git
        // describe detail are build noise.
        appVersion = releaseVersion,
        engineVersion = "v$releaseVersion",
        expandedGroups = expandedGroups,
    )

    private fun accountSection() = AccountSectionUi(
        state = AccountUiState(
            loading = false,
            account = ACCOUNT,
            accounts = ACCOUNTS,
            selectedID = "a",
        ),
    )

    private fun appState(theme: ThemeId) = SettingsAppState(
        theme = theme,
        accent = KumihoAccent.BLUE,
        accentPreviews = KumihoAccent.entries.associateWith { accent ->
            PaletteMapping.fromJson(
                dev.benyamin.kumiho.go.mobile.Mobile.palette(theme.id, accent.id),
                theme,
                accent,
            ).primary
        },
        themePreviews = ThemeId.entries.associateWith { candidate ->
            PaletteMapping.fromJson(
                dev.benyamin.kumiho.go.mobile.Mobile.palette(candidate.id, KumihoAccent.BLUE.id),
                candidate,
                KumihoAccent.BLUE,
            )
        },
        accentPalettes = KumihoAccent.entries.associateWith { accent ->
            PaletteMapping.fromJson(
                dev.benyamin.kumiho.go.mobile.Mobile.palette(theme.id, accent.id),
                theme,
                accent,
            )
        },
        alwaysOn = true,
        lockdown = true,
        notificationsAllowed = false,
        battery = BatteryOptimization.OPTIMIZED,
        bypassLoaded = true,
    )

    private fun noOpActions() = SettingsActions(
        onToggleAdvanced = {},
        onToggle = { _, _ -> },
        onApply = { _, _ -> },
        onReset = {},
        onClearError = {},
        onRetryLoad = {},
        onRetryNotice = {},
        onDismissNotice = {},
        onThemeSelected = {},
        onAccentSelected = {},
        onCheckForUpdates = {},
        onOpenRelease = {},
        onOpenNotificationSettings = {},
        onOpenBatterySettings = {},
        onOpenVpnSettings = {},
        onDismissLaunchError = {},
        onToggleBypass = {},
    )

    private companion object {
        val ACCOUNT = Account(
            email = "user@example.com",
            uid = "9f3c2a7d",
            subscribed = true,
            maxBytes = 50L * 1024L * 1024L * 1024L,
            limitedBandwidth = false,
            quotaRemaining = 12L * 1024L * 1024L * 1024L,
            tokenExpires = 2_000_000_000L,
            error = null,
        )

        val ACCOUNTS = Accounts(
            accounts = listOf(
                AccountSummary(
                    id = "a",
                    email = "user@example.com",
                    label = "Home",
                    method = "browser",
                    active = true,
                    reauthRequired = false,
                    lastUsedAt = 1_761_086_400L,
                    quota = null,
                ),
            ),
            active = "a",
            rotation = false,
            threshold = 10,
            lastMethod = "browser",
            notice = null,
            error = null,
        )

        val SETTINGS = Settings(
            socksPort = 1080,
            mtu = 1500,
            exitCheck = true,
            dohProvider = "automatic",
            dnsUpstream = "9.9.9.9",
            edgeAddress = "203.0.113.7",
            upstreamProxy = "http://proxy.example:3128",
            excludeCidrs = listOf("10.0.0.0/8", "192.168.1.0/24"),
            allowLan = false,
            logLevel = "info",
            redactTargets = true,
            killSwitch = "on",
            autoconnect = "on",
            killSwitchEffective = true,
            autoconnectEffective = true,
            quotaPollMinutes = 30,
            overridden = emptyList(),
            tlsSplit = "first-byte",
            httpProxy = true,
            httpProxyPort = 8080,
            solveChallenges = true,
            keepaliveProfile = "standard",
        )
    }
}
