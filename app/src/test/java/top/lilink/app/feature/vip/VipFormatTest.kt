package top.lilink.app.feature.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import top.lilink.app.data.vip.VipOutcome
import top.lilink.app.data.vip.VipStatus

class VipFormatTest {

    private fun status(active: Boolean, expiresAt: Long?) = VipStatus(
        active = active,
        activatedAt = null,
        expiresAt = expiresAt,
        durationDays = 30,
        priceYuan = "29.90",
        outcome = VipOutcome.UNKNOWN,
    )

    @Test
    fun `activation code keeps only alphanumerics`() {
        assertEquals(
            "ABCD1234EFGH5678IJKL9012",
            normalizeActivationCode("  abcd-1234 efgh 5678 ijkl 9012 "),
        )
    }

    @Test
    fun `activation code must be exactly 24 alphanumerics`() {
        assertNull(normalizeActivationCode("ABCD1234EFGH5678IJKL901")) // 23
        assertNull(normalizeActivationCode("ABCD1234EFGH5678IJKL90123")) // 25
        assertNull(normalizeActivationCode("ABCD1234EFGH5678IJKL901!"))
        assertNull(normalizeActivationCode(""))
    }

    @Test
    fun `vip badges follow the api state`() {
        assertEquals("状态暂不可用", vipBadge(null))
        assertEquals("已开通", vipBadge(status(active = true, expiresAt = 1_800_000_000_000L)))
        assertEquals("已到期", vipBadge(status(active = false, expiresAt = 1_700_000_000_000L)))
        assertEquals("未开通", vipBadge(status(active = false, expiresAt = null)))
    }

    @Test
    fun `beijing dates are zero padded`() {
        // 2026-12-07T00:00:00+08:00
        assertEquals("2026/12/07", vipDate(1_796_601_600_000L))
        assertEquals("2026/01/05", vipDate(1_767_542_400_000L))
    }

    @Test
    fun `result copy distinguishes the four outcomes`() {
        assertEquals("此激活码已兑换", vipResultTitle(VipOutcome.ALREADY_REDEEMED))
        assertEquals("VIP 续费成功", vipResultTitle(VipOutcome.EXTENDED))
        assertEquals("VIP 开通成功", vipResultTitle(VipOutcome.REACTIVATED))
        assertEquals(
            "此码已绑定当前账号，本次未增加会员时长。",
            vipResultMessage(VipOutcome.ALREADY_REDEEMED, active = true),
        )
        assertEquals(
            "此激活码已兑换，会员已到期。请使用新的激活码重新开通。",
            vipResultMessage(VipOutcome.ALREADY_REDEEMED, active = false),
        )
        assertEquals(
            "已在原到期时间后顺延 30 天，原有剩余时长完整保留。",
            vipResultMessage(VipOutcome.EXTENDED, active = true),
        )
    }
}
