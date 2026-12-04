package dev.benyamin.kumiho.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.data.AppLanguage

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

/** The Latin/UI house type scale. */
val KumihoTypography = Typography(
    displayLarge = style(32, FontWeight.Bold, lineHeight = 38, tracking = -0.02),
    displayMedium = style(24, FontWeight.Bold, lineHeight = 30, tracking = -0.02),
    displaySmall = style(24, FontWeight.Bold, lineHeight = 30, tracking = -0.02),
    headlineLarge = style(24, FontWeight.Bold, lineHeight = 30, tracking = -0.02),
    headlineMedium = style(20, FontWeight.SemiBold, lineHeight = 26, tracking = -0.01),
    headlineSmall = style(20, FontWeight.SemiBold, lineHeight = 26, tracking = -0.01),
    titleLarge = style(20, FontWeight.SemiBold, lineHeight = 26, tracking = -0.01),
    titleMedium = style(16, FontWeight.SemiBold, lineHeight = 24),
    titleSmall = style(14, FontWeight.SemiBold, lineHeight = 20),
    bodyLarge = style(16, lineHeight = 24),
    bodyMedium = style(14, lineHeight = 20),
    bodySmall = style(12, lineHeight = 16),
    labelLarge = style(14, FontWeight.SemiBold, lineHeight = 20),
    labelMedium = style(12, FontWeight.Medium, lineHeight = 16),
    labelSmall = style(12, lineHeight = 16),
)

/** Uppercase Latin section labels carry the house tracking; Persian does not. */
val KumihoSectionLabel = style(
    12,
    FontWeight.Medium,
    lineHeight = 16,
    tracking = 0.14,
)

/**
 * Persian keeps the six house sizes. Vazirmatn needs more vertical room:
 * body at 1.6, labels at 1.5 and headings at 1.25–1.3. Persian never takes
 * tracking or uppercase.
 */
val PersianKumihoTypography = Typography(
    displayLarge = style(32, FontWeight.Bold, lineHeight = 40, family = KumihoPersianFontFamily),
    displayMedium = style(24, FontWeight.Bold, lineHeight = 31, family = KumihoPersianFontFamily),
    displaySmall = style(24, FontWeight.Bold, lineHeight = 31, family = KumihoPersianFontFamily),
    headlineLarge = style(24, FontWeight.Bold, lineHeight = 31, family = KumihoPersianFontFamily),
    headlineMedium = style(20, FontWeight.SemiBold, lineHeight = 26, family = KumihoPersianFontFamily),
    headlineSmall = style(20, FontWeight.SemiBold, lineHeight = 26, family = KumihoPersianFontFamily),
    titleLarge = style(20, FontWeight.SemiBold, lineHeight = 26, family = KumihoPersianFontFamily),
    titleMedium = style(16, FontWeight.SemiBold, lineHeight = 26, family = KumihoPersianFontFamily),
    titleSmall = style(14, FontWeight.SemiBold, lineHeight = 22, family = KumihoPersianFontFamily),
    bodyLarge = style(16, lineHeight = 26, family = KumihoPersianFontFamily),
    bodyMedium = style(14, lineHeight = 22, family = KumihoPersianFontFamily),
    bodySmall = style(12, lineHeight = 20, family = KumihoPersianFontFamily),
    labelLarge = style(14, FontWeight.Medium, lineHeight = 22, family = KumihoPersianFontFamily),
    labelMedium = style(12, FontWeight.Medium, lineHeight = 18, family = KumihoPersianFontFamily),
    labelSmall = style(12, lineHeight = 20, family = KumihoPersianFontFamily),
)

/** The type scale for the effective language. */
fun kumihoTypography(language: AppLanguage): Typography =
    if (language == AppLanguage.PERSIAN) PersianKumihoTypography else KumihoTypography
