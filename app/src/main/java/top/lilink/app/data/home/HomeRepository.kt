package top.lilink.app.data.home

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
) {
    /** Synchronous disk read moved off the caller's thread; safe to call before the first frame. */
    suspend fun cached(): HomeSnapshot? = withContext(Dispatchers.IO) { store.load() }

    /** True when a previous session left a snapshot behind, i.e. the home screen has something to show offline. */
    suspend fun hasCache(): Boolean = withContext(Dispatchers.IO) { store.load() != null }

    suspend fun refreshHome(): HomeSnapshot {
        val response = api.decode(api.get(HOME_PATH), HomeResponse.serializer())
        val snapshot = HomeSnapshot(
            user = response.user,
            cycle = response.dashboard.currentCycle?.toCycle(),
            availableCoupons = response.dashboard.couponAgenda?.availableCount ?: 0,
            unreadCoupons = response.dashboard.couponAgenda?.unreadAvailableCount ?: 0,
            matchPublished = response.dashboard.latestMatch != null,
            syncedAt = System.currentTimeMillis(),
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

    fun clear() {
        store.clear()
    }

    private companion object {
        const val HOME_PATH = "/me/page-bootstrap/home"
        const val DASHBOARD_PATH = "/me/dashboard"
    }
}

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

private fun parseInstant(value: String): Long? =
    runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
