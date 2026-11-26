package top.lilink.app.feature.center

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.lilink.app.BuildConfig
import top.lilink.app.R
import top.lilink.app.data.account.AccountRepository
import top.lilink.app.data.education.EducationStatus
import top.lilink.app.data.vip.VipStatus
import top.lilink.app.feature.home.HomeUiState
import top.lilink.app.feature.home.HomeViewModel
import top.lilink.app.feature.vip.vipExpiryLine
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkPasswordField
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.components.LiLinkTextButton
import top.lilink.app.ui.components.LiLinkTextField
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.components.avatarInitial
import top.lilink.app.ui.theme.AppFont
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing
import top.lilink.app.ui.theme.LocalAppFont

private val VipGradient = Brush.linearGradient(listOf(Color(0xFF66283B), Color(0xFF81374E)))

/**
 * Account tab. Mirrors the web user-center structure: identity, VIP, education, benefits, account
 * actions. VIP activation and the 云猫 purchase both happen outside the tab: this screen only shows
 * state and hands the user to the dedicated pages.
 */
@Composable
fun CenterScreen(
    viewModel: HomeViewModel,
    centerViewModel: CenterViewModel,
    onOpenProfile: () -> Unit,
    onOpenCoupons: () -> Unit,
    onOpenReferrals: () -> Unit,
    onOpenVip: () -> Unit,
    onOpenEducation: () -> Unit,
    onResetPassword: () -> Unit,
    onFontChange: (AppFont) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val center by centerViewModel.state.collectAsStateWithLifecycle()

    // Returning from the VIP or education page re-enters this composable; refetch so the badges
    // reflect what the user just did instead of what the tab was opened with.
    LaunchedEffect(Unit) { centerViewModel.refresh() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = LiLinkSpacing.Xl,
            end = LiLinkSpacing.Xl,
            top = LiLinkSpacing.Lg,
            bottom = LiLinkSpacing.Xxxl,
        ),
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg),
    ) {
        item("heading") {
            Column {
                Text(
                    text = "用户中心",
                    fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 26.sp,
                    color = LiLinkColors.Ink,
                    modifier = Modifier.testTag("center-title"),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "管理你的账号与权益。",
                    fontSize = 13.sp,
                    color = LiLinkColors.InkSecondary,
                )
            }
        }

        item("identity") {
            IdentityCard(
                state = state,
                vipActive = center.vip?.active == true,
                educationVerified = center.education?.verified,
                onOpenProfile = onOpenProfile,
            )
        }

        item("vip") { VipCard(vip = center.vip, onOpen = onOpenVip) }

        item("education") { EducationCard(education = center.education, onOpen = onOpenEducation) }

        item("benefits") {
            BenefitsSection(
                state = state,
                center = center,
                onOpenReferrals = onOpenReferrals,
                onOpenCoupons = onOpenCoupons,
            )
        }

        item("font") { FontSetting(onFontChange) }

        item("account") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(LiLinkRadius.Card))
                    .background(LiLinkColors.Surface)
                    .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card)),
            ) {
                ActionRow(
                    label = "修改密码",
                    icon = R.drawable.ic_chevron_right,
                    testTag = "center-reset-password",
                    onClick = onResetPassword,
                )
                HorizontalDivider(thickness = 1.dp, color = LiLinkColors.Border)
                ActionRow(
                    label = "注销账号",
                    icon = R.drawable.ic_chevron_right,
                    testTag = "center-delete-account",
                    tone = LiLinkColors.Danger,
                    onClick = centerViewModel::openDeleteDialog,
                )
                HorizontalDivider(thickness = 1.dp, color = LiLinkColors.Border)
                ActionRow(
                    label = "退出登录",
                    icon = R.drawable.ic_logout,
                    testTag = "center-logout",
                    onClick = onLogout,
                )
            }
        }

        item("version") {
            Text(
                text = "LiLink Android · ${BuildConfig.VERSION_NAME}",
                fontSize = 11.sp,
                color = LiLinkColors.InkMuted,
                modifier = Modifier.padding(top = LiLinkSpacing.Sm),
            )
        }
    }

    if (center.delete.open) {
        DeleteAccountDialog(
            state = center.delete,
            onPasswordChange = centerViewModel::updateDeletePassword,
            onConfirmationChange = centerViewModel::updateDeleteConfirmation,
            onDismiss = centerViewModel::closeDeleteDialog,
            onSubmit = centerViewModel::submitDelete,
            onRecheck = centerViewModel::confirmDeleteResult,
        )
    }
}

