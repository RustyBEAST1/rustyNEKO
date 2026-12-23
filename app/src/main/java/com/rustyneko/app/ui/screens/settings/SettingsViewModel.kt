package com.rustyneko.app.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.ApiConfig
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.backup.BackupManager
import com.rustyneko.app.data.backup.BackupPayload
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.AccentPalette
import com.rustyneko.app.domain.model.AuthFlowType
import com.rustyneko.app.domain.model.ConflictPolicy
import com.rustyneko.app.domain.model.ConnectedAccount
import com.rustyneko.app.domain.model.ExtendedThemeMode
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.SyncTrigger
import com.rustyneko.app.domain.model.ThemeMode
import com.rustyneko.app.domain.model.UserPreferences
import com.rustyneko.app.domain.repository.AuthRepository
import com.rustyneko.app.domain.usecase.SyncProviderUseCase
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
    val extendedThemeMode: ExtendedThemeMode = ExtendedThemeMode.SYSTEM,
    val accentPalette: AccentPalette = AccentPalette.CRIMSON,
    val accentPreset: AccentPreset = AccentPreset.CRIMSON,
    val showTrailers: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val pendingRestoreJson: String? = null,
    val pendingRestoreSummary: String? = null,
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
    private val syncProvider: SyncProviderUseCase,
    private val backupManager: BackupManager,
) : ViewModel() {

    private val kitsuDialogFlow = MutableStateFlow(false)
    private val anilistDialogFlow = MutableStateFlow(false)
    private val messageFlow = MutableStateFlow<String?>(null)
    private val pendingRestoreFlow = MutableStateFlow<Pair<String, String>?>(null)

    init {
        viewModelScope.launch {
            authRepository.observeAccounts().collect { accounts ->
                if (accounts.any { it.provider == Provider.ANILIST }) {
                    anilistDialogFlow.value = false
                }
            }
        }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            preferencesRepository.preferences,
            preferencesRepository.observeAppearance(),
            preferencesRepository.observeShowTrailers(),
            preferencesRepository.observeAutoBackupEnabled(),
        ) { prefs, app, showTrailers, autoBackup ->
            listOf(prefs, app, showTrailers, autoBackup)
        },
        authRepository.observeAccounts(),
        combine(kitsuDialogFlow, anilistDialogFlow, pendingRestoreFlow) { k, a, r -> Triple(k, a, r) },
        messageFlow,
    ) { prefsTuple, accounts, (showKitsu, showAnilist, pendingRestore), msg ->
        val prefs = prefsTuple[0] as UserPreferences
        val app = prefsTuple[1] as com.rustyneko.app.domain.model.AppearanceSettings
        val showTrailers = prefsTuple[2] as Boolean
        val autoBackup = prefsTuple[3] as Boolean
        val preset = when (app.accentPalette) {
            AccentPalette.CRIMSON -> AccentPreset.CRIMSON
            AccentPalette.AZURE -> AccentPreset.AZURE
            AccentPalette.EMERALD -> AccentPreset.VERDANT
            AccentPalette.AMBER -> AccentPreset.AMBER
            AccentPalette.VIOLET -> AccentPreset.VIOLET
            else -> AccentPreset.CRIMSON
        }
        SettingsUiState(
            preferences = prefs,
            extendedThemeMode = app.themeMode,
            accentPalette = app.accentPalette,
            accentPreset = preset,
            showTrailers = showTrailers,
            autoBackupEnabled = autoBackup,
            pendingRestoreJson = pendingRestore?.first,
            pendingRestoreSummary = pendingRestore?.second,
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

    fun setShowTrailers(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowTrailers(enabled)
        }
    }

    fun setExtendedThemeMode(mode: ExtendedThemeMode) {
        viewModelScope.launch {
            preferencesRepository.updateAppearance { it.copy(themeMode = mode) }
        }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch {
            preferencesRepository.updateAppearance { it.copy(accentPalette = palette) }
        }
    }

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
                            try {
                                context.startActivity(intent)
                                if (provider == Provider.ANILIST) {
                                    anilistDialogFlow.value = true
                                }
                            } catch (_: ActivityNotFoundException) {
                                messageFlow.value = "No browser app found to open ${provider.displayName} sign-in."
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
                    if (preferencesRepository.get().autoSyncOnConnect) {
                        syncProvider(Provider.KITSU, SyncTrigger.CONNECT)
                    }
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
        } else if (ApiConfig.anilistClientSecret.isNotEmpty()) {
            "https://github.com/RustyBEAST1/rustyNEKO?code=${Uri.encode(trimmed)}"
        } else {
            "https://github.com/RustyBEAST1/rustyNEKO#access_token=${Uri.encode(trimmed)}"
        }
        viewModelScope.launch {
            when (val res = authRepository.handleRedirect(uriString)) {
                is AppResult.Success -> {
                    messageFlow.value = "Connected AniList as ${res.data.username}"
                    if (preferencesRepository.get().autoSyncOnConnect) {
                        syncProvider(Provider.ANILIST, SyncTrigger.CONNECT)
                    }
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

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoBackupEnabled(enabled)
            if (enabled) {
                runCatching { backupManager.saveAutoBackupSnapshot() }
                    .onSuccess { messageFlow.value = "Automatic local backup enabled & snapshot saved" }
                    .onFailure { messageFlow.value = "Auto-backup enabled (snapshot failed: ${it.message})" }
            } else {
                messageFlow.value = "Automatic local backup disabled"
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val jsonString = backupManager.exportToJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonString.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open output stream")
            }.onSuccess {
                messageFlow.value = "Backup exported successfully"
            }.onFailure { err ->
                messageFlow.value = "Export failed: ${err.message}"
            }
        }
    }

    fun prepareRestoreFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Unable to read backup file")
                val payload: BackupPayload = backupManager.parseAndValidate(raw).getOrThrow()
                val summary = "${payload.libraryEntries.size} anime, ${payload.collections.size} collections, ${payload.journalEntries.size} journal entries"
                raw to summary
            }.onSuccess { pair ->
                pendingRestoreFlow.value = pair
            }.onFailure { err ->
                messageFlow.value = "Invalid backup file: ${err.message}"
            }
        }
    }

    fun confirmRestore(overwriteExisting: Boolean) {
        val raw = pendingRestoreFlow.value?.first ?: return
        pendingRestoreFlow.value = null
        viewModelScope.launch {
            backupManager.restoreFromJson(raw, overwriteExisting)
                .onSuccess { summary ->
                    messageFlow.value = "Restored ${summary.libraryCount} anime, ${summary.collectionCount} collections, ${summary.journalCount} journal entries"
                }
                .onFailure { err ->
                    messageFlow.value = "Restore failed: ${err.message}"
                }
        }
    }

    fun cancelRestore() {
        pendingRestoreFlow.value = null
    }
}
