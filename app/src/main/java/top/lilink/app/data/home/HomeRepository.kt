package top.lilink.app.data.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient
import top.lilink.app.core.net.NetworkException
import top.lilink.app.data.auth.SessionRepository
import java.time.Instant

/**
 * Everything one dashboard read produces: the cacheable [snapshot] plus the parts that must stay in
 * memory ([match] carries the counterpart's contact details, which are never written to disk).
 */
data class HomePayload(
    val snapshot: HomeSnapshot,
    val match: MatchDetail? = null,
    /** `VISIBLE` / `LIMITED`; null when there is no revealed match. */
    val matchVisibility: String? = null,
    /** `REPORTED` / `BLOCKED` / `ACCOUNT_DEACTIVATED` when the round is limited. */
    val matchLimitedReason: String? = null,
    /** Past rounds that produced a match, keyed by cycle id. Memory only, same reason as [match]. */
    val historyMatches: Map<String, MatchDetail> = emptyMap(),
)

/**
 * Last-known home state. [refreshHome] is what the first screen calls; [refreshCycle] is the light
 * poll the 15-minute worker uses so a background check does not pay for the questionnaire and
 * contact-preference joins that `/me/page-bootstrap/home` performs.
 */
class HomeRepository(
    private val api: ApiClient,
    private val store: SnapshotStore,
    private val json: Json,
    private val session: SessionRepository,
) {
    /** Synchronous disk read moved off the caller's thread; safe to call before the first frame. */
    suspend fun cached(generation: Long): HomeSnapshot? = withContext(Dispatchers.IO) {
        session.withSession(generation) { current ->
            store.load()?.takeIf { current.user == null || it.user.id == current.user.id }
        }
    }

    /** True when a previous session left a snapshot behind, i.e. the dashboard has something to show offline. */
    suspend fun hasCache(): Boolean = cached(session.state.value.generation) != null

    suspend fun refreshHome(generation: Long): HomePayload {
        requireSession(generation)
        val response = api.decode(api.get(HOME_PATH), HomeResponse.serializer())
        val dashboard = response.dashboard
        val snapshot = HomeSnapshot(
            user = response.user,
            cycle = dashboard.currentCycle?.toCycle(),
            availableCoupons = dashboard.couponAgenda?.availableCount ?: 0,
            unreadCoupons = dashboard.couponAgenda?.unreadAvailableCount ?: 0,
            matchPublished = dashboard.latestMatch != null,
            syncedAt = System.currentTimeMillis(),
            questionnaireDoneAt = (response.dashboard.questionnaireSubmittedAt ?: response.questionnaireSubmittedAt)?.let(::parseInstant),
            intent = dashboard.currentCycle?.intent,
            history = dashboard.recentMatchHistory.mapNotNull { it.toHistory() },
            lastRound = dashboard.lastRevealedRound?.toLastRound(),
        )
        val saved = withContext(Dispatchers.IO) {
            session.withSession(generation) { current ->
                if (current.user != null && current.user.id != snapshot.user.id) {
                    throw NetworkException("登录状态已变更，请刷新后重试。")
                }
                val intent = snapshot.intent ?: store.load()?.takeIf { it.user.id == snapshot.user.id }?.intent
                snapshot.copy(intent = intent).also(store::save)
            }
        } ?: throw CancellationException("Dashboard session changed")
        return HomePayload(
            snapshot = saved,
            match = dashboard.latestMatch?.toDetail(),
            matchVisibility = dashboard.latestMatchVisibility,
            matchLimitedReason = dashboard.latestMatchLimitedReason,
            historyMatches = dashboard.recentMatchHistory.mapNotNull { item ->
                item.match?.let { item.cycleId to it.toDetail() }
            }.toMap(),
        )
    }

    /** Returns the current cycle (or null when the server has none) and refreshes the cache. */
    suspend fun refreshCycle(generation: Long): HomeCycle? {
        requireSession(generation)
        val startedAt = System.currentTimeMillis()
        val dashboard = api.decode(api.get(DASHBOARD_PATH), HomeDashboard.serializer())
        val cycle = dashboard.currentCycle?.toCycle()
        withContext(Dispatchers.IO) {
            session.withSession(generation) { current ->
                store.load()
                    ?.takeIf { it.syncedAt <= startedAt && (current.user == null || it.user.id == current.user.id) }
                    ?.let { store.save(it.copy(cycle = cycle)) }
            }
        }
        return cycle
    }

    /**
     * Opt in (or switch intent) for the open cycle. The server answers 400 with a user-facing message
     * when the questionnaire is incomplete or the cycle is locked, so the caller just displays
     * `ApiException.message`.
     */
    suspend fun joinCycle(generation: Long, intent: String): HomePayload {
        requireSession(generation)
        api.put(PARTICIPATION_PATH, json.encodeToString(JoinBody.serializer(), JoinBody(optIn = true, intent = intent)))
        return refreshHome(generation)
    }

    /** Opt out of the current cycle; also used by the "取消报名" secondary action. */
    suspend fun leaveCycle(generation: Long): HomePayload {
        requireSession(generation)
        api.put(PARTICIPATION_PATH, json.encodeToString(JoinBody.serializer(), JoinBody(optIn = false, intent = null)))
        return refreshHome(generation)
    }

    /**
     * Reports the counterpart of a revealed match. The endpoint answers `{ok:true}`; the dashboard is
     * re-read afterwards because reporting flips the round to LIMITED (the server hides the other
     * participant), and the screens must show that immediately.
     */
    suspend fun reportMatch(generation: Long, matchId: String, reason: String, details: String?): HomePayload {
        requireSession(generation)
        val body = ReportBody(reason = reason, details = details?.trim()?.takeIf { it.isNotEmpty() })
        api.post(REPORT_PATH.replace("{matchId}", matchId), json.encodeToString(ReportBody.serializer(), body))
        return refreshHome(generation)
    }

    private fun requireSession(generation: Long) {
        session.withSession(generation) { Unit } ?: throw CancellationException("Dashboard session changed")
    }

    private companion object {
        const val HOME_PATH = "/me/page-bootstrap/home"
        const val DASHBOARD_PATH = "/me/dashboard"
        const val PARTICIPATION_PATH = "/me/participation"
        const val REPORT_PATH = "/me/matches/{matchId}/report"
    }
}

