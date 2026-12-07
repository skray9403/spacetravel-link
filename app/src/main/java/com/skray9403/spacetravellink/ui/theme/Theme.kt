package com.skray9403.spacetravellink.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val St2DarkColors = darkColorScheme(
    primary = Color(0xFFFF8A50),
    onPrimary = Color(0xFF3E1200),
    primaryContainer = Color(0xFF5D2200),
    onPrimaryContainer = Color(0xFFFFDBCC),
    secondary = Color(0xFF7AD7A8),
    onSecondary = Color(0xFF003822),
    secondaryContainer = Color(0xFF005233),
    onSecondaryContainer = Color(0xFF96F4C3),
    tertiary = Color(0xFFAEC6FF),
    background = Color(0xFF101318),
    onBackground = Color(0xFFE4E7EE),
    surface = Color(0xFF101318),
    onSurface = Color(0xFFE4E7EE),
    surfaceContainerLowest = Color(0xFF0B0D11),
    surfaceContainerLow = Color(0xFF171B22),
    surfaceContainer = Color(0xFF1C2129),
    surfaceContainerHigh = Color(0xFF262C36),
    surfaceContainerHighest = Color(0xFF313844),
    outlineVariant = Color(0xFF39414F),
)

private val St2LightColors = lightColorScheme(
    primary = Color(0xFFD84B0A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBCC),
    onPrimaryContainer = Color(0xFF3B1100),
    secondary = Color(0xFF006C46),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF96F4C3),
    onSecondaryContainer = Color(0xFF002113),
    background = Color(0xFFF6F7FA),
    onBackground = Color(0xFF171B22),
    surface = Color(0xFFF6F7FA),
    onSurface = Color(0xFF171B22),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFECEFF4),
    surfaceContainerHigh = Color(0xFFE2E6EE),
    outlineVariant = Color(0xFFC7CFD9),
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val ExpressiveTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun SpaceTravelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> St2DarkColors
        else -> St2LightColors
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = ExpressiveShapes,
        typography = ExpressiveTypography,
        content = content,
    )
}
