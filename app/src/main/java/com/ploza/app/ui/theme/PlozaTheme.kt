package com.ploza.app.ui.theme

import android.app.Activity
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.ploza.app.domain.ThemeMode

/**
 * PLŌZA — Fintech Masterclass Design System (Jetpack Compose / Material 3).
 *
 * Direction artistique :
 * - Mode Clair (par défaut) : toile lumineuse, neutre et aérée (#F7F7F6 / #FFFFFF / #F0F0EE).
 *   Seul le bouton d'action principal (CTA) utilise le marron signature (#40332E) ;
 *   tous les autres composants restent sobres, neutres et hautement lisibles.
 * - Mode Sombre : jamais de noir pur (#000000). Échelle architecturale de 5 gris gradués
 *   (#141619 -> #181A1E -> #1D2025 -> #252930 -> #2E333C) avec bordures fines (#2B3038).
 */
object PlozaColors {
    // Signature Marron PLŌZA (réservé au CTA principal & identité logo)
    val EarthBrown = Color(0xFF40332E)
    val EarthBrownPressed = Color(0xFF312622)
    val DarkCtaBrown = Color(0xFF8E634D)
    val WarmIvory = Color(0xFFF3EFEA)

    // Light Mode — Toile claire, neutre et lumineuse
    val LightBackground = Color(0xFFF7F7F6)          // surfaceContainerLowest
    val LightSurfaceCard = Color(0xFFFFFFFF)         // surface / surfaceContainer
    val LightSurfaceSubtle = Color(0xFFF0F0EE)       // surfaceContainerLow (pistes, pavé, champs)
    val LightSurfaceElevated = Color(0xFFE7E7E4)     // surfaceContainerHigh (pastilles actives)
    val LightBorderDefault = Color(0xFFE5E5E2)       // bordure fine structurelle 1dp
    val LightBorderStrong = Color(0xFFC8C8C3)        // bordure focus neutre
    val LightTextPrimary = Color(0xFF171717)         // encre principale haute lisibilité
    val LightTextSecondary = Color(0xFF6B6B67)       // texte secondaire calme
    val LightTextTertiary = Color(0xFF9A9A95)        // métadonnées discrètes
    val LightOnCta = Color(0xFFFFFFFF)
    val LightChartNeutral = Color(0xFF3F3F46)

    // Light Mode — Sémantiques financières sobres
    val LightSuccess = Color(0xFF1F7A53)
    val LightSuccessContainer = Color(0xFFEAF5EF)
    val LightWarning = Color(0xFF945814)
    val LightWarningContainer = Color(0xFFFDF3E6)
    val LightError = Color(0xFFB43C2F)
    val LightErrorContainer = Color(0xFFFCECE9)
    val LightInfo = Color(0xFF2E5E82)
    val LightInfoContainer = Color(0xFFEBF2F8)

    // Dark Mode — Échelle de gris gradués (ZÉRO noir pur #000000)
    val DarkBackground = Color(0xFF141619)           // Niveau 0 : fond principal (graphite profond)
    val DarkNavBackground = Color(0xFF181A1E)        // Niveau 1 : barre de navigation
    val DarkSurfaceCard = Color(0xFF1D2025)          // Niveau 2 : cartes et conteneurs
    val DarkSurfaceSubtle = Color(0xFF252930)        // Niveau 3 : surfaces secondaires / touches pavé
    val DarkSurfaceElevated = Color(0xFF2E333C)      // Niveau 4 : pastille active / modale élevée
    val DarkBorderDefault = Color(0xFF2B3038)        // Bordure fine 1dp pour profondeur
    val DarkBorderStrong = Color(0xFF454B56)         // Bordure active / focus
    val DarkTextPrimary = Color(0xFFF3F4F6)          // Blanc cassé doux
    val DarkTextSecondary = Color(0xFF9CA3AF)        // Gris secondaire équilibré
    val DarkTextTertiary = Color(0xFF6B7280)         // Gris tertiaire discret
    val DarkOnCta = Color(0xFFFFFFFF)
    val DarkChartNeutral = Color(0xFFB0B7C3)

