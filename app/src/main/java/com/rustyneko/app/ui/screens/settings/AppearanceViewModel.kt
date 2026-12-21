package com.rustyneko.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.AccentPalette
import com.rustyneko.app.domain.model.AnimationIntensity
import com.rustyneko.app.domain.model.AppearanceSettings
import com.rustyneko.app.domain.model.AppearanceStyle
import com.rustyneko.app.domain.model.BackgroundStyle
import com.rustyneko.app.domain.model.ExtendedThemeMode
import com.rustyneko.app.domain.model.FontWeightPreset
import com.rustyneko.app.domain.model.GlassIntensity
import com.rustyneko.app.domain.model.GridColumns
import com.rustyneko.app.domain.model.HomeSectionType
import com.rustyneko.app.domain.model.LayoutDensity
import com.rustyneko.app.domain.model.NavBarStyle
import com.rustyneko.app.domain.model.PosterAspectRatio
import com.rustyneko.app.domain.model.PosterSize
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppearanceUiState(
    val settings: AppearanceSettings = AppearanceSettings(),
    val canRestorePrevious: Boolean = false,
)

@HiltViewModel
class AppearanceViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepositoryImpl,
) : ViewModel() {

    val uiState: StateFlow<AppearanceUiState> = combine(
        preferencesRepository.observeAppearance(),
        preferencesRepository.observePreviousAppearance(),
    ) { current, previous ->
        AppearanceUiState(
            settings = current,
            canRestorePrevious = previous != null && previous != current,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppearanceUiState(),
    )

    fun setThemeMode(mode: ExtendedThemeMode) = update { it.copy(themeMode = mode) }
    fun setAccentPalette(palette: AccentPalette) = update { it.copy(accentPalette = palette) }
    fun setCustomAccentArgb(argb: Long) = update {
        it.copy(accentPalette = AccentPalette.CUSTOM, customAccentArgb = argb)
    }
    fun setStylePreset(style: AppearanceStyle) = update { it.withStylePreset(style) }
    fun setAnimationIntensity(intensity: AnimationIntensity) = update { it.copy(animationIntensity = intensity) }
    fun setReducedMotionOverride(enabled: Boolean) = update { it.copy(reducedMotionOverride = enabled) }
    fun setBackgroundStyle(style: BackgroundStyle) = update { it.copy(backgroundStyle = style) }
    fun setDynamicDetailAtmosphere(enabled: Boolean) = update { it.copy(dynamicDetailAtmosphere = enabled) }
    fun setBackgroundTintStrength(strength: Float) = update { it.copy(backgroundTintStrength = strength) }
    fun setGlassIntensity(intensity: GlassIntensity) = update { it.copy(glassIntensity = intensity) }
    fun setGlassOpacity(opacity: Float) = update { it.copy(glassOpacity = opacity) }
    fun setGlassBorderHighlight(enabled: Boolean) = update { it.copy(glassBorderHighlight = enabled) }
    fun setGlassDepthShadow(enabled: Boolean) = update { it.copy(glassDepthShadow = enabled) }
    fun setCardCornerRadius(dp: Int) = update { it.copy(cardCornerRadiusDp = dp) }
    fun setFontScale(scale: Float) = update { it.copy(fontScale = scale) }
    fun setFontWeightPreset(preset: FontWeightPreset) = update { it.copy(fontWeightPreset = preset) }
    fun setLayoutDensity(density: LayoutDensity) = update { it.copy(layoutDensity = density) }
    fun setPosterSize(size: PosterSize) = update { it.copy(posterSize = size) }
    fun setGridColumns(cols: GridColumns) = update { it.copy(gridColumns = cols) }
    fun setPosterAspectRatio(ratio: PosterAspectRatio) = update { it.copy(posterAspectRatio = ratio) }
    fun setNavBarStyle(style: NavBarStyle) = update { it.copy(navBarStyle = style) }
    fun setShowNavLabels(show: Boolean) = update { it.copy(showNavLabels = show) }

    fun toggleHomeSection(type: HomeSectionType) = update { current ->
        val updated = current.homeSections.map {
            if (it.type == type) it.copy(visible = !it.visible) else it
        }
        current.copy(homeSections = updated)
    }

    fun moveHomeSectionUp(type: HomeSectionType) = update { current ->
        val list = current.homeSections.toMutableList()
        val idx = list.indexOfFirst { it.type == type }
        if (idx > 0) {
            val item = list.removeAt(idx)
            list.add(idx - 1, item)
        }
        current.copy(homeSections = list)
    }

    fun resetThemeAndColors() = update {
        val d = AppearanceSettings()
        it.copy(
            themeMode = d.themeMode,
            accentPalette = d.accentPalette,
            customAccentArgb = d.customAccentArgb,
            backgroundStyle = d.backgroundStyle,
            dynamicDetailAtmosphere = d.dynamicDetailAtmosphere,
            backgroundTintStrength = d.backgroundTintStrength,
        )
    }

    fun resetGlass() = update {
        val d = AppearanceSettings()
        it.copy(
            glassIntensity = d.glassIntensity,
            glassOpacity = d.glassOpacity,
            glassBorderHighlight = d.glassBorderHighlight,
            glassDepthShadow = d.glassDepthShadow,
            cardCornerRadiusDp = d.cardCornerRadiusDp,
        )
    }

    fun resetLayoutAndTypography() = update {
        val d = AppearanceSettings()
        it.copy(
            fontScale = d.fontScale,
            fontWeightPreset = d.fontWeightPreset,
            layoutDensity = d.layoutDensity,
            posterSize = d.posterSize,
            gridColumns = d.gridColumns,
            posterAspectRatio = d.posterAspectRatio,
            navBarStyle = d.navBarStyle,
            showNavLabels = d.showNavLabels,
            homeSections = d.homeSections,
        )
    }

    fun restorePrevious() {
        viewModelScope.launch { preferencesRepository.restorePreviousAppearance() }
    }

    fun resetAll() {
        viewModelScope.launch { preferencesRepository.resetAppearanceToDefaults() }
    }

    private fun update(transform: (AppearanceSettings) -> AppearanceSettings) {
        viewModelScope.launch {
            preferencesRepository.updateAppearance(transform)
        }
    }
}
