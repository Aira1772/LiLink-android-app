package top.lilink.app.core.coupon

import java.io.ByteArrayOutputStream
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * RFC 4648 base32, tolerant of the shapes secrets arrive in: otpauth emits unpadded uppercase, but
 * a secret copied out of a support ticket may carry padding, spaces or lowercase.
 */
internal object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val SKIPPED = "= \t\r\n-"

    fun decode(input: String): ByteArray {
        // Padding, spaces and line breaks are stripped; anything else outside the alphabet throws,
        // because silently dropping a stray character would keep producing plausible but wrong codes.
        val cleaned = buildString {
            for (char in input.uppercase()) {
                when {
                    char in SKIPPED -> Unit
                    ALPHABET.indexOf(char) >= 0 -> append(char)
                    else -> throw IllegalArgumentException("not base32: '$char'")
                }
            }
        }
        require(cleaned.isNotEmpty()) { "empty base32 secret" }
        val out = ByteArrayOutputStream(cleaned.length * 5 / 8)
        var buffer = 0
        var bits = 0
        for (char in cleaned) {
            buffer = (buffer shl 5) or ALPHABET.indexOf(char)
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }
}

/**
 * The coupon redemption token, bit-for-bit the same as `packages/shared/src/coupon-totp.ts`:
 * 60-second period, 6 digits, HMAC-SHA1, and the merchant verifies with a ±1 step window.
 *
 * This is the one place where a small divergence silently breaks a physical redemption, so the
 * implementation follows the shared TypeScript verbatim and is pinned by golden vectors in
 * `CouponTotpTest`.
 */
object CouponTotp {
    const val PERIOD_SECONDS = 60
    const val DIGITS = 6

    fun token(secretBase32: String, atMillis: Long = System.currentTimeMillis()): String {
        val counter = atMillis / 1000 / PERIOD_SECONDS
        val message = ByteArray(8) { index -> ((counter ushr (8 * (7 - index))) and 0xFF).toByte() }
        val mac = Mac.getInstance("HmacSHA1").apply {
            init(SecretKeySpec(Base32.decode(secretBase32), "HmacSHA1"))
        }
        val hash = mac.doFinal(message)
        val offset = hash[19].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        return (binary % 1_000_000).toString().padStart(DIGITS, '0')
    }

    /**
     * Seconds until the current token rolls over, matching the web dialog's countdown: it reads
     * "60 秒后刷新" on the boundary second rather than "0".
     */
    fun secondsRemaining(atMillis: Long = System.currentTimeMillis()): Int {
        val second = atMillis / 1000 % PERIOD_SECONDS
        return (PERIOD_SECONDS - second).toInt()
    }

    /** The dashed form the merchant types in by hand when a camera is unavailable. */
    fun redeemCode(code: String, token: String): String = "$code-$token"
}
