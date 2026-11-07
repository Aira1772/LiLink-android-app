package top.lilink.app.feature.referrals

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
import top.lilink.app.data.referral.ReferralRepository
import top.lilink.app.data.referral.ReferralSummary

data class ReferralsUiState(
    val summary: ReferralSummary? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
) {
    val code: String? get() = summary?.code
    val links: List<top.lilink.app.data.referral.ReferralLink> get() = summary?.links.orEmpty()
}

class ReferralsViewModel(private val repository: ReferralRepository) : ViewModel() {
    private val _state = MutableStateFlow(ReferralsUiState())
    val state: StateFlow<ReferralsUiState> = _state.asStateFlow()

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
                val summary = repository.summary()
                _state.update {
                    it.copy(summary = summary, loading = false, refreshing = false, error = null)
                }
            } catch (error: ApiException) {
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = if (error.status == 401) null else error.inlineMessage() ?: LOAD_FAILED,
                    )
                }
            } catch (error: NetworkException) {
                _state.update {
                    it.copy(loading = false, refreshing = false, error = error.message)
                }
            }
        }
    }

    /**
     * Reported after the URL reached the clipboard: the server counts a SHARE row per event, so a
     * failed copy must not inflate the funnel.
     */
    fun recordShare(channel: ReferralChannel) {
        viewModelScope.launch {
            runCatching { repository.recordShare(channel.wire) }
        }
    }

    private companion object {
        const val LOAD_FAILED = "邀请信息加载失败，请重试。"
    }
}
