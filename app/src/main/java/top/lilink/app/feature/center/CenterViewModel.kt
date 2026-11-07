package top.lilink.app.feature.center

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.data.account.AccountRepository
import top.lilink.app.data.coupons.CouponRepository
import top.lilink.app.data.education.EducationRepository
import top.lilink.app.data.education.EducationStatus
import top.lilink.app.data.vip.VipRepository
import top.lilink.app.data.vip.VipStatus

/**
 * The status rows the user center cannot get from the home snapshot. Every request is best-effort:
 * a failure degrades to "状态待刷新" instead of blanking the tab.
 */
data class CenterUiState(
    val vip: VipStatus? = null,
    val education: EducationStatus? = null,
    /** Available coupons on the server; `null` until the first successful load. */
    val couponCount: Int? = null,
    val loading: Boolean = true,
    val delete: DeleteAccountState = DeleteAccountState(),
)

/** Mirrors the web dialog: password + typed confirmation, with an "uncertain" branch for 5xx. */
data class DeleteAccountState(
    val open: Boolean = false,
    val password: String = "",
    val confirmation: String = "",
    val error: String? = null,
    val submitting: Boolean = false,
    /** The server may or may not have deleted the account; retrying blindly is unsafe. */
    val uncertain: Boolean = false,
    val checking: Boolean = false,
) {
    val canSubmit: Boolean
        get() = !submitting && !uncertain && password.length >= 8 &&
            confirmation == AccountRepository.CONFIRMATION
}

class CenterViewModel(
    private val vipRepository: VipRepository,
    private val educationRepository: EducationRepository,
    private val couponRepository: CouponRepository,
    private val accountRepository: AccountRepository,
    /** Called once the account is gone: the shell clears the session and returns to login. */
    private val onAccountDeleted: () -> Unit,
) : ViewModel() {
    private val _state = MutableStateFlow(CenterUiState())
    val state: StateFlow<CenterUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val vip = async { runCatching { vipRepository.status() }.getOrNull() }
            val education = async { runCatching { educationRepository.status() }.getOrNull() }
            val coupons = async {
                runCatching { couponRepository.overview().available.items.size }.getOrNull()
            }
            val vipStatus = vip.await()
            val educationStatus = education.await()
            val couponCount = coupons.await()
            _state.update {
                it.copy(
                    vip = vipStatus ?: it.vip,
                    education = educationStatus ?: it.education,
                    couponCount = couponCount ?: it.couponCount,
                    loading = false,
                )
            }
        }
    }

    fun openDeleteDialog() {
        _state.update {
            it.copy(delete = DeleteAccountState(open = true))
        }
    }

    fun closeDeleteDialog() {
        _state.update { current ->
            if (current.delete.submitting) current
            else current.copy(delete = DeleteAccountState())
        }
    }

    fun updateDeletePassword(value: String) {
        _state.update { current ->
            val delete = current.delete
            if (delete.submitting || delete.uncertain) current
            else current.copy(delete = delete.copy(password = value, error = null))
        }
    }

    fun updateDeleteConfirmation(value: String) {
        _state.update { current ->
            val delete = current.delete
            if (delete.submitting || delete.uncertain) current
            else current.copy(delete = delete.copy(confirmation = value, error = null))
        }
    }

    fun submitDelete() {
        val delete = _state.value.delete
        if (!delete.canSubmit) return
        _state.update {
            it.copy(delete = it.delete.copy(submitting = true, error = null))
        }
        viewModelScope.launch {
            try {
                accountRepository.deleteAccount(delete.password, delete.confirmation)
                _state.update { it.copy(delete = it.delete.copy(submitting = false)) }
                onAccountDeleted()
            } catch (error: ApiException) {
                if (error.status == 401 && AccountRepository.isWrongPassword(error.message)) {
                    _state.update {
                        it.copy(delete = it.delete.copy(submitting = false, error = error.message))
                    }
                } else if (error.status == 401) {
                    // Not a password mismatch: the session itself is gone.
                    _state.update { it.copy(delete = it.delete.copy(submitting = false)) }
                    onAccountDeleted()
                } else if (error.status >= 500) {
                    _state.update {
                        it.copy(
                            delete = it.delete.copy(
                                submitting = false,
                                uncertain = true,
                                error = UNCERTAIN_NOTE,
                            ),
                        )
                    }
                    confirmDeleteResult()
                } else {
                    _state.update {
                        it.copy(delete = it.delete.copy(submitting = false, error = error.message))
                    }
                }
            } catch (error: NetworkException) {
                _state.update {
                    it.copy(
                        delete = it.delete.copy(
                            submitting = false,
                            uncertain = true,
                            error = UNCERTAIN_NOTE,
                        ),
                    )
                }
                confirmDeleteResult()
            }
        }
    }

    /** Re-reads `/auth/me` through the delete endpoint's result: still signed in means still here. */
    fun confirmDeleteResult() {
        if (_state.value.delete.checking) return
        _state.update { it.copy(delete = it.delete.copy(checking = true)) }
        viewModelScope.launch {
            val stillHere = runCatching { accountRepository.isStillSignedIn() }.getOrNull()
            _state.update { current ->
                current.copy(
                    delete = current.delete.copy(
                        checking = false,
                        error = when (stillHere) {
                            false -> null
                            else -> STILL_ACTIVE_NOTE
                        },
                        uncertain = stillHere != false,
                    ),
                )
            }
            if (stillHere == false) onAccountDeleted()
        }
    }

    private companion object {
        const val UNCERTAIN_NOTE = "注销结果待确认，正在读取账号状态，请勿重复提交。"
        const val STILL_ACTIVE_NOTE = "当前账号仍可使用。确认要注销后，可重新提交；不会自动重复注销。"
    }
}
