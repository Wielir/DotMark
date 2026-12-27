package ru.dotmark.app.data.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TokenStorage(context: Context) {
    private val prefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Throwable) {
        context.getSharedPreferences(PREFS_NAME_FALLBACK, Context.MODE_PRIVATE)
    }

    private val _session = MutableStateFlow(readSession())
    val sessionFlow: StateFlow<AuthSession> = _session.asStateFlow()

    val current: AuthSession
        get() = _session.value

    private fun readSession(): AuthSession = AuthSession(
        accessToken = prefs.getString(KEY_ACCESS, "").orEmpty(),
        refreshToken = prefs.getString(KEY_REFRESH, "").orEmpty(),
        expiresAtMillis = prefs.getLong(KEY_EXPIRES, 0L),
        selectedServerId = prefs.getString(KEY_SERVER_ID, "").orEmpty(),
        selectedServerName = prefs.getString(KEY_SERVER_NAME, "").orEmpty(),
        selectedServerUrl = prefs.getString(KEY_SERVER_URL, "").orEmpty(),
        moduleEvents = prefs.getBoolean(KEY_MOD_EVENTS, false),
        modulePeriodEvents = prefs.getBoolean(KEY_MOD_PERIOD_EVENTS, false),
        selectedStudentId = prefs.getInt(KEY_STUDENT_ID, 0),
        selectedStudentName = prefs.getString(KEY_STUDENT_NAME, "").orEmpty(),
        selectedUserId = prefs.getInt(KEY_USER_ID, 0),
        selectedSchoolYearId = prefs.getInt(KEY_SCHOOL_YEAR_ID, 0),
        isDemoMode = prefs.getBoolean(KEY_DEMO, false),
        isErsatzToken = prefs.getBoolean(KEY_ERSATZ, false)
    )

    fun save(session: AuthSession) {
        prefs.edit()
            .putString(KEY_ACCESS, session.accessToken)
            .putString(KEY_REFRESH, session.refreshToken)
            .putLong(KEY_EXPIRES, session.expiresAtMillis)
            .putString(KEY_SERVER_ID, session.selectedServerId)
            .putString(KEY_SERVER_NAME, session.selectedServerName)
            .putString(KEY_SERVER_URL, session.selectedServerUrl)
            .putBoolean(KEY_MOD_EVENTS, session.moduleEvents)
            .putBoolean(KEY_MOD_PERIOD_EVENTS, session.modulePeriodEvents)
            .putInt(KEY_STUDENT_ID, session.selectedStudentId)
            .putString(KEY_STUDENT_NAME, session.selectedStudentName)
            .putInt(KEY_USER_ID, session.selectedUserId)
            .putInt(KEY_SCHOOL_YEAR_ID, session.selectedSchoolYearId)
            .putBoolean(KEY_DEMO, session.isDemoMode)
            .putBoolean(KEY_ERSATZ, session.isErsatzToken)
            .apply()
        _session.value = session
    }

    fun updateTokens(accessToken: String, refreshToken: String?, expiresInSeconds: Long) {
        val next = current.copy(
            accessToken = accessToken,
            refreshToken = refreshToken?.takeIf { it.isNotBlank() } ?: current.refreshToken,
            expiresAtMillis = System.currentTimeMillis() + (expiresInSeconds * 1000L),
            isErsatzToken = false
        )
        save(next)
    }

    fun updateStudent(studentId: Int, studentName: String, userId: Int, schoolYearId: Int) {
        save(
            current.copy(
                selectedStudentId = studentId,
                selectedStudentName = studentName,
                selectedUserId = userId,
                selectedSchoolYearId = schoolYearId
            )
        )
    }

    fun clear() {
        prefs.edit().clear().apply()
        _session.value = AuthSession()
    }

    companion object {
        private const val PREFS_NAME = "dotmark_auth_secure"
        private const val PREFS_NAME_FALLBACK = "dotmark_auth_fallback"
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_EXPIRES = "expires_at"
        private const val KEY_SERVER_ID = "server_id"
        private const val KEY_SERVER_NAME = "server_name"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_MOD_EVENTS = "module_events"
        private const val KEY_MOD_PERIOD_EVENTS = "module_period_events"
        private const val KEY_STUDENT_ID = "student_id"
        private const val KEY_STUDENT_NAME = "student_name"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_SCHOOL_YEAR_ID = "school_year_id"
        private const val KEY_DEMO = "is_demo"
        private const val KEY_ERSATZ = "is_ersatz"
    }
}
