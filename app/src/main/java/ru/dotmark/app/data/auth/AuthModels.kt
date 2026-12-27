package ru.dotmark.app.data.auth

import kotlinx.serialization.Serializable

@Serializable
data class RegionEndpoint(
    val id: Int = 0,
    val serverId: String = "",
    val name: String = "",
    val description: String = "",
    val url: String = "",
    val timeout: Int = 30,
    val demo: Boolean = false,
    val modulePortfolio: Boolean = false,
    val moduleEvents: Boolean = false,
    val moduleReferences: Boolean = false,
    val moduleSchoolFood: Boolean = false,
    val modulePeriodEvents: Boolean = false,
    val pushNotifications: Boolean = false,
    val unavailable: Boolean = false,
    val comment: String? = null
)

@Serializable
data class TokenResponse(
    val access_token: String,
    val refresh_token: String? = null,
    val expires_in: Long = 3600,
    val token_type: String = "Bearer"
)

@Serializable
data class UserEndpointRef(
    val serverId: String = "",
    val url: String = "",
    val name: String = ""
)

data class AuthSession(
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAtMillis: Long = 0L,
    val selectedServerId: String = "",
    val selectedServerName: String = "",
    val selectedServerUrl: String = "",
    val moduleEvents: Boolean = false,
    val modulePeriodEvents: Boolean = false,
    val selectedStudentId: Int = 0,
    val selectedStudentName: String = "",
    val selectedUserId: Int = 0,
    val selectedSchoolYearId: Int = 0,
    val isDemoMode: Boolean = false,
    val isErsatzToken: Boolean = false
) {
    val isAuthenticated: Boolean
        get() = isDemoMode || (accessToken.isNotBlank() && selectedServerUrl.isNotBlank())

    fun isExpiringSoon(nowMillis: Long = System.currentTimeMillis(), leewayMillis: Long = 60_000L): Boolean {
        if (isDemoMode || isErsatzToken) return false
        if (expiresAtMillis <= 0L) return false
        return nowMillis + leewayMillis >= expiresAtMillis
    }
}

data class DeeplinkAuthResult(
    val pin: String,
    val consent: Boolean = true
)
