package top.lilink.app.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.core.net.PersistentCookieJar

data class SessionState(
    val generation: Long,
    val user: AuthUser? = null,
    val active: Boolean = false,
    val expired: Boolean = false,
) {
    fun owns(generation: Long): Boolean = active && this.generation == generation
}

/**
 * Owns the current account session. A generation also distinguishes two logins by the same user.
 *
 * [onSessionChanged] clears data tied to the previous sign-in before the new state is published.
 */
class SessionRepository(
    private val authApi: AuthApi,
    private val cookieJar: PersistentCookieJar,
    private val onSessionChanged: () -> Unit,
) {
    private val lock = Any()
    private val _state = MutableStateFlow(SessionState(generation = 0, active = cookieJar.hasSession()))
    val state: StateFlow<SessionState> = _state.asStateFlow()

    /** Guards synchronous side effects, including cache writes, against a concurrent account change. */
    fun <T> withSession(generation: Long, action: (SessionState) -> T): T? = synchronized(lock) {
        val current = _state.value
        if (current.owns(generation)) action(current) else null
    }

    /** Cheap pre-check for the splash decision: a live cookie, no network. */
    fun hasStoredSession(): Boolean = cookieJar.hasSession()

    /**
     * Restores the session after process death. A 401 means the cookie expired (14 days) or the
     * password was reset elsewhere; either way the jar is cleared so the UI can fall back to login.
     */
    suspend fun restore(): AuthUser? {
        if (!hasStoredSession()) return null
        val generation = state.value.generation
        return try {
            val user = authApi.me()
            withSession(generation) { current ->
                _state.value = current.copy(user = user)
                user
            }
        } catch (error: ApiException) {
            if (error.status == 401) clear(generation)
            null
        } catch (error: NetworkException) {
            // Offline: keep the cookie, let the caller decide whether to show a cached screen.
            null
        }
    }

    suspend fun login(email: String, password: String): AuthUser =
        authApi.login(email, password).also(::open)

    suspend fun register(body: RegisterBody): AuthUser =
        authApi.register(body).also(::open)

    suspend fun resetPassword(email: String, code: String, newPassword: String): AuthUser =
        authApi.resetPassword(email, code, newPassword).also(::open)

    suspend fun logout(): Boolean {
        val generation = state.value.generation
        runCatching { authApi.logout() }
        return clear(generation)
    }

    private fun open(user: AuthUser) = synchronized(lock) {
        onSessionChanged()
        _state.value = SessionState(_state.value.generation + 1, user, active = true)
    }

    fun clear(generation: Long, expired: Boolean = false): Boolean =
        withSession(generation) {
            cookieJar.clear()
            onSessionChanged()
            _state.value = SessionState(generation + 1, expired = expired)
            true
        } == true
}
