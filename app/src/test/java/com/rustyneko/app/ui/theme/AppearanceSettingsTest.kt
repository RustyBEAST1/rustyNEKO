package com.rustyneko.app.ui.theme

import com.rustyneko.app.domain.model.AccentPalette
import com.rustyneko.app.domain.model.AnimationIntensity
import com.rustyneko.app.domain.model.AppearanceSettings
import com.rustyneko.app.domain.model.AppearanceStyle
import com.rustyneko.app.domain.model.BackgroundStyle
import com.rustyneko.app.domain.model.ExtendedThemeMode
import com.rustyneko.app.domain.model.GlassIntensity
import com.rustyneko.app.domain.model.GridColumns
import com.rustyneko.app.domain.model.LayoutDensity
import com.rustyneko.app.domain.model.NavBarStyle
import com.rustyneko.app.domain.model.PosterSize
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceSettingsTest {

    @Test
    fun `AppearanceSettings round-trips through JSON serialization`() {
        val custom = AppearanceSettings(
            themeMode = ExtendedThemeMode.AMOLED,
            accentPalette = AccentPalette.CUSTOM,
            customAccentArgb = 0xFF10B981,
            glassIntensity = GlassIntensity.SIMPLIFIED,
            cardCornerRadiusDp = 26,
            fontScale = 1.15f,
            layoutDensity = LayoutDensity.COMPACT,
            posterSize = PosterSize.LARGE,
            gridColumns = GridColumns.THREE,
            navBarStyle = NavBarStyle.DOCKED_BAR,
            showNavLabels = false,
        )

        val encoded = Json.encodeToString(custom)
        val decoded = Json.decodeFromString<AppearanceSettings>(encoded)
        assertEquals(custom, decoded)
    }

    @Test
    fun `AppSpacing and AppTypography scale cleanly with density and fontScale`() {
        val compactSpacing = AppSpacing.forDensity(LayoutDensity.COMPACT)
        val spaciousSpacing = AppSpacing.forDensity(LayoutDensity.SPACIOUS)
        assertTrue(compactSpacing.sectionGap < spaciousSpacing.sectionGap)

        val scaledType = AppTypography.from(AppearanceSettings(fontScale = 1.2f))
        val defaultType = AppTypography.from(AppearanceSettings(fontScale = 1.0f))
        assertTrue(scaledType.bodyMedium.fontSize.value > defaultType.bodyMedium.fontSize.value)
    }

    @Test
    fun `style presets configure cohesive glass, background, and radius tokens`() {
        val base = AppearanceSettings()
        val minimal = base.withStylePreset(AppearanceStyle.MINIMAL)
        val liquid = base.withStylePreset(AppearanceStyle.LIQUID_GLASS)
        val cinematic = base.withStylePreset(AppearanceStyle.CINEMATIC)

        assertEquals(GlassIntensity.SIMPLIFIED, minimal.glassIntensity)
        assertEquals(BackgroundStyle.SOLID, minimal.backgroundStyle)
        assertEquals(GlassIntensity.BALANCED, liquid.glassIntensity)
        assertEquals(GlassIntensity.RICH, cinematic.glassIntensity)
        assertEquals(BackgroundStyle.ATMOSPHERE_GLOW, cinematic.backgroundStyle)
        assertTrue(minimal.cardCornerRadiusDp < cinematic.cardCornerRadiusDp)
    }
}
