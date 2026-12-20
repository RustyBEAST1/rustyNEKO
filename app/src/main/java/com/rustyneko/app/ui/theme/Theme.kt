package com.rustyneko.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.rustyneko.app.domain.model.ThemeMode

@Composable
fun RustyNekoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPreset: AccentPreset = AccentPreset.CRIMSON,
    atmosphere: AnimeAtmosphere? = null,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val primary = atmosphere?.accent ?: if (isDark) accentPreset.primaryDark else accentPreset.primaryLight
    val secondary = if (isDark) accentPreset.secondaryDark else accentPreset.secondaryLight

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = atmosphere?.onAccent ?: DarkBackground,
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = DarkOnBackground,
            secondary = secondary,
            onSecondary = DarkBackground,
            secondaryContainer = DarkSurfaceElevated,
            onSecondaryContainer = DarkOnSurface,
            background = DarkBackground,
            onBackground = DarkOnBackground,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkOnSurfaceVariant,
            outline = DarkOutline,
            outlineVariant = DarkOutlineSubtle,
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = atmosphere?.onAccent ?: LightSurface,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = LightOnBackground,
            secondary = secondary,
            onSecondary = LightSurface,
            secondaryContainer = LightSurfaceVariant,
            onSecondaryContainer = LightOnSurface,
            background = LightBackground,
            onBackground = LightOnBackground,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightOnSurfaceVariant,
            outline = LightOutline,
            outlineVariant = LightOutlineSubtle,
        )
    }

    val glassTokens = rememberLiquidGlassTokens(
        isDark = isDark,
        ambientAccent = primary,
    )

    CompositionLocalProvider(LocalLiquidGlass provides glassTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RustyNekoTypography,
            shapes = RustyNekoShapes,
            content = content,
        )
    }
}
