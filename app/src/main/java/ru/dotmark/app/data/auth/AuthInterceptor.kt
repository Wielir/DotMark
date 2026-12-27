package ru.dotmark.app.data.auth

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val tokenStorage: TokenStorage,
    private val authApi: IrTechAuthApi
) : Interceptor {

    private val refreshMutex = Mutex()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val session = tokenStorage.current

        if (session.accessToken.isNotBlank() && session.isExpiringSoon() && session.refreshToken.isNotBlank()) {
            refreshSafely(session.accessToken)
        }

        val currentToken = tokenStorage.current.accessToken
        val enrichedUrl = original.url.newBuilder().apply {
            if (original.url.queryParameter("lng") == null) addQueryParameter("lng", "ru")
            if (original.url.queryParameter("appVersion") == null) addQueryParameter("appVersion", IrTechAuthApi.APP_VERSION)
        }.build()

        val authedRequest = original.newBuilder()
            .url(enrichedUrl)
            .apply {
                if (currentToken.isNotBlank()) {
                    header("Authorization", "Bearer $currentToken")
                }
                header("Accept", "application/json")
            }
            .build()

        val response = chain.proceed(authedRequest)
        if (response.code == 401 && !tokenStorage.current.isErsatzToken && tokenStorage.current.refreshToken.isNotBlank()) {
            val refreshed = refreshSafely(currentToken)
            if (refreshed) {
                response.close()
                val newToken = tokenStorage.current.accessToken
                val retryRequest = authedRequest.newBuilder()
                    .header("Authorization", "Bearer $newToken")
                    .build()
                return chain.proceed(retryRequest)
            }
        }
        return response
    }

    private fun refreshSafely(failedToken: String): Boolean {
        return runBlocking {
            refreshMutex.withLock {
                val latest = tokenStorage.current
                if (latest.accessToken.isNotBlank() && latest.accessToken != failedToken && !latest.isExpiringSoon()) {
                    return@withLock true
                }
                if (latest.refreshToken.isBlank() || latest.isErsatzToken) return@withLock false
                runCatching {
                    val tokens = authApi.refreshToken(latest.refreshToken)
                    tokenStorage.updateTokens(tokens.access_token, tokens.refresh_token, tokens.expires_in)
                    true
                }.getOrDefault(false)
            }
        }
    }
}