@Composable
private fun FontSetting(onFontChange: (AppFont) -> Unit) {
    val currentFont = LocalAppFont.current
    val shape = RoundedCornerShape(LiLinkRadius.Card)
    val optionShape = RoundedCornerShape(LiLinkRadius.Field)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LiLinkColors.Surface)
            .border(1.dp, LiLinkColors.Border, shape)
            .padding(LiLinkSpacing.Lg),
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md),
    ) {
        Text(
            text = "界面字体",
            style = MaterialTheme.typography.titleMedium,
            color = LiLinkColors.Ink,
        )
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm),
        ) {
            AppFont.entries.forEach { option ->
                val selected = currentFont == option
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(optionShape)
                        .background(if (selected) LiLinkColors.BrandSoft else LiLinkColors.SurfaceMuted)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onFontChange(option) })
                        .testTag("font-${option.preferenceValue}")
                        .padding(horizontal = LiLinkSpacing.Sm, vertical = LiLinkSpacing.Xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = option.previewFamily,
                        color = if (selected) LiLinkColors.BrandInk else LiLinkColors.InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun IdentityCard(
    state: HomeUiState,
    vipActive: Boolean,
    educationVerified: Boolean?,
    onOpenProfile: () -> Unit,
) {
    val user = state.user
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(LiLinkColors.Coral, LiLinkColors.Accent))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = avatarInitial(user),
                color = LiLinkColors.OnBrand,
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.width(LiLinkSpacing.Lg))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user?.displayName?.takeIf { it.isNotBlank() } ?: "未命名同学",
                    fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                    fontSize = 22.sp,
                    color = LiLinkColors.Ink,
                )
                Spacer(Modifier.width(LiLinkSpacing.Sm))
                if (vipActive) IdentityBadge(text = "VIP ✦", testTag = "center-badge-vip", gold = true)
                if (educationVerified != null) {
                    IdentityBadge(
                        text = if (educationVerified) "教育用户" else "非教育用户",
                        testTag = "center-badge-education",
                        gold = false,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(text = user?.email.orEmpty(), fontSize = 13.sp, color = LiLinkColors.InkSecondary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "编辑匹配资料 →",
                fontSize = 12.sp,
                color = LiLinkColors.Brand,
                modifier = Modifier
                    .clickable(onClick = onOpenProfile)
                    .testTag("center-open-profile"),
            )
        }
    }
}

@Composable
private fun IdentityBadge(text: String, testTag: String, gold: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(LiLinkRadius.Pill))
            .background(if (gold) LiLinkColors.GoldSoft else LiLinkColors.SuccessSoft)
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .testTag(testTag),
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            color = if (gold) LiLinkColors.GoldInk else LiLinkColors.Success,
        )
    }
}

@Composable
private fun VipCard(vip: VipStatus?, onOpen: () -> Unit) {
    val badge = when {
        vip == null -> "状态待刷新"
        vip.active -> "已开通"
        vip.expiresAt != null -> "已到期"
        else -> "未开通"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Sheet))
            .background(VipGradient)
            .border(1.5.dp, LiLinkColors.GoldStroke, RoundedCornerShape(LiLinkRadius.Sheet))
            .padding(LiLinkSpacing.Xl)
            .testTag("center-vip"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_crown),
                contentDescription = null,
                tint = LiLinkColors.GoldStroke,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(LiLinkSpacing.Sm))
            Text(
                text = "LiLink VIP",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = LiLinkColors.OnBrand,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(LiLinkRadius.Pill))
                    .background(Color(0x33FFFFFF))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
                    .testTag("center-vip-badge"),
            ) {
                Text(text = badge, fontSize = 11.sp, color = LiLinkColors.OnBrand)
            }
        }
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Xl)) {
            VipFeature(title = "优先匹配", caption = "匹配时最优先安排")
            VipFeature(title = "高级筛选", caption = "更贴近你的期待")
        }
        if (vip?.active == true && vip.expiresAt != null) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Text(
                text = vipExpiryLine(vip),
                fontSize = 11.sp,
                color = Color(0xCCFFF7EE),
            )
        }
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LiLinkRadius.Pill))
                .background(Color(0xFFFFF9F5))
                .clickable(onClick = onOpen)
                .padding(vertical = 11.dp)
                .testTag("center-vip-open"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "查看权益与激活 →",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = LiLinkColors.GoldInk,
            )
        }
    }
}

@Composable
private fun EducationCard(education: EducationStatus?, onOpen: () -> Unit) {
    val verified = education?.verified == true
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(LiLinkColors.Surface)
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
            .clickable(onClick = onOpen)
            .padding(LiLinkSpacing.Lg)
            .testTag("center-education"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (verified) "已通过教育认证" else "教育认证",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = LiLinkColors.Ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (verified) "已认证" else "去认证 →",
                fontSize = 12.sp,
                color = if (verified) LiLinkColors.Success else LiLinkColors.Brand,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                verified && education?.schoolName != null ->
                    "${education.schoolName} · 享有教育用户匹配优先权"
                verified -> "享有教育用户匹配优先权"
                else -> "支持教育邮箱或邀请码认证"
            },
            fontSize = 12.sp,
            color = LiLinkColors.InkMuted,
        )
    }
}