    // Dark Mode — Sémantiques financières adaptées au gris sombre
    val DarkSuccess = Color(0xFF6EE7B7)
    val DarkSuccessContainer = Color(0xFF173128)
    val DarkWarning = Color(0xFFFBBF77)
    val DarkWarningContainer = Color(0xFF332718)
    val DarkError = Color(0xFFFCA5A5)
    val DarkErrorContainer = Color(0xFF361E20)
    val DarkInfo = Color(0xFF93C5FD)
    val DarkInfoContainer = Color(0xFF1A2A3D)
}

@Immutable
data class PlozaExtraColors(
    val isDark: Boolean,
    val backgroundCanvas: Color,
    val cardSurface: Color,
    val subtleSurface: Color,
    val elevatedSurface: Color,
    val navBackground: Color,
    val borderDefault: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val ctaBackground: Color,
    val onCta: Color,
    val accentPrimary: Color,
    val onAccentPrimary: Color,
    val accentChart: Color,
    val chipActiveBg: Color,
    val chipActiveFg: Color,
    val segmentActiveBg: Color,
    val brandWordmark: Color,
    val logoContainerBg: Color,
    val logoGlyph: Color,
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
    isDark = false,
    backgroundCanvas = PlozaColors.LightBackground,
    cardSurface = PlozaColors.LightSurfaceCard,
    subtleSurface = PlozaColors.LightSurfaceSubtle,
    elevatedSurface = PlozaColors.LightSurfaceElevated,
    navBackground = PlozaColors.LightSurfaceCard,
    borderDefault = PlozaColors.LightBorderDefault,
    borderStrong = PlozaColors.LightBorderStrong,
    textPrimary = PlozaColors.LightTextPrimary,
    textSecondary = PlozaColors.LightTextSecondary,
    textTertiary = PlozaColors.LightTextTertiary,
    ctaBackground = PlozaColors.EarthBrown,
    onCta = PlozaColors.LightOnCta,
    accentPrimary = PlozaColors.LightTextPrimary,
    onAccentPrimary = Color.White,
    accentChart = PlozaColors.LightChartNeutral,
    chipActiveBg = PlozaColors.LightSurfaceSubtle,
    chipActiveFg = PlozaColors.LightTextPrimary,
    segmentActiveBg = PlozaColors.LightSurfaceCard,
    brandWordmark = PlozaColors.LightTextPrimary,
    logoContainerBg = PlozaColors.LightSurfaceCard,
    logoGlyph = PlozaColors.EarthBrown,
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
    isDark = true,
    backgroundCanvas = PlozaColors.DarkBackground,
    cardSurface = PlozaColors.DarkSurfaceCard,
    subtleSurface = PlozaColors.DarkSurfaceSubtle,
    elevatedSurface = PlozaColors.DarkSurfaceElevated,
    navBackground = PlozaColors.DarkNavBackground,
    borderDefault = PlozaColors.DarkBorderDefault,
    borderStrong = PlozaColors.DarkBorderStrong,
    textPrimary = PlozaColors.DarkTextPrimary,
    textSecondary = PlozaColors.DarkTextSecondary,
    textTertiary = PlozaColors.DarkTextTertiary,
    ctaBackground = PlozaColors.DarkCtaBrown,
    onCta = PlozaColors.DarkOnCta,
    accentPrimary = PlozaColors.DarkTextPrimary,
    onAccentPrimary = PlozaColors.DarkBackground,
    accentChart = PlozaColors.DarkChartNeutral,
    chipActiveBg = PlozaColors.DarkSurfaceElevated,
    chipActiveFg = PlozaColors.DarkTextPrimary,
    segmentActiveBg = PlozaColors.DarkSurfaceElevated,
    brandWordmark = PlozaColors.DarkTextPrimary,
    logoContainerBg = PlozaColors.DarkSurfaceSubtle,
    logoGlyph = PlozaColors.WarmIvory,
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
    val PrimaryActionHeight = 54.dp
    val KeypadButtonHeight = 58.dp
    val BottomNavHeight = 68.dp
}

