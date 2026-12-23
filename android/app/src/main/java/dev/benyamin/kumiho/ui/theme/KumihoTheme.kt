package dev.benyamin.kumiho.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.benyamin.kumiho.data.AppLanguage

/**
 * The active [KumihoColors]. Provided by [KumihoTheme]; components read status
 * roles (profit/loss/warning) that Material's scheme has no slot for.
 */
val LocalKumihoColors = staticCompositionLocalOf<KumihoColors> {
    error("KumihoTheme is not applied")
}

/** The effective UI language, used by shared panes that set their own type. */
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }

/** The active App / System font choice, for panes that build their own type. */
val LocalAppFont = staticCompositionLocalOf { AppFont.APP }

/**
 * True inside the Android TV presentation. Shared Compose screens read it to
 * drop phone-only controls (glass effects, the Android facts card) without
 * forking into a second copy of the screen.
 */
val LocalKumihoTvMode = staticCompositionLocalOf { false }

/** The house colours for the current theme, for reads inside components. */
object KumihoTheme {
    val colors: KumihoColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKumihoColors.current
}

/**
 * Applies the house palette, type scale and shapes. There is no dynamic colour
 * and no Material You: every role comes from the Go palette.
 */
@Composable
fun KumihoTheme(
    colors: KumihoColors,
    language: AppLanguage = AppLanguage.ENGLISH,
    font: AppFont = AppFont.APP,
    content: @Composable () -> Unit,
) {
    ApplySystemBarAppearance(dark = colors.theme != ThemeId.LIGHT)
    CompositionLocalProvider(
        LocalKumihoColors provides colors,
        LocalAppLanguage provides language,
        LocalAppFont provides font,
    ) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(),
            typography = kumihoTypography(language, font),
            shapes = KumihoShapes,
            content = content,
        )
    }
}

/**
 * Status- and navigation-bar icon appearance follows the house theme, not the
 * OS night mode: a stored Dark or OLED choice on a light system must not leave
 * dark system icons on a near-black surface.
 */
@Composable
private fun ApplySystemBarAppearance(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
