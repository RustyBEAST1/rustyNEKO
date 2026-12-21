package com.rustyneko.app.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.AccentPalette
import com.rustyneko.app.domain.model.AuthFlowType
import com.rustyneko.app.domain.model.ConflictPolicy
import com.rustyneko.app.domain.model.ConnectedAccount
import com.rustyneko.app.domain.model.ExtendedThemeMode
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.ThemeMode
import com.rustyneko.app.domain.model.UserPreferences
import com.rustyneko.app.domain.repository.AuthRepository
import com.rustyneko.app.ui.theme.AccentPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val accentPreset: AccentPreset = AccentPreset.CRIMSON,
    val accounts: Map<Provider, ConnectedAccount> = emptyMap(),
    val showKitsuLoginDialog: Boolean = false,
    val showAniListCallbackDialog: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepositoryImpl,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val kitsuDialogFlow = MutableStateFlow(false)
    private val anilistDialogFlow = MutableStateFlow(false)
    private val messageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        preferencesRepository.observeAppearance().map { app ->
            when (app.accentPalette) {
                AccentPalette.CRIMSON -> AccentPreset.CRIMSON
                AccentPalette.AZURE -> AccentPreset.AZURE
                AccentPalette.EMERALD -> AccentPreset.VERDANT
                AccentPalette.AMBER -> AccentPreset.AMBER
                AccentPalette.VIOLET -> AccentPreset.VIOLET
                else -> AccentPreset.CRIMSON
            }
        },
        authRepository.observeAccounts(),
        combine(kitsuDialogFlow, anilistDialogFlow) { k, a -> k to a },
        messageFlow,
    ) { prefs, accent, accounts, (showKitsu, showAnilist), msg ->
        SettingsUiState(
            preferences = prefs,
            accentPreset = accent,
            accounts = accounts.associateBy { it.provider },
            showKitsuLoginDialog = showKitsu,
            showAniListCallbackDialog = showAnilist,
            statusMessage = msg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            val ext = when (mode) {
                ThemeMode.SYSTEM -> ExtendedThemeMode.SYSTEM
                ThemeMode.LIGHT -> ExtendedThemeMode.LIGHT
                ThemeMode.DARK -> ExtendedThemeMode.DARK
            }
            preferencesRepository.updateAppearance { it.copy(themeMode = ext) }
        }
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch {
            val palette = when (preset) {
                AccentPreset.CRIMSON -> AccentPalette.CRIMSON
                AccentPreset.AZURE -> AccentPalette.AZURE
                AccentPreset.VERDANT -> AccentPalette.EMERALD
                AccentPreset.AMBER -> AccentPalette.AMBER
                AccentPreset.VIOLET -> AccentPalette.VIOLET
            }
            preferencesRepository.updateAppearance { it.copy(accentPalette = palette) }
        }
    }

    fun setDefaultCatalogProvider(provider: Provider) {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(defaultCatalogProvider = provider) }
        }
    }

    fun setConflictPolicy(policy: ConflictPolicy) {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(conflictPolicy = policy) }
        }
    }

    fun setAutoSyncOnConnect(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(autoSyncOnConnect = enabled) }
        }
    }

    fun setHighQualityArtworkOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(highQualityArtworkOnly = enabled) }
        }
    }

    fun connectProvider(provider: Provider) {
        viewModelScope.launch {
            messageFlow.value = null
            when (val launch = authRepository.beginAuth(provider)) {
                is AppResult.Success -> {
                    when (launch.data.flowType) {
                        AuthFlowType.BROWSER_REDIRECT -> {
                            val url = launch.data.authorizationUrl ?: return@launch
                            val intent = CustomTabsIntent.Builder().build().intent.apply {
                                data = Uri.parse(url)
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            if (provider == Provider.ANILIST) {
                                anilistDialogFlow.value = true
                            }
                        }

                        AuthFlowType.CREDENTIAL_EXCHANGE -> {
                            kitsuDialogFlow.value = true
                        }
                    }
                }

                is AppResult.Failure -> {
                    messageFlow.value = launch.error.userMessage()
                }
            }
        }
    }

    fun signInKitsu(username: String, password: String) {
        viewModelScope.launch {
            kitsuDialogFlow.value = false
            when (val res = authRepository.signInWithPassword(Provider.KITSU, username, password)) {
                is AppResult.Success -> {
                    messageFlow.value = "Connected to Kitsu as ${res.data.username}"
                }

                is AppResult.Failure -> {
                    messageFlow.value = res.error.userMessage()
                }
            }
        }
    }

    fun dismissKitsuDialog() {
        kitsuDialogFlow.value = false
    }

    fun dismissAniListDialog() {
        anilistDialogFlow.value = false
    }

    fun completeAniListRedirect(input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        anilistDialogFlow.value = false
        val uriString = if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("rustyneko://")) {
            trimmed
        } else {
            "https://github.com/RustyBEAST1/rustyNEKO?code=${Uri.encode(trimmed)}"
        }
        viewModelScope.launch {
            when (val res = authRepository.handleRedirect(uriString)) {
                is AppResult.Success -> {
                    messageFlow.value = "Connected AniList as ${res.data.username}"
                }

                is AppResult.Failure -> {
                    messageFlow.value = res.error.userMessage()
                }
            }
        }
    }

    fun disconnectProvider(provider: Provider) {
        viewModelScope.launch {
            authRepository.disconnect(provider)
            messageFlow.value = "Disconnected ${provider.displayName}"
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            preferencesRepository.clearSearchHistory()
            messageFlow.value = "Search history cleared"
        }
    }
}
