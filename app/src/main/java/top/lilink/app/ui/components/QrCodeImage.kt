package top.lilink.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.lilink.app.core.qr.QrCodes

/**
 * A white-tiled QR code. Bitmaps are built once per (content, size): the redemption token changes
 * every 60 seconds, and re-encoding on every countdown tick would allocate a 180dp bitmap a second.
 */
@Composable
fun QrCodeImage(
    content: String,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    cornerRadius: Dp = 8.dp,
) {
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val bitmap = remember(content, pixels) { QrCodes.bitmap(content, pixels) }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "二维码",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color.White),
    )
}
