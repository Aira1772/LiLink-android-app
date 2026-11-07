package top.lilink.app.core.coupon

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Golden vectors from `packages/shared/src/coupon-totp.ts` (60 s / 6 digits / HMAC-SHA1). If the app
 * ever disagrees with these, a student stands at a counter with a code the merchant cannot scan, so
 * the table is generated, not hand-written: the generator was first checked against the RFC 6238
 * SHA1 vectors (T=59 → 94287082, T=1111111109 → 07081804).
 */
class CouponTotpTest {
    private val secret = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP"

    @Test
    fun `token matches the shared implementation`() {
        val vectors = mapOf(
            1_767_225_600L to "993231", // 2026-01-01T00:00:00Z, boundary
            1_767_225_630L to "993231", // +30 s, same step
            1_767_225_659L to "993231", // +59 s, last second of the step
            1_767_225_660L to "053924", // +60 s, next step
            1_767_225_661L to "053924",
            1_767_229_200L to "367688", // +1 h
            1_767_312_000L to "073926", // +1 day
            1_700_000_000L to "398554",
            1_800_000_000L to "348402",
            1_900_000_000L to "108185",
        )
        vectors.forEach { (epochSecond, expected) ->
            assertEquals("at $epochSecond", expected, CouponTotp.token(secret, epochSecond * 1000))
        }
    }

    @Test
    fun `countdown reports a full minute on the boundary second`() {
        // The web dialog shows "60 秒后刷新" on the exact boundary rather than a zero-length window.
        assertEquals(60, CouponTotp.secondsRemaining(1_767_225_600_000L))
        assertEquals(59, CouponTotp.secondsRemaining(1_767_225_601_000L))
        assertEquals(1, CouponTotp.secondsRemaining(1_767_225_659_000L))
    }

    @Test
    fun `redeem code joins the two halves with a hyphen`() {
        assertEquals("ABC234-993231", CouponTotp.redeemCode("ABC234", "993231"))
    }

    @Test
    fun `base32 tolerates padding lowercase and spacing`() {
        val canonical = Base32.decode(secret)
        assertEquals(canonical.toList(), Base32.decode(secret.lowercase() + "====").toList())
        val spaced = secret.chunked(4).joinToString(" ")
        assertEquals(canonical.toList(), Base32.decode(spaced).toList())
        assertEquals(20, canonical.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `base32 rejects characters outside the alphabet`() {
        // '0' and '1' are deliberately not in the alphabet; accepting them would shift every byte.
        Base32.decode("JBSWY3DP0HPK")
    }
}
