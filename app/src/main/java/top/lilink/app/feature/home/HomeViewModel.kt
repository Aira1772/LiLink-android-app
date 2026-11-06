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
import top.lilink.app.core.net.inlineMessage
import top.lilink.app.core.reminder.RevealReminderScheduler
import top.lilink.app.data.auth.AuthUser
import top.lilink.app.data.auth.SessionRepository
import top.lilink.app.data.home.HomeCycle
import top.lilink.app.data.home.HomeHistory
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
    /** Epoch ms of questionnaire submission; null blocks opting in. */
    val questionnaireDoneAt: Long? = null,
    val intent: String? = null,
    val history: List<HomeHistory> = emptyList(),
    val joining: Boolean = false,
    /** Error from the last opt-in attempt, shown inside the cycle card instead of as a page error. */
    val joinError: String? = null,
    /** One-shot confirmation for the snackbar; cleared once the shell has shown it. */
    val message: String? = null,
) {
    val hasContent: Boolean get() = user != null || cycle != null

    /** Opting in is possible only with a submitted questionnaire and an open, unlocked cycle. */
    val canOptIn: Boolean
        get() {
            val open = cycle ?: return false
            val deadline = open.deadline
            // A minute of slack keeps the button from flickering away while the countdown ticks.
            return questionnaireDoneAt != null && !open.optedIn &&
                (deadline == null || System.currentTimeMillis() < deadline)
        }

    val cycleLocked: Boolean
        get() {
            val deadline = cycle?.deadline ?: return false
            return System.currentTimeMillis() >= deadline
        }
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
    private var started = false

    init {
        viewModelScope.launch {
            val cached = repository.cached()
            if (cached != null) {
                apply(cached)
                _state.update { it.copy(loading = false, refreshing = true) }
            }
            start()
        }
    }

    /**
     * Loads once per process. The shell keeps one instance for all four tabs, so switching tabs must
     * not re-hit the network; [refresh] is the explicit way to re-read.
     */
    private suspend fun start() {
        if (started) return
        started = true
        doRefresh()
    }

    fun refresh() {
        viewModelScope.launch { doRefresh() }
    }

    private suspend fun doRefresh() {
        _state.update { it.copy(refreshing = true) }
        try {
            apply(repository.refreshHome())
            _state.update { it.copy(loading = false, refreshing = false, stale = false, error = null) }
        } catch (error: ApiException) {
            // A 401 is handled globally: the navigation host leaves for login, so painting a
            // banner behind that transition would only flash.
            val message = if (error.status == 401) null else error.inlineMessage()
            _state.update {
                it.copy(loading = false, refreshing = false, stale = it.hasContent, error = message)
            }
        } catch (error: NetworkException) {
            _state.update {
                it.copy(loading = false, refreshing = false, stale = it.hasContent, error = error.message)
            }
        }
    }

    /** Tapped after the notification permission dialog (or when no dialog is needed). */
    fun armReminder() {
        val cycle = _state.value.cycle?.takeIf { it.optedIn } ?: return
        val armed = reminders.sync(cycle.id, cycle.revealAt)
        _state.update { it.copy(reminderAt = armed) }
    }

    /** Opt in for the open cycle with [intent] (`FRIEND` / `DATE` / `BOTH`). */
    fun join(intent: String) {
        if (_state.value.joining) return
        viewModelScope.launch {
            _state.update { it.copy(joining = true, joinError = null) }
            try {
                repository.joinCycle(intent)
                repository.cached()?.let { apply(it) }
                _state.update {
                    it.copy(joining = false, joinError = null, message = "已报名本周匹配，截止前可以随时撤回。")
                }
            } catch (error: ApiException) {
                val message = if (error.status == 401) null else error.inlineMessage()?.let(::joinMessage)
                _state.update { it.copy(joining = false, joinError = message) }
            } catch (error: NetworkException) {
                _state.update { it.copy(joining = false, joinError = error.message) }
            }
        }
    }

    fun leaveCycle() {
        if (_state.value.joining) return
        viewModelScope.launch {
            _state.update { it.copy(joining = true, joinError = null) }
            try {
                repository.leaveCycle()
                repository.cached()?.let { apply(it) }
                _state.update { it.copy(joining = false, message = "已撤回本周报名。") }
            } catch (error: ApiException) {
                val message = if (error.status == 401) null else error.inlineMessage()?.let(::joinMessage)
                _state.update { it.copy(joining = false, joinError = message) }
            } catch (error: NetworkException) {
                _state.update { it.copy(joining = false, joinError = error.message) }
            }
        }
    }

    fun dismissJoinError() {
        _state.update { it.copy(joinError = null) }
    }

    /** The shell has shown [HomeUiState.message]; drop it so a recomposition does not replay it. */
    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            session.logout()
            onLoggedOut()
        }
    }

    /**
     * Validation failures on the participation endpoint arrive as raw English sentences (e.g. the
     * questionnaire guard). Showing those next to Chinese UI copy is worse than a generic line, so
     * anything without Chinese characters is replaced.
     */
    private fun joinMessage(raw: String): String =
        if (raw.any { it in '\u4e00'..'\u9fff' }) raw else "暂时无法更新匹配意向，请稍后再试。"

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
                questionnaireDoneAt = snapshot.questionnaireDoneAt,
                intent = snapshot.intent,
                history = snapshot.history,
            )
        }
    }
}
