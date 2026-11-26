package top.lilink.app.core.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * An API-wide 503: the release is being upgraded and every endpoint is answering with the maintenance
 * body plus `Retry-After`. The window is a real clock instant rather than "offline", because the page
 * counts down to when the API says it will be back and then probes `/health` on its own.
 */
data class MaintenanceState(
    /** Wall clock of when the server promised to be back, epoch ms. */
    val untilMillis: Long,
    /** The delay the server advertised, reused when a probe fails and the window must be extended. */
    val retryAfterSeconds: Int,
)

/**
 * Holds the maintenance window and probes `/health`. It sits outside the account session instead of
 * inside the screen so the window survives navigation and configuration changes: one 503 anywhere is
 * enough to cover the app, and a lone screen cannot own that decision.
 */
class MaintenanceSignals(
    private val client: OkHttpClient,
    private val baseUrl: String,
) {
    private val _state = MutableStateFlow<MaintenanceState?>(null)
    val state: StateFlow<MaintenanceState?> = _state.asStateFlow()

    /**
     * Called by [ApiClient] for every 503. A window that is still running is left alone: a burst of
     * concurrent requests must not restart the countdown five times.
     */
    fun notify(retryAfterSeconds: Int?) {
        val current = _state.value
        if (current != null && current.untilMillis > System.currentTimeMillis()) return
        open(retryAfterSeconds)
    }

    /** A probe failed, or the user asked again early: push the window out by one advertised delay. */
    fun extend(retryAfterSeconds: Int? = null) {
        open(retryAfterSeconds ?: _state.value?.retryAfterSeconds)
    }

    fun clear() {
        _state.value = null
    }

    /**
     * `GET /health`. Any 2xx/3xx counts as back; a network error means still down, so the page keeps
     * counting rather than dropping the user into a broken form.
     */
    suspend fun probe(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + HEALTH_PATH)
            .header("Accept", "application/json")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response -> response.code in 200..399 }
        } catch (error: IOException) {
            false
        }
    }

    private fun open(retryAfterSeconds: Int?) {
        val seconds = (retryAfterSeconds ?: DEFAULT_RETRY_AFTER_SECONDS).coerceIn(1, MAX_RETRY_AFTER_SECONDS)
        _state.value = MaintenanceState(
            untilMillis = System.currentTimeMillis() + seconds * 1_000L,
            retryAfterSeconds = seconds,
        )
    }

    companion object {
        /** Relative to `API_BASE_URL`, so the probe rides the same version prefix as every other call. */
        const val HEALTH_PATH = "/health"

        /** The release gate sends `Retry-After: 60`; this is only a fallback for a proxy that strips it. */
        const val DEFAULT_RETRY_AFTER_SECONDS = 60

        /** Guard against a broken header pinning the page up for a day. */
        private const val MAX_RETRY_AFTER_SECONDS = 3_600
    }
}
