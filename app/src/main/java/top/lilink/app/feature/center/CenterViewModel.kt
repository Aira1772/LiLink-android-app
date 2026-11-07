package top.lilink.app.feature.center

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
)

class CenterViewModel(
    private val vipRepository: VipRepository,
    private val educationRepository: EducationRepository,
    private val couponRepository: CouponRepository,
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
}
