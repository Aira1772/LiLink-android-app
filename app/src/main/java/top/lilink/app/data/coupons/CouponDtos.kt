package top.lilink.app.data.coupons

import kotlinx.serialization.Serializable

/**
 * Wire shapes of `GET /me/coupons*`. `status` is already the *effective* status: the server folds
 * "ISSUED but past expiresAt" into `EXPIRED`, so the app never has to re-derive it.
 */
@Serializable
internal data class CouponDto(
    val id: String,
    val status: String = "ISSUED",
    val code: String = "",
    val merchantName: String = "",
    val title: String = "",
    val benefitText: String? = null,
    val redemptionGroupId: String? = null,
    val voidReason: String? = null,
    val issuedAt: String? = null,
    val expiresAt: String? = null,
    val redeemedAt: String? = null,
)

@Serializable
internal data class CouponPageResponse(
    val items: List<CouponDto> = emptyList(),
    val nextCursor: String? = null,
)

/** `GET /me/coupons` answers `{items}` only; `/overview` adds the two partitions. */
@Serializable
internal data class CouponListResponse(
    val items: List<CouponDto> = emptyList(),
)

@Serializable
internal data class CouponOverviewResponse(
    val available: CouponPageResponse = CouponPageResponse(),
    val history: CouponPageResponse = CouponPageResponse(),
)

/** `GET /me/coupons/:id/redeem-secret` — the TOTP seed, valid for one dialog session in memory. */
@Serializable
internal data class RedeemSecretResponse(
    val code: String,
    val secret: String,
    val period: Int = 60,
    val digits: Int = 6,
)

/** `GET /me/coupons/:id/status` — `redeemedAt` is omitted, not null, until the coupon is used. */
@Serializable
internal data class CouponStatusResponse(
    val status: String = "ISSUED",
    val voidReason: String? = null,
    val redeemedAt: String? = null,
)

@Serializable
internal data class CouponReadStateResponse(
    val target: String? = null,
    val version: String? = null,
    val availableCount: Int = 0,
    val unreadAvailableCount: Int = 0,
    val read: Boolean = false,
    val readAt: String? = null,
    val href: String? = null,
)
