package top.lilink.app.feature.referrals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferralChannelsTest {

    @Test
    fun `wire values match the api enum in order`() {
        assertEquals(
            listOf(
                "WECHAT_MOMENTS",
                "WECHAT_GROUP",
                "WECHAT_PRIVATE",
                "COPY_LINK",
                "QR",
                "OTHER",
            ),
            ReferralChannel.entries.map { it.wire },
        )
    }

    @Test
    fun `from maps server channels and rejects unknown ones`() {
        ReferralChannel.entries.forEach { channel ->
            assertEquals(channel, ReferralChannel.from(channel.wire))
        }
        assertNull(ReferralChannel.from(null))
        assertNull(ReferralChannel.from("TELEGRAM"))
    }

    @Test
    fun `wechat channels open the app while copy and qr do not`() {
        assertTrue(ReferralChannel.WECHAT_PRIVATE.opensWeChat)
        assertTrue(ReferralChannel.WECHAT_GROUP.opensWeChat)
        assertTrue(ReferralChannel.WECHAT_MOMENTS.opensWeChat)
        assertEquals(false, ReferralChannel.COPY_LINK.opensWeChat)
        assertEquals(false, ReferralChannel.QR.opensWeChat)
        assertEquals(false, ReferralChannel.OTHER.opensWeChat)
    }
}
