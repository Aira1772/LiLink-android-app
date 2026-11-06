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
import top.lilink.app.data.auth.RegisterBody
import top.lilink.app.data.auth.SchoolOption
import top.lilink.app.data.auth.SessionRepository

data class RegisterUiState(
    val email: String = "",
    val code: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val referralCode: String = "",
    val selectedSchool: SchoolOption? = null,
    val schools: List<SchoolOption> = emptyList(),
    val registrationMode: String? = null,
    val requiresReferral: Boolean = false,
    val acceptedTerms: Boolean = false,
    val sendingCode: Boolean = false,
    val submitting: Boolean = false,
    val codeSent: Boolean = false,
    val resendInSeconds: Int = 0,
    val error: String? = null,
    val info: String? = null,
)

class RegisterViewModel(
    private val authApi: AuthApi,
    private val session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    private var countdownJob: Job? = null
    private var schoolsJob: Job? = null

    fun onEmailChange(value: String) = update { copy(email = value, error = null, info = null) }
    fun onCodeChange(value: String) = update { copy(code = value.filter { it.isDigit() }.take(6), error = null) }
    fun onPasswordChange(value: String) = update { copy(password = value, error = null) }
    fun onConfirmPasswordChange(value: String) = update { copy(confirmPassword = value, error = null) }
    fun onReferralCodeChange(value: String) = update { copy(referralCode = value.trim(), error = null) }
    fun onTermsChange(value: Boolean) = update { copy(acceptedTerms = value, error = null) }
    fun onSchoolSelected(school: SchoolOption) = update { copy(selectedSchool = school, error = null) }

    /**
     * Asking for a code is throttled server-side to one per email every 30 seconds, so the button
     * counts down instead of letting users burn the bucket.
     */
    fun sendCode() {
        val current = _state.value
        if (current.sendingCode || current.resendInSeconds > 0) return

        val email = current.email.trim()
        if (email.isEmpty()) {
            update { copy(error = "请输入邮箱") }
            return
        }
        if (!email.contains("@")) {
            update { copy(error = "邮箱格式不正确") }
            return
        }

        update { copy(sendingCode = true, error = null, info = null) }
        viewModelScope.launch {
            try {
                val response = authApi.requestCode(email, current.referralCode.ifBlank { null })
                val requiresReferral = response.requiresReferral
                update {
                    copy(
                        sendingCode = false,
                        codeSent = true,
                        registrationMode = response.registrationMode,
                        requiresReferral = requiresReferral,
                        info = when {
                            response.devCode != null -> "开发环境验证码：${response.devCode}"
                            requiresReferral -> "验证码已发送。该邮箱不在学校域名名单内，还需要邀请码与学校信息。"
                            else -> "验证码已发送，请查收邮箱。"
                        },
                    )
                }
                if (requiresReferral) loadSchools()
                startCountdown()
            } catch (error: ApiException) {
                val message = if (error.status == 429) "同一邮箱 30 秒内只能获取一次验证码，请稍后再试。" else error.inlineMessage()
                update { copy(sendingCode = false, error = message) }
            } catch (error: NetworkException) {
                update { copy(sendingCode = false, error = error.message) }
            }
        }
    }

    fun submit(onSuccess: () -> Unit) {
        val current = _state.value
        if (current.submitting) return

        val email = current.email.trim()
        val problem = when {
            email.isEmpty() -> "请输入邮箱"
            current.code.length != 6 -> "请输入 6 位验证码"
            current.password.length < 8 -> "密码至少 8 位"
            !current.password.any { it.isLetter() } || !current.password.any { it.isDigit() } ->
                "密码需同时包含字母与数字"
            current.password != current.confirmPassword -> "两次输入的密码不一致"
            current.requiresReferral && current.referralCode.isBlank() -> "非教育邮箱注册需要填写邀请码"
            current.requiresReferral && current.selectedSchool == null -> "请选择你的学校"
            !current.acceptedTerms -> "请先阅读并同意服务条款与隐私政策"
            else -> null
        }
        if (problem != null) {
            update { copy(error = problem) }
            return
        }

        update { copy(submitting = true, error = null) }
        viewModelScope.launch {
            try {
                session.register(
                    RegisterBody(
                        email = email,
                        code = current.code,
                        password = current.password,
                        acceptedTerms = true,
                        referralCode = current.referralCode.ifBlank { null },
                        manualSchoolId = if (current.requiresReferral) current.selectedSchool?.id else null,
                    ),
                )
                update { copy(submitting = false) }
                onSuccess()
            } catch (error: ApiException) {
                update { copy(submitting = false, error = error.inlineMessage()) }
            } catch (error: NetworkException) {
                update { copy(submitting = false, error = error.message) }
            }
        }
    }

    private fun loadSchools() {
        if (_state.value.schools.isNotEmpty() || schoolsJob?.isActive == true) return
        schoolsJob = viewModelScope.launch {
            runCatching { authApi.schools() }
                .onSuccess { list -> update { copy(schools = list) } }
        }
    }

    private fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (remaining in 30 downTo 1) {
                update { copy(resendInSeconds = remaining) }
                delay(1_000)
            }
            update { copy(resendInSeconds = 0) }
        }
    }

    private fun update(block: RegisterUiState.() -> RegisterUiState) {
        _state.value = _state.value.block()
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }
}
