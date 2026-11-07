package top.lilink.app.feature.coupons

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.core.net.inlineMessage
import top.lilink.app.data.coupons.Coupon
import top.lilink.app.data.coupons.CouponRepository
import top.lilink.app.data.coupons.CouponStatus
import top.lilink.app.data.coupons.CouponStatusSnapshot

data class CouponsUiState(
    val available: List<Coupon> = emptyList(),
    val history: List<Coupon> = emptyList(),
    val availableCursor: String? = null,
    val historyCursor: String? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMoreAvailable: Boolean = false,
    val loadingMoreHistory: Boolean = false,
    val error: String? = null,
    /** Set once the read-state POST succeeded, so the list is only reported seen once per visit. */
    val readMarked: Boolean = false,
) {
    val hasContent: Boolean get() = available.isNotEmpty() || history.isNotEmpty()
}

/**
 * One overview request paints both partitions. Paging is keyset, so a redeemed or expired coupon
 * moving between sections never shifts a cursor.
 */
class CouponsViewModel(private val repository: CouponRepository) : ViewModel() {
    private val _state = MutableStateFlow(CouponsUiState())
    val state: StateFlow<CouponsUiState> = _state.asStateFlow()

    init {
        load(refreshing = false)
    }

    fun refresh() {
        if (_state.value.refreshing) return
        load(refreshing = true)
    }

    /** The dialog owns the lifecycle; the view model only forwards so the repository stays private. */
    suspend fun redeemSecret(couponId: String) = repository.redeemSecret(couponId)

    suspend fun pollStatus(couponId: String) = repository.status(couponId)

    private fun load(refreshing: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = refreshing, error = null) }
            try {
                val overview = repository.overview()
                _state.update {
                    it.copy(
                        available = overview.available.items,
                        history = overview.history.items,
                        availableCursor = overview.available.nextCursor,
                        historyCursor = overview.history.nextCursor,
                        loading = false,
                        refreshing = false,
                        error = null,
                    )
                }
            } catch (error: ApiException) {
                fail(error.status, error.inlineMessage(), refreshing)
            } catch (error: NetworkException) {
                fail(null, error.message, refreshing)
            }
        }
    }

    private fun fail(status: Int?, message: String?, refreshing: Boolean) {
        _state.update {
            it.copy(
                loading = false,
                refreshing = false,
                // A 401 leaves for the login screen; painting a banner under that transition flashes.
                error = if (status == 401) null else message ?: REFRESH_FALLBACK,
            )
        }
    }

    fun loadMore(section: String) {
        val available = section == "available"
        val cursor = if (available) _state.value.availableCursor else _state.value.historyCursor
        if (cursor == null) return
        if (available && _state.value.loadingMoreAvailable) return
        if (!available && _state.value.loadingMoreHistory) return
        viewModelScope.launch {
            _state.update {
                if (available) it.copy(loadingMoreAvailable = true) else it.copy(loadingMoreHistory = true)
            }
            try {
                val page = repository.page(section, cursor)
                _state.update { state ->
                    if (available) {
                        // Dedupe by id: the first page can overlap a page fetched after a redemption.
                        val merged = (state.available + page.items).distinctBy { it.id }
                        state.copy(
                            available = merged,
                            availableCursor = page.nextCursor,
                            loadingMoreAvailable = false,
                        )
                    } else {
                        val merged = (state.history + page.items).distinctBy { it.id }
                        state.copy(
                            history = merged,
                            historyCursor = page.nextCursor,
                            loadingMoreHistory = false,
                        )
                    }
                }
            } catch (error: ApiException) {
                moreFail(available, error.status, error.inlineMessage())
            } catch (error: NetworkException) {
                moreFail(available, null, error.message)
            }
        }
    }

    private fun moreFail(available: Boolean, status: Int?, message: String?) {
        _state.update {
            if (available) {
                it.copy(loadingMoreAvailable = false, error = if (status == 401) null else message ?: MORE_FALLBACK)
            } else {
                it.copy(loadingMoreHistory = false, error = if (status == 401) null else message ?: MORE_FALLBACK)
            }
        }
    }

    /**
     * The web marks the agenda read once the list has been ≥60% visible for 2 s. On a phone the list
     * fills the screen as soon as it renders, so the timer starts when the rows arrive.
     */
    fun onListShown() {
        val state = _state.value
        if (state.readMarked || state.available.isEmpty()) return
        viewModelScope.launch {
            delay(READ_DELAY_MS)
            if (_state.value.readMarked) return@launch
            try {
                repository.markRead()
                _state.update { it.copy(readMarked = true) }
            } catch (_: ApiException) {
                // Read tracking is best effort; the badge corrects itself on the next home refresh.
            } catch (_: NetworkException) {
            }
        }
    }

    /**
     * Folds a poll result back into the list: the card leaves "available" and lands at the top of
     * "history". A group coupon forces a reload because a voided sibling cannot say which member of
     * the bundle was actually redeemed.
     */
    fun applyStatus(couponId: String, snapshot: CouponStatusSnapshot) {
        if (snapshot.status == CouponStatus.ISSUED) return
        val coupon = _state.value.available.firstOrNull { it.id == couponId } ?: return
        val updated = coupon.copy(
            status = snapshot.status,
            voidReason = snapshot.voidReason,
            redeemedAt = snapshot.redeemedAt ?: coupon.redeemedAt,
        )
        _state.update {
            it.copy(
                available = it.available.filterNot { row -> row.id == couponId },
                history = listOf(updated) + it.history,
            )
        }
        if (coupon.redemptionGroupId != null) refresh()
    }

    private companion object {
        const val READ_DELAY_MS = 2_000L
        const val REFRESH_FALLBACK = "优惠券加载失败，请重试。"
        const val MORE_FALLBACK = "更多优惠券加载失败，请重试。"
    }
}
