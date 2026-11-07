package top.lilink.app.feature.vip

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.lilink.app.core.WebLinks
import top.lilink.app.core.openExternal
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkCard
import top.lilink.app.ui.components.LiLinkLoading
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.components.LiLinkTextField
import top.lilink.app.ui.components.LiLinkTopBar
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.components.SectionTitle
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Focused page (no tab bar), mirroring `/dashboard/vip`. Payment never happens here: the CTA opens
 * the 云猫 storefront in the system browser and the user comes back with a 24-character code.
 */
@Composable
fun VipScreen(
    viewModel: VipViewModel,
    onBack: () -> Unit,
    onOpenAdvancedFilters: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LiLinkColors.Canvas),
    ) {
        LiLinkTopBar(title = "LiLink VIP", onBack = onBack)
        if (state.loading && state.status == null) {
            LiLinkLoading(modifier = Modifier.padding(top = LiLinkSpacing.Xxl), text = "正在读取会员状态…")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = LiLinkSpacing.Xl,
                    end = LiLinkSpacing.Xl,
                    top = LiLinkSpacing.Lg,
                    bottom = LiLinkSpacing.Xxxl,
                ),
                verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg),
            ) {
                if (state.error != null) {
                    item { LiLinkNotice(text = state.error.orEmpty(), tone = NoticeTone.Danger) }
                }
                item { HeroCard(state) }
                item {
                    PerksCard(
                        active = state.status?.active == true,
                        onActivate = viewModel::openDialog,
                        onOpenAdvancedFilters = onOpenAdvancedFilters,
                    )
                }
                item {
                    PurchaseCard(
                        enabled = state.status != null,
                        onActivate = viewModel::openDialog,
                        onBuy = { openExternal(context, WebLinks.VIP_SHOP) },
                    )
                }
                item { FaqCard() }
                item { SupportCard() }
            }
        }
    }

    if (state.dialogOpen) {
        ActivationDialog(
            state = state,
            onCodeChange = viewModel::updateCode,
            onDismiss = viewModel::closeDialog,
            onSubmit = viewModel::submit,
        )
    }

    state.result?.let { result ->
        ResultDialog(
            result = result,
            onDismiss = viewModel::dismissResult,
        )
    }
}

@Composable
private fun HeroCard(state: VipUiState) {
    LiLinkCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "LiLink VIP",
                style = MaterialTheme.typography.titleLarge,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.weight(1f))
            StatusBadge(vipBadge(state.status), active = state.status?.active == true)
        }
        Spacer(Modifier.height(LiLinkSpacing.Md))
        Text(
            text = vipPriceLine(state.status),
            style = MaterialTheme.typography.headlineMedium,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(LiLinkSpacing.Sm))
        Text(
            text = vipExpiryLine(state.status),
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(LiLinkSpacing.Xs))
        Text(
            text = if (state.status?.active == true) {
                "新激活码可顺延 30 天"
            } else {
                "从激活时起享受 30 天权益"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
        )
    }
}

@Composable
private fun StatusBadge(text: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(LiLinkRadius.Pill),
        color = if (active) LiLinkColors.GoldSoft else LiLinkColors.SurfaceMuted,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (active) LiLinkColors.GoldInk else LiLinkColors.InkSecondary,
            modifier = Modifier.padding(horizontal = LiLinkSpacing.Md, vertical = LiLinkSpacing.Xs),
        )
    }
}

@Composable
private fun PerksCard(active: Boolean, onActivate: () -> Unit, onOpenAdvancedFilters: () -> Unit) {
    LiLinkCard {
        SectionTitle("专属权益")
        Spacer(Modifier.height(LiLinkSpacing.Md))
        PerkRow(
            title = "优先匹配",
            description = "参与每周匹配享受优先安排",
            action = if (active) "已解锁" else "去开通 →",
            actionEnabled = !active,
            onAction = onActivate,
        )
        Spacer(Modifier.height(LiLinkSpacing.Md))
        PerkRow(
            title = "高级筛选",
            description = "学校、身高等 5 项专属筛选",
            action = if (active) "去设置 →" else "暂未开放",
            actionEnabled = active,
            onAction = onOpenAdvancedFilters,
        )
    }
}

