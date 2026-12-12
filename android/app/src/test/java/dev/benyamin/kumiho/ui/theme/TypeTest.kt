package dev.benyamin.kumiho.ui.theme

import androidx.compose.ui.text.font.FontFamily
import dev.benyamin.kumiho.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The App / System font choice. The house scales keep their sizes and weights;
 * only the family changes, per script.
 */
class TypeTest {

    @Test
    fun `the app font is the house default`() {
        for (language in AppLanguage.entries) {
            val chosen = kumihoTypography(language, AppFont.APP)
            val fallback = kumihoTypography(language)
            assertEquals(
                "font family for $language",
                fallback.bodyMedium.fontFamily,
                chosen.bodyMedium.fontFamily,
            )
            assertNotEquals(FontFamily.Default, chosen.bodyMedium.fontFamily)
        }
    }

    @Test
    fun `the system font uses the platform family for both scripts`() {
        assertEquals(
            FontFamily.Default,
            kumihoTypography(AppLanguage.ENGLISH, AppFont.SYSTEM).bodyMedium.fontFamily,
        )
        assertEquals(
            FontFamily.Default,
            kumihoTypography(AppLanguage.PERSIAN, AppFont.SYSTEM).bodyMedium.fontFamily,
        )
    }

    @Test
    fun `font ids normalize to the app font`() {
        assertEquals(AppFont.APP, AppFont.fromId(null))
        assertEquals(AppFont.APP, AppFont.fromId(""))
        assertEquals(AppFont.APP, AppFont.fromId("serif"))
        assertEquals(AppFont.APP, AppFont.fromId("APP"))
        assertEquals(AppFont.APP, AppFont.fromId("app"))
        assertEquals(AppFont.SYSTEM, AppFont.fromId("system"))
    }
}
