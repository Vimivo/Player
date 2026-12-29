@file:Suppress("TooManyFunctions")

package dev.vimivo.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object VimivoSpacing {
    val none: Dp = 0.dp
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
    val huge: Dp = 48.dp
}

object VimivoRadius {
    val none: Dp = 0.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val pill: Dp = 999.dp
}

object VimivoElevation {
    val level0: Dp = 0.dp
    val level1: Dp = 1.dp
    val level2: Dp = 3.dp
    val level3: Dp = 6.dp
    val level4: Dp = 8.dp
}

/** Semantic layout aliases built from the primitive spacing scale. */
object VimivoLayout {
    val compactScreenPadding: Dp = VimivoSpacing.lg
    val expandedScreenPadding: Dp = VimivoSpacing.xl
    val sectionSpacing: Dp = VimivoSpacing.xxl
    val compactContentGap: Dp = VimivoSpacing.sm
    val comfortableContentGap: Dp = VimivoSpacing.lg
    val minimumTouchTarget: Dp = 48.dp
    val maximumReadingWidth: Dp = 720.dp
    val maximumContentWidth: Dp = 1_280.dp
}

/** Component tokens and breakpoint policy for the responsive application shell. */
object VimivoShell {
    val compactNavigationHeight: Dp = 80.dp
    val navigationRailWidth: Dp = 88.dp
    val expandedSidebarWidth: Dp = 220.dp
    val collapsedSidebarWidth: Dp = 88.dp
    val desktopToolbarHeight: Dp = 64.dp
    val desktopQueueWidth: Dp = 360.dp
    val floatingDockMaxWidth: Dp = 960.dp
    val tabBarHeight: Dp = 64.dp

    /** Side margin, corner radius, and gap shared by the floating tab bar and mini player stack. */
    val floatingChromeMargin: Dp = VimivoSpacing.lg
    val floatingChromeRadius: Dp = 32.dp
    val floatingChromeGap: Dp = VimivoSpacing.sm

    fun navigationMode(width: Dp): ShellNavigationMode = when {
        width < 720.dp -> ShellNavigationMode.BOTTOM_BAR
        width < 1_000.dp -> ShellNavigationMode.RAIL
        else -> ShellNavigationMode.RAIL_WITH_SPLIT_VIEW
    }
}

enum class ShellNavigationMode {
    BOTTOM_BAR,
    RAIL,
    RAIL_WITH_SPLIT_VIEW,
}

/** Component-layer measurements for the immersive audio player. */
object VimivoPlayer {
    val compactArtwork: Dp = 48.dp
    val queueArtwork: Dp = 52.dp
    val transportButton: Dp = 48.dp
    val primaryTransportButton: Dp = 72.dp
    val lyricsViewport: Dp = 280.dp
    val artworkMaximum: Dp = 520.dp
}

/** Shared motion timings. Callers must bypass decorative transitions when [LocalReducedMotion] is true. */
object VimivoMotion {
    const val instantMillis: Int = 0
    const val feedbackMillis: Int = 120
    const val fastMillis: Int = 160
    const val navigationMillis: Int = 240
    const val sheetMillis: Int = 300
    const val playerMillis: Int = 360
}

enum class VimivoGlassVariant {
    NAVIGATION,
    FLOATING_PLAYER,
    CONTROL,
    SHEET,
    POPOVER,
    ON_VIDEO,
    SOLID_FALLBACK,
}

/** Component-layer tokens for an optical Aurora Liquid Glass surface variant. */
data class VimivoGlassTokens(
    val containerAlpha: Float,
    val borderAlpha: Float,
    val topSpecularAlpha: Float,
    val sheenAlpha: Float,
    val blurRadius: Dp,
    val noiseFactor: Float,
    val radius: Dp,
    val elevation: Dp,
    val opaque: Boolean,
)

fun resolveGlassTokens(
    variant: VimivoGlassVariant,
    reducedTransparency: Boolean,
): VimivoGlassTokens {
    val opaque = reducedTransparency || variant == VimivoGlassVariant.SOLID_FALLBACK
    return VimivoGlassTokens(
        containerAlpha = if (opaque) 1f else glassContainerAlpha(variant),
        borderAlpha = if (opaque) 0.72f else glassBorderAlpha(variant),
        topSpecularAlpha = if (opaque) 0f else glassTopSpecularAlpha(variant),
        sheenAlpha = if (opaque) 0f else glassSheenAlpha(variant),
        blurRadius = if (opaque || variant == VimivoGlassVariant.ON_VIDEO) 0.dp else glassBlurRadius(variant),
        noiseFactor = if (opaque || variant == VimivoGlassVariant.ON_VIDEO) 0f else 0.035f,
        radius = glassRadius(variant),
        elevation = if (opaque) VimivoElevation.level0 else glassElevation(variant),
        opaque = opaque,
    )
}

