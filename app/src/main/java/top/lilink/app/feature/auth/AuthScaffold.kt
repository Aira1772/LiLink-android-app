package top.lilink.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSpacing

/** Serif wordmark + campaign line, matching the web masthead (`--font-display`). */
@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "LiLink",
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 34.sp,
            color = LiLinkColors.Ink,
        )
        Text(
            text = "校园里的，认真相遇",
            style = MaterialTheme.typography.bodyLarge,
            color = LiLinkColors.InkSecondary,
            modifier = Modifier.padding(top = LiLinkSpacing.Sm),
        )
    }
}

@Composable
fun AuthHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm),
    ) {
        Text(
            text = title,
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 26.sp,
            color = LiLinkColors.Ink,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
            )
        }
    }
}
