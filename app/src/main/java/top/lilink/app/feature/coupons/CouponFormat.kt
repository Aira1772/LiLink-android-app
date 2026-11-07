package top.lilink.app.feature.coupons

import top.lilink.app.data.coupons.Coupon
import top.lilink.app.data.coupons.CouponStatus
import java.time.Instant
import java.time.ZoneId

/** Badge text for the archived list; a group sibling reads differently from a plain void. */
fun couponBadgeLabel(coupon: Coupon): String = when {
    coupon.status == CouponStatus.VOID && coupon.voidReason == GROUP_USED -> "已使用同组其他优惠"
    else -> couponStatusLabel(coupon.status)
}

fun couponStatusLabel(status: CouponStatus): String = when (status) {
    CouponStatus.ISSUED -> "可用"
    CouponStatus.REDEEMED -> "已使用"
    CouponStatus.EXPIRED -> "已过期"
    CouponStatus.VOID -> "已作废"
    CouponStatus.UNKNOWN -> "状态未知"
}

/**
 * `2026/11/10 前有效`, matching the web's `toLocaleDateString("zh-CN") + " 前有效"`. The date is
 * rendered in the device zone, like every other date in the app.
 */
fun couponExpiryLabel(expiresAt: Long?, zone: ZoneId = ZoneId.systemDefault()): String {
    if (expiresAt == null) return "长期有效"
    val date = Instant.ofEpochMilli(expiresAt).atZone(zone).toLocalDate()
    return "${date.year}/${date.monthValue}/${date.dayOfMonth} 前有效"
}

const val GROUP_USED = "GROUP_USED"

/** The coupon-dialog copy the web shows when the code cannot be fetched. */
const val NOT_REDEEMABLE_HINT = "该券当前不可用，请关闭并刷新优惠券列表。"
const val COUPON_CODE_HINT = "请向店员出示此核销码"
const val COUPON_POLL_RETRY_NOTE = "核销状态暂时无法更新，正在自动重试。"
