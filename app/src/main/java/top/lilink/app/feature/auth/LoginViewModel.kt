package top.lilink.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.data.auth.SessionRepository

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val submitting: Boolean = false,
    val error: String? = null,
)

class LoginViewModel(private val session: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) {
        _state.value = _state.value.copy(email = value, error = null)
    }

    fun onPasswordChange(value: String) {
        _state.value = _state.value.copy(password = value, error = null)
    }

    fun submit(onSuccess: () -> Unit) {
        val current = _state.value
        if (current.submitting) return

        val email = current.email.trim()
        if (email.isEmpty()) {
            _state.value = current.copy(error = "请输入邮箱")
            return
        }
        if (current.password.isEmpty()) {
            _state.value = current.copy(error = "请输入密码")
            return
        }

        _state.value = current.copy(submitting = true, error = null)
        viewModelScope.launch {
            try {
                session.login(email, current.password)
                _state.value = _state.value.copy(submitting = false)
                onSuccess()
            } catch (error: ApiException) {
                // 429 means the per-email login bucket is full; the API sends no Retry-After here.
                val message = if (error.status == 429) "尝试次数过多，请稍后再试。" else error.message
                _state.value = _state.value.copy(submitting = false, error = message)
            } catch (error: NetworkException) {
                _state.value = _state.value.copy(submitting = false, error = error.message)
            }
        }
    }
}