@Serializable
private data class JoinBody(val optIn: Boolean, val intent: String? = null)

@Serializable
private data class ReportBody(val reason: String, val details: String? = null)

private fun HomeCycleDto.toCycle(): HomeCycle? {
    val revealAtMillis = parseInstant(revealAt) ?: return null
    return HomeCycle(
        id = id,
        codename = codename,
        revealAt = revealAtMillis,
        deadline = participationDeadline?.let(::parseInstant),
        status = status,
        optedIn = participationStatus == "OPTED_IN",
    )
}

private fun HomeLastRoundDto.toLastRound(): HomeLastRound = HomeLastRound(
    cycleId = cycleId,
    codename = codename,
    revealAt = parseInstant(revealAt),
    participationStatus = participationStatus,
    matched = matched,
)

private fun HomeHistoryDto.toHistory(): HomeHistory? {
    val id = cycleId.takeIf { it.isNotBlank() } ?: return null
    return HomeHistory(
        cycleId = id,
        codename = codename.ifBlank { "上一轮" },
        revealAt = revealAt?.let(::parseInstant),
        matched = result == "MATCHED" || match != null,
        result = result,
        visibility = visibility,
        limitedReason = limitedReason,
    )
}

private fun HomeMatchDto.toDetail(): MatchDetail = MatchDetail(
    id = id,
    score = score,
    introducedAt = introducedAt?.let(::parseInstant),
    reportStatus = reportStatus,
    participants = participants.map { it.toParticipant() },
)

private fun HomeParticipantDto.toParticipant(): MatchParticipant = MatchParticipant(
    userId = userId,
    displayName = displayName,
    introLine = introLine,
    email = email,
    schoolName = schoolName,
    gender = gender,
    partnerGenders = partnerGenders,
    weeklyIntent = weeklyIntent,
    vipActive = vipActive == true,
    educationVerified = educationVerified == true,
    contact = contact?.let { PublicContact(type = it.type, label = it.label, value = it.value) },
)

private fun parseInstant(value: String): Long? =
    runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
