package com.rustyneko.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.artwork.BetterPosterRepository
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.SyncTrigger
import com.rustyneko.app.domain.repository.AuthRepository
import com.rustyneko.app.domain.usecase.SyncProviderUseCase
import com.rustyneko.app.ui.navigation.RustyNekoAppShell
import com.rustyneko.app.ui.theme.LocalPosterRepository
import com.rustyneko.app.ui.theme.RustyNekoTheme
import com.rustyneko.app.widget.WidgetUpdateHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: PreferencesRepositoryImpl
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var syncProvider: SyncProviderUseCase
    @Inject lateinit var betterPosterRepository: BetterPosterRepository

    private var widgetAnimeId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val appearance by preferencesRepository.observeAppearance()
                .collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalPosterRepository provides betterPosterRepository) {
                RustyNekoTheme(appearance = appearance) {
                    RustyNekoAppShell(
                        pendingAnimeId = widgetAnimeId,
                        onPendingAnimeConsumed = { widgetAnimeId = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val extraAnimeId = intent?.getLongExtra(WidgetUpdateHelper.EXTRA_ANIME_ID, -1L) ?: -1L
        if (extraAnimeId > 0L) {
            widgetAnimeId = extraAnimeId
        }
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "rustyneko") return
        lifecycleScope.launch {
            when (val result = authRepository.handleRedirect(data.toString())) {
                is AppResult.Success -> {
                    val account = result.data
                    Toast.makeText(
                        this@MainActivity,
                        "Connected ${account.provider.displayName} as ${account.username}",
                        Toast.LENGTH_SHORT,
                    ).show()
                    if (preferencesRepository.get().autoSyncOnConnect) {
                        syncProvider(account.provider, SyncTrigger.CONNECT)
                    }
                }

                is AppResult.Failure -> {
                    Toast.makeText(
                        this@MainActivity,
                        result.error.userMessage(),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }
}
