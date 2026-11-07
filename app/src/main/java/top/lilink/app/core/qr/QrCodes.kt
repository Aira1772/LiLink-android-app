package top.lilink.app.core.qr

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Offline QR encoder. The web renders these with `qrcode.toCanvas(value, { margin: 1, color: {
 * dark: "#000000", light: "#ffffff" } })` and the default M error correction; the same three
 * settings here keep a coupon scanned in the app identical to one scanned off the site.
 */
object QrCodes {
    fun bitmap(
        content: String,
        sizePx: Int,
        dark: Int = 0xFF000000.toInt(),
        light: Int = 0xFFFFFFFF.toInt(),
    ): Bitmap {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            // One module of quiet zone, matching the `margin: 1` the web passes.
            EncodeHintType.MARGIN to 1,
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val row = y * sizePx
            for (x in 0 until sizePx) {
                pixels[row + x] = if (matrix[x, y]) dark else light
            }
        }
        return Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    }
}