@Composable
private fun VipFeature(title: String, caption: String) {
    Column {
        Text(text = title, fontSize = 13.sp, color = LiLinkColors.OnBrand)
        Spacer(Modifier.height(2.dp))
        Text(text = caption, fontSize = 11.sp, color = Color(0xCCFFF7EE))
    }
}

@Composable
private fun BenefitsSection(
    state: HomeUiState,
    center: CenterUiState,
    onOpenReferrals: () -> Unit,
    onOpenCoupons: () -> Unit,
) {
    Column {
        Text(
            text = "我的权益",
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = 19.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(LiLinkSpacing.Md))
        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md)) {
            BenefitCard(
                title = "我的邀请",
                caption = "邀请同学加入",
                modifier = Modifier.weight(1f),
                testTag = "center-referrals",
                onClick = onOpenReferrals,
            )
            BenefitCard(
                title = "我的优惠券",
                caption = couponCaption(state, center),
                modifier = Modifier.weight(1f),
                testTag = "center-coupons",
                onClick = onOpenCoupons,
            )
        }
    }
}

/** Prefer the freshly loaded count; the home snapshot can be stale after a redemption. */
private fun couponCaption(state: HomeUiState, center: CenterUiState): String {
    if (state.unreadCoupons > 0) return "${state.unreadCoupons} 张未读"
    val count = center.couponCount ?: state.availableCoupons
    return "共 $count 张"
}

@Composable
private fun BenefitCard(
    title: String,
    caption: String,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(LiLinkColors.Surface)
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
            .clickable(onClick = onClick)
            .padding(LiLinkSpacing.Lg)
            .testTag(testTag),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = LiLinkColors.Ink,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(R.drawable.ic_arrow_right),
                contentDescription = null,
                tint = LiLinkColors.InkMuted,
                modifier = Modifier.size(14.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(text = caption, fontSize = 12.sp, color = LiLinkColors.InkMuted)
    }
}

@Composable
private fun ActionRow(
    label: String,
    icon: Int,
    testTag: String,
    onClick: () -> Unit,
    tone: Color = LiLinkColors.Ink,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = LiLinkSpacing.Xl, vertical = LiLinkSpacing.Lg)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, fontSize = 14.sp, color = tone, modifier = Modifier.weight(1f))
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = if (tone == LiLinkColors.Ink) LiLinkColors.InkMuted else tone,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * Account deletion. Two-step by design: the web build requires the password *and* a typed
 * confirmation, and a 5xx must not invite a blind retry — see [DeleteAccountState.uncertain].
 */
@Composable
private fun DeleteAccountDialog(
    state: DeleteAccountState,
    onPasswordChange: (String) -> Unit,
    onConfirmationChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    onRecheck: () -> Unit,
) {
    Dialog(
        onDismissRequest = { if (!state.submitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LiLinkSpacing.Xl)
                .clip(RoundedCornerShape(LiLinkRadius.Sheet))
                .background(LiLinkColors.Surface)
                .padding(LiLinkSpacing.Xl)
                .testTag("center-delete-dialog"),
        ) {
            Text(
                text = "注销账号",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontSize = 20.sp,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.height(LiLinkSpacing.Md))
            LiLinkNotice(
                text = "注销后，这个账号将无法再登录或参加匹配。",
                tone = NoticeTone.Danger,
            )
            Spacer(Modifier.height(LiLinkSpacing.Sm))
            Text(
                text = "原邮箱会释放，可重新注册。",
                fontSize = 12.sp,
                color = LiLinkColors.InkSecondary,
            )
            Spacer(Modifier.height(LiLinkSpacing.Lg))
            LiLinkPasswordField(
                value = state.password,
                onValueChange = onPasswordChange,
                label = "当前登录密码",
                enabled = !state.submitting && !state.uncertain,
            )
            Spacer(Modifier.height(LiLinkSpacing.Md))
            LiLinkTextField(
                value = state.confirmation,
                onValueChange = onConfirmationChange,
                label = "输入“注销账号”确认",
                placeholder = AccountRepository.CONFIRMATION,
                enabled = !state.submitting && !state.uncertain,
            )
            if (state.error != null) {
                Spacer(Modifier.height(LiLinkSpacing.Md))
                LiLinkNotice(text = state.error, tone = NoticeTone.Danger)
            }
            Spacer(Modifier.height(LiLinkSpacing.Xl))
            LiLinkButton(
                text = "确认注销账号",
                onClick = onSubmit,
                enabled = state.canSubmit,
                loading = state.submitting,
            )
            if (state.uncertain) {
                Spacer(Modifier.height(LiLinkSpacing.Sm))
                LiLinkSecondaryButton(
                    text = if (state.checking) "正在确认账号状态…" else "重新确认账号状态",
                    onClick = onRecheck,
                    enabled = !state.checking,
                )
            }
            Spacer(Modifier.height(LiLinkSpacing.Sm))
            LiLinkTextButton(
                text = "暂不注销，返回",
                onClick = onDismiss,
                enabled = !state.submitting,
            )
        }
    }
}
