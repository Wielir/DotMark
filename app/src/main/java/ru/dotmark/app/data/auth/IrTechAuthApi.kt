package ru.dotmark.app.data.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class IrTechAuthApi(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val identityBaseUrl: String = DEFAULT_IDENTITY_BASE_URL,
    private val mobileBaseUrl: String = DEFAULT_MOBILE_BASE_URL,
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
) {
    suspend fun getEndPoints(): List<RegionEndpoint> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${mobileBaseUrl.trimEnd('/')}/mobile/parent/end-points?lng=ru&appVersion=$APP_VERSION")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Не удалось загрузить список регионов: HTTP ${response.code}")
            }
            parseEndPoints(body)
        }
    }

    suspend fun exchangePin(pin: String): TokenResponse = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("grant_type", GRANT_TYPE_DEVICE_CODE)
            .add("device_code", pin.trim())
            .add("client_id", CLIENT_ID)
            .add("client_secret", CLIENT_SECRET)
            .add("appVersion", APP_VERSION)
            .build()
        postToken(form)
    }

    suspend fun refreshToken(refreshToken: String): TokenResponse = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .add("client_id", CLIENT_ID)
            .add("client_secret", CLIENT_SECRET)
            .build()
        postToken(form)
    }

    suspend fun getUserServers(accessToken: String): List<UserEndpointRef> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${identityBaseUrl.trimEnd('/')}/users/endpoints?lng=ru&appVersion=$APP_VERSION")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@withContext emptyList()
            }
            runCatching {
                val root = json.parseToJsonElement(body)
                val arr: JsonArray = when (root) {
                    is JsonArray -> root
                    is JsonObject -> root["items"]?.jsonArray ?: root["endpoints"]?.jsonArray ?: JsonArray(emptyList())
                    else -> JsonArray(emptyList())
                }
                arr.mapNotNull { el ->
                    val obj = el as? JsonObject ?: return@mapNotNull null
                    UserEndpointRef(
                        serverId = obj["serverId"]?.jsonPrimitive?.contentOrNull
                            ?: obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        url = obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                }
            }.getOrDefault(emptyList())
        }
    }

    private fun postToken(form: FormBody): TokenResponse {
        val request = Request.Builder()
            .url("${identityBaseUrl.trimEnd('/')}/connect/token")
            .header("Content-Type", "application/x-www-form-urlencoded")
            .post(form)
            .build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    val obj = json.parseToJsonElement(body).jsonObject
                    obj["error_description"]?.jsonPrimitive?.contentOrNull
                        ?: obj["error"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IOException("Ошибка авторизации (${response.code})${detail?.let { ": $it" } ?: ""}")
            }
            return json.decodeFromString(TokenResponse.serializer(), body)
        }
    }

    fun parseEndPoints(rawJson: String): List<RegionEndpoint> {
        val root = json.parseToJsonElement(rawJson)
        val items = when (root) {
            is JsonArray -> root
            is JsonObject -> root["items"]?.jsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        return items.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val url = obj["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (url.isBlank()) return@mapNotNull null
            RegionEndpoint(
                id = obj["id"]?.jsonPrimitive?.intOrNull ?: 0,
                serverId = obj["serverId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                url = url.trimEnd('/'),
                timeout = obj["timeout"]?.jsonPrimitive?.intOrNull ?: 30,
                demo = obj["demo"]?.jsonPrimitive?.booleanOrNull ?: false,
                modulePortfolio = obj["modulePortfolio"]?.jsonPrimitive?.booleanOrNull ?: false,
                moduleEvents = obj["moduleEvents"]?.jsonPrimitive?.booleanOrNull ?: false,
                moduleReferences = obj["moduleReferences"]?.jsonPrimitive?.booleanOrNull ?: false,
                moduleSchoolFood = obj["moduleSchoolFood"]?.jsonPrimitive?.booleanOrNull ?: false,
                modulePeriodEvents = obj["modulePeriodEvents"]?.jsonPrimitive?.booleanOrNull ?: false,
                pushNotifications = obj["pushNotifications"]?.jsonPrimitive?.booleanOrNull ?: false,
                unavailable = obj["unavailable"]?.jsonPrimitive?.booleanOrNull ?: false,
                comment = obj["comment"]?.jsonPrimitive?.contentOrNull
            )
        }
    }

    companion object {
        const val DEFAULT_IDENTITY_BASE_URL = "https://identity.ir-tech.ru"
        const val DEFAULT_MOBILE_BASE_URL = "https://mobile.ir-tech.ru/api/v1"
        const val CLIENT_ID = "parent-mobile"
        const val CLIENT_SECRET = "04064338-13df-4747-8dea-69849f9ecdf0"
        const val GRANT_TYPE_DEVICE_CODE = "urn:ietf:params:oauth:grant-type:device_code"
        const val APP_VERSION = "2.5.0"

        fun stripMobileApiSuffix(url: String): String {
            return url.trim()
                .trimEnd('/')
                .removeSuffix("/api/mobile")
                .removeSuffix("/api/mobile/")
                .trimEnd('/')
        }

        fun buildLoginUrl(serverUrl: String): String {
            return "${stripMobileApiSuffix(serverUrl)}/login?mobile&appVer=$APP_VERSION"
        }

        fun extractPinFromDeeplink(rawUrl: String): DeeplinkAuthResult? {
            val lower = rawUrl.lowercase()
            val isCustomScheme = lower.startsWith("irtech://") ||
                lower.startsWith("mobile-app://") ||
                (!lower.startsWith("http://") && !lower.startsWith("https://"))
            if (!isCustomScheme && !lower.contains("pincode=") && !lower.contains("auth=")) {
                return null
            }
            val queryPart = rawUrl.substringAfter('?', "").substringBefore('#')
            if (queryPart.isBlank()) return null
            val params = mutableMapOf<String, String>()
            queryPart.split('&').forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    val key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
                    val value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                    params[key.lowercase()] = value
                }
            }
            val pin = params["pincode"] ?: params["auth"] ?: params["code"] ?: params["pin"] ?: return null
            if (pin.isBlank()) return null
            val consent = params["consent"]?.let { it.equals("true", ignoreCase = true) || it == "1" } ?: true
            return DeeplinkAuthResult(pin = pin.trim(), consent = consent)
        }
    }
}
