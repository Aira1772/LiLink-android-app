package top.lilink.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.core.net.inlineMessage
import top.lilink.app.data.auth.AuthApi
import top.lilink.app.data.auth.SessionRepository

data class ResetUiState(
    val step: Int = 1,
    val email: String = "",
    val code: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val submitting: Boolean = false,
    val resendInSeconds: Int = 0,
    val info: String? = null,
    val error: String? = null,
)

/**
 * Two-step password reset: request a code, then exchange code + new password. The reset endpoint
 * also signs the user in (it issues a fresh cookie), so success goes straight to the app.
 */
class ResetPasswordViewModel(
    private val authApi: AuthApi,
    private val session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ResetUiState())
    val state: StateFlow<ResetUiState> = _state.asStateFlow()

    private var countdownJob: Job? = null

    fun onEmailChange(value: String) {
        _state.value = _state.value.copy(email = value, error = null)
    }

    fun onCodeChange(value: String) {
        _state.value = _state.value.copy(code = value.filter { it.isDigit() }.take(6), error = null)
    }

    fun onPasswordChange(value: String) {
        _state.value = _state.value.copy(password = value, error = null)
    }

    fun onConfirmPasswordChange(value: String) {
        _state.value = _state.value.copy(confirmPassword = value, error = null)
    }

    fun backToEmail() {
        _state.value = _state.value.copy(step = 1, code = "", info = null, error = null)
    }

    fun requestCode() {
        val current = _state.value
        if (current.submitting || current.resendInSeconds > 0) return

        val email = current.email.trim()
        if (email.isEmpty() || !email.contains("@")) {
            _state.value = current.copy(error = "请输入有效邮箱")
            return
        }

        _state.value = current.copy(submitting = true, error = null)
        viewModelScope.launch {
            try {
                val response = authApi.requestResetCode(email)
                _state.value = _state.value.copy(
                    submitting = false,
                    step = 2,
                    info = response.devCode?.let { "开发环境验证码：$it" } ?: "验证码已发送，请查收邮箱。",
                )
                startCountdown()
            } catch (error: ApiException) {
                val message = if (error.status == 429) "请求过于频繁，请稍后再试。" else error.inlineMessage()
                _state.value = _state.value.copy(submitting = false, error = message)
            } catch (error: NetworkException) {
                _state.value = _state.value.copy(submitting = false, error = error.message)
            }
        }
    }

    fun submit(onSuccess: () -> Unit) {
        val current = _state.value
        if (current.submitting) return

        val problem = when {
            current.code.length != 6 -> "请输入 6 位验证码"
            current.password.length < 8 -> "新密码至少 8 位"
            !current.password.any { it.isLetter() } || !current.password.any { it.isDigit() } ->
                "密码需同时包含字母与数字"
            current.password != current.confirmPassword -> "两次输入的密码不一致"
            else -> null
        }
        if (problem != null) {
            _state.value = current.copy(error = problem)
            return
        }

        _state.value = current.copy(submitting = true, error = null)
        viewModelScope.launch {
            try {
                session.resetPassword(current.email.trim(), current.code, current.password)
                _state.value = _state.value.copy(submitting = false)
                onSuccess()
            } catch (error: ApiException) {
                _state.value = _state.value.copy(submitting = false, error = error.inlineMessage())
            } catch (error: NetworkException) {
                _state.value = _state.value.copy(submitting = false, error = error.message)
            }
        }
    }

    private fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (remaining in 60 downTo 1) {
                _state.value = _state.value.copy(resendInSeconds = remaining)
                delay(1_000)
            }
            _state.value = _state.value.copy(resendInSeconds = 0)
        }
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }
}