private fun glassContainerAlpha(variant: VimivoGlassVariant): Float = when (variant) {
    VimivoGlassVariant.FLOATING_PLAYER -> 0.84f
    VimivoGlassVariant.SHEET -> 0.88f
    VimivoGlassVariant.ON_VIDEO -> 0.88f
    VimivoGlassVariant.CONTROL -> 0.78f
    VimivoGlassVariant.POPOVER -> 0.84f
    else -> 0.82f
}

private fun glassBorderAlpha(variant: VimivoGlassVariant): Float = when (variant) {
    VimivoGlassVariant.ON_VIDEO -> 0.34f
    VimivoGlassVariant.FLOATING_PLAYER, VimivoGlassVariant.SHEET -> 0.28f
    else -> 0.24f
}

private fun glassTopSpecularAlpha(variant: VimivoGlassVariant): Float = when (variant) {
    VimivoGlassVariant.ON_VIDEO -> 0.38f
    VimivoGlassVariant.FLOATING_PLAYER, VimivoGlassVariant.CONTROL -> 0.36f
    VimivoGlassVariant.SHEET, VimivoGlassVariant.POPOVER -> 0.30f
    else -> 0.26f
}

private fun glassSheenAlpha(variant: VimivoGlassVariant): Float = when (variant) {
    VimivoGlassVariant.FLOATING_PLAYER, VimivoGlassVariant.CONTROL -> 0.11f
    VimivoGlassVariant.ON_VIDEO -> 0.09f
    VimivoGlassVariant.SHEET, VimivoGlassVariant.POPOVER -> 0.08f
    else -> 0.06f
}

private fun glassBlurRadius(variant: VimivoGlassVariant): Dp = when (variant) {
    VimivoGlassVariant.SHEET -> 28.dp
    VimivoGlassVariant.FLOATING_PLAYER, VimivoGlassVariant.NAVIGATION -> 24.dp
    VimivoGlassVariant.POPOVER, VimivoGlassVariant.CONTROL -> 20.dp
    else -> 0.dp
}

private fun glassRadius(variant: VimivoGlassVariant): Dp = when (variant) {
    VimivoGlassVariant.FLOATING_PLAYER, VimivoGlassVariant.SHEET -> VimivoRadius.xl
    VimivoGlassVariant.CONTROL, VimivoGlassVariant.ON_VIDEO -> VimivoRadius.pill
    VimivoGlassVariant.POPOVER, VimivoGlassVariant.NAVIGATION -> VimivoRadius.lg
    VimivoGlassVariant.SOLID_FALLBACK -> VimivoRadius.md
}

private fun glassElevation(variant: VimivoGlassVariant): Dp = when (variant) {
    VimivoGlassVariant.FLOATING_PLAYER, VimivoGlassVariant.SHEET -> VimivoElevation.level4
    VimivoGlassVariant.POPOVER, VimivoGlassVariant.ON_VIDEO -> VimivoElevation.level3
    VimivoGlassVariant.NAVIGATION -> VimivoElevation.level2
    else -> VimivoElevation.level1
}

object VimivoIconSize {
    val small: Dp = 16.dp
    val medium: Dp = 24.dp
    val large: Dp = 32.dp
    val hero: Dp = 48.dp
}

enum class WindowSizeClass {
    COMPACT,
    MEDIUM,
    EXPANDED;

    companion object {
        fun fromWidth(widthDp: Float): WindowSizeClass = when {
            widthDp < 600f -> COMPACT
            widthDp < 840f -> MEDIUM
            else -> EXPANDED
        }

        fun fromWidth(width: Dp): WindowSizeClass = fromWidth(width.value)
    }
}

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalReducedTransparency = staticCompositionLocalOf { false }
val LocalHighContrast = staticCompositionLocalOf { false }
val LocalIsAmoled = staticCompositionLocalOf { false }
val LocalWindowSizeClass = staticCompositionLocalOf { WindowSizeClass.MEDIUM }
val LocalTouchTargetScale = staticCompositionLocalOf { 1.0f }

object VimivoColors {
    // Primary Brand Accents: Refined Apple-Studio Aurora Cyan & Ice Sky
    val NeonCyan = Color(0xFF38BDF8)
    val NeonCyanDark = Color(0xFF0284C7)
    val ElectricViolet = Color(0xFF55CEFF)
    val ElectricVioletLight = Color(0xFF7DD3FC)

    // Neutral Surfaces & Backgrounds
    val DarkBackground = Color(0xFF0B0E14)
    val DarkSurface = Color(0xFF101520)
    val DarkSurfaceElevated = Color(0xFF171E2C)
    val DarkBorder = Color(0xFF232D40)
    val DarkBorderLight = Color(0xFF303E56)

    // Typography Tokens
    val TextPrimary = Color(0xFFF4F7FB)
    val TextSecondary = Color(0xFF9AA7BC)
    val TextTertiary = Color(0xFF6B7890)

    // Legacy Aurora brand accents for backward compatibility
    val AuroraTeal = Color(0xFF0284C7)
    val AuroraTealLight = Color(0xFF55CEFF)
    val AuroraWarm = Color(0xFFF59E0B)

