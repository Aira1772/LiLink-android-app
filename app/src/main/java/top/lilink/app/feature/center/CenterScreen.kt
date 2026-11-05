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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.lilink.app.BuildConfig
import top.lilink.app.R
import top.lilink.app.feature.home.HomeUiState
import top.lilink.app.feature.home.HomeViewModel
import top.lilink.app.ui.components.avatarInitial
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

private val VipGradient = Brush.linearGradient(listOf(Color(0xFF66283B), Color(0xFF81374E)))

/**
 * Account tab. Mirrors the web user-center structure: identity, VIP, benefits, account actions.
 * VIP activation and password reset stay browser-handled per the no-store-billing constraint, so
 * the rows are inert placeholders until P4 links them out.
 */
@Composable
fun CenterScreen(
    viewModel: HomeViewModel,
    onOpenProfile: () -> Unit,
    onResetPassword: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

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
            Text(
                text = "用户中心",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Medium,
                fontSize = 26.sp,
                color = LiLinkColors.Ink,
                modifier = Modifier.testTag("center-title"),
            )
        }

        item("identity") { IdentityCard(state = state, onOpenProfile = onOpenProfile) }

        item("vip") { VipCard() }

        item("benefits") { BenefitsSection(state = state) }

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
}

@Composable
private fun IdentityCard(state: HomeUiState, onOpenProfile: () -> Unit) {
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
            Text(
                text = user?.displayName?.takeIf { it.isNotBlank() } ?: "未设置昵称",
                fontFamily = FontFamily.Serif,
                fontSize = 22.sp,
                color = LiLinkColors.Ink,
            )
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
private fun VipCard() {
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
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(text = "未开通", fontSize = 11.sp, color = LiLinkColors.OnBrand)
            }
        }
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Xl)) {
            VipFeature(title = "优先匹配", caption = "提前进入匹配池")
            VipFeature(title = "高级筛选", caption = "更多期待维度")
        }
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LiLinkRadius.Pill))
                .background(Color(0xFFFFF9F5))
                .padding(vertical = 11.dp),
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
private fun VipFeature(title: String, caption: String) {
    Column {
        Text(text = title, fontSize = 13.sp, color = LiLinkColors.OnBrand)
        Spacer(Modifier.height(2.dp))
        Text(text = caption, fontSize = 11.sp, color = Color(0xCCFFF7EE))
    }
}

@Composable
private fun BenefitsSection(state: HomeUiState) {
    Column {
        Text(
            text = "我的权益",
            fontFamily = FontFamily.Serif,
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
            )
            BenefitCard(
                title = "我的优惠券",
                caption = if (state.unreadCoupons > 0) "${state.unreadCoupons} 张未读" else "共 ${state.availableCoupons} 张",
                modifier = Modifier.weight(1f),
                testTag = "center-coupons",
            )
        }
    }
}

@Composable
private fun BenefitCard(title: String, caption: String, modifier: Modifier = Modifier, testTag: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(LiLinkColors.Surface)
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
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
private fun ActionRow(label: String, icon: Int, testTag: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = LiLinkSpacing.Xl, vertical = LiLinkSpacing.Lg)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, fontSize = 14.sp, color = LiLinkColors.Ink, modifier = Modifier.weight(1f))
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = LiLinkColors.InkMuted,
            modifier = Modifier.size(16.dp),
        )
    }
}
