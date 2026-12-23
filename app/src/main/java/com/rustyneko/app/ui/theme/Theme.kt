package com.rustyneko.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.rustyneko.app.domain.model.AccentPalette
import com.rustyneko.app.domain.model.AppearanceSettings
import com.rustyneko.app.domain.model.ExtendedThemeMode

@Composable
fun RustyNekoTheme(
    appearance: AppearanceSettings = AppearanceSettings(),
    atmosphere: AnimeAtmosphere? = null,
    content: @Composable () -> Unit,
) {
    val isDark = when (appearance.themeMode) {
        ExtendedThemeMode.SYSTEM -> isSystemInDarkTheme()
        ExtendedThemeMode.LIGHT -> false
        ExtendedThemeMode.DARK, ExtendedThemeMode.AMOLED -> true
    }
    val isAmoled = appearance.themeMode == ExtendedThemeMode.AMOLED

    val palettePrimary = when (appearance.accentPalette) {
        AccentPalette.CUSTOM -> Color(appearance.customAccentArgb.toInt())
        else -> Color((if (isDark) appearance.accentPalette.darkHex else appearance.accentPalette.lightHex).toInt())
    }
    val primary = if (appearance.dynamicDetailAtmosphere && atmosphere != null) {
        atmosphere.accent
    } else {
        palettePrimary
    }
    val onPrimary = if (primary.luminance() > 0.48f) Color(0xFF12151C) else Color(0xFFF8F9FC)

    val colorScheme = remember(isDark, isAmoled, primary, onPrimary) {
        if (isDark) {
            val bg = if (isAmoled) AppColors.AmoledBackground else DarkBackground
            val surf = if (isAmoled) AppColors.AmoledSurface else DarkSurface
            val surfVar = if (isAmoled) AppColors.AmoledSurfaceVariant else DarkSurfaceVariant
            val surfElev = if (isAmoled) AppColors.AmoledSurfaceElevated else DarkSurfaceElevated
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primary.copy(alpha = 0.22f),
                onPrimaryContainer = DarkOnBackground,
                secondary = primary.copy(alpha = 0.78f),
                onSecondary = onPrimary,
                secondaryContainer = surfElev,
                onSecondaryContainer = DarkOnSurface,
                background = bg,
                onBackground = DarkOnBackground,
                surface = surf,
                onSurface = DarkOnSurface,
                surfaceVariant = surfVar,
                onSurfaceVariant = DarkOnSurfaceVariant,
                outline = DarkOutline,
                outlineVariant = DarkOutlineSubtle,
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primary.copy(alpha = 0.14f),
                onPrimaryContainer = LightOnBackground,
                secondary = primary.copy(alpha = 0.75f),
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
    }

    val glassTokens = rememberLiquidGlassTokens(
        isDark = isDark,
        isAmoled = isAmoled,
        ambientAccent = primary,
        appearance = appearance,
    )
    val spacing = remember(appearance.layoutDensity) { AppSpacing.forDensity(appearance.layoutDensity) }
    val dimensions = remember(appearance) { AppDimensions.from(appearance) }
    val typography = remember(appearance) {
        AppTypography.from(appearance)
    }
    val shapes = remember(appearance.cardCornerRadiusDp) { AppShapes.from(appearance.cardCornerRadiusDp) }

    CompositionLocalProvider(
        LocalAppearanceSettings provides appearance,
        LocalAppSpacing provides spacing,
        LocalAppDimensions provides dimensions,
        LocalLiquidGlass provides glassTokens,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
