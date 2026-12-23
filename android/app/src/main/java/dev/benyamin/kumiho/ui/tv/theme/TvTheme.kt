package dev.benyamin.kumiho.ui.tv.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ColorScheme
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Shapes
import androidx.tv.material3.Typography
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.ui.theme.AppFont
import dev.benyamin.kumiho.ui.theme.KumihoColors
import dev.benyamin.kumiho.ui.theme.KumihoShapes
import dev.benyamin.kumiho.ui.theme.LocalAppFont
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoColors
import dev.benyamin.kumiho.ui.theme.LocalKumihoTvMode

/**
 * Applies the house palette to both Material themes. No raw hex lives here:
 * every role is the matching [KumihoColors] role. The phone `KumihoTheme`
 * remains the only theme for phone routes; the Material 3 theme is supplied
 * too because the shared sign-in and editor text fields are Material 3.
 */
@Composable
fun TvKumihoTheme(
    colors: KumihoColors,
    language: AppLanguage = AppLanguage.ENGLISH,
    font: AppFont = AppFont.APP,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalKumihoColors provides colors,
        LocalAppLanguage provides language,
        LocalAppFont provides font,
    ) {
        androidx.compose.material3.MaterialTheme(
            colorScheme = colors.toColorScheme(),
            typography = if (language == AppLanguage.PERSIAN) {
                if (font == AppFont.SYSTEM) PersianSystemTvM3Typography else PersianTvM3Typography
            } else {
                if (font == AppFont.SYSTEM) SystemTvM3Typography else EnglishTvM3Typography
            },
            shapes = KumihoShapes,
        ) {
            // Phone screens reused on TV need a visible remote focus ring on
            // every focused control: Material 3 1.5's inset ring, in the
            // house primary, on top of the same ripple for raw clickables.
            CompositionLocalProvider(
                LocalRippleThemeConfiguration provides RippleDefaults.InsetFocusRingThemeConfiguration,
                LocalRippleConfiguration provides RippleConfiguration(
                    focus = RippleConfiguration.Focus.InsetRing(
                        outerStrokeColor = colors.primary,
                        // Primary-filled controls hide the outer ring in their
                        // own fill; the contrasting inner stroke keeps focus
                        // visible there too.
                        innerStrokeColor = colors.onPrimary,
                    ),
                ),
                LocalKumihoTvMode provides true,
            ) {
                MaterialTheme(
                    colorScheme = colors.toTvColorScheme(),
                    typography = tvTypography(language, font),
                    shapes = TvShapes,
                    content = content,
                )
            }
        }
    }
}

/** The TV radius scale mirrors the house 6/8/12/16 scale. */
val TvShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

/**
 * The same TV scale expressed for Compose Material 3, used only where a shared
 * phone pane (sign-in, browser waiting) is embedded in a TV page.
 */
val TvM3Typography: androidx.compose.material3.Typography
    @Composable
    @ReadOnlyComposable
    get() = when {
        LocalAppLanguage.current == AppLanguage.PERSIAN &&
            LocalAppFont.current == AppFont.SYSTEM -> PersianSystemTvM3Typography
        LocalAppLanguage.current == AppLanguage.PERSIAN -> PersianTvM3Typography
        LocalAppFont.current == AppFont.SYSTEM -> SystemTvM3Typography
        else -> EnglishTvM3Typography
    }

private fun tvM3(scale: Typography): androidx.compose.material3.Typography =
    androidx.compose.material3.Typography(
        displayLarge = scale.displayLarge,
        displayMedium = scale.displayMedium,
        displaySmall = scale.displaySmall,
        headlineLarge = scale.headlineLarge,
        headlineMedium = scale.headlineMedium,
        headlineSmall = scale.headlineSmall,
        titleLarge = scale.titleLarge,
        titleMedium = scale.titleMedium,
        titleSmall = scale.titleSmall,
        bodyLarge = scale.bodyLarge,
        bodyMedium = scale.bodyMedium,
        bodySmall = scale.bodySmall,
        labelLarge = scale.labelLarge,
        labelMedium = scale.labelMedium,
        labelSmall = scale.labelSmall,
    )

private val EnglishTvM3Typography = tvM3(TvTypography)
private val PersianTvM3Typography = tvM3(PersianTvTypography)
private val SystemTvM3Typography = tvM3(SystemTvTypography)
private val PersianSystemTvM3Typography = tvM3(SystemPersianTvTypography)

/**
 * TV Material has a different role list than Material 3. Status colours live in
 * [LocalKumihoColors] and are read directly by TV components.
 */
fun KumihoColors.toTvColorScheme(): ColorScheme = ColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    inversePrimary = inversePrimary,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    onTertiary = onTertiary,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    background = background,
    onBackground = onBackground,
    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surfaceContainerLow,
    onSurfaceVariant = onSurfaceVariant,
    surfaceTint = surfaceTint,
    inverseSurface = inverseSurface,
    inverseOnSurface = inverseOnSurface,
    error = error,
    onError = onError,
    errorContainer = errorContainer,
    onErrorContainer = onErrorContainer,
    border = outline,
    borderVariant = outlineVariant,
    scrim = scrim,
)
