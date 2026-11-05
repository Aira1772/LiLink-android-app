package top.lilink.app.data.home

import kotlinx.serialization.Serializable
import top.lilink.app.data.auth.AuthUser

/**
 * Wire subset of `GET /me/page-bootstrap/home`. Everything else in that payload (questionnaire
 * progress, contact preferences, match participants) is deliberately not modeled: the screens do
 * not render it yet, and a field that is not modeled cannot leak into the on-disk snapshot.
 */
@Serializable
internal data class HomeResponse(
    val user: AuthUser,
    val dashboard: HomeDashboard = HomeDashboard(),
    /** ISO instant of the questionnaire submission; null until the user completes it. */
    val questionnaireSubmittedAt: String? = null,
)

@Serializable
internal data class HomeDashboard(
    val currentCycle: HomeCycleDto? = null,
    val latestMatch: HomeMatchDto? = null,
    val latestMatchVisibility: String? = null,
    val couponAgenda: HomeCouponDto? = null,
    val recentMatchHistory: List<HomeHistoryDto> = emptyList(),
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

@Serializable
internal data class HomeMatchDto(
    val id: String,
    val score: Double? = null,
    val introducedAt: String? = null,
)

@Serializable
internal data class HomeCouponDto(
    val availableCount: Int = 0,
    val unreadAvailableCount: Int = 0,
)

/** One past round, as rendered by the "过往匹配记录" list. */
@Serializable
internal data class HomeHistoryDto(
    val cycleId: String? = null,
    val codename: String? = null,
    val revealAt: String? = null,
    val matched: Boolean? = null,
    val participationStatus: String? = null,
)
