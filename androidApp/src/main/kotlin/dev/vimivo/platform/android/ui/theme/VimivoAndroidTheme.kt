@file:Suppress("ArgumentListWrapping", "CyclomaticComplexMethod", "ImportOrdering", "MaximumLineLength", "MaxLineLength")

package dev.vimivo.platform.android.ui.theme

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import dev.vimivo.settings.AccentColor
import dev.vimivo.settings.AppSettings
import dev.vimivo.settings.ThemeMode
import dev.vimivo.ui.theme.LocalHighContrast
import dev.vimivo.ui.theme.LocalIsAmoled
import dev.vimivo.ui.theme.LocalReducedTransparency
import dev.vimivo.ui.theme.LocalTouchTargetScale
import dev.vimivo.ui.theme.VimivoAmoledColorScheme
import dev.vimivo.ui.theme.VimivoColors
import dev.vimivo.ui.theme.VimivoDarkColorScheme
import dev.vimivo.ui.theme.VimivoHighContrastDarkColorScheme
import dev.vimivo.ui.theme.VimivoHighContrastLightColorScheme
import dev.vimivo.ui.theme.VimivoLightColorScheme
import dev.vimivo.ui.theme.VimivoTypography
import dev.vimivo.ui.theme.LocalReducedMotion as SharedLocalReducedMotion

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalLargeTouchTargets = staticCompositionLocalOf { false }

private data class AccentPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
)

private fun accentPaletteFor(accent: AccentColor, dark: Boolean): AccentPalette = if (dark) {
    when (accent) {
        AccentColor.AURORA -> AccentPalette(VimivoColors.NeonCyan, Color(0xFF04131D), Color(0xFF103147), Color(0xFFC5EEFF))
        AccentColor.VIOLET -> AccentPalette(Color(0xFFC4B5FD), Color(0xFF2E1065), Color(0xFF4C1D95), Color(0xFFEDE9FE))
        AccentColor.BLUE -> AccentPalette(Color(0xFF7DD3FC), Color(0xFF082F49), Color(0xFF0C4A6E), Color(0xFFE0F2FE))
        AccentColor.GREEN -> AccentPalette(Color(0xFF6EE7B7), Color(0xFF064E3B), Color(0xFF065F46), Color(0xFFD1FAE5))
        AccentColor.ORANGE -> AccentPalette(Color(0xFFFDBA74), Color(0xFF431407), Color(0xFF7C2D12), Color(0xFFFFEDD5))
        AccentColor.PINK -> AccentPalette(Color(0xFFF9A8D4), Color(0xFF500724), Color(0xFF831843), Color(0xFFFCE7F3))
    }
} else {
    when (accent) {
        AccentColor.AURORA -> AccentPalette(VimivoColors.AuroraTeal, Color.White, Color(0xFFD9F0FF), Color(0xFF06253A))
        AccentColor.VIOLET -> AccentPalette(Color(0xFF6C5CE7), Color.White, Color(0xFFE9E6FF), Color(0xFF211466))
        AccentColor.BLUE -> AccentPalette(Color(0xFF1769E0), Color.White, Color(0xFFD7E6FF), Color(0xFF001C4D))
        AccentColor.GREEN -> AccentPalette(Color(0xFF087F5B), Color.White, Color(0xFFCFFAEA), Color(0xFF00291C))
        AccentColor.ORANGE -> AccentPalette(Color(0xFFC45100), Color.White, Color(0xFFFFE1CC), Color(0xFF3E1500))
        AccentColor.PINK -> AccentPalette(Color(0xFFB52B67), Color.White, Color(0xFFFFD8E7), Color(0xFF43001E))
    }
}

@Composable
fun VimivoAndroidTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
    }
    val isAmoled = settings.themeMode == ThemeMode.AMOLED && !settings.highContrast
    val baseScheme = when {
        settings.highContrast && dark -> VimivoHighContrastDarkColorScheme
        settings.highContrast -> VimivoHighContrastLightColorScheme
        settings.themeMode == ThemeMode.AMOLED -> VimivoAmoledColorScheme
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> VimivoDarkColorScheme
        else -> VimivoLightColorScheme
    }
    val finalScheme = if (!settings.highContrast && !settings.dynamicColor) {
        val palette = accentPaletteFor(settings.accentColor, dark)
        baseScheme.copy(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
        )
    } else {
        baseScheme
    }
    val reducedMotion = settings.reduceAnimations || !ValueAnimator.areAnimatorsEnabled()
    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        // Shared components such as VimivoTabBar read the common-code motion preference.
        SharedLocalReducedMotion provides reducedMotion,
        LocalHighContrast provides settings.highContrast,
        LocalIsAmoled provides isAmoled,
        LocalReducedTransparency provides (settings.reduceTransparency || settings.highContrast),
        LocalLargeTouchTargets provides settings.largerTouchTargets,
        LocalTouchTargetScale provides if (settings.largerTouchTargets) 1.15f else 1.0f,
    ) {
        MaterialTheme(colorScheme = finalScheme, typography = VimivoTypography, content = content)
    }
}
