package dev.benyamin.kumiho.ui.theme

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.font.FontFamily
import dev.benyamin.kumiho.go.mobile.Mobile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The theme must thread the App / System choice into the Material type scale;
 * the choice only swaps the family, never a size or weight.
 */
class FontThemeTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val palette = PaletteMapping.fromJson(
        Mobile.palette(ThemeId.LIGHT.id, KumihoAccent.BLUE.id),
        ThemeId.LIGHT,
        KumihoAccent.BLUE,
    )

    @Test
    fun theSystemFontReachesTheMaterialScale() {
        val captured = mutableStateOf<FontFamily?>(null)
        rule.setContent {
            KumihoTheme(colors = palette, font = AppFont.SYSTEM) {
                val family = MaterialTheme.typography.bodyMedium.fontFamily
                SideEffect { captured.value = family }
            }
        }
        rule.waitForIdle()

        assertEquals(FontFamily.Default, captured.value)
    }

    @Test
    fun theAppFontKeepsTheHouseFamily() {
        val captured = mutableStateOf<FontFamily?>(null)
        rule.setContent {
            KumihoTheme(colors = palette, font = AppFont.APP) {
                val family = MaterialTheme.typography.bodyMedium.fontFamily
                SideEffect { captured.value = family }
            }
        }
        rule.waitForIdle()

        assertEquals(KumihoTypography.bodyMedium.fontFamily, captured.value)
    }
}
