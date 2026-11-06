package top.lilink.app.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.lilink.app.ui.components.LiLinkTextField
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * The four contact channels from the web editor. Email is the account address and cannot be
 * edited here; the other three are free text, saved with the revision CAS on every debounce.
 */
@Composable
fun ContactEditor(
    contact: ContactUiState,
    onSelectChannel: (String) -> Unit,
    onValueChange: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "联系方式",
            fontSize = 15.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "任选一种，只需填写一个",
            fontSize = 12.sp,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(LiLinkSpacing.Sm))

        ContactUiState.CHANNELS.forEach { (type, label) ->
            val selected = contact.channel == type
            val rowLabel = if (type == ContactUiState.CHANNEL_EMAIL) {
                "$label · ${contact.email}"
            } else {
                label
            }
            RadioOptionRow(
                label = rowLabel,
                selected = selected,
                onClick = { onSelectChannel(type) },
                tag = "profile-contact-$type",
            )
            if (selected && type != ContactUiState.CHANNEL_EMAIL) {
                val value = contact.valueFor(type)
                Column(modifier = Modifier.padding(start = 30.dp, top = 2.dp, bottom = 6.dp)) {
                    LiLinkTextField(
                        value = value,
                        onValueChange = { onValueChange(type, it) },
                        label = label,
                        placeholder = placeholderFor(type),
                        hint = if (type == ContactUiState.CHANNEL_PHONE) {
                            "请带国家码，例如 +8613800138000"
                        } else {
                            null
                        },
                        keyboardType = if (type == ContactUiState.CHANNEL_PHONE) KeyboardType.Phone else KeyboardType.Text,
                        imeAction = ImeAction.Done,
                        modifier = Modifier.testTag("profile-contact-value"),
                    )
                }
            }
        }

        Spacer(Modifier.height(LiLinkSpacing.Sm))
        ContactStatusLine(contact)
    }
}

@Composable
private fun ContactStatusLine(contact: ContactUiState) {
    val (text, color) = when {
        contact.status == ContactStatus.ERROR && contact.error != null ->
            contact.error to LiLinkColors.Danger
        contact.status == ContactStatus.SAVING -> "联系方式正在保存…" to LiLinkColors.InkSecondary
        contact.status == ContactStatus.PENDING -> "联系方式待保存…" to LiLinkColors.Warning
        contact.status == ContactStatus.SAVED -> "已自动保存 · 匹配成功后向对方展示" to LiLinkColors.Success
        else -> "匹配成功后才会向对方展示" to LiLinkColors.InkMuted
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = text, fontSize = 12.sp, lineHeight = 18.sp, color = color)
        if (contact.channel != ContactUiState.CHANNEL_EMAIL) {
            Text(
                text = "这个渠道会作为对方联系你的首选方式。",
                fontSize = 11.sp,
                color = LiLinkColors.InkMuted,
            )
        }
    }
}

private fun placeholderFor(type: String): String = when (type) {
    ContactUiState.CHANNEL_WECHAT -> "你的微信号"
    ContactUiState.CHANNEL_QQ -> "你的 QQ 号"
    ContactUiState.CHANNEL_PHONE -> "+8613800138000"
    else -> ""
}
