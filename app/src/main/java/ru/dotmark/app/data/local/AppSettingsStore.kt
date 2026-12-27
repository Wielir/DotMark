package ru.dotmark.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ru.dotmark.app.domain.AiPromptBuilder
import ru.dotmark.app.domain.PinHasher

private val Context.dataStore by preferencesDataStore(name = "dotmark_settings")

enum class ThemeMode {
    DARK, LIGHT, SYSTEM
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val promptTemplate: String = AiPromptBuilder.DEFAULT_TEMPLATE,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometricEnabled: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val notificationIntervalMinutes: Int = 30
)

class AppSettingsStore(private val context: Context) {
    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[KEY_THEME] ?: ThemeMode.DARK.name
        val theme = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.DARK)
        AppSettings(
            themeMode = theme,
            promptTemplate = prefs[KEY_PROMPT_TEMPLATE] ?: AiPromptBuilder.DEFAULT_TEMPLATE,
            pinEnabled = prefs[KEY_PIN_ENABLED] ?: false,
            pinHash = prefs[KEY_PIN_HASH].orEmpty(),
            pinSalt = prefs[KEY_PIN_SALT].orEmpty(),
            biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
            notificationsEnabled = prefs[KEY_NOTIF_ENABLED] ?: false,
            notificationIntervalMinutes = prefs[KEY_NOTIF_INTERVAL] ?: 30
        )
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME] = mode.name }
    }

    suspend fun setPromptTemplate(template: String) {
        context.dataStore.edit {
            it[KEY_PROMPT_TEMPLATE] = template.ifBlank { AiPromptBuilder.DEFAULT_TEMPLATE }
        }
    }

    suspend fun setPin(pin: String) {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hash(pin, salt)
        context.dataStore.edit {
            it[KEY_PIN_SALT] = salt
            it[KEY_PIN_HASH] = hash
            it[KEY_PIN_ENABLED] = true
        }
    }

    suspend fun disablePin() {
        context.dataStore.edit {
            it[KEY_PIN_ENABLED] = false
            it[KEY_PIN_HASH] = ""
            it[KEY_PIN_SALT] = ""
            it[KEY_BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_NOTIF_ENABLED] = enabled }
    }

    suspend fun setNotificationInterval(minutes: Int) {
        context.dataStore.edit { it[KEY_NOTIF_INTERVAL] = minutes.coerceAtLeast(15) }
    }

    companion object {
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_PROMPT_TEMPLATE = stringPreferencesKey("prompt_template")
        private val KEY_PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        private val KEY_PIN_HASH = stringPreferencesKey("pin_hash")
        private val KEY_PIN_SALT = stringPreferencesKey("pin_salt")
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        private val KEY_NOTIF_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_NOTIF_INTERVAL = intPreferencesKey("notification_interval_min")
    }
}
