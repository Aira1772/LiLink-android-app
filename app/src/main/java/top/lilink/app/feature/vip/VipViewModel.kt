package top.lilink.app.feature.vip

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.core.net.inlineMessage
import top.lilink.app.data.vip.VipOutcome
import top.lilink.app.data.vip.VipRepository
import top.lilink.app.data.vip.VipStatus

data class VipResult(
    val outcome: VipOutcome,
    val active: Boolean,
    val previousExpiresAt: Long?,
)

data class VipUiState(
    val status: VipStatus? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val dialogOpen: Boolean = false,
    val code: String = "",
    val codeError: String? = null,
    val activating: Boolean = false,
    val result: VipResult? = null,
)

class VipViewModel(private val repository: VipRepository) : ViewModel() {
    private val _state = MutableStateFlow(VipUiState())
    val state: StateFlow<VipUiState> = _state.asStateFlow()

    init {
        load(refreshing = false)
    }

    fun refresh() {
        if (_state.value.refreshing) return
        load(refreshing = true)
    }

    private fun load(refreshing: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = refreshing, error = null) }
            try {
                val status = repository.status()
                _state.update { it.copy(status = status, loading = false, refreshing = false, error = null) }
            } catch (error: ApiException) {
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = when {
                            error.status == 401 -> null
                            else -> error.inlineMessage() ?: "权益状态暂时无法更新，稍后会自动重试。"
                        },
                    )
                }
            } catch (error: NetworkException) {
                _state.update {
                    it.copy(loading = false, refreshing = false, error = error.message)
                }
            }
        }
    }

    fun openDialog() {
        _state.update { it.copy(dialogOpen = true, code = "", codeError = null) }
    }

    fun closeDialog() {
        _state.update { it.copy(dialogOpen = false, activating = false, codeError = null) }
    }

    fun updateCode(value: String) {
        _state.update { it.copy(code = value, codeError = null) }
    }

    fun submit() {
        if (_state.value.activating) return
        val normalized = normalizeActivationCode(_state.value.code)
        if (normalized == null) {
            _state.update { it.copy(codeError = INVALID_CODE_HINT) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(activating = true, codeError = null) }
            try {
                val status = repository.activate(normalized)
                _state.update {
                    it.copy(
                        status = status,
                        activating = false,
                        dialogOpen = false,
                        code = "",
                        result = VipResult(
                            outcome = status.outcome ?: VipOutcome.UNKNOWN,
                            active = status.active,
                            previousExpiresAt = status.previousExpiresAt,
                        ),
                    )
                }
            } catch (error: ApiException) {
                _state.update {
                    it.copy(activating = false, codeError = activationMessage(error))
                }
            } catch (error: NetworkException) {
                _state.update {
                    it.copy(
                        activating = false,
                        codeError = "网络或服务暂时不可用，请先刷新会员状态，再重试。",
                    )
                }
            }
        }
    }

    fun dismissResult() {
        _state.update { it.copy(result = null) }
    }

    private fun activationMessage(error: ApiException): String = when {
        // The 429 body is untranslated English; the app never shows it verbatim.
        error.status == 429 -> "操作太频繁，请稍等一分钟后再试。"
        else -> error.inlineMessage() ?: "激活失败，请稍后重试。"
    }

    private companion object {
        const val INVALID_CODE_HINT = "请输入完整的 24 位字母或数字激活码，可直接粘贴云猫订单中的卡密。"
    }
}
