package top.lilink.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius

private data class IntentOption(val value: String, val title: String, val caption: String)

private val INTENTS = listOf(
    IntentOption("FRIEND", "认识朋友", "先从朋友开始，慢慢认识"),
    IntentOption("DATE", "约会", "希望发展成一段恋爱关系"),
    IntentOption("BOTH", "都可以", "两种关系都愿意尝试"),
)

/**
 * Opt-in sheet. Mirrors the web's intent picker: three radios and one confirm action, no free text.
 * The server validates the intent enum, so the client only ever sends these three values.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun JoinIntentSheet(
    current: String?,
    submitting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selected by remember(current) { mutableStateOf(current ?: "FRIEND") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LiLinkColors.Surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // The sheet lives in its own dialog window, so the activity-level
                // `testTagsAsResourceId` does not reach it; expose the tags here for automation.
                .semantics { testTagsAsResourceId = true }
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "选择本轮匹配意向",
                style = MaterialTheme.typography.titleLarge,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "对方看到的是意向本身，不会看到你的联系方式。",
                fontSize = 13.sp,
                color = LiLinkColors.InkSecondary,
            )
            Spacer(Modifier.height(16.dp))

            INTENTS.forEach { option ->
                val active = option.value == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("intent-${option.value}")
                        .background(
                            color = if (active) LiLinkColors.BrandTint else LiLinkColors.Surface,
                            shape = RoundedCornerShape(LiLinkRadius.Card),
                        )
                        .border(
                            width = 1.dp,
                            color = if (active) LiLinkColors.Brand.copy(alpha = 0.4f) else LiLinkColors.Border,
                            shape = RoundedCornerShape(LiLinkRadius.Card),
                        )
                        .clickable { selected = option.value }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = option.title,
                            fontSize = 15.sp,
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                            color = LiLinkColors.Ink,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(text = option.caption, fontSize = 12.sp, color = LiLinkColors.InkSecondary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (active) "已选择" else "选择",
                        fontSize = 12.sp,
                        color = if (active) LiLinkColors.Brand else LiLinkColors.InkMuted,
                    )
                }
            }

            if (error != null) {
                Spacer(Modifier.height(12.dp))
                Text(text = error, fontSize = 13.sp, color = LiLinkColors.Danger)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { onConfirm(selected) },
                enabled = !submitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("intent-confirm"),
                shape = RoundedCornerShape(LiLinkRadius.Pill),
            ) {
                Text(
                    text = when {
                        submitting -> "提交中…"
                        current == null -> "确认报名"
                        else -> "保存意向"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("稍后再说", color = LiLinkColors.InkSecondary, fontSize = 13.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
