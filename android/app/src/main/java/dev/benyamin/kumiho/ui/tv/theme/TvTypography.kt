package dev.benyamin.kumiho.ui.tv.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Typography
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.ui.theme.KumihoLatinFontFamily
import dev.benyamin.kumiho.ui.theme.KumihoPersianFontFamily

/**
 * The ten-foot type scale: exactly 16/18/20/24/32/40sp in the house script
 * families. This is the approved house-style departure from the phone's
 * 12/14/16/20/24/32sp scale.
 */
val TvTypography: Typography = Typography(
    displayLarge = tvStyle(40, 48, FontWeight.Bold),
    displayMedium = tvStyle(40, 48, FontWeight.Bold),
    displaySmall = tvStyle(32, 40, FontWeight.Bold),
    headlineLarge = tvStyle(32, 40, FontWeight.Bold),
    headlineMedium = tvStyle(24, 32, FontWeight.SemiBold),
    headlineSmall = tvStyle(24, 32, FontWeight.SemiBold),
    titleLarge = tvStyle(24, 32, FontWeight.SemiBold),
    titleMedium = tvStyle(20, 28, FontWeight.SemiBold),
    titleSmall = tvStyle(18, 24, FontWeight.SemiBold),
    bodyLarge = tvStyle(18, 26),
    bodyMedium = tvStyle(18, 26),
    bodySmall = tvStyle(16, 22),
    labelLarge = tvStyle(18, 24, FontWeight.SemiBold),
    labelMedium = tvStyle(16, 22, FontWeight.Medium),
    labelSmall = tvStyle(16, 20),
)

/** Persian keeps the TV sizes with Vazirmatn and more line height. */
val PersianTvTypography: Typography = Typography(
    displayLarge = tvStyle(40, 56, FontWeight.Bold, KumihoPersianFontFamily),
    displayMedium = tvStyle(40, 56, FontWeight.Bold, KumihoPersianFontFamily),
    displaySmall = tvStyle(32, 46, FontWeight.Bold, KumihoPersianFontFamily),
    headlineLarge = tvStyle(32, 46, FontWeight.Bold, KumihoPersianFontFamily),
    headlineMedium = tvStyle(24, 34, FontWeight.SemiBold, KumihoPersianFontFamily),
    headlineSmall = tvStyle(24, 34, FontWeight.SemiBold, KumihoPersianFontFamily),
    titleLarge = tvStyle(24, 34, FontWeight.SemiBold, KumihoPersianFontFamily),
    titleMedium = tvStyle(20, 28, FontWeight.SemiBold, KumihoPersianFontFamily),
    titleSmall = tvStyle(18, 26, FontWeight.SemiBold, KumihoPersianFontFamily),
    bodyLarge = tvStyle(18, 30, FontWeight.Normal, KumihoPersianFontFamily),
    bodyMedium = tvStyle(18, 30, FontWeight.Normal, KumihoPersianFontFamily),
    bodySmall = tvStyle(16, 27, FontWeight.Normal, KumihoPersianFontFamily),
    labelLarge = tvStyle(18, 27, FontWeight.Medium, KumihoPersianFontFamily),
    labelMedium = tvStyle(16, 24, FontWeight.Medium, KumihoPersianFontFamily),
    labelSmall = tvStyle(16, 24, FontWeight.Normal, KumihoPersianFontFamily),
)

/** The TV type scale for the effective language. */
fun tvTypography(language: AppLanguage): Typography =
    if (language == AppLanguage.PERSIAN) PersianTvTypography else TvTypography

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
