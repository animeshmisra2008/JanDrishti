package com.jandrishti.app.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

// Stitch-style civic palette: light blue/lavender canvas, deep navy actions, warm orange reporting, green success.
val JdBackground = Color(0xFFF4F6FD)
val JdLavender = Color(0xFFEEF2FF)
val JdLavenderStrong = Color(0xFFDDE5FF)
val JdNavy = Color(0xFF0F2E5C)
val JdNavyLight = Color(0xFF12336B)
val JdBlue = Color(0xFF2563EB)
val JdBlueSoft = Color(0xFFDBEAFE)
val JdOrange = Color(0xFFF97316)
val JdOrangeDark = Color(0xFFC2410C)
val JdOrangeSoft = Color(0xFFFFF1E6)
val JdGreen = Color(0xFF1E9E6A)
val JdGreenSoft = Color(0xFFDCFCE7)
val JdAmber = Color(0xFFB45309)
val JdAmberSoft = Color(0xFFFEF3C7)
val JdRed = Color(0xFFB91C1C)
val JdRedSoft = Color(0xFFFEE2E2)
val JdSlate = Color(0xFF475569)
val JdSlateSoft = Color(0xFFF1F5F9)
val JdInk = Color(0xFF0F172A)
val JdOutline = Color(0xFFD7DEEF)
val JdOutlineSoft = Color(0xFFE6EBF7)
val JdPurple = Color(0xFF6D28D9)
val JdPurpleSoft = Color(0xFFEDE9FE)
val JdWhite = Color(0xFFFFFFFF)

private val JdColors = lightColorScheme(
    primary = JdNavy,
    onPrimary = JdWhite,
    primaryContainer = JdLavenderStrong,
    onPrimaryContainer = JdNavy,
    secondary = JdNavyLight,
    onSecondary = JdWhite,
    secondaryContainer = JdLavender,
    onSecondaryContainer = JdNavy,
    tertiary = JdOrange,
    onTertiary = JdWhite,
    tertiaryContainer = JdOrangeSoft,
    onTertiaryContainer = JdOrangeDark,
    background = JdBackground,
    onBackground = JdInk,
    surface = JdWhite,
    onSurface = JdInk,
    surfaceVariant = JdLavender,
    onSurfaceVariant = JdSlate,
    surfaceContainer = JdWhite,
    surfaceContainerHigh = JdWhite,
    surfaceContainerLow = JdWhite,
    outline = JdOutline,
    outlineVariant = JdOutlineSoft,
    error = JdRed,
    onError = JdWhite,
    errorContainer = JdRedSoft,
    onErrorContainer = JdRed,
)

private val JdTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp),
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
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
        }
    }
    MaterialTheme(
        colorScheme = JdColors,
        typography = JdTypography,
        shapes = JdShapes,
        content = content,
    )
}
