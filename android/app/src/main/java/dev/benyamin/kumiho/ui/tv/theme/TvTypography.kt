package dev.benyamin.kumiho.ui.tv.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Typography
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.ui.theme.AppFont
import dev.benyamin.kumiho.ui.theme.KumihoLatinFontFamily
import dev.benyamin.kumiho.ui.theme.KumihoPersianFontFamily

/**
 * The ten-foot type scale: exactly 16/18/20/24/32/40sp in the house script
 * families. This is the approved house-style departure from the phone's
 * 12/14/16/20/24/32sp scale. The App / System font choice swaps only the
 * family; sizes, weights and line heights stay the same.
 */
private fun tvScale(family: FontFamily): Typography = Typography(
    displayLarge = tvStyle(40, 48, FontWeight.Bold, family),
    displayMedium = tvStyle(40, 48, FontWeight.Bold, family),
    displaySmall = tvStyle(32, 40, FontWeight.Bold, family),
    headlineLarge = tvStyle(32, 40, FontWeight.Bold, family),
    headlineMedium = tvStyle(24, 32, FontWeight.SemiBold, family),
    headlineSmall = tvStyle(24, 32, FontWeight.SemiBold, family),
    titleLarge = tvStyle(24, 32, FontWeight.SemiBold, family),
    titleMedium = tvStyle(20, 28, FontWeight.SemiBold, family),
    titleSmall = tvStyle(18, 24, FontWeight.SemiBold, family),
    bodyLarge = tvStyle(18, 26, FontWeight.Normal, family),
    bodyMedium = tvStyle(18, 26, FontWeight.Normal, family),
    bodySmall = tvStyle(16, 22, FontWeight.Normal, family),
    labelLarge = tvStyle(18, 24, FontWeight.SemiBold, family),
    labelMedium = tvStyle(16, 22, FontWeight.Medium, family),
    labelSmall = tvStyle(16, 20, FontWeight.Normal, family),
)

/** Persian keeps the TV sizes with more line height. */
private fun persianTvScale(family: FontFamily): Typography = Typography(
    displayLarge = tvStyle(40, 56, FontWeight.Bold, family),
    displayMedium = tvStyle(40, 56, FontWeight.Bold, family),
    displaySmall = tvStyle(32, 46, FontWeight.Bold, family),
    headlineLarge = tvStyle(32, 46, FontWeight.Bold, family),
    headlineMedium = tvStyle(24, 34, FontWeight.SemiBold, family),
    headlineSmall = tvStyle(24, 34, FontWeight.SemiBold, family),
    titleLarge = tvStyle(24, 34, FontWeight.SemiBold, family),
    titleMedium = tvStyle(20, 28, FontWeight.SemiBold, family),
    titleSmall = tvStyle(18, 26, FontWeight.SemiBold, family),
    bodyLarge = tvStyle(18, 30, FontWeight.Normal, family),
    bodyMedium = tvStyle(18, 30, FontWeight.Normal, family),
    bodySmall = tvStyle(16, 27, FontWeight.Normal, family),
    labelLarge = tvStyle(18, 27, FontWeight.Medium, family),
    labelMedium = tvStyle(16, 24, FontWeight.Medium, family),
    labelSmall = tvStyle(16, 24, FontWeight.Normal, family),
)

/** The Latin/UI TV scale in the house family. */
val TvTypography: Typography = tvScale(KumihoLatinFontFamily)

/** The Persian TV scale in Vazirmatn. */
val PersianTvTypography: Typography = persianTvScale(KumihoPersianFontFamily)

/** The Latin/UI TV scale in the platform UI font. */
internal val SystemTvTypography: Typography = tvScale(FontFamily.Default)

/** The Persian TV scale in the platform UI font (system fallback per glyph). */
internal val SystemPersianTvTypography: Typography = persianTvScale(FontFamily.Default)

/** The TV type scale for the effective language and font choice. */
fun tvTypography(
    language: AppLanguage,
    font: AppFont = AppFont.APP,
): Typography = when {
    font == AppFont.SYSTEM && language == AppLanguage.PERSIAN -> SystemPersianTvTypography
    font == AppFont.SYSTEM -> SystemTvTypography
    language == AppLanguage.PERSIAN -> PersianTvTypography
    else -> TvTypography
}

private fun tvStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
    family: FontFamily = KumihoLatinFontFamily,
): TextStyle = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontFeatureSettings = "tnum",
)
