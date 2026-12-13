package dev.benyamin.kumiho.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.benyamin.kumiho.go.mobile.Mobile
import dev.benyamin.kumiho.ui.theme.AppFont
import dev.benyamin.kumiho.ui.theme.KumihoAccent
import dev.benyamin.kumiho.ui.theme.KumihoTheme
import dev.benyamin.kumiho.ui.theme.PaletteMapping
import dev.benyamin.kumiho.ui.theme.ThemeId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The appearance block on its own: a live theme card, the accent grid, the two
 * font specimens and the glass switch, with no nested lazy list to hide the
 * lower panels.
 */
class AppearanceSettingsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()

    @Test
    fun theFontAndGlassControlsApplyImmediately() {
        rule.setContent {
            KumihoTheme(
                colors = PaletteMapping.fromJson(
                    Mobile.palette(ThemeId.LIGHT.id, KumihoAccent.BLUE.id),
                    ThemeId.LIGHT,
                    KumihoAccent.BLUE,
                ),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AppearanceSettings(
                        state = SettingsAppState(
                            theme = ThemeId.LIGHT,
                            accent = KumihoAccent.BLUE,
                        ),
                        actions = actions(),
                    )
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag(SettingsTags.fontOption(AppFont.SYSTEM.id))
            .performScrollTo()
            .performClick()
        rule.onNodeWithTag(SettingsTags.GLASS_TOGGLE)
            .performScrollTo()
            .performClick()

        assertEquals(listOf("font-system", "glass-false"), calls)
    }

    private fun actions() = SettingsActions(
        onToggleAdvanced = {},
        onToggle = { _, _ -> },
        onApply = { _, _ -> },
        onReset = {},
        onClearError = {},
        onRetryLoad = {},
        onRetryNotice = {},
        onDismissNotice = {},
        onThemeSelected = { calls += "theme-${it.id}" },
        onAccentSelected = { calls += "accent-${it.id}" },
        onFontSelected = { calls += "font-${it.id}" },
        onGlassChanged = { calls += "glass-$it" },
        onCheckForUpdates = {},
        onOpenRelease = {},
        onOpenNotificationSettings = {},
        onOpenBatterySettings = {},
        onOpenVpnSettings = {},
        onDismissLaunchError = {},
        onToggleBypass = {},
    )
}
