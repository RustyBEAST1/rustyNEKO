package com.rustyneko.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: PreferencesRepositoryImpl
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var syncProvider: SyncProviderUseCase
    @Inject lateinit var betterPosterRepository: BetterPosterRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleOAuthIntent(intent)

        setContent {
            val appearance by preferencesRepository.observeAppearance()
                .collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalPosterRepository provides betterPosterRepository) {
                RustyNekoTheme(appearance = appearance) {
                    RustyNekoAppShell()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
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
