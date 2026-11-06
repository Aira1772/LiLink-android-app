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
import top.lilink.app.data.home.HomeLastRound
import top.lilink.app.data.home.HomePayload
import top.lilink.app.data.home.HomeRepository
import top.lilink.app.data.home.HomeSnapshot
import top.lilink.app.data.home.MatchDetail

data class HomeUiState(
    val user: AuthUser? = null,
    val cycle: HomeCycle? = null,
    val availableCoupons: Int = 0,
    val unreadCoupons: Int = 0,
    val matchPublished: Boolean = false,
    /** The revealed match with the counterpart's details. Memory only; null while offline. */
    val match: MatchDetail? = null,
    /** `VISIBLE` / `LIMITED` for [match]. */
    val matchVisibility: String? = null,
    val matchLimitedReason: String? = null,
    val lastRound: HomeLastRound? = null,
    /** Past rounds that produced a match, keyed by cycle id. Memory only, like [match]. */
    val historyMatches: Map<String, MatchDetail> = emptyMap(),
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
    val reporting: Boolean = false,
    val reportError: String? = null,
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

    /** True when a match was revealed but the details are not in memory yet (cold start, offline). */
    val matchPending: Boolean get() = matchPublished && match == null
}

/**
 * Home = the cached first frame plus one background refresh. The cache is read before the network
 * call (§3.3), so a cold start on a bad network still shows last week's cycle with a "stale" banner.
 *
 * The match tab renders from the same state: one `/me/page-bootstrap/home` answer feeds both tabs,
 * which is also why the reveal details do not need a second endpoint.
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
        // The shell builds this model before anyone signs in, so the first refresh already happens
        // without a cookie and comes back 401. Without this collector the home stays on that empty
        // error frame (and `started` keeps it there) until the process is restarted.
        viewModelScope.launch {
            session.user.collect { user ->
                val signedIn = user != null && _state.value.user == null
                _state.update { it.copy(user = user) }
                if (signedIn) {
                    started = false
                    start()
                }
            }
        }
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
            applyPayload(repository.refreshHome())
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
                applyPayload(repository.joinCycle(intent))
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
                applyPayload(repository.leaveCycle())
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

    /**
     * Reports the counterpart of a revealed match. The server accepts one report per match and
     * answers with a Chinese message for the repeat case, which is surfaced as-is.
     */
    fun submitReport(matchId: String, reason: String, details: String?) {
        if (_state.value.reporting) return
        viewModelScope.launch {
            _state.update { it.copy(reporting = true, reportError = null) }
            try {
                applyPayload(repository.reportMatch(matchId, reason, details))
                _state.update {
                    it.copy(
                        reporting = false,
                        reportError = null,
                        message = "已收到举报，我们会尽快处理。",
                    )
                }
            } catch (error: ApiException) {
                val message = if (error.status == 401) {
                    null
                } else {
                    error.inlineMessage()?.let(::reportMessage)
                }
                _state.update { it.copy(reporting = false, reportError = message) }
            } catch (error: NetworkException) {
                _state.update { it.copy(reporting = false, reportError = error.message) }
            }
        }
    }

    fun dismissReportError() {
        _state.update { it.copy(reportError = null) }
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

    private fun reportMessage(raw: String): String =
        if (raw.any { it in '\u4e00'..'\u9fff' }) raw else "举报未提交成功，请稍后再试。"

    private fun applyPayload(payload: HomePayload) {
        apply(payload.snapshot)
        _state.update {
            it.copy(
                match = payload.match,
                matchVisibility = payload.matchVisibility,
                matchLimitedReason = payload.matchLimitedReason,
                historyMatches = payload.historyMatches,
            )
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
                questionnaireDoneAt = snapshot.questionnaireDoneAt,
                intent = snapshot.intent,
                history = snapshot.history,
                lastRound = snapshot.lastRound,
            )
        }
    }
}