    // Semantic Status
    val Success = Color(0xFF10B981)
    val SuccessContainer = Color(0xFF064E3B)
    val Warning = Color(0xFFF59E0B)
    val WarningContainer = Color(0xFF78350F)
    val Error = Color(0xFFEF4444)
    val ErrorContainer = Color(0xFF7F1D1D)
    val Info = Color(0xFF38BDF8)
    val InfoContainer = Color(0xFF0C4A6E)

    // Focus Outline Token (High-visibility for keyboard navigation)
    val FocusOutlineLight = Color(0xFF0284C7)
    val FocusOutlineDark = Color(0xFF38BDF8)
}

val VimivoLightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9F0FF),
    onPrimaryContainer = Color(0xFF06253A),
    secondary = Color(0xFF0369A1),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C2D48),
    tertiary = Color(0xFF0EA5E9),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF8FAFC),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE6ECF4),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F5F9),
    surfaceContainer = Color(0xFFEAF0F7),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFD8E1EC),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
)

val VimivoDarkColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF04131D),
    primaryContainer = Color(0xFF103147),
    onPrimaryContainer = Color(0xFFC5EEFF),
    secondary = Color(0xFF7DD3FC),
    onSecondary = Color(0xFF061B29),
    secondaryContainer = Color(0xFF132D42),
    onSecondaryContainer = Color(0xFFD9F3FF),
    tertiary = Color(0xFF55CEFF),
    onTertiary = Color(0xFF04131D),
    background = Color(0xFF0B0E14),
    onBackground = Color(0xFFF4F7FB),
    surface = Color(0xFF0F131C),
    onSurface = Color(0xFFF4F7FB),
    surfaceVariant = Color(0xFF182030),
    onSurfaceVariant = Color(0xFF9AA7BC),
    surfaceContainerLowest = Color(0xFF090C12),
    surfaceContainerLow = Color(0xFF121824),
    surfaceContainer = Color(0xFF161D2B),
    surfaceContainerHigh = Color(0xFF1D2638),
    surfaceContainerHighest = Color(0xFF253046),
    error = Color(0xFFEF4444),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    outline = Color(0xFF2C384E),
    outlineVariant = Color(0xFF1E283A),
)

val VimivoAmoledColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF04131D),
    primaryContainer = Color(0xFF0D2A3D),
    onPrimaryContainer = Color(0xFFC5EEFF),
    secondary = Color(0xFF7DD3FC),
    onSecondary = Color(0xFF061B29),
    secondaryContainer = Color(0xFF112638),
    onSecondaryContainer = Color(0xFFD9F3FF),
    background = Color.Black,
    onBackground = Color(0xFFF4F7FB),
    surface = Color.Black,
    onSurface = Color(0xFFF4F7FB),
    surfaceVariant = Color(0xFF0F141E),
    onSurfaceVariant = Color(0xFF9AA7BC),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF080B10),
    surfaceContainer = Color(0xFF0E131D),
    surfaceContainerHigh = Color(0xFF151C2A),
    surfaceContainerHighest = Color(0xFF1E2738),
    error = Color(0xFFEF4444),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    outline = Color(0xFF222C3E),
    outlineVariant = Color(0xFF161D2B),
)

val VimivoHighContrastLightColorScheme = lightColorScheme(
    primary = Color(0xFF000080),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF0000B3),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF000000),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E0E0),
    onSecondaryContainer = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFEEEEEE),
    onSurfaceVariant = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F7F7),
    surfaceContainer = Color(0xFFF0F0F0),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFDFDFDF),
    error = Color(0xFF990000),
    onError = Color(0xFFFFFFFF),
    outline = Color(0xFF000000),
    outlineVariant = Color(0xFF333333),
)

val VimivoHighContrastDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFFF00),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFFE6E600),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF2B2B2B),
    onSecondaryContainer = Color(0xFFFFFFFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1C1C1C),
    surfaceContainerHighest = Color(0xFF262626),
    error = Color(0xFFFF6666),
    onError = Color(0xFF000000),
    outline = Color(0xFFFFFFFF),
    outlineVariant = Color(0xFFCCCCCC),
)

/** Shared tabular-numeral text style helper so timestamps and bitrates never jitter horizontally. */
fun TextStyle.tabularNumerals(): TextStyle = copy(fontFeatureSettings = "tnum")

val VimivoTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.15).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.35.sp,
    ),
)

fun calculateRelativeLuminance(color: Color): Double {
    fun channelLuminance(value: Float): Double {
        val d = value.toDouble()
        return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }
    val r = channelLuminance(color.red)
    val g = channelLuminance(color.green)
    val b = channelLuminance(color.blue)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

fun calculateContrastRatio(foreground: Color, background: Color): Double {
    val lum1 = calculateRelativeLuminance(foreground)
    val lum2 = calculateRelativeLuminance(background)
    val brighter = max(lum1, lum2)
    val darker = min(lum1, lum2)
    return (brighter + 0.05) / (darker + 0.05)
}
