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
    onPrimary = Color(0xFF1C1500),
    primaryContainer = Color(0xFF342A10),
    onPrimaryContainer = ChampagneGold,
    secondary = MintEvent,
    onSecondary = Color(0xFF00201E),
    secondaryContainer = Color(0xFF123634),
    onSecondaryContainer = MintEvent,
    tertiary = CoralBirthday,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF421924),
    onTertiaryContainer = Color(0xFFFFB8C2),
    background = CelestialMidnight,
    onBackground = Color(0xFFF4F6FC),
    surface = CelestialSurface,
    onSurface = Color(0xFFF4F6FC),
    surfaceVariant = CelestialSurfaceVariant,
    onSurfaceVariant = Color(0xFFA9B4D6),
    surfaceContainerLowest = Color(0xFF080A13),
    surfaceContainerLow = Color(0xFF0F1323),
    surfaceContainer = CelestialSurface,
    surfaceContainerHigh = CelestialSurfaceVariant,
    surfaceContainerHighest = CelestialCardElevated,
    outline = Color(0xFF3F4A78),
    outlineVariant = CelestialHairline,
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF2C000A),
    errorContainer = Color(0xFF4A1320),
    onErrorContainer = Color(0xFFFFC2CA)
)

private val LightColorScheme = lightColorScheme(
    primary = DaylightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E9FF),
    onPrimaryContainer = Color(0xFF1E1A59),
    secondary = DaylightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F5F0),
    onSecondaryContainer = Color(0xFF0A4741),
    tertiary = DaylightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE4EA),
    onTertiaryContainer = Color(0xFF881337),
    background = DaylightBackground,
    onBackground = Color(0xFF15161E),
    surface = DaylightSurface,
    onSurface = Color(0xFF15161E),
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = Color(0xFF565B6B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCFBF8),
    surfaceContainer = DaylightSurface,
    surfaceContainerHigh = Color(0xFFF3EFE6),
    surfaceContainerHighest = DaylightSurfaceVariant,
    outline = Color(0xFFCFC8BA),
    outlineVariant = DaylightOutline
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
