package com.nexohub.bicha.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nexohub.bicha.data.ThemeMode

val BichaObsidian = Color(0xFF110D1D)
val BichaRoyalViolet = Color(0xFF4C1D95)
val BichaElectricViolet = Color(0xFF7C3AED)
val BichaVioletGlow = Color(0xFFA78BFA)
val BichaGhostWhite = Color(0xFFFAF8FF)
val BichaLavender = Color(0xFFEDE9FE)
val BichaDarkSurface = Color(0xFF1A142B)
val BichaAmoledBg = Color(0xFF000000)
val BichaAmoledSurface = Color(0xFF0E0B16)

private val DarkScheme = darkColorScheme(
    primary = BichaElectricViolet,
    onPrimary = BichaGhostWhite,
    primaryContainer = BichaRoyalViolet,
    onPrimaryContainer = BichaLavender,
    secondary = BichaVioletGlow,
    onSecondary = Color(0xFF1A1033),
    background = BichaObsidian,
    onBackground = BichaGhostWhite,
    surface = BichaDarkSurface,
    onSurface = BichaGhostWhite,
    surfaceVariant = Color(0xFF241B3A),
    onSurfaceVariant = Color(0xFFC4B5FD),
    outline = Color(0xFF3E3160)
)

private val AmoledScheme = darkColorScheme(
    primary = BichaElectricViolet,
    onPrimary = BichaGhostWhite,
    primaryContainer = BichaRoyalViolet,
    onPrimaryContainer = BichaLavender,
    secondary = BichaVioletGlow,
    onSecondary = BichaAmoledSurface,
    background = BichaAmoledBg,
    onBackground = BichaGhostWhite,
    surface = BichaAmoledSurface,
    onSurface = BichaGhostWhite,
    surfaceVariant = Color(0xFF161124),
    onSurfaceVariant = Color(0xFFC4B5FD),
    outline = Color(0xFF2D2347)
)

private val LightScheme = lightColorScheme(
    primary = BichaElectricViolet,
    onPrimary = BichaGhostWhite,
    primaryContainer = BichaLavender,
    onPrimaryContainer = BichaRoyalViolet,
    secondary = BichaRoyalViolet,
    onSecondary = BichaGhostWhite,
    background = BichaGhostWhite,
    onBackground = BichaObsidian,
    surface = Color.White,
    onSurface = BichaObsidian,
    surfaceVariant = Color(0xFFF1ECFF),
    onSurfaceVariant = Color(0xFF5B4C86),
    outline = Color(0xFFD8CEFA)
)

@Composable
fun BichaTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        ThemeMode.LIGHT -> LightScheme
        ThemeMode.DARK -> DarkScheme
        ThemeMode.AMOLED -> AmoledScheme
        ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) DarkScheme else LightScheme
    }
    val typography = Typography(
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
        labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = typography,
        content = content
    )
}
