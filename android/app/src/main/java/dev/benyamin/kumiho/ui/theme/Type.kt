package dev.benyamin.kumiho.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.data.AppLanguage

/** The App font setting: the house families or the platform UI font. */
enum class AppFont(val id: String) {
    APP("app"),
    SYSTEM("system"),
    ;

    companion object {
        /** The house default. */
        val Default: AppFont = APP

        /** Resolves a stored id; absent or unknown means the app font. */
        fun fromId(id: String?): AppFont = entries.firstOrNull { it.id == id } ?: Default
    }
}

/** JetBrains Mono is the Latin/UI family; one variable file covers 400–700. */
internal val KumihoLatinFontFamily = FontFamily(
    jetBrainsMono(FontWeight.Normal, 400),
    jetBrainsMono(FontWeight.Medium, 500),
    jetBrainsMono(FontWeight.SemiBold, 600),
    jetBrainsMono(FontWeight.Bold, 700),
)

private fun jetBrainsMono(weight: FontWeight, wght: Int) = Font(
    resId = R.font.jetbrains_mono_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(wght)),
)

/** Vazirmatn is the Persian family, not a second Latin family. */
internal val KumihoPersianFontFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

/**
 * A closed scale, house rule: 12 / 14 / 16 / 20 / 24 / 32sp. Every Material
 * slot maps onto one of those six sizes; hierarchy is weight and size only,
 * never a display/body pairing within a script.
 */
private fun style(
    size: Int,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: Int,
    family: FontFamily = KumihoLatinFontFamily,
    tracking: Double = 0.0,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.em,
    fontFeatureSettings = "tnum",
)

/** The Latin/UI scale; only the family varies between App and System. */
private fun latinScale(family: FontFamily) = Typography(
    displayLarge = style(32, FontWeight.Bold, lineHeight = 38, family = family, tracking = -0.02),
    displayMedium = style(24, FontWeight.Bold, lineHeight = 30, family = family, tracking = -0.02),
    displaySmall = style(24, FontWeight.Bold, lineHeight = 30, family = family, tracking = -0.02),
    headlineLarge = style(24, FontWeight.Bold, lineHeight = 30, family = family, tracking = -0.02),
    headlineMedium = style(20, FontWeight.SemiBold, lineHeight = 26, family = family, tracking = -0.01),
    headlineSmall = style(20, FontWeight.SemiBold, lineHeight = 26, family = family, tracking = -0.01),
    titleLarge = style(20, FontWeight.SemiBold, lineHeight = 26, family = family, tracking = -0.01),
    titleMedium = style(16, FontWeight.SemiBold, lineHeight = 24, family = family),
    titleSmall = style(14, FontWeight.SemiBold, lineHeight = 20, family = family),
    bodyLarge = style(16, lineHeight = 24, family = family),
    bodyMedium = style(14, lineHeight = 20, family = family),
    bodySmall = style(12, lineHeight = 16, family = family),
    labelLarge = style(14, FontWeight.SemiBold, lineHeight = 20, family = family),
    labelMedium = style(12, FontWeight.Medium, lineHeight = 16, family = family),
    labelSmall = style(12, lineHeight = 16, family = family),
)

/**
 * Persian keeps the six house sizes. Vazirmatn needs more vertical room:
 * body at 1.6, labels at 1.5 and headings at 1.25–1.3. Persian never takes
 * tracking or uppercase.
 */
private fun persianScale(family: FontFamily) = Typography(
    displayLarge = style(32, FontWeight.Bold, lineHeight = 40, family = family),
    displayMedium = style(24, FontWeight.Bold, lineHeight = 31, family = family),
    displaySmall = style(24, FontWeight.Bold, lineHeight = 31, family = family),
    headlineLarge = style(24, FontWeight.Bold, lineHeight = 31, family = family),
    headlineMedium = style(20, FontWeight.SemiBold, lineHeight = 26, family = family),
    headlineSmall = style(20, FontWeight.SemiBold, lineHeight = 26, family = family),
    titleLarge = style(20, FontWeight.SemiBold, lineHeight = 26, family = family),
    titleMedium = style(16, FontWeight.SemiBold, lineHeight = 26, family = family),
    titleSmall = style(14, FontWeight.SemiBold, lineHeight = 22, family = family),
    bodyLarge = style(16, lineHeight = 26, family = family),
    bodyMedium = style(14, lineHeight = 22, family = family),
    bodySmall = style(12, lineHeight = 20, family = family),
    labelLarge = style(14, FontWeight.Medium, lineHeight = 22, family = family),
    labelMedium = style(12, FontWeight.Medium, lineHeight = 18, family = family),
    labelSmall = style(12, lineHeight = 20, family = family),
)

/** The Latin/UI house type scale. */
val KumihoTypography: Typography = latinScale(KumihoLatinFontFamily)

/** The Persian house type scale. */
val PersianKumihoTypography: Typography = persianScale(KumihoPersianFontFamily)

/** The Latin/UI scale in the platform UI font. */
internal val SystemKumihoTypography: Typography = latinScale(FontFamily.Default)

/** The Persian scale in the platform UI font (system fallback per glyph). */
internal val SystemPersianKumihoTypography: Typography = persianScale(FontFamily.Default)

/**
 * The static App-font section label (uppercase Latin carries the house
 * tracking; Persian does not). UI call sites use [kumihoSectionLabelStyle] so
 * the family follows the App/System font setting.
 */
val KumihoSectionLabel = style(
    12,
    FontWeight.Medium,
    lineHeight = 16,
    tracking = 0.14,
)

/**
 * The English section/field label shape (12sp medium, 16sp line height,
 * 0.14em tracking) derived from a Material type slot so the family and font
 * features follow the active App/System font choice.
 */
fun sectionLabelStyle(base: TextStyle): TextStyle = base.copy(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.14.em,
)

/** The English section/field label style for the active Material type scale. */
@Composable
fun kumihoSectionLabelStyle(): TextStyle =
    sectionLabelStyle(MaterialTheme.typography.labelMedium)

/** The type scale for the effective language and font choice. */
fun kumihoTypography(
    language: AppLanguage,
    font: AppFont = AppFont.APP,
): Typography = when {
    font == AppFont.SYSTEM && language == AppLanguage.PERSIAN -> SystemPersianKumihoTypography
    font == AppFont.SYSTEM -> SystemKumihoTypography
    language == AppLanguage.PERSIAN -> PersianKumihoTypography
    else -> KumihoTypography
}
