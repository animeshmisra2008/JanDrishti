package com.jandrishti.app.core.designsystem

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
import androidx.compose.runtime.ReadOnlyComposable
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

// Civic Forest Green + Terracotta + Warm Paper palette aligned with JanDrishti mockups.
val JdBackground = Color(0xFFF6F8F5)
val JdMint = Color(0xFFE6F3E4)
val JdMintStrong = Color(0xFFD0E9CD)
val JdForest = Color(0xFF0E6B1E)
val JdForestDark = Color(0xFF0A4714)
val JdTerracotta = Color(0xFFB84B0B)
val JdTerracottaDark = Color(0xFF7D2E04)
val JdTerracottaSoft = Color(0xFFFCEEE3)
val JdGreen = Color(0xFF15803D)
val JdGreenDark = Color(0xFF14532D)
val JdGreenSoft = Color(0xFFDCFCE7)
val JdAmber = Color(0xFF92400E)
val JdAmberSoft = Color(0xFFFEF3C7)
val JdSky = Color(0xFF075985)
val JdSkySoft = Color(0xFFE0F2FE)
val JdRed = Color(0xFFB91C1C)
val JdRedDark = Color(0xFF881313)
val JdRedSoft = Color(0xFFFEE2E2)
val JdSlate = Color(0xFF4F5950)
val JdSlateSoft = Color(0xFFECEFE9)
val JdInk = Color(0xFF141A15)
val JdOutline = Color(0xFFC8D1C6)
val JdOutlineSoft = Color(0xFFE1E6DF)
val JdWhite = Color(0xFFFFFFFF)

private val JdLightColors = lightColorScheme(
    primary = JdForest,
    onPrimary = JdWhite,
    primaryContainer = JdMint,
    onPrimaryContainer = JdForestDark,
    secondary = Color(0xFF3E5E43),
    onSecondary = JdWhite,
    secondaryContainer = Color(0xFFEDF4EC),
    onSecondaryContainer = Color(0xFF1A301D),
    tertiary = JdTerracotta,
    onTertiary = JdWhite,
    tertiaryContainer = JdTerracottaSoft,
    onTertiaryContainer = JdTerracottaDark,
    background = JdBackground,
    onBackground = JdInk,
    surface = JdWhite,
    onSurface = JdInk,
    surfaceVariant = Color(0xFFEFF3ED),
    onSurfaceVariant = JdSlate,
    surfaceContainerLowest = JdWhite,
    surfaceContainerLow = Color(0xFFF9FAF8),
    surfaceContainer = Color(0xFFF2F5F0),
    surfaceContainerHigh = Color(0xFFEAEFE8),
    surfaceContainerHighest = Color(0xFFE2E8DF),
    outline = JdOutline,
    outlineVariant = JdOutlineSoft,
    error = JdRed,
    onError = JdWhite,
    errorContainer = JdRedSoft,
    onErrorContainer = JdRedDark,
)

private val JdDarkColors = darkColorScheme(
    primary = Color(0xFF6CD97B),
    onPrimary = Color(0xFF06290C),
    primaryContainer = Color(0xFF17401F),
    onPrimaryContainer = Color(0xFFC4F1C9),
    secondary = Color(0xFFA7C9AC),
    onSecondary = Color(0xFF142B18),
    secondaryContainer = Color(0xFF213624),
    onSecondaryContainer = Color(0xFFD5EBD7),
    tertiary = Color(0xFFF5985E),
    onTertiary = Color(0xFF3E1500),
    tertiaryContainer = Color(0xFF4D230B),
    onTertiaryContainer = Color(0xFFFFDCC7),
    background = Color(0xFF0E130F),
    onBackground = Color(0xFFECEFE9),
    surface = Color(0xFF151C16),
    onSurface = Color(0xFFECEFE9),
    surfaceVariant = Color(0xFF212B23),
    onSurfaceVariant = Color(0xFFB8C2B9),
    surfaceContainerLowest = Color(0xFF0B0F0C),
    surfaceContainerLow = Color(0xFF151C16),
    surfaceContainer = Color(0xFF1B231D),
    surfaceContainerHigh = Color(0xFF242E26),
    surfaceContainerHighest = Color(0xFF2D382F),
    outline = Color(0xFF3C493E),
    outlineVariant = Color(0xFF29342B),
    error = Color(0xFFF87171),
    onError = Color(0xFF3F0808),
    errorContainer = Color(0xFF531818),
    onErrorContainer = Color(0xFFFECACA),
)

@Immutable
data class JdSemanticColors(
    val openBg: Color,
    val openFg: Color,
    val reviewBg: Color,
    val reviewFg: Color,
    val scheduledBg: Color,
    val scheduledFg: Color,
    val progressBg: Color,
    val progressFg: Color,
    val resolvedBg: Color,
    val resolvedFg: Color,
    val verifiedBg: Color,
    val verifiedFg: Color,
    val neutralBg: Color,
    val neutralFg: Color,
    val mapLand: Color,
    val mapBlock: Color,
    val mapRoad: Color,
    val mapRoadMinor: Color,
)

private val LightSemanticColors = JdSemanticColors(
    openBg = JdTerracottaSoft,
    openFg = JdTerracottaDark,
    reviewBg = JdMint,
    reviewFg = JdForestDark,
    scheduledBg = JdAmberSoft,
    scheduledFg = JdAmber,
    progressBg = JdSkySoft,
    progressFg = JdSky,
    resolvedBg = JdAmberSoft,
    resolvedFg = JdAmber,
    verifiedBg = JdGreenSoft,
    verifiedFg = JdGreenDark,
    neutralBg = JdSlateSoft,
    neutralFg = JdSlate,
    mapLand = Color(0xFFE7EFE5),
    mapBlock = Color(0xFFD7E5D4),
    mapRoad = Color(0xFFFDFEFD),
    mapRoadMinor = Color(0xFFE0EAD9),
)

private val DarkSemanticColors = JdSemanticColors(
    openBg = Color(0xFF4D230B),
    openFg = Color(0xFFFFDCC7),
    reviewBg = Color(0xFF17401F),
    reviewFg = Color(0xFFC4F1C9),
    scheduledBg = Color(0xFF422A08),
    scheduledFg = Color(0xFFFDE68A),
    progressBg = Color(0xFF11354A),
    progressFg = Color(0xFFBAE6FD),
    resolvedBg = Color(0xFF422A08),
    resolvedFg = Color(0xFFFDE68A),
    verifiedBg = Color(0xFF123C22),
    verifiedFg = Color(0xFFBBF7D0),
    neutralBg = Color(0xFF252E26),
    neutralFg = Color(0xFFC2CCC3),
    mapLand = Color(0xFF18221A),
    mapBlock = Color(0xFF223025),
    mapRoad = Color(0xFF324336),
    mapRoadMinor = Color(0xFF27362A),
)

private val LocalJdSemanticColors = staticCompositionLocalOf { LightSemanticColors }

object JdTheme {
    val semantic: JdSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalJdSemanticColors.current
}

private val JdTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

private val JdShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JanDrishtiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) JdDarkColors else JdLightColors
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    CompositionLocalProvider(LocalJdSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JdTypography,
            shapes = JdShapes,
            content = content,
        )
    }
}
