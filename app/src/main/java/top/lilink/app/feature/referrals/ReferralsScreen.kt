package top.lilink.app.feature.referrals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.lilink.app.core.openExternal
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkCard
import top.lilink.app.ui.components.LiLinkEmpty
import top.lilink.app.ui.components.LiLinkError
import top.lilink.app.ui.components.LiLinkLoading
import top.lilink.app.ui.components.LiLinkSnackbar
import top.lilink.app.ui.components.LiLinkTextButton
import top.lilink.app.ui.components.LiLinkTopBar
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing
import top.lilink.app.ui.theme.LocalAppFont

/**
 * Focused page mirroring `/dashboard/referrals`: one code, six channel links, and the education
 * quota counter. Sharing is copy + paste — there is no share-intent template on either client.
 */
@Composable
fun ReferralsScreen(
    viewModel: ReferralsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var sheetOpen by remember { mutableStateOf(false) }
    var qrUrl by remember { mutableStateOf<String?>(null) }
    var codeCopied by remember { mutableStateOf(false) }

    LaunchedEffect(codeCopied) {
        if (codeCopied) {
            delay(2_000L)
            codeCopied = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LiLinkColors.Canvas),
    ) {
        Column(Modifier.fillMaxSize()) {
            LiLinkTopBar(title = "我的邀请", onBack = onBack)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = LiLinkSizes.ScreenPadding,
                    end = LiLinkSizes.ScreenPadding,
                    top = LiLinkSpacing.Xs,
                    bottom = LiLinkSpacing.Xxxl,
                ),
                verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg),
            ) {
                when {
                    state.loading -> item { LiLinkLoading(text = "加载中……") }
                    state.error != null && state.summary == null -> item {
                        LiLinkError(message = state.error!!, onRetry = viewModel::refresh)
                    }
                    state.summary == null -> item {
                        LiLinkEmpty(title = "邀请信息暂不可用", description = "请稍后重试。")
                    }
                    else -> {
                        item {
                            CodeCard(
                                code = state.code,
                                copied = codeCopied,
                                onCopy = {
                                    val code = state.code ?: return@CodeCard
                                    codeCopied = copyText(context, "邀请码", code)
                                    scope.launch {
                                        snackbar.showSnackbar(
                                            if (codeCopied) "邀请码已复制" else "复制失败，请手动选择复制",
                                        )
                                    }
                                },
                            )
                        }
                        item { QuotaCard(state) }
                        item {
                            LiLinkButton(
                                text = "邀请同学",
                                enabled = state.links.isNotEmpty(),
                                onClick = { sheetOpen = true },
                            )
                        }
                        item { StatsHeader(state) }
                        item { StatCards(invited = state.summary?.invited ?: 0, activated = state.summary?.activated ?: 0) }
                    }
                }
            }
        }
        LiLinkSnackbar(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = LiLinkSpacing.Md),
        )
    }

    if (sheetOpen) {
        ReferralShareSheet(
            links = state.links,
            onDismiss = { sheetOpen = false },
            onPick = { channel, url ->
                sheetOpen = false
                if (channel == ReferralChannel.QR) {
                    qrUrl = url
                    return@ReferralShareSheet
                }
                val copied = copyText(context, "邀请链接", url)
                if (copied) {
                    viewModel.recordShare(channel)
                    scope.launch { snackbar.showSnackbar(channel.guide) }
                    if (channel.opensWeChat) openExternal(context, "weixin://")
                } else {
                    scope.launch { snackbar.showSnackbar("复制失败，请手动选择复制") }
                }
            },
        )
    }

    val qrTarget = qrUrl
    if (qrTarget != null) {
        ReferralQrDialog(url = qrTarget, onClose = { qrUrl = null })
    }
}

@Composable
private fun CodeCard(code: String?, copied: Boolean, onCopy: () -> Unit) {
    LiLinkCard {
        Text(
            text = "我的邀请码",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
        )
        Text(
            text = code ?: "尚未生成",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = LocalAppFont.current.codeFamily,
                letterSpacing = 4.sp,
            ),
            color = if (code == null) LiLinkColors.InkMuted else LiLinkColors.Ink,
            modifier = Modifier.padding(top = LiLinkSpacing.Sm),
        )
        if (code != null) {
            LiLinkTextButton(
                text = if (copied) "邀请码已复制" else "复制邀请码",
                onClick = onCopy,
                modifier = Modifier.padding(top = LiLinkSpacing.Sm),
            )
        }
    }
}

@Composable
private fun QuotaCard(state: ReferralsUiState) {
    val quota = state.summary?.quota ?: return
    val fraction = if (quota.limit > 0) {
        (quota.uses.toFloat() / quota.limit.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    LiLinkCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "教育认证邀请名额",
                style = MaterialTheme.typography.titleLarge,
                color = LiLinkColors.Ink,
            )
            Text(
                text = quotaBadge(quota.limit, quota.remaining),
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkSecondary,
            )
        }
        Text(
            text = "${quota.uses} / ${quota.limit}",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
            modifier = Modifier.padding(top = LiLinkSpacing.Sm),
        )
        LinearProgressIndicator(
            progress = { fraction },
            color = LiLinkColors.Brand,
            trackColor = LiLinkColors.SurfaceMuted,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = LiLinkSpacing.Sm),
        )
        val hint = when {
            quota.limit == 0 -> "分享链接可邀请所有邮箱注册；你的邀请码暂无教育认证名额。"
            quota.remaining == 0 -> "教育认证名额已用完，分享链接仍可邀请朋友注册。"
            else -> null
        }
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
                modifier = Modifier.padding(top = LiLinkSpacing.Md),
            )
        }
    }
}

private fun quotaBadge(limit: Int, remaining: Int): String = when {
    limit == 0 -> "暂无教育认证名额"
    remaining > 0 -> "剩余 $remaining 个名额"
    else -> "名额已用完"
}

@Composable
private fun StatsHeader(state: ReferralsUiState) {
    val invited = state.summary?.invited ?: 0
    Column(Modifier.padding(top = LiLinkSpacing.Sm)) {
        Text(
            text = "我邀请的同学",
            style = MaterialTheme.typography.titleLarge,
            color = LiLinkColors.Ink,
        )
        Text(
            text = if (invited > 0) {
                "已有 $invited 位同学通过你的链接注册"
            } else {
                "分享链接给同学，他们注册后会显示在这里"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
            modifier = Modifier.padding(top = LiLinkSpacing.Xs),
        )
    }
}

@Composable
private fun StatCards(invited: Int, activated: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md),
    ) {
        StatCard(
            modifier = Modifier.weight(1f),
            label = "已注册加入",
            caption = "通过你的链接创建了账号",
            value = invited,
        )
        StatCard(
            modifier = Modifier.weight(1f),
            label = "资料已完善",
            caption = "填好问卷并报名匹配周期",
            value = activated,
        )
    }
}

@Composable
private fun StatCard(modifier: Modifier, label: String, caption: String, value: Int) {
    LiLinkCard(modifier = modifier) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.displaySmall,
            color = LiLinkColors.Brand,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = LiLinkColors.Ink,
            modifier = Modifier.padding(top = LiLinkSpacing.Xs),
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
            textAlign = TextAlign.Start,
            modifier = Modifier.padding(top = LiLinkSpacing.Xs),
        )
    }
}

private fun copyText(context: Context, label: String, text: String): Boolean = runCatching {
    val manager = context.getSystemService(ClipboardManager::class.java)
        ?: return@runCatching false
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
    true
}.getOrDefault(false)
