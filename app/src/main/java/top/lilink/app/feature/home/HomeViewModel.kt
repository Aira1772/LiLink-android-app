package top.lilink.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.core.reminder.RevealReminderScheduler
import top.lilink.app.data.auth.AuthUser
import top.lilink.app.data.auth.SessionRepository
import top.lilink.app.data.home.HomeCycle
import top.lilink.app.data.home.HomeRepository
import top.lilink.app.data.home.HomeSnapshot

data class HomeUiState(
    val user: AuthUser? = null,
    val cycle: HomeCycle? = null,
    val availableCoupons: Int = 0,
    val unreadCoupons: Int = 0,
    val matchPublished: Boolean = false,
    val syncedAt: Long? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    /** True when [error] is set but a cached snapshot is still on screen. */
    val stale: Boolean = false,
    val error: String? = null,
    /** When the booked notification is due, or null when nothing is booked. */
    val reminderAt: Long? = null,
) {
    val hasContent: Boolean get() = user != null || cycle != null
}

/**
 * Home = the cached first frame plus one background refresh. The cache is read before the network
 * call (§3.3), so a cold start on a bad network still shows last week's cycle with a "stale" banner.
 */
class HomeViewModel(
    private val session: SessionRepository,
    private val repository: HomeRepository,
    private val reminders: RevealReminderScheduler,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState(user = session.user.value))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val cached = repository.cached()
            if (cached != null) {
                apply(cached)
                _state.update { it.copy(loading = false, refreshing = true) }
            }
            refresh()
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            try {
                apply(repository.refreshHome())
                _state.update { it.copy(loading = false, refreshing = false, stale = false, error = null) }
            } catch (error: ApiException) {
                // A 401 is handled globally: the navigation host leaves for login, so painting a
                // banner behind that transition would only flash.
                val message = if (error.status == 401) null else error.message
                _state.update {
                    it.copy(loading = false, refreshing = false, stale = it.hasContent, error = message)
                }
            } catch (error: NetworkException) {
                _state.update {
                    it.copy(loading = false, refreshing = false, stale = it.hasContent, error = error.message)
                }
            }
        }
    }

    /** Tapped after the notification permission dialog (or when no dialog is needed). */
    fun armReminder() {
        val cycle = _state.value.cycle?.takeIf { it.optedIn } ?: return
        val armed = reminders.sync(cycle.id, cycle.revealAt)
        _state.update { it.copy(reminderAt = armed) }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            session.logout()
            onLoggedOut()
        }
    }

    private fun apply(snapshot: HomeSnapshot) {
        val reminderCycle = snapshot.cycle?.takeIf { it.optedIn }
        // The scheduler owns the truth here: it knows whether an alarm could actually be armed.
        val armed = reminders.sync(reminderCycle?.id, reminderCycle?.revealAt ?: 0L)
        _state.update {
            it.copy(
                user = snapshot.user,
                cycle = snapshot.cycle,
                availableCoupons = snapshot.availableCoupons,
                unreadCoupons = snapshot.unreadCoupons,
                matchPublished = snapshot.matchPublished,
                syncedAt = snapshot.syncedAt,
                reminderAt = armed,
            )
        }
    }
}
