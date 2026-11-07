package top.lilink.app.feature.education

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
import top.lilink.app.data.auth.SchoolOption
import top.lilink.app.data.education.EducationRepository
import top.lilink.app.data.education.EducationStatus

enum class EducationMode { INVITE, EMAIL }

data class EducationUiState(
    val status: EducationStatus? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val mode: EducationMode = EducationMode.INVITE,
    val referralCode: String = "",
    val school: SchoolOption? = null,
    val schools: List<SchoolOption> = emptyList(),
    val schoolsLoading: Boolean = false,
    val pickerOpen: Boolean = false,
    val email: String = "",
    val code: String = "",
    val sentTo: String? = null,
    val cooldown: Int = 0,
    val sending: Boolean = false,
    val submitting: Boolean = false,
    val formError: String? = null,
    val notice: String? = null,
) {
    val verified: Boolean get() = status?.verified == true
}

class EducationViewModel(private val repository: EducationRepository) : ViewModel() {
    private val _state = MutableStateFlow(EducationUiState())
    val state: StateFlow<EducationUiState> = _state.asStateFlow()

    private var cooldownJob: Job? = null

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val status = repository.status()
                _state.update { it.copy(status = status, loading = false) }
            } catch (error: ApiException) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = when {
                            error.status == 401 -> null
                            else -> error.inlineMessage() ?: "认证状态加载失败，请重试。"
                        },
                    )
                }
            } catch (error: NetworkException) {
                _state.update { it.copy(loading = false, error = error.message) }
            }
        }
    }

    fun selectMode(mode: EducationMode) {
        _state.update { it.copy(mode = mode, formError = null) }
    }

    fun updateReferralCode(value: String) {
        _state.update { it.copy(referralCode = value, formError = null) }
    }

    fun openPicker() {
        _state.update { it.copy(pickerOpen = true) }
        if (_state.value.schools.isEmpty() && !_state.value.schoolsLoading) {
            viewModelScope.launch {
                _state.update { it.copy(schoolsLoading = true) }
                runCatching { repository.schools() }
                    .onSuccess { list -> _state.update { it.copy(schools = list, schoolsLoading = false) } }
                    .onFailure { _state.update { it.copy(schoolsLoading = false) } }
            }
        }
    }

    fun dismissPicker() {
        _state.update { it.copy(pickerOpen = false) }
    }

    fun selectSchool(school: SchoolOption) {
        _state.update { it.copy(school = school, pickerOpen = false, formError = null) }
    }

    fun submitInvite() {
        val current = _state.value
        if (current.submitting) return
        val code = current.referralCode.trim()
        if (code.isEmpty()) {
            _state.update { it.copy(formError = "请填写邀请码。") }
            return
        }
        val schoolId = current.school?.id
        if (schoolId == null) {
            _state.update { it.copy(formError = "请选择认证学校。") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, formError = null) }
            try {
                val status = repository.invite(code, schoolId)
                _state.update { it.copy(status = status, submitting = false, notice = INVITE_SUCCESS) }
            } catch (error: ApiException) {
                _state.update { it.copy(submitting = false, formError = inviteMessage(error)) }
            } catch (error: NetworkException) {
                _state.update { it.copy(submitting = false, formError = error.message) }
            }
        }
    }

    fun updateEmail(value: String) {
        _state.update { it.copy(email = value, formError = null) }
    }

    fun updateCode(value: String) {
        _state.update { it.copy(code = value, formError = null) }
    }

    fun sendCode() {
        val current = _state.value
        if (current.sending || current.cooldown > 0) return
        val email = current.email.trim()
        if (!looksLikeEmail(email)) {
            _state.update { it.copy(formError = "请填写有效的邮箱地址。") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(sending = true, formError = null, notice = null) }
            try {
                repository.requestCode(email)
                _state.update {
                    it.copy(
                        sending = false,
                        sentTo = email,
                        notice = "验证码已发送，请检查收件箱或垃圾邮件。",
                    )
                }
                startCooldown(CODE_COOLDOWN_SECONDS)
            } catch (error: ApiException) {
                if (error.status == 429) startCooldown(CODE_COOLDOWN_SECONDS)
                _state.update {
                    it.copy(
                        sending = false,
                        formError = when (error.status) {
                            429 -> "验证码请求过于频繁，请稍后重试。"
                            else -> error.inlineMessage() ?: "验证码发送失败，请稍后重试。"
                        },
                    )
                }
            } catch (error: NetworkException) {
                _state.update { it.copy(sending = false, formError = error.message) }
            }
        }
    }

    fun submitEmail() {
        val current = _state.value
        if (current.submitting) return
        val email = current.email.trim()
        if (!looksLikeEmail(email)) {
            _state.update { it.copy(formError = "请填写有效的邮箱地址。") }
            return
        }
        if (current.sentTo != email) {
            _state.update { it.copy(formError = "请先向当前邮箱发送验证码。") }
            return
        }
        if (current.code.length != 6) {
            _state.update { it.copy(formError = "请输入 6 位验证码。") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, formError = null) }
            try {
                val status = repository.verify(email, current.code)
                _state.update { it.copy(status = status, submitting = false, notice = VERIFY_SUCCESS) }
            } catch (error: ApiException) {
                if (error.status >= 500) {
                    confirmNotVerified()
                } else {
                    _state.update { it.copy(submitting = false, formError = error.inlineMessage() ?: "认证失败，请重试。") }
                }
            } catch (error: NetworkException) {
                confirmNotVerified()
            }
        }
    }

    /**
     * A network failure during verify leaves the outcome unknown. Re-read the status once so the
     * screen stops claiming failure when the server actually verified the account.
     */
    private suspend fun confirmNotVerified() {
        val status = runCatching { repository.status() }.getOrNull()
        _state.update {
            it.copy(
                submitting = false,
                status = status ?: it.status,
                formError = if (status?.verified == true) null else UNCERTAIN_VERIFY,
            )
        }
        if (status?.verified == true) {
            _state.update { it.copy(notice = VERIFY_SUCCESS) }
        }
    }

    fun consumeNotice() {
        _state.update { it.copy(notice = null) }
    }

    private fun startCooldown(seconds: Int) {
        cooldownJob?.cancel()
        _state.update { it.copy(cooldown = seconds) }
        cooldownJob = viewModelScope.launch {
            while (_state.value.cooldown > 0) {
                delay(1_000)
                _state.update { it.copy(cooldown = (it.cooldown - 1).coerceAtLeast(0)) }
            }
        }
    }

    private fun looksLikeEmail(value: String): Boolean {
        val at = value.indexOf('@')
        return at > 0 && at < value.length - 3 && value.substringAfter('@').contains('.')
    }

    private fun inviteMessage(error: ApiException): String = when (error.status) {
        429 -> "操作太频繁，请稍后重试。"
        else -> error.inlineMessage() ?: "邀请码认证失败，请重试。"
    }

    private companion object {
        const val CODE_COOLDOWN_SECONDS = 30
        const val INVITE_SUCCESS = "已通过邀请码完成教育认证。"
        const val VERIFY_SUCCESS = "已通过教育邮箱完成认证。"
        const val UNCERTAIN_VERIFY =
            "当前尚未通过教育认证。确认填写无误后，可重新提交；重复认证不会重复扣减邀请名额。"
    }
}
