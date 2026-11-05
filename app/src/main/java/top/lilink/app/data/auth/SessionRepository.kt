package top.lilink.app.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.core.net.PersistentCookieJar

/**
 * Owns "who is signed in". The cookie jar is the source of truth; [user] is the in-memory mirror
 * that screens observe, and it is refilled from `/auth/me` on cold start.
 *
 * [onSessionCleared] is the seam that keeps other caches honest: a cached home snapshot and a
 * booked alarm describe one account, so both die together with the cookie (logout or a 401).
 */
class SessionRepository(
    private val authApi: AuthApi,
    private val cookieJar: PersistentCookieJar,
    private val onSessionCleared: () -> Unit = {},
) {
    private val _user = MutableStateFlow<AuthUser?>(null)
    val user: StateFlow<AuthUser?> = _user.asStateFlow()

    /** Cheap pre-check for the splash decision: a live cookie, no network. */
    fun hasStoredSession(): Boolean = cookieJar.hasSession()

    /**
     * Restores the session after process death. A 401 means the cookie expired (14 days) or the
     * password was reset elsewhere; either way the jar is cleared so the UI can fall back to login.
     */
    suspend fun restore(): AuthUser? {
        if (!hasStoredSession()) return null
        return try {
            authApi.me().also { _user.value = it }
        } catch (error: ApiException) {
            if (error.status == 401) clear()
            null
        } catch (error: NetworkException) {
            // Offline: keep the cookie, let the caller decide whether to show a cached screen.
            null
        }
    }

    suspend fun login(email: String, password: String): AuthUser =
        authApi.login(email, password).also { _user.value = it }

    suspend fun register(body: RegisterBody): AuthUser =
        authApi.register(body).also { _user.value = it }

    suspend fun resetPassword(email: String, code: String, newPassword: String): AuthUser =
        authApi.resetPassword(email, code, newPassword).also { _user.value = it }

    suspend fun logout() {
        runCatching { authApi.logout() }
        clear()
    }

    fun clear() {
        _user.value = null
        cookieJar.clear()
        onSessionCleared()
    }
}
