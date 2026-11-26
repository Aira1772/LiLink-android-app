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
    val schoolsLoading: Boolean = false,
    val schoolsError: String? = null,
    val registrationMode: String? = null,
    val acceptedTerms: Boolean = false,
    val sendingCode: Boolean = false,
    val submitting: Boolean = false,
    val sentTo: String? = null,
    val resendInSeconds: Int = 0,
    val error: String? = null,
    val info: String? = null,
) {
    val codeSent: Boolean get() = sentTo == email.normalizedEmail()
    val isOrdinaryEmail: Boolean get() = codeSent && registrationMode == "ORDINARY_EMAIL"

    internal fun validationError(): String? = when {
        email.isBlank() -> "请输入邮箱"
        !codeSent -> "请先为当前邮箱获取验证码"
        code.length != 6 -> "请输入 6 位验证码"
        password.length < 8 -> "密码至少 8 位"
        !password.any { it.isLetter() } || !password.any { it.isDigit() } -> "密码需同时包含字母与数字"
        password != confirmPassword -> "两次输入的密码不一致"
        !acceptedTerms -> "请先阅读并同意服务条款与隐私政策"
        else -> null
    }

    internal fun registerBody() = RegisterBody(
        email = email.normalizedEmail(),
        code = code,
        password = password,
        acceptedTerms = acceptedTerms,
        referralCode = referralCode.takeIf { isOrdinaryEmail && it.isNotBlank() },
        manualSchoolId = selectedSchool?.id?.takeIf { isOrdinaryEmail },
    )
}

private fun String.normalizedEmail(): String = trim().lowercase()

class RegisterViewModel(
    private val authApi: AuthApi,
    private val session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    private var countdownJob: Job? = null
    private var schoolsJob: Job? = null

    fun onEmailChange(value: String) {
        val current = _state.value
        if (current.sendingCode || current.submitting) return
        if (value.normalizedEmail() == current.email.normalizedEmail()) {
            update { copy(email = value, error = null) }
            return
        }
        countdownJob?.cancel()
        update {
            copy(
                email = value,
                code = "",
                sentTo = null,
                registrationMode = null,
                selectedSchool = null,
                resendInSeconds = 0,
                error = null,
                info = null,
            )
        }
    }
    fun onCodeChange(value: String) = update { copy(code = value.filter { it.isDigit() }.take(6), error = null) }
    fun onPasswordChange(value: String) = update { copy(password = value, error = null) }
    fun onConfirmPasswordChange(value: String) = update { copy(confirmPassword = value, error = null) }
    fun onReferralCodeChange(value: String) = update { copy(referralCode = value.trim(), error = null) }
    fun onTermsChange(value: Boolean) = update { copy(acceptedTerms = value, error = null) }
    fun onSchoolSelected(school: SchoolOption?) = update { copy(selectedSchool = school, error = null) }

    /**
     * Asking for a code is throttled server-side to one per email every 30 seconds, so the button
     * counts down instead of letting users burn the bucket.
     */
    fun sendCode() {
        val current = _state.value
        if (current.sendingCode || current.submitting || current.resendInSeconds > 0) return

        val email = current.email.normalizedEmail()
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
                val response = authApi.requestCode(email, current.referralCode.takeIf { current.isOrdinaryEmail && it.isNotBlank() })
                update {
                    copy(
                        sendingCode = false,
                        code = "",
                        sentTo = email,
                        registrationMode = response.registrationMode,
                        info = response.devCode?.let { "开发环境验证码：$it" } ?: "验证码已发送，请查收邮箱。",
                    )
                }
                if (_state.value.isOrdinaryEmail) loadSchools()
                startCountdown(email)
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
        if (current.submitting || current.sendingCode) return

        val problem = current.validationError()
        if (problem != null) {
            update { copy(error = problem) }
            return
        }

        update { copy(submitting = true, error = null) }
        viewModelScope.launch {
            try {
                session.register(current.registerBody())
                update { copy(submitting = false) }
                onSuccess()
            } catch (error: ApiException) {
                update { copy(submitting = false, error = error.inlineMessage()) }
            } catch (error: NetworkException) {
                update { copy(submitting = false, error = error.message) }
            }
        }
    }

    fun loadSchools() {
        if (_state.value.schools.isNotEmpty() || schoolsJob?.isActive == true) return
        update { copy(schoolsLoading = true, schoolsError = null) }
        schoolsJob = viewModelScope.launch {
            try {
                val schools = authApi.schools()
                update {
                    copy(
                        schools = schools,
                        schoolsLoading = false,
                        schoolsError = if (schools.isEmpty()) "暂无可选学校" else null,
                    )
                }
            } catch (error: ApiException) {
                update { copy(schoolsLoading = false, schoolsError = error.inlineMessage() ?: "暂时无法加载学校") }
            } catch (error: NetworkException) {
                update { copy(schoolsLoading = false, schoolsError = error.message) }
            }
        }
    }

    private fun startCountdown(email: String) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (remaining in 30 downTo 1) {
                update { if (email == sentTo) copy(resendInSeconds = remaining) else this }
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
