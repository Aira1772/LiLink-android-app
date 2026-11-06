package top.lilink.app.data.home

import kotlinx.serialization.Serializable
import top.lilink.app.data.auth.AuthUser

/**
 * What the dashboard screens can render before the network answers. It is persisted encrypted, so
 * it holds only the fields the first frame needs and **never partner contact data**: the letter and
 * its contact details are re-fetched on every launch and kept in memory only.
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
    val lastRound: HomeLastRound? = null,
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

/** The round revealed most recently, whether or not it produced a match. */
@Serializable
data class HomeLastRound(
    val cycleId: String,
    val codename: String,
    val revealAt: Long? = null,
    val participationStatus: String? = null,
    val matched: Boolean = false,
)

@Serializable
data class HomeHistory(
    val cycleId: String,
    val codename: String,
    val revealAt: Long? = null,
    val matched: Boolean = false,
    /** `MATCHED` / `UNMATCHED` / `NOT_PARTICIPATED`; null on snapshots written before P3. */
    val result: String? = null,
    /** `VISIBLE` / `LIMITED` / `NOT_APPLICABLE`. */
    val visibility: String? = null,
    val limitedReason: String? = null,
)

/**
 * A revealed match, held only in memory. The cached snapshot deliberately stores nothing from here:
 * a rooted device must not be able to read the last partner's WeChat id off disk.
 */
data class MatchDetail(
    val id: String,
    val score: Double?,
    val introducedAt: Long?,
    /** `OPEN` / `RESOLVED` / `DISMISSED`; null when the user never reported this match. */
    val reportStatus: String?,
    val participants: List<MatchParticipant>,
) {
    /** Everyone but [userId]; normally exactly one person. */
    fun counterpart(userId: String?): MatchParticipant? =
        participants.firstOrNull { it.userId != userId }
}

data class MatchParticipant(
    val userId: String,
    val displayName: String?,
    val introLine: String?,
    val email: String?,
    val schoolName: String?,
    val gender: String?,
    val partnerGenders: List<String>,
    val weeklyIntent: String?,
    val vipActive: Boolean,
    val educationVerified: Boolean,
    val contact: PublicContact?,
) {
    /** The introduced channel, falling back to the account email exactly like the web does. */
    fun publicContact(): PublicContact? =
        contact ?: email?.let { PublicContact(type = "EMAIL", label = "联络邮箱", value = it) }
}

data class PublicContact(val type: String, val label: String, val value: String)
