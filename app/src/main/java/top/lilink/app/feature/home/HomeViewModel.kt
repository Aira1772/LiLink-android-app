package top.lilink.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
import top.lilink.app.data.home.MatchDetail

data class HomeUiState(
    val user: AuthUser? = null,
    val sessionGeneration: Long = -1,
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
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private var sessionJob: Job? = null
    private var refreshJob: Job? = null
    private var requests = Mutex()

    init {
        viewModelScope.launch {
            session.state.collect { current ->
                if (_state.value.sessionGeneration == current.generation) {
                    _state.update { it.copy(user = current.user) }
                    return@collect
                }
                sessionJob?.cancel()
                sessionJob = null
                refreshJob = null
                requests = Mutex()
                _state.value = HomeUiState(
                    user = current.user,
                    sessionGeneration = current.generation,
                    loading = current.active,
                )
                if (current.active) {
                    sessionJob = SupervisorJob(viewModelScope.coroutineContext[Job])
                    requestRefresh(loadCache = true)
                }
            }
        }
    }

    private fun launchForSession(action: suspend (Long) -> Unit): Job? {
        val generation = _state.value.sessionGeneration
        if (!session.state.value.owns(generation)) return null
        val parent = sessionJob?.takeIf { it.isActive } ?: return null
        val currentRequests = requests
        return viewModelScope.launch(parent) {
            currentRequests.withLock { action(generation) }
        }
    }

    fun refresh() = requestRefresh(loadCache = false)

    /** Called while the activity is resumed. Publishing can take until the next server job tick. */
    internal suspend fun refreshAtReveal() {
        state.map { it.cycle?.let { cycle -> cycle.id to cycle.revealAt } }
            .distinctUntilChanged()
            .collectLatest { cycle ->
                val revealAt = cycle?.second ?: return@collectLatest
                while (true) {
                    val wait = revealRefreshDelayMillis(revealAt, System.currentTimeMillis()) ?: break
                    if (wait > 0L) {
                        delay(wait)
                    } else {
                        refresh()
                        delay(30_000L)
                    }
                }
            }
    }

    private fun requestRefresh(loadCache: Boolean) {
        if (refreshJob?.isActive == true) return
        refreshJob = launchForSession { generation ->
            if (loadCache) {
                repository.cached(generation)?.let { snapshot ->
                    session.withSession(generation) {
                        applyPayload(HomePayload(snapshot))
                        _state.update { it.copy(loading = false) }
                    }
                }
            }
            doRefresh(generation)
        }
    }

    private suspend fun doRefresh(generation: Long) {
        updateSession(generation) { it.copy(refreshing = true) }
        try {
            val payload = repository.refreshHome(generation)
            session.withSession(generation) {
                applyPayload(payload)
                _state.update { it.copy(loading = false, refreshing = false, stale = false, error = null) }
            }
        } catch (error: ApiException) {
            // A 401 is handled globally: the navigation host leaves for login, so painting a
            // banner behind that transition would only flash.
            val message = if (error.status == 401) null else error.inlineMessage()
            updateSession(generation) {
                it.copy(loading = false, refreshing = false, stale = it.hasContent, error = message)
            }
        } catch (error: NetworkException) {
            updateSession(generation) {
                it.copy(loading = false, refreshing = false, stale = it.hasContent, error = error.message)
            }
        }
    }

    /** Tapped after the notification permission dialog (or when no dialog is needed). */
    fun armReminder() {
        val current = _state.value
        val cycle = current.cycle?.takeIf { it.optedIn } ?: return
        session.withSession(current.sessionGeneration) {
            val armed = reminders.sync(cycle.id, cycle.revealAt)
            _state.update { it.copy(reminderAt = armed) }
        }
    }

    /** Opt in for the open cycle with [intent] (`FRIEND` / `DATE` / `BOTH`). */
    fun join(intent: String) =
        updateParticipation("已报名本周匹配，截止前可以随时撤回。") { generation ->
            repository.joinCycle(generation, intent)
        }

    fun leaveCycle() = updateParticipation("已撤回本周报名。", repository::leaveCycle)

    private fun updateParticipation(message: String, submit: suspend (Long) -> HomePayload) {
        if (_state.value.joining) return
        _state.update { it.copy(joining = true, joinError = null) }
        launchForSession { generation ->
            try {
                val payload = submit(generation)
                session.withSession(generation) {
                    applyPayload(payload)
                    _state.update { it.copy(joining = false, message = message) }
                }
            } catch (error: ApiException) {
                val detail = if (error.status == 401) null else error.inlineMessage()?.let(::joinMessage)
                updateSession(generation) { it.copy(joining = false, joinError = detail) }
            } catch (error: NetworkException) {
                updateSession(generation) { it.copy(joining = false, joinError = error.message) }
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
        _state.update { it.copy(reporting = true, reportError = null) }
        launchForSession { generation ->
            try {
                val payload = repository.reportMatch(generation, matchId, reason, details)
                session.withSession(generation) {
                    applyPayload(payload)
                    _state.update {
                        it.copy(reporting = false, reportError = null, message = "已收到举报，我们会尽快处理。")
                    }
                }
            } catch (error: ApiException) {
                val message = if (error.status == 401) {
                    null
                } else {
                    error.inlineMessage()?.let(::reportMessage)
                }
                updateSession(generation) { it.copy(reporting = false, reportError = message) }
            } catch (error: NetworkException) {
                updateSession(generation) { it.copy(reporting = false, reportError = error.message) }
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
            if (session.logout()) onLoggedOut()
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

    private fun updateSession(generation: Long, transform: (HomeUiState) -> HomeUiState) {
        session.withSession(generation) { _state.update(transform) }
    }

    private fun applyPayload(payload: HomePayload) {
        val snapshot = payload.snapshot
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
                match = payload.match,
                matchVisibility = payload.matchVisibility,
                matchLimitedReason = payload.matchLimitedReason,
                historyMatches = payload.historyMatches,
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

internal fun revealRefreshDelayMillis(revealAt: Long, now: Long): Long? =
    if (now - revealAt > 6 * 60_000L) null else (revealAt - now).coerceAtLeast(0L)