private val PlozaLightColorScheme = lightColorScheme(
    primary = PlozaColors.LightTextPrimary,
    onPrimary = Color.White,
    primaryContainer = PlozaColors.LightSurfaceSubtle,
    onPrimaryContainer = PlozaColors.LightTextPrimary,
    secondary = PlozaColors.EarthBrown,
    onSecondary = Color.White,
    secondaryContainer = PlozaColors.LightSurfaceSubtle,
    onSecondaryContainer = PlozaColors.LightTextPrimary,
    tertiary = PlozaColors.LightTextSecondary,
    onTertiary = Color.White,
    background = PlozaColors.LightBackground,
    onBackground = PlozaColors.LightTextPrimary,
    surface = PlozaColors.LightSurfaceCard,
    onSurface = PlozaColors.LightTextPrimary,
    surfaceVariant = PlozaColors.LightSurfaceSubtle,
    onSurfaceVariant = PlozaColors.LightTextSecondary,
    surfaceDim = PlozaColors.LightSurfaceSubtle,
    surfaceBright = PlozaColors.LightSurfaceCard,
    surfaceContainerLowest = PlozaColors.LightBackground,
    surfaceContainerLow = PlozaColors.LightSurfaceSubtle,
    surfaceContainer = PlozaColors.LightSurfaceCard,
    surfaceContainerHigh = PlozaColors.LightSurfaceElevated,
    surfaceContainerHighest = PlozaColors.LightBorderDefault,
    outline = PlozaColors.LightBorderStrong,
    outlineVariant = PlozaColors.LightBorderDefault,
    error = PlozaColors.LightError,
    onError = Color.White,
    errorContainer = PlozaColors.LightErrorContainer,
    onErrorContainer = PlozaColors.LightError
)

private val PlozaDarkColorScheme = darkColorScheme(
    primary = PlozaColors.DarkTextPrimary,
    onPrimary = PlozaColors.DarkBackground,
    primaryContainer = PlozaColors.DarkSurfaceElevated,
    onPrimaryContainer = PlozaColors.DarkTextPrimary,
    secondary = PlozaColors.DarkCtaBrown,
    onSecondary = Color.White,
    secondaryContainer = PlozaColors.DarkSurfaceSubtle,
    onSecondaryContainer = PlozaColors.DarkTextPrimary,
    tertiary = PlozaColors.DarkTextSecondary,
    onTertiary = PlozaColors.DarkBackground,
    background = PlozaColors.DarkBackground,
    onBackground = PlozaColors.DarkTextPrimary,
    surface = PlozaColors.DarkSurfaceCard,
    onSurface = PlozaColors.DarkTextPrimary,
    surfaceVariant = PlozaColors.DarkSurfaceSubtle,
    onSurfaceVariant = PlozaColors.DarkTextSecondary,
    surfaceDim = PlozaColors.DarkBackground,
    surfaceBright = PlozaColors.DarkSurfaceElevated,
    surfaceContainerLowest = PlozaColors.DarkBackground,
    surfaceContainerLow = PlozaColors.DarkNavBackground,
    surfaceContainer = PlozaColors.DarkSurfaceCard,
    surfaceContainerHigh = PlozaColors.DarkSurfaceSubtle,
    surfaceContainerHighest = PlozaColors.DarkSurfaceElevated,
    outline = PlozaColors.DarkBorderStrong,
    outlineVariant = PlozaColors.DarkBorderDefault,
    error = PlozaColors.DarkError,
    onError = PlozaColors.DarkBackground,
    errorContainer = PlozaColors.DarkErrorContainer,
    onErrorContainer = PlozaColors.DarkError
)

val ManropeFontFamily: FontFamily = FontFamily.SansSerif
val DmSansFontFamily: FontFamily = FontFamily.SansSerif

val PlozaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.75).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
        fontFeatureSettings = "tnum"
    ),
    bodyLarge = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.05.sp
    ),
    labelLarge = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.05.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum"
    )
)

val PlozaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object PlozaTheme {
    val colors: PlozaExtraColors
        @Composable
        get() = LocalPlozaColors.current
}

@Composable
fun PlozaTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val extraColors = if (isDark) DarkExtraColors else LightExtraColors
    val colorScheme = if (isDark) PlozaDarkColorScheme else PlozaLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalPlozaColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PlozaTypography,
            shapes = PlozaShapes,
            content = content
        )
    }
}
