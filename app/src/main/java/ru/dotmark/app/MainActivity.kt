package ru.dotmark.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch
import ru.dotmark.app.data.auth.AuthSession
import ru.dotmark.app.data.auth.IrTechAuthApi
import ru.dotmark.app.data.auth.RegionEndpoint
import ru.dotmark.app.data.local.AppSettings
import ru.dotmark.app.data.local.ThemeMode
import ru.dotmark.app.ui.MainScaffold
import ru.dotmark.app.ui.auth.AuthWebViewScreen
import ru.dotmark.app.ui.auth.RegionSelectScreen
import ru.dotmark.app.ui.lock.LockScreen
import ru.dotmark.app.ui.theme.DotMarkTheme
import ru.dotmark.app.worker.GradeCheckWorker

class MainActivity : FragmentActivity() {
    private val pendingDeeplinkPin = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        val app = application as DotMarkApp

        setContent {
            val session by app.tokenStorage.sessionFlow.collectAsState()
            val settings by app.settingsStore.settingsFlow.collectAsState(initial = AppSettings())
            val scope = rememberCoroutineScope()
            var selectedRegion by remember { mutableStateOf<RegionEndpoint?>(null) }
            var unlocked by remember { mutableStateOf(false) }

            val darkTheme = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            DotMarkTheme(darkTheme = darkTheme) {
                when {
                    settings.pinEnabled && !unlocked && session.isAuthenticated -> {
                        LockScreen(
                            pinHash = settings.pinHash,
                            pinSalt = settings.pinSalt,
                            biometricEnabled = settings.biometricEnabled,
                            onUnlocked = { unlocked = true }
                        )
                    }
                    !session.isAuthenticated -> {
                        val region = selectedRegion
                        if (region == null) {
                            RegionSelectScreen(
                                authApi = app.authApi,
                                onRegionSelected = { selectedRegion = it },
                                onManualTokenAuth = { ep, token ->
                                    app.tokenStorage.save(
                                        AuthSession(
                                            accessToken = token,
                                            selectedServerId = ep.serverId,
                                            selectedServerName = ep.name,
                                            selectedServerUrl = ep.url,
                                            moduleEvents = ep.moduleEvents,
                                            modulePeriodEvents = ep.modulePeriodEvents,
                                            isErsatzToken = true
                                        )
                                    )
                                    unlocked = true
                                },
                                onDemoMode = {
                                    app.tokenStorage.save(
                                        AuthSession(
                                            selectedServerName = "Демо-школа",
                                            isDemoMode = true
                                        )
                                    )
                                    unlocked = true
                                }
                            )
                        } else {
                            AuthWebViewScreen(
                                endpoint = region,
                                authApi = app.authApi,
                                pendingDeeplinkPin = pendingDeeplinkPin.value,
                                onDeeplinkConsumed = { pendingDeeplinkPin.value = null },
                                onBack = { selectedRegion = null },
                                onSuccess = { newSession ->
                                    app.tokenStorage.save(newSession)
                                    selectedRegion = null
                                    unlocked = true
                                }
                            )
                        }
                    }
                    else -> {
                        MainScaffold(
                            app = app,
                            session = session,
                            settings = settings,
                            onLogout = {
                                scope.launch {
                                    app.repository.clearCaches()
                                    app.tokenStorage.clear()
                                    GradeCheckWorker.schedule(this@MainActivity, false, 30)
                                    selectedRegion = null
                                    unlocked = false
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.dataString ?: return
        IrTechAuthApi.extractPinFromDeeplink(data)?.let { result ->
            pendingDeeplinkPin.value = result.pin
        }
    }
}
