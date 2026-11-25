package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.data.preferences.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = Color(0xFF1A1400),
    primaryContainer = Color(0xFF3B3014),
    onPrimaryContainer = ChampagneGold,
    secondary = MintEvent,
    onSecondary = Color(0xFF00201E),
    secondaryContainer = Color(0xFF173D3B),
    onSecondaryContainer = MintEvent,
    tertiary = CoralBirthday,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF4A1D24),
    onTertiaryContainer = Color(0xFFFFB3B3),
    background = CelestialMidnight,
    onBackground = Color(0xFFF3F4FA),
    surface = CelestialSurface,
    onSurface = Color(0xFFF3F4FA),
    surfaceVariant = CelestialSurfaceVariant,
    onSurfaceVariant = Color(0xFFB8C0E0),
    outline = Color(0xFF454C73)
)

private val LightColorScheme = lightColorScheme(
    primary = DaylightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = DaylightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = DaylightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE4E6),
    onTertiaryContainer = Color(0xFF881337),
    background = DaylightBackground,
    onBackground = Color(0xFF18181B),
    surface = DaylightSurface,
    onSurface = Color(0xFF18181B),
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = Color(0xFF52525B),
    outline = Color(0xFFD4D4D8)
)

@Composable
fun MomentoOrbitTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
