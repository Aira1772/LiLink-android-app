package top.lilink.app.core.net

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import top.lilink.app.BuildConfig
import java.io.IOException

/** The API answered, but with a non-2xx status. [message] is already user-facing Chinese. */
class ApiException(
    val status: Int,
    override val message: String,
    val retryAfterSeconds: Int? = null,
) : Exception(message)

/** No HTTP answer at all: airplane mode, DNS failure, TLS rejection, timeout. */
class NetworkException(message: String, cause: Throwable? = null) : Exception(message, cause)

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

/**
 * Thin wrapper over OkHttp: JSON in, JSON out, API errors translated once so every screen can just
 * show `e.message`. Cookies are owned by [PersistentCookieJar], so nothing here touches the token.
 */
class ApiClient(
    private val baseUrl: String,
    private val client: OkHttpClient,
    private val json: Json,
    private val sessionGeneration: () -> Long,
    /**
     * Called once per 401 on an endpoint that needs a session. Credential endpoints are excluded:
     * a 401 from `/auth/login` means "wrong password", not "your session died".
     */
    private val onUnauthorized: (Long) -> Unit,
    /**
     * Called on any 503. The release gate answers every endpoint with 503 + `Retry-After` while an
     * upgrade is running, so this is the one status that must be handled above the screen layer:
     * whatever the user was doing, the app shows the maintenance page instead of an error toast.
     */
    private val onMaintenance: (retryAfterSeconds: Int?) -> Unit = {},
) {
    suspend fun get(path: String): String = execute("GET", path, null)

    suspend fun post(path: String, bodyJson: String? = null): String = execute("POST", path, bodyJson)

    suspend fun put(path: String, bodyJson: String? = null): String = execute("PUT", path, bodyJson)

    suspend fun delete(path: String, bodyJson: String? = null): String = execute("DELETE", path, bodyJson)

    private suspend fun execute(method: String, path: String, bodyJson: String?): String {
        val generation = sessionGeneration()
        val sessionEndpoint = path.startsWith("/me/") || path == "/me"
        return withContext(Dispatchers.IO) {
            if (sessionEndpoint && generation != sessionGeneration()) {
                throw CancellationException("Request session changed")
            }
            val request = Request.Builder()
                .url(baseUrl.trimEnd('/') + path)
                .header("Accept", "application/json")
                .apply {
                    when (method) {
                        "GET" -> get()
                        "DELETE" -> if (bodyJson == null) {
                            delete()
                        } else {
                            delete(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                        }
                        else -> {
                            val body = (bodyJson ?: "{}").toRequestBody(JSON_MEDIA_TYPE)
                            method(method, body)
                        }
                    }
                }
                .build()

            val response = try {
                client.newCall(request).execute()
            } catch (error: IOException) {
                throw NetworkException("网络连接失败，请检查网络后重试。", error)
            }

            response.use { res ->
                ensureActive()
                if (sessionEndpoint && generation != sessionGeneration()) {
                    throw CancellationException("Request session changed")
                }
                val text = res.body?.string().orEmpty()
                if (BuildConfig.DEBUG) {
                    // Never log bodies or headers: they carry the session cookie and contact data.
                    Log.d("LiLink.Api", "$method ${request.url.encodedPath} → ${res.code}")
                }
                if (!res.isSuccessful) {
                    // `/me/account` answers 401 for a wrong password, which is a form error, not a
                    // dead session: the user stays signed in and sees the message in the dialog.
                    if (res.code == 401 && sessionEndpoint && path != "/me/account") {
                        onUnauthorized(generation)
                    }
                    val retryAfter = res.header("Retry-After")?.toIntOrNull()
                    if (res.code == 503) onMaintenance(retryAfter)
                    throw ApiException(
                        status = res.code,
                        message = parseErrorMessage(text, res.code),
                        retryAfterSeconds = retryAfter,
                    )
                }
                text
            }
        }
    }

    fun <T> decode(text: String, deserializer: DeserializationStrategy<T>): T =
        try {
            json.decodeFromString(deserializer, text)
        } catch (error: Exception) {
            throw NetworkException("服务器返回了无法解析的数据。", error)
        }

    private fun parseErrorMessage(text: String, status: Int): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return "请求失败（$status）"
        return try {
            val body = json.parseToJsonElement(trimmed).jsonObject
            when (val message = body["message"]) {
                is JsonPrimitive -> userFacingMessage(message.content)
                is JsonArray -> message
                    .filterIsInstance<JsonPrimitive>()
                    .firstOrNull()
                    ?.let { userFacingMessage(it.content) }
                    ?: "请求失败（$status）"
                else -> "请求失败（$status）"
            }
        } catch (error: Exception) {
            "请求失败（$status）"
        }
    }

    companion object {
        /** Parses a `{"message": ...}` body without a client instance (used by tests). */
        fun peekMessage(text: String): String? = try {
            (Json.parseToJsonElement(text) as? JsonObject)
                ?.get("message")
                ?.let { if (it is JsonPrimitive) userFacingMessage(it.content) else null }
        } catch (error: Exception) {
            null
        }
    }
}
