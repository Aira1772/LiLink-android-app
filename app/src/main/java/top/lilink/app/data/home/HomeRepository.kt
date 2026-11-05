package top.lilink.app.data.home

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.lilink.app.core.net.ApiClient
import java.time.Instant

/**
 * Last-known home state. [refreshHome] is what the first screen calls; [refreshCycle] is the light
 * poll the 15-minute worker uses so a background check does not pay for the questionnaire and
 * contact-preference joins that `/me/page-bootstrap/home` performs.
 */
class HomeRepository(
    private val api: ApiClient,
    private val store: SnapshotStore,
    private val json: Json,
) {
    /** Synchronous disk read moved off the caller's thread; safe to call before the first frame. */
    suspend fun cached(): HomeSnapshot? = withContext(Dispatchers.IO) { store.load() }

    /** True when a previous session left a snapshot behind, i.e. the dashboard has something to show offline. */
    suspend fun hasCache(): Boolean = withContext(Dispatchers.IO) { store.load() != null }

    suspend fun refreshHome(): HomeSnapshot {
        val response = api.decode(api.get(HOME_PATH), HomeResponse.serializer())
        val dashboard = response.dashboard
        val snapshot = HomeSnapshot(
            user = response.user,
            cycle = dashboard.currentCycle?.toCycle(),
            availableCoupons = dashboard.couponAgenda?.availableCount ?: 0,
            unreadCoupons = dashboard.couponAgenda?.unreadAvailableCount ?: 0,
            matchPublished = dashboard.latestMatch != null,
            syncedAt = System.currentTimeMillis(),
            questionnaireDoneAt = response.questionnaireSubmittedAt?.let(::parseInstant),
            intent = dashboard.currentCycle?.intent ?: lastIntent(),
            history = dashboard.recentMatchHistory.mapNotNull { it.toHistory() },
        )
        withContext(Dispatchers.IO) { store.save(snapshot) }
        return snapshot
    }

    /** Returns the current cycle (or null when the server has none) and refreshes the cache. */
    suspend fun refreshCycle(): HomeCycle? {
        val dashboard = api.decode(api.get(DASHBOARD_PATH), HomeDashboard.serializer())
        val cycle = dashboard.currentCycle?.toCycle()
        withContext(Dispatchers.IO) {
            store.load()?.let { store.save(it.copy(cycle = cycle, syncedAt = System.currentTimeMillis())) }
        }
        return cycle
    }

    /**
     * Opt in (or switch intent) for the open cycle. The server answers 400 with a user-facing message
     * when the questionnaire is incomplete or the cycle is locked, so the caller just displays
     * `ApiException.message`.
     */
    suspend fun joinCycle(intent: String) {
        api.put(PARTICIPATION_PATH, json.encodeToString(JoinBody.serializer(), JoinBody(optIn = true, intent = intent)))
        refreshHome()
    }

    /** Opt out of the current cycle; also used by the "取消报名" secondary action. */
    suspend fun leaveCycle() {
        api.put(PARTICIPATION_PATH, json.encodeToString(JoinBody.serializer(), JoinBody(optIn = false, intent = null)))
        refreshHome()
    }

    fun clear() {
        store.clear()
    }

    private suspend fun lastIntent(): String? = withContext(Dispatchers.IO) { store.load()?.intent }

    private companion object {
        const val HOME_PATH = "/me/page-bootstrap/home"
        const val DASHBOARD_PATH = "/me/dashboard"
        const val PARTICIPATION_PATH = "/me/participation"
    }
}

@Serializable
private data class JoinBody(val optIn: Boolean, val intent: String? = null)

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

private fun HomeHistoryDto.toHistory(): HomeHistory? {
    val id = cycleId ?: return null
    return HomeHistory(
        cycleId = id,
        codename = codename ?: "上一轮",
        revealAt = revealAt?.let(::parseInstant),
        matched = matched == true,
    )
}

private fun parseInstant(value: String): Long? =
    runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
