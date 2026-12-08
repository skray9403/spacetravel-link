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
    primary = Color(0xFFFF7A3D),
    onPrimary = Color(0xFF1A0800),
    primaryContainer = Color(0xFF4A200B),
    onPrimaryContainer = Color(0xFFFFDBC9),
    secondary = Color(0xFF4CE09B),
    onSecondary = Color(0xFF002615),
    secondaryContainer = Color(0xFF0E3D28),
    onSecondaryContainer = Color(0xFFA8F7CE),
    tertiary = Color(0xFF7FB2FF),
    onTertiary = Color(0xFF001C3B),
    tertiaryContainer = Color(0xFF16325C),
    onTertiaryContainer = Color(0xFFD6E6FF),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0000),
    background = Color(0xFF090B10),
    onBackground = Color(0xFFF4F7FC),
    surface = Color(0xFF090B10),
    onSurface = Color(0xFFF4F7FC),
    onSurfaceVariant = Color(0xFFB3BDCE),
    surfaceContainerLowest = Color(0xFF06080C),
    surfaceContainerLow = Color(0xFF141822),
    surfaceContainer = Color(0xFF1B212E),
    surfaceContainerHigh = Color(0xFF242C3D),
    surfaceContainerHighest = Color(0xFF2E384D),
    outline = Color(0xFF56637D),
    outlineVariant = Color(0xFF333D52),
)

private val St2LightColors = lightColorScheme(
    primary = Color(0xFFD9480F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBCC),
    onPrimaryContainer = Color(0xFF3B1100),
    secondary = Color(0xFF006C46),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF96F4C3),
    onSecondaryContainer = Color(0xFF002113),
    tertiary = Color(0xFF1D5BBF),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD6E6FF),
    onTertiaryContainer = Color(0xFF001C3B),
    background = Color(0xFFF6F8FC),
    onBackground = Color(0xFF11151E),
    surface = Color(0xFFF6F8FC),
    onSurface = Color(0xFF11151E),
    onSurfaceVariant = Color(0xFF475266),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEDF1F7),
    surfaceContainerHigh = Color(0xFFE1E7F0),
    surfaceContainerHighest = Color(0xFFD5DDE9),
    outline = Color(0xFF7B879D),
    outlineVariant = Color(0xFFC5CFE0),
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
    dynamicColor: Boolean = false,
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
