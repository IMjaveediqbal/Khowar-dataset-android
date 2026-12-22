package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = TealAccent,
    onPrimary = Navy900,
    primaryContainer = Navy700,
    onPrimaryContainer = Color(0xFFE5FFFC),
    secondary = EmeraldGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF24483F),
    onSecondaryContainer = Color(0xFFD1F5E8),
    tertiary = AmberAccent,
    onTertiary = Navy900,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB9C7D6),
    outline = DarkBorder,
    error = ErrorColor,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF087F7A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2F3EF),
    onPrimaryContainer = Color(0xFF073F3D),
    secondary = EmeraldGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8F0E7),
    onSecondaryContainer = Color(0xFF123F31),
    tertiary = AmberAccent,
    onTertiary = Navy900,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF526174),
    outline = LightBorder,
    error = ErrorColor,
    onError = Color.White
)

@Composable
fun KhowarDatasetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
