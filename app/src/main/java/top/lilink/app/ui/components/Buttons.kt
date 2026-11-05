package top.lilink.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSizes

/**
 * Pill-shaped primary action, matching `.ui-button` on the web.
 * While [loading] the label stays in place and a small spinner replaces it, so the button
 * does not change width mid-tap.
 */
@Composable
fun LiLinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(LiLinkRadius.Pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = LiLinkColors.Brand,
            contentColor = LiLinkColors.OnBrand,
            disabledContainerColor = LiLinkColors.SurfaceMuted,
            disabledContentColor = LiLinkColors.InkMuted,
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(LiLinkSizes.ButtonHeight),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.height(18.dp),
                strokeWidth = 2.dp,
                color = LiLinkColors.OnBrand,
            )
        } else {
            Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        }
    }
}

/** Secondary action: same geometry, outline instead of fill. */
@Composable
fun LiLinkSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(LiLinkRadius.Pill),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = LiLinkColors.Brand,
            disabledContentColor = LiLinkColors.InkMuted,
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(LiLinkSizes.ButtonHeight),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.height(18.dp),
                strokeWidth = 2.dp,
                color = LiLinkColors.Brand,
            )
        } else {
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun LiLinkTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) LiLinkColors.Brand else LiLinkColors.InkMuted,
        )
    }
}
