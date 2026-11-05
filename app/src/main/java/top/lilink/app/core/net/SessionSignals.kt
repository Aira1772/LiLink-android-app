package top.lilink.app.core.net

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One-shot "the API said 401" signal. It lives outside [ApiClient] because the client is built
 * before the session graph (the cookie jar it owns is the session) and because a [StateFlow] keeps
 * the signal across a configuration change or a background call, unlike a cold SharedFlow.
 *
 * The value is the wall-clock millisecond of the last expiry, so collectors can tell "handled" from
 * "new". 0 means no expiry since process start.
 */
class SessionSignals {
    private val _expiredAt = MutableStateFlow(0L)
    val expiredAt: StateFlow<Long> = _expiredAt.asStateFlow()

    fun notifyExpired() {
        _expiredAt.value = System.currentTimeMillis()
    }

    /** Called once the UI has navigated to login, so a replayed value does not navigate twice. */
    fun acknowledge() {
        _expiredAt.value = 0L
    }
}
