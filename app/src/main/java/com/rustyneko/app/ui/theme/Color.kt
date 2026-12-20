package com.rustyneko.app.ui.theme

import androidx.compose.ui.graphics.Color

enum class AccentPreset(
    val key: String,
    val label: String,
    val primaryDark: Color,
    val primaryLight: Color,
    val secondaryDark: Color,
    val secondaryLight: Color,
) {
    CRIMSON(
        key = "crimson",
        label = "Crimson",
        primaryDark = Color(0xFFFF5A79),
        primaryLight = Color(0xFFC81E4A),
        secondaryDark = Color(0xFFFFB4C2),
        secondaryLight = Color(0xFF8C2A45),
    ),
    AZURE(
        key = "azure",
        label = "Azure",
        primaryDark = Color(0xFF63B3FF),
        primaryLight = Color(0xFF0B62B8),
        secondaryDark = Color(0xFFB3DAFF),
        secondaryLight = Color(0xFF285B8E),
    ),
    VERDANT(
        key = "verdant",
        label = "Verdant",
        primaryDark = Color(0xFF4ADEA0),
        primaryLight = Color(0xFF0A7D53),
        secondaryDark = Color(0xFFA7F3D0),
        secondaryLight = Color(0xFF286950),
    ),
    AMBER(
        key = "amber",
        label = "Amber",
        primaryDark = Color(0xFFFFBE55),
        primaryLight = Color(0xFFB36B00),
        secondaryDark = Color(0xFFFFDFAA),
        secondaryLight = Color(0xFF7D5416),
    ),
    VIOLET(
        key = "violet",
        label = "Violet",
        primaryDark = Color(0xFFB388FF),
        primaryLight = Color(0xFF6236B8),
        secondaryDark = Color(0xFFD8C2FF),
        secondaryLight = Color(0xFF543C85),
    );

    companion object {
        fun fromKey(key: String?): AccentPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CRIMSON
    }
}

// Dark surface tokens — deep obsidian ink for cinematic anime artwork contrast
val DarkBackground = Color(0xFF0A0C10)
val DarkSurface = Color(0xFF12151C)
val DarkSurfaceVariant = Color(0xFF1B202B)
val DarkSurfaceElevated = Color(0xFF222836)
val DarkOnBackground = Color(0xFFF3F4F8)
val DarkOnSurface = Color(0xFFECEEF4)
val DarkOnSurfaceVariant = Color(0xFFA5AEBE)
val DarkOutline = Color(0x33FFFFFF)
val DarkOutlineSubtle = Color(0x1AFFFFFF)

// Light surface tokens — warm alabaster paper
val LightBackground = Color(0xFFF7F5F2)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFECE9E4)
val LightSurfaceElevated = Color(0xFFFDFCFA)
val LightOnBackground = Color(0xFF14161B)
val LightOnSurface = Color(0xFF181B22)
val LightOnSurfaceVariant = Color(0xFF5A6170)
val LightOutline = Color(0x2214161B)
val LightOutlineSubtle = Color(0x1214161B)

// Semantic status tokens
val StatusWatching = Color(0xFF38BDF8)
val StatusCompleted = Color(0xFF34D399)
val StatusPlanning = Color(0xFFA78BFA)
val StatusOnHold = Color(0xFFFBBF24)
val StatusDropped = Color(0xFFF87171)
val RatingGold = Color(0xFFFFC145)
