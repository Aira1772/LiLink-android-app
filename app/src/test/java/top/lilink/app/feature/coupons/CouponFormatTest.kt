package top.lilink.app.feature.coupons

import org.junit.Assert.assertEquals
import org.junit.Test
import top.lilink.app.data.coupons.Coupon
import top.lilink.app.data.coupons.CouponStatus
import java.time.ZoneId

class CouponFormatTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    private fun coupon(status: CouponStatus, voidReason: String? = null) = Coupon(
        id = "co1",
        status = status,
        code = "ABC234",
        merchantName = "云猫咖啡",
        title = "到店九折",
        benefitText = null,
        redemptionGroupId = null,
        voidReason = voidReason,
        issuedAt = null,
        expiresAt = null,
        redeemedAt = null,
    )

    @Test
    fun `status labels mirror the web copy`() {
        assertEquals("可用", couponStatusLabel(CouponStatus.ISSUED))
        assertEquals("已使用", couponStatusLabel(CouponStatus.REDEEMED))
        assertEquals("已过期", couponStatusLabel(CouponStatus.EXPIRED))
        assertEquals("已作废", couponStatusLabel(CouponStatus.VOID))
        assertEquals("状态未知", couponStatusLabel(CouponStatus.UNKNOWN))
    }

    @Test
    fun `group sibling void reads as used-by-sibling`() {
        assertEquals("已使用同组其他优惠", couponBadgeLabel(coupon(CouponStatus.VOID, GROUP_USED)))
        assertEquals("已作废", couponBadgeLabel(coupon(CouponStatus.VOID, "ADMIN")))
        assertEquals("已使用", couponBadgeLabel(coupon(CouponStatus.REDEEMED)))
    }

    @Test
    fun `expiry label renders the local date`() {
        val expiresAt = 1_762_000_000_000L // 2025-11-01T20:26:40+08:00
        val label = couponExpiryLabel(expiresAt, shanghai)
        assertEquals("2025/11/1 前有效", label)
    }

    @Test
    fun `coupon without expiry is permanent`() {
        assertEquals("长期有效", couponExpiryLabel(null, shanghai))
    }
}
