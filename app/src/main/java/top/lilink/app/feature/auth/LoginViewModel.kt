package top.lilink.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.core.net.inlineMessage
import top.lilink.app.data.auth.SessionRepository

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val submitting: Boolean = false,
    val error: String? = null,
    /** Seconds left on the login rate limit. Above zero the submit button stays disabled. */
    val retryInSeconds: Int = 0,
)

class LoginViewModel(private val session: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    private var countdown: Job? = null

    fun onEmailChange(value: String) {
        _state.update { it.copy(email = value, error = if (it.retryInSeconds > 0) it.error else null) }
    }

    fun onPasswordChange(value: String) {
        _state.update { it.copy(password = value, error = if (it.retryInSeconds > 0) it.error else null) }
    }

    fun submit(onSuccess: () -> Unit) {
        val current = _state.value
        // A rate-limited form is not submittable at all: the button is disabled, and the guard here
        // stops an IME "Done" press from slipping past the disabled state.
        if (current.submitting || current.retryInSeconds > 0) return

        val email = current.email.trim()
        if (email.isEmpty()) {
            _state.update { it.copy(error = "请输入邮箱") }
            return
        }
        if (current.password.isEmpty()) {
            _state.update { it.copy(error = "请输入密码") }
            return
        }

        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            try {
                session.login(email, current.password)
                _state.update { it.copy(submitting = false) }
                onSuccess()
            } catch (error: ApiException) {
                _state.update { it.copy(submitting = false) }
                if (error.status == 429) {
                    startCountdown(error.retryAfterSeconds ?: DEFAULT_LOCKOUT_SECONDS)
                } else {
                    _state.update { it.copy(error = error.inlineMessage()) }
                }
            } catch (error: NetworkException) {
                _state.update { it.copy(submitting = false, error = error.message) }
            }
        }
    }

    /**
     * The login bucket is per email and the API answers 429 without a `Retry-After`, so the window is
     * a guess: 60 s is the plan's number, and it is also what the web form waits. The message counts
     * down in place instead of freezing at "稍后再试", which reads as a dead button.
     */
    private fun startCountdown(seconds: Int) {
        countdown?.cancel()
        countdown = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _state.update {
                    it.copy(retryInSeconds = remaining, error = "尝试次数过多，请在 $remaining 秒后重试。")
                }
                delay(1_000)
            }
            _state.update { it.copy(retryInSeconds = 0, error = null) }
        }
    }

    private companion object {
        const val DEFAULT_LOCKOUT_SECONDS = 60
    }
}
