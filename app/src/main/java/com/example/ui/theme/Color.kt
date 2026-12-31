package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Aurora Obsidian Dark Palette
val CelestialMidnight = Color(0xFF0A0D18)
val CelestialSurface = Color(0xFF121629)
val CelestialSurfaceVariant = Color(0xFF1B213B)
val CelestialCardElevated = Color(0xFF232B4A)
val CelestialHairline = Color(0xFF2E3860)

val ChampagneGold = Color(0xFFFFD166)
val ChampagneGoldDark = Color(0xFFE5B33D)
val CoralBirthday = Color(0xFFFF6B7A)
val MintEvent = Color(0xFF3FD6C6)
val VioletTask = Color(0xFFB398FF)
val SkyWork = Color(0xFF60A5FA)
val RoseFestival = Color(0xFFF472B6)
val WhatsAppGreen = Color(0xFF25D366)

// Warm Ivory Daylight Palette
val DaylightBackground = Color(0xFFF8F6F1)
val DaylightSurface = Color(0xFFFFFFFF)
val DaylightSurfaceVariant = Color(0xFFEEEAE1)
val DaylightOutline = Color(0xFFE2DDD2)
val DaylightPrimary = Color(0xFF2A2670)
val DaylightSecondary = Color(0xFF0D9488)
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
