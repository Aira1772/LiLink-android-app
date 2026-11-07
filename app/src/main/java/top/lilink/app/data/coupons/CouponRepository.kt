package top.lilink.app.data.coupons

import top.lilink.app.core.net.ApiClient
import java.time.Instant

/** `ISSUED` is the only redeemable shape; the server has already resolved expiry. */
enum class CouponStatus {
    ISSUED,
    REDEEMED,
    EXPIRED,
    VOID,
    UNKNOWN,
    ;

    companion object {
        fun from(raw: String?): CouponStatus = when (raw) {
            "ISSUED" -> ISSUED
            "REDEEMED" -> REDEEMED
            "EXPIRED" -> EXPIRED
            "VOID" -> VOID
            else -> UNKNOWN
        }
    }
}

data class Coupon(
    val id: String,
    val status: CouponStatus,
    val code: String,
    val merchantName: String,
    val title: String,
    val benefitText: String?,
    /** Non-null when the coupon belongs to a "use one of this group" bundle. */
    val redemptionGroupId: String?,
    val voidReason: String?,
    val issuedAt: Long?,
    val expiresAt: Long?,
    val redeemedAt: Long?,
)

data class CouponPage(val items: List<Coupon>, val nextCursor: String?)

data class CouponOverview(val available: CouponPage, val history: CouponPage)

/**
 * The TOTP seed. Held in memory for the lifetime of one code dialog and never written to disk —
 * a persisted seed would keep minting valid redemption codes long after the coupon is gone.
 */
data class RedeemSecret(val code: String, val secret: String)

data class CouponStatusSnapshot(
    val status: CouponStatus,
    val voidReason: String?,
    val redeemedAt: Long?,
)

/**
 * The four coupon routes the app uses. `/me/coupons` (flat) is deliberately unused: the overview
 * gives both partitions in one snapshot, which is what the page renders.
 */
class CouponRepository(private val api: ApiClient) {
    suspend fun overview(): CouponOverview {
        val response = api.decode(api.get(OVERVIEW_PATH), CouponOverviewResponse.serializer())
        return CouponOverview(response.available.toPage(), response.history.toPage())
    }

    suspend fun page(status: String, cursor: String?): CouponPage {
        require(status == AVAILABLE || status == HISTORY) { "unknown coupon page status: $status" }
        val path = if (cursor == null) {
            "$PAGE_PATH?status=$status"
        } else {
            "$PAGE_PATH?status=$status&cursor=$cursor"
        }
        return api.decode(api.get(path), CouponPageResponse.serializer()).toPage()
    }

    /** 404 means "not an issued coupon" — the dialog shows its not-redeemable copy for that. */
    suspend fun redeemSecret(couponId: String): RedeemSecret {
        val response = api.decode(
            api.get("/me/coupons/$couponId/redeem-secret"),
            RedeemSecretResponse.serializer(),
        )
        return RedeemSecret(code = response.code, secret = response.secret)
    }

    suspend fun status(couponId: String): CouponStatusSnapshot {
        val response = api.decode(
            api.get("/me/coupons/$couponId/status"),
            CouponStatusResponse.serializer(),
        )
        return CouponStatusSnapshot(
            status = CouponStatus.from(response.status),
            voidReason = response.voidReason,
            redeemedAt = parseInstant(response.redeemedAt),
        )
    }

    /** `POST` takes no body; the server treats it as "the list has been seen". */
    suspend fun markRead() {
        api.post(READ_STATE_PATH)
    }

    private fun CouponPageResponse.toPage() = CouponPage(items.map { it.toModel() }, nextCursor)

    private fun CouponDto.toModel() = Coupon(
        id = id,
        status = CouponStatus.from(status),
        code = code,
        merchantName = merchantName,
        title = title,
        benefitText = benefitText?.takeIf { it.isNotBlank() },
        redemptionGroupId = redemptionGroupId,
        voidReason = voidReason,
        issuedAt = parseInstant(issuedAt),
        expiresAt = parseInstant(expiresAt),
        redeemedAt = parseInstant(redeemedAt),
    )

    private companion object {
        const val AVAILABLE = "available"
        const val HISTORY = "history"
        const val OVERVIEW_PATH = "/me/coupons/overview"
        const val PAGE_PATH = "/me/coupons/page"
        const val READ_STATE_PATH = "/me/coupons/read-state"
    }
}

internal fun parseInstant(value: String?): Long? =
    value?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
