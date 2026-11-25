package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Celestial Celebration Dark Palette
val CelestialMidnight = Color(0xFF0E1020)
val CelestialSurface = Color(0xFF171A30)
val CelestialSurfaceVariant = Color(0xFF222645)
val CelestialCardElevated = Color(0xFF282D52)

val ChampagneGold = Color(0xFFFFD166)
val ChampagneGoldDark = Color(0xFFE5B33D)
val CoralBirthday = Color(0xFFFF6B6B)
val MintEvent = Color(0xFF4ECDC4)
val VioletTask = Color(0xFFA78BFA)
val WhatsAppGreen = Color(0xFF25D366)

// Warm Daylight Light Palette
val DaylightBackground = Color(0xFFFAF8F5)
val DaylightSurface = Color(0xFFFFFFFF)
val DaylightSurfaceVariant = Color(0xFFF0EDE6)
val DaylightPrimary = Color(0xFF312E81)
val DaylightSecondary = Color(0xFFD97706)
val DaylightTertiary = Color(0xFFE11D48)

fun parseColorHex(hex: String, fallback: Color = MintEvent): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000 or value)
            8 -> Color(value)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
