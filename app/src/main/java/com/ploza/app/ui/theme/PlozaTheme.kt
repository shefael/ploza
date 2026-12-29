package com.ploza.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ploza.app.domain.ThemeMode

/**
 * PLŌZA — Neutral Canvas + Warm Earth Accents (Android 8+ / API 26+, Compose Material 3)
 * Discipline produit (façon WhatsApp / Pinterest) :
 * - Mode clair : ~85-90 % blanc doux (#F9F9F8 / #FFFFFF / #F2F2F0)
 * - Mode sombre : ~85-90 % noir doux légèrement gris (#121212 / #1C1C1B / #252523)
 * - Accents Warm Earth (~5-10 %) : boutons d'action, notifications, onglet actif, jauges, logo PLŌZA.
 */
object PlozaColors {
    val EarthBrown = Color(0xFF40332E)
    val WarmCream = Color(0xFFF0E9DF)
    val Terracotta = Color(0xFFB77D5B)
    val TerracottaDark = Color(0xFF8E5739)
    val TerracottaPressed = Color(0xFF75462D)
    val TerracottaLight = Color(0xFFD49572)
    val Sand = Color(0xFFC7B7A5)

    // Light Mode — Blanc doux neutre
    val LightBackground = Color(0xFFF9F9F8)
    val LightSurfaceCard = Color(0xFFFFFFFF)
    val LightSurfaceSubtle = Color(0xFFF2F2F0)
    val LightBorderDefault = Color(0xFFE6E6E3)
    val LightBorderStrong = Color(0xFF8A8A86)
    val LightTextPrimary = Color(0xFF1A1A1A)
    val LightTextSecondary = Color(0xFF666664)
    val LightOnAccent = Color(0xFFFFFFFF)

    // Light Mode — Sémantiques
    val LightSuccess = Color(0xFF2F6B4F)
    val LightSuccessContainer = Color(0xFFDCECE3)
    val LightWarning = Color(0xFF8A4F0F)
    val LightWarningContainer = Color(0xFFF7E8D0)
    val LightError = Color(0xFF9E3B2E)
    val LightErrorContainer = Color(0xFFF6DFDC)
    val LightInfo = Color(0xFF3B5F7A)
    val LightInfoContainer = Color(0xFFDDE8F0)

    // Dark Mode — Noir doux légèrement gris
    val DarkBackground = Color(0xFF121212)
    val DarkSurfaceCard = Color(0xFF1C1C1B)
    val DarkSurfaceSubtle = Color(0xFF252523)
    val DarkBorderDefault = Color(0xFF2C2C2A)
    val DarkBorderStrong = Color(0xFF666662)
    val DarkTextPrimary = Color(0xFFF4F4F2)
    val DarkTextSecondary = Color(0xFFA3A39E)
    val DarkOnAccent = Color(0xFF1A1412)
    val DarkChipContainer = Color(0xFF2D231E)
    val DarkNavBackground = Color(0xFF181817)

    // Dark Mode — Sémantiques
    val DarkSuccess = Color(0xFF7BC7A0)
    val DarkSuccessContainer = Color(0xFF183226)
    val DarkWarning = Color(0xFFF0B36B)
    val DarkWarningContainer = Color(0xFF352613)
    val DarkError = Color(0xFFF08B7D)
    val DarkErrorContainer = Color(0xFF3A1D19)
    val DarkInfo = Color(0xFF88B6D8)
    val DarkInfoContainer = Color(0xFF182A38)
}

@Immutable
data class PlozaExtraColors(
    val backgroundCanvas: Color,
    val cardSurface: Color,
    val subtleSurface: Color,
    val navBackground: Color,
    val borderDefault: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentPrimary: Color,
    val onAccentPrimary: Color,
    val accentChart: Color,
    val chipActiveBg: Color,
    val chipActiveFg: Color,
    val brandWordmark: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val info: Color,
    val infoContainer: Color
)

private val LightExtraColors = PlozaExtraColors(
    backgroundCanvas = PlozaColors.LightBackground,
    cardSurface = PlozaColors.LightSurfaceCard,
    subtleSurface = PlozaColors.LightSurfaceSubtle,
    navBackground = PlozaColors.LightSurfaceCard,
    borderDefault = PlozaColors.LightBorderDefault,
    borderStrong = PlozaColors.LightBorderStrong,
    textPrimary = PlozaColors.LightTextPrimary,
    textSecondary = PlozaColors.LightTextSecondary,
    accentPrimary = PlozaColors.TerracottaDark,
    onAccentPrimary = PlozaColors.LightOnAccent,
    accentChart = PlozaColors.Terracotta,
    chipActiveBg = PlozaColors.WarmCream,
    chipActiveFg = PlozaColors.EarthBrown,
    brandWordmark = PlozaColors.EarthBrown,
    success = PlozaColors.LightSuccess,
    successContainer = PlozaColors.LightSuccessContainer,
    warning = PlozaColors.LightWarning,
    warningContainer = PlozaColors.LightWarningContainer,
    error = PlozaColors.LightError,
    errorContainer = PlozaColors.LightErrorContainer,
    info = PlozaColors.LightInfo,
    infoContainer = PlozaColors.LightInfoContainer
)

