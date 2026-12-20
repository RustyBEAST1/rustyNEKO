package com.rustyneko.app

import android.app.Application
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class RustyNekoApplication : Application() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepositoryImpl

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            preferencesRepository.loadExtras()
        }
    }
}
