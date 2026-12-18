package dev.benyamin.kumiho.ui.theme

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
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
        val labelStyle = mutableStateOf<TextStyle?>(null)
        rule.setContent {
            KumihoTheme(colors = palette, font = AppFont.SYSTEM) {
                val family = MaterialTheme.typography.bodyMedium.fontFamily
                val sectionLabel = kumihoSectionLabelStyle()
                SideEffect {
                    captured.value = family
                    labelStyle.value = sectionLabel
                }
            }
        }
        rule.waitForIdle()

        assertEquals(FontFamily.Default, captured.value)
        val style = requireNotNull(labelStyle.value)
        assertEquals(FontFamily.Default, style.fontFamily)
        assertSectionLabelShape(style)
    }

    @Test
    fun theAppFontKeepsTheHouseFamily() {
        val captured = mutableStateOf<FontFamily?>(null)
        val labelStyle = mutableStateOf<TextStyle?>(null)
        rule.setContent {
            KumihoTheme(colors = palette, font = AppFont.APP) {
                val family = MaterialTheme.typography.bodyMedium.fontFamily
                val sectionLabel = kumihoSectionLabelStyle()
                SideEffect {
                    captured.value = family
                    labelStyle.value = sectionLabel
                }
            }
        }
        rule.waitForIdle()

        assertEquals(KumihoTypography.bodyMedium.fontFamily, captured.value)
        val style = requireNotNull(labelStyle.value)
        assertEquals(KumihoTypography.bodyMedium.fontFamily, style.fontFamily)
        assertSectionLabelShape(style)
    }

    private fun assertSectionLabelShape(style: TextStyle) {
        assertEquals(12.sp, style.fontSize)
        assertEquals(16.sp, style.lineHeight)
        assertEquals(FontWeight.Medium, style.fontWeight)
        assertEquals(0.14.em, style.letterSpacing)
    }
}
