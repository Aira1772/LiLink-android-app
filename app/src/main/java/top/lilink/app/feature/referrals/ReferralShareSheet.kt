package top.lilink.app.feature.referrals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.lilink.app.data.referral.ReferralLink
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.QrCodeImage
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Channel picker. Picking copies the channel URL and closes; the caller decides whether to follow
 * up with `weixin://` (the web opens it for the three WeChat channels, never inside WeChat itself).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun ReferralShareSheet(
    links: List<ReferralLink>,
    onDismiss: () -> Unit,
    onPick: (ReferralChannel, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = links.mapNotNull { link ->
        ReferralChannel.from(link.channel)?.let { it to link.url }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LiLinkColors.Surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // The sheet is its own dialog window; republish the automation tag bridge here.
                .semantics { testTagsAsResourceId = true }
                .padding(horizontal = LiLinkSpacing.Xl)
                .padding(bottom = LiLinkSpacing.Xxl),
        ) {
            Text(
                text = "分享邀请",
                fontSize = 12.sp,
                color = LiLinkColors.InkMuted,
            )
            Spacer(Modifier.height(LiLinkSpacing.Xs))
            Text(
                text = "选择分享方式",
                style = MaterialTheme.typography.titleLarge,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.height(LiLinkSpacing.Sm))
            Text(
                text = "选好渠道后会自动复制专属链接，再粘贴到对应 App 即可。",
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkSecondary,
            )
            Spacer(Modifier.height(LiLinkSpacing.Lg))

            options.forEach { (channel, url) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = LiLinkSpacing.Xs)
                        .testTag("share-${channel.wire}")
                        .background(LiLinkColors.Canvas, RoundedCornerShape(LiLinkRadius.Card))
                        .clickable { onPick(channel, url) }
                        .padding(horizontal = LiLinkSpacing.Lg, vertical = LiLinkSpacing.Md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = channel.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = LiLinkColors.Ink,
                        )
                        Text(
                            text = channel.hint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiLinkColors.InkMuted,
                        )
                    }
                    Text(
                        text = "复制",
                        style = MaterialTheme.typography.labelLarge,
                        color = LiLinkColors.Brand,
                    )
                }
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = LiLinkSpacing.Sm),
            ) {
                Text("取消", color = LiLinkColors.InkSecondary, fontSize = 13.sp)
            }
        }
    }
}

/** Local QR for the QR channel; the payload is the same URL the web hands to qrserver. */
@Composable
internal fun ReferralQrDialog(url: String, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = LiLinkColors.Surface,
            modifier = Modifier
                .padding(horizontal = LiLinkSpacing.Xl)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(LiLinkSpacing.Xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md),
            ) {
                Text(
                    text = "面对面扫码",
                    style = MaterialTheme.typography.titleLarge,
                    color = LiLinkColors.Ink,
                )
                QrCodeImage(content = url, size = 220.dp)
                Text(
                    text = "请同学用微信扫一扫",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkSecondary,
                    textAlign = TextAlign.Center,
                )
                LiLinkButton(text = "关闭", onClick = onClose)
            }
        }
    }
}