private val DarkExtraColors = PlozaExtraColors(
    backgroundCanvas = PlozaColors.DarkBackground,
    cardSurface = PlozaColors.DarkSurfaceCard,
    subtleSurface = PlozaColors.DarkSurfaceSubtle,
    navBackground = PlozaColors.DarkNavBackground,
    borderDefault = PlozaColors.DarkBorderDefault,
    borderStrong = PlozaColors.DarkBorderStrong,
    textPrimary = PlozaColors.DarkTextPrimary,
    textSecondary = PlozaColors.DarkTextSecondary,
    accentPrimary = PlozaColors.TerracottaLight,
    onAccentPrimary = PlozaColors.DarkOnAccent,
    accentChart = PlozaColors.TerracottaLight,
    chipActiveBg = PlozaColors.DarkChipContainer,
    chipActiveFg = PlozaColors.TerracottaLight,
    brandWordmark = PlozaColors.DarkTextPrimary,
    success = PlozaColors.DarkSuccess,
    successContainer = PlozaColors.DarkSuccessContainer,
    warning = PlozaColors.DarkWarning,
    warningContainer = PlozaColors.DarkWarningContainer,
    error = PlozaColors.DarkError,
    errorContainer = PlozaColors.DarkErrorContainer,
    info = PlozaColors.DarkInfo,
    infoContainer = PlozaColors.DarkInfoContainer
)

val LocalPlozaColors = staticCompositionLocalOf { LightExtraColors }

object PlozaDimens {
    val SpaceXxs = 4.dp
    val SpaceXs = 8.dp
    val SpaceSm = 12.dp
    val SpaceMd = 16.dp
    val SpaceLg = 20.dp
    val SpaceXl = 24.dp
    val SpaceXxl = 32.dp

    val MinTouchTarget = 48.dp
    val PrimaryActionHeight = 56.dp
    val KeypadButtonHeight = 60.dp
    val BottomNavHeight = 72.dp
}

private val PlozaLightColorScheme = lightColorScheme(
    primary = PlozaColors.TerracottaDark,
    onPrimary = PlozaColors.LightOnAccent,
    primaryContainer = PlozaColors.WarmCream,
    onPrimaryContainer = PlozaColors.EarthBrown,
    secondary = PlozaColors.EarthBrown,
    onSecondary = Color.White,
    secondaryContainer = PlozaColors.LightSurfaceSubtle,
    onSecondaryContainer = PlozaColors.LightTextPrimary,
    tertiary = PlozaColors.Terracotta,
    onTertiary = PlozaColors.LightTextPrimary,
    background = PlozaColors.LightBackground,
    onBackground = PlozaColors.LightTextPrimary,
    surface = PlozaColors.LightSurfaceCard,
    onSurface = PlozaColors.LightTextPrimary,
    surfaceVariant = PlozaColors.LightSurfaceSubtle,
    onSurfaceVariant = PlozaColors.LightTextSecondary,
    outline = PlozaColors.LightBorderStrong,
    outlineVariant = PlozaColors.LightBorderDefault,
    error = PlozaColors.LightError,
    onError = Color.White,
    errorContainer = PlozaColors.LightErrorContainer,
    onErrorContainer = PlozaColors.LightError
)

private val PlozaDarkColorScheme = darkColorScheme(
    primary = PlozaColors.TerracottaLight,
    onPrimary = PlozaColors.DarkOnAccent,
    primaryContainer = PlozaColors.DarkChipContainer,
    onPrimaryContainer = PlozaColors.TerracottaLight,
    secondary = PlozaColors.DarkTextPrimary,
    onSecondary = PlozaColors.DarkBackground,
    secondaryContainer = PlozaColors.DarkSurfaceSubtle,
    onSecondaryContainer = PlozaColors.DarkTextPrimary,
    tertiary = PlozaColors.Terracotta,
    onTertiary = PlozaColors.DarkBackground,
    background = PlozaColors.DarkBackground,
    onBackground = PlozaColors.DarkTextPrimary,
    surface = PlozaColors.DarkSurfaceCard,
    onSurface = PlozaColors.DarkTextPrimary,
    surfaceVariant = PlozaColors.DarkSurfaceSubtle,
    onSurfaceVariant = PlozaColors.DarkTextSecondary,
    outline = PlozaColors.DarkBorderStrong,
    outlineVariant = PlozaColors.DarkBorderDefault,
    error = PlozaColors.DarkError,
    onError = PlozaColors.DarkOnAccent,
    errorContainer = PlozaColors.DarkErrorContainer,
    onErrorContainer = PlozaColors.DarkError
)

val ManropeFontFamily: FontFamily = FontFamily.SansSerif
val DmSansFontFamily: FontFamily = FontFamily.SansSerif

val PlozaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp
    )
)

val PlozaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object PlozaTheme {
    val colors: PlozaExtraColors
        @Composable
        get() = LocalPlozaColors.current
}

@Composable
fun PlozaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val extraColors = if (isDark) DarkExtraColors else LightExtraColors
    val colorScheme = if (isDark) PlozaDarkColorScheme else PlozaLightColorScheme

    CompositionLocalProvider(LocalPlozaColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PlozaTypography,
            shapes = PlozaShapes,
            content = content
        )
    }
}