@Composable
private fun PerkRow(
    title: String,
    description: String,
    action: String,
    actionEnabled: Boolean,
    onAction: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = LiLinkColors.Ink)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkSecondary,
            )
        }
        Text(
            text = action,
            style = MaterialTheme.typography.bodyMedium,
            color = if (actionEnabled) LiLinkColors.Brand else LiLinkColors.InkMuted,
            modifier = if (actionEnabled) {
                Modifier.clickable(onClick = onAction)
            } else {
                Modifier
            },
        )
    }
}

@Composable
private fun PurchaseCard(enabled: Boolean, onActivate: () -> Unit, onBuy: () -> Unit) {
    LiLinkCard {
        Text(
            text = "开通 VIP",
            style = MaterialTheme.typography.titleLarge,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(LiLinkSpacing.Md))
        LiLinkButton(text = "使用激活码", onClick = onActivate, enabled = enabled)
        Spacer(Modifier.height(LiLinkSpacing.Md))
        LiLinkSecondaryButton(text = "购买激活码 ↗", onClick = onBuy)
        Spacer(Modifier.height(LiLinkSpacing.Sm))
        Text(
            text = "云猫购买，返回本站激活",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
        )
    }
}

@Composable
private fun FaqCard() {
    LiLinkCard {
        SectionTitle("常见问题")
        Spacer(Modifier.height(LiLinkSpacing.Md))
        FaqItem("激活码多久生效？", "立即生效，30 天从本次激活时开始计算。")
        FaqItem("有效期内再次激活？", "剩余天数完整保留，在原到期时间后顺延 30 天。")
        FaqItem("激活码可以给别人吗？", "激活码绑定首次激活的账号，请勿公开或转发。")
    }
}

@Composable
private fun FaqItem(question: String, answer: String) {
    Column(Modifier.padding(bottom = LiLinkSpacing.Md)) {
        Text(
            text = question,
            style = MaterialTheme.typography.bodyLarge,
            color = LiLinkColors.Ink,
        )
        Text(
            text = answer,
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkSecondary,
        )
    }
}

@Composable
private fun SupportCard() {
    LiLinkCard {
        SectionTitle("遇到问题？")
        Spacer(Modifier.height(LiLinkSpacing.Md))
        Text(
            text = "客服邮箱 ${WebLinks.SUPPORT_EMAIL}",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkSecondary,
        )
        Text(
            text = "客服微信 ${WebLinks.SUPPORT_WECHAT}",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(LiLinkSpacing.Sm))
        Text(
            text = "购买问题请附上云猫订单号。",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
        )
    }
}

@Composable
private fun ActivationDialog(
    state: VipUiState,
    onCodeChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { if (!state.activating) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(LiLinkRadius.Sheet),
            color = LiLinkColors.Surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(LiLinkSpacing.Xl),
        ) {
            Column(
                modifier = Modifier.padding(LiLinkSpacing.Xxl),
                verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg),
            ) {
                Text(
                    text = "使用激活码",
                    style = MaterialTheme.typography.titleLarge,
                    color = LiLinkColors.Ink,
                )
                Text(
                    text = "开通或续费 ${state.status?.durationDays ?: DEFAULT_DAYS} 天 VIP",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkSecondary,
                )
                Text(
                    text = "有效期内激活，剩余天数顺延",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkMuted,
                )
                LiLinkTextField(
                    value = state.code,
                    onValueChange = onCodeChange,
                    label = "VIP 激活码",
                    placeholder = "输入或粘贴 24 位激活码",
                    error = state.codeError,
                    enabled = !state.activating,
                    imeAction = ImeAction.Done,
                )
                Text(
                    text = "激活后绑定当前账号，请勿公开或转发。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md)) {
                    LiLinkSecondaryButton(
                        text = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        enabled = !state.activating,
                    )
                    LiLinkButton(
                        text = "确认激活",
                        onClick = onSubmit,
                        modifier = Modifier.weight(1f),
                        loading = state.activating,
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultDialog(result: VipResult, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(LiLinkRadius.Sheet),
            color = LiLinkColors.Surface,
        ) {
            Column(
                modifier = Modifier.padding(LiLinkSpacing.Xxl),
                verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md),
            ) {
                Text(
                    text = vipResultTitle(result.outcome),
                    style = MaterialTheme.typography.titleLarge,
                    color = LiLinkColors.Ink,
                )
                Text(
                    text = vipResultMessage(result.outcome, result.active),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkSecondary,
                )
                LiLinkButton(text = "知道了", onClick = onDismiss)
            }
        }
    }
}
