package top.lilink.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.lilink.app.core.net.MaintenanceSignals
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * The release gate: while `RELEASE_MAINTENANCE` is on, every endpoint answers 503 + `Retry-After`,
 * including `/auth/me`, so no route is usable. Rather than let each screen show its own error, the
 * shell paints this page over the whole navigation host and takes it away again on its own once
 * `/health` says the deploy is done.
 */
@Composable
fun MaintenanceOverlay(signals: MaintenanceSignals) {
    val state by signals.state.collectAsStateWithLifecycle()
    val current = state ?: return

    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // The countdown is wall-clock driven, so it keeps the same value across a recomposition storm.
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }

    // Wait out the advertised window, then ask /health exactly once. A failing probe pushes the
    // deadline out, which re-keys this effect; there is never more than one probe in flight and no
    // background traffic once the page is gone.
    LaunchedEffect(current.untilMillis) {
        val deadline = current.untilMillis
        while (System.currentTimeMillis() < deadline) delay(200)
        if (signals.state.value?.untilMillis != deadline) return@LaunchedEffect
        if (signals.probe()) signals.clear() else signals.extend(current.retryAfterSeconds)
    }

    val retryNow: () -> Unit = {
        if (!checking) {
            checking = true
            scope.launch {
                val healthy = signals.probe()
                checking = false
                if (healthy) signals.clear() else signals.extend(current.retryAfterSeconds)
            }
        }
    }

    val remaining = (((current.untilMillis - now) + 999) / 1_000).coerceAtLeast(0).toInt()

    // Nothing behind the page is reachable: the back key and every tap are swallowed rather than
    // letting the user sign in against an API that will only answer 503 again.
    BackHandler(enabled = true) { }
    Surface(
        color = LiLinkColors.Canvas,
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .testTag("maintenance"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LiLinkSizes.ScreenPadding),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "LiLink",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 34.sp,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.height(LiLinkSpacing.Xxxl))
            Text(
                text = "系统维护中",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                color = LiLinkColors.Ink,
                modifier = Modifier.testTag("maintenance-title"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Text(
                text = if (remaining > 0) {
                    "请稍后再试（$remaining 秒）"
                } else {
                    "正在确认服务是否恢复…"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = LiLinkColors.InkSecondary,
                modifier = Modifier.testTag("maintenance-countdown"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Lg))
            Text(
                text = "升级期间无法登录，也发不出报名。你的账号和历史记录都会保留。",
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
            )
            Spacer(Modifier.height(LiLinkSpacing.Xxl))
            LiLinkSecondaryButton(
                text = if (checking) "正在检查…" else "立即重试",
                onClick = retryNow,
                enabled = !checking,
                loading = checking,
                modifier = Modifier.testTag("maintenance-retry"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Xxxl))
            Text(
                text = "服务恢复后会自动回到你刚才的页面。",
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
            )
        }
    }
}
