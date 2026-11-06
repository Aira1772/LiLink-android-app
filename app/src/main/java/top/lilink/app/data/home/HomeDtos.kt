package top.lilink.app.data.home

import kotlinx.serialization.Serializable
import top.lilink.app.data.auth.AuthUser

/**
 * Wire subset of `GET /me/page-bootstrap/home`. Everything the reveal screens render is modeled
 * here; what stays out (questionnaire progress, contact preferences) belongs to the profile tab.
 *
 * `participants` carries the counterpart's contact details for the current round only, and the
 * server empties the list when the round is limited (reported / blocked / deactivated).
 */
@Serializable
internal data class HomeResponse(
    val user: AuthUser,
    val dashboard: HomeDashboard = HomeDashboard(),
    /** Legacy top-level copy; the server now nests it inside [HomeDashboard]. */
    val questionnaireSubmittedAt: String? = null,
)

@Serializable
internal data class HomeDashboard(
    val currentCycle: HomeCycleDto? = null,
    val lastRevealedRound: HomeLastRoundDto? = null,
    val latestMatch: HomeMatchDto? = null,
    val latestMatchVisibility: String? = null,
    val latestMatchLimitedReason: String? = null,
    val couponAgenda: HomeCouponDto? = null,
    val recentMatchHistory: List<HomeHistoryDto> = emptyList(),
    /** ISO instant of the questionnaire submission; null until the user completes it. */
    val questionnaireSubmittedAt: String? = null,
)

/** `GET /me/dashboard` returns [HomeDashboard] directly, without the user block. */
@Serializable
internal data class HomeCycleDto(
    val id: String,
    val codename: String,
    /** ISO-8601 as sent by the API (`2026-11-10T13:00:00.000Z`). */
    val revealAt: String,
    val participationDeadline: String? = null,
    val status: String = "OPEN",
    val participationStatus: String? = null,
    val intent: String? = null,
)

/** The round that was revealed last, matched or not. Drives the empty-state copy. */
@Serializable
internal data class HomeLastRoundDto(
    val cycleId: String,
    val codename: String,
    val revealAt: String,
    val participationStatus: String? = null,
    val matched: Boolean = false,
)

@Serializable
internal data class HomeMatchDto(
    val id: String,
    val score: Double? = null,
    val introducedAt: String? = null,
    val reportStatus: String? = null,
    val participants: List<HomeParticipantDto> = emptyList(),
)

@Serializable
internal data class HomeParticipantDto(
    val userId: String,
    val vipActive: Boolean? = null,
    val educationVerified: Boolean? = null,
    val displayName: String? = null,
    val introLine: String? = null,
    val email: String? = null,
    val contact: HomeContactDto? = null,
    val schoolName: String? = null,
    val gender: String? = null,
    val partnerGenders: List<String> = emptyList(),
    val weeklyIntent: String? = null,
)

/** Already localized by the server: `{type:"WECHAT", label:"微信号", value:"aster_wx"}`. */
@Serializable
internal data class HomeContactDto(
    val type: String,
    val label: String,
    val value: String,
)

@Serializable
internal data class HomeCouponDto(
    val availableCount: Int = 0,
    val unreadAvailableCount: Int = 0,
)

/** One past round, as rendered by the "过往匹配记录" list. */
@Serializable
internal data class HomeHistoryDto(
    val cycleId: String,
    val codename: String,
    val revealAt: String,
    val participationStatus: String? = null,
    /** `MATCHED` / `UNMATCHED` / `NOT_PARTICIPATED`. */
    val result: String? = null,
    /** `VISIBLE` / `LIMITED` / `NOT_APPLICABLE`. */
    val visibility: String? = null,
    /** `REPORTED` / `BLOCKED` / `ACCOUNT_DEACTIVATED`. */
    val limitedReason: String? = null,
    val match: HomeMatchDto? = null,
)
