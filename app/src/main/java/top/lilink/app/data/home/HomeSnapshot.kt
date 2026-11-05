package top.lilink.app.data.home

import kotlinx.serialization.Serializable
import top.lilink.app.data.auth.AuthUser

/**
 * What the dashboard screens can render before the network answers. It is persisted encrypted, so
 * it holds only the fields the first frame needs and never partner contact data.
 *
 * Epoch milliseconds instead of ISO strings: the countdown and the alarm both work on instants, and
 * a locale-free long is stable across app upgrades.
 */
@Serializable
data class HomeSnapshot(
    val user: AuthUser,
    val cycle: HomeCycle? = null,
    val availableCoupons: Int = 0,
    val unreadCoupons: Int = 0,
    val matchPublished: Boolean = false,
    val syncedAt: Long = 0L,
    /** Epoch ms of questionnaire submission; null means the user cannot opt in yet. */
    val questionnaireDoneAt: Long? = null,
    val intent: String? = null,
    val history: List<HomeHistory> = emptyList(),
)

@Serializable
data class HomeCycle(
    val id: String,
    val codename: String,
    val revealAt: Long,
    val deadline: Long? = null,
    val status: String,
    val optedIn: Boolean,
)

@Serializable
data class HomeHistory(
    val cycleId: String,
    val codename: String,
    val revealAt: Long? = null,
    val matched: Boolean = false,
)
