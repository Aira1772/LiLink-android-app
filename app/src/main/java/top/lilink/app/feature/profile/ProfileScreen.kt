package top.lilink.app.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.lilink.app.R
import top.lilink.app.feature.home.HomeUiState
import top.lilink.app.feature.home.HomeViewModel
import top.lilink.app.ui.components.avatarInitial
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Profile tab. P2 owns the editors and the questionnaire; this pass lays out the structure the web
 * uses (identity card, grouped facts, expectation block) and states plainly what is still missing.
 */
@Composable
fun ProfileScreen(
    viewModel: HomeViewModel,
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
            Column {
                Text(
                    text = "我的资料",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 26.sp,
                    color = LiLinkColors.Ink,
                    modifier = Modifier.testTag("profile-title"),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "匹配成功后，对方会看到这里的内容。",
                    fontSize = 13.sp,
                    color = LiLinkColors.InkSecondary,
                )
            }
        }

        item("identity") { IdentityCard(state) }

        item("substantive") {
            Column(verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg)) {
                FactGroup(
                    title = "关于我",
                    rows = listOf(
                        "昵称" to (state.user?.displayName ?: "待完善"),
                        "学校" to "待完善",
                        "年级" to "待完善",
                    ),
                )
                FactGroup(
                    title = "生活习惯",
                    rows = listOf(
                        "作息" to "待完善",
                        "兴趣" to "待完善",
                        "理想的相处方式" to "待完善",
                    ),
                )
                FactGroup(
                    title = "择偶期待",
                    rows = listOf(
                        "期待的关系" to "待完善",
                        "希望对方" to "待完善",
                    ),
                )
            }
        }

        item("notice") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(LiLinkRadius.Card))
                    .background(LiLinkColors.SurfaceTinted)
                    .padding(LiLinkSpacing.Lg),
            ) {
                Text(
                    text = "资料编辑与问卷将在 P2 阶段开放",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = LiLinkColors.Ink,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "提交问卷后才能报名本周匹配。当前版本先按网站的信息结构排版，编辑入口随后接入。",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = LiLinkColors.InkSecondary,
                )
            }
        }
    }
}

@Composable
private fun IdentityCard(state: HomeUiState) {
    val user = state.user
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(LiLinkColors.Surface)
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
            .padding(LiLinkSpacing.Xl),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(LiLinkColors.Coral, LiLinkColors.Accent))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = avatarInitial(user),
                color = LiLinkColors.OnBrand,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.width(LiLinkSpacing.Lg))
        Column(Modifier.weight(1f)) {
            Text(
                text = user?.displayName?.takeIf { it.isNotBlank() } ?: "未设置昵称",
                fontFamily = FontFamily.Serif,
                fontSize = 21.sp,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = user?.email.orEmpty(),
                fontSize = 13.sp,
                color = LiLinkColors.InkSecondary,
            )
        }
        Text(
            text = if (state.questionnaireDoneAt != null) "问卷已提交" else "问卷未提交",
            fontSize = 12.sp,
            color = if (state.questionnaireDoneAt != null) LiLinkColors.Success else LiLinkColors.Warning,
        )
    }
}

@Composable
private fun FactGroup(title: String, rows: List<Pair<String, String>>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(LiLinkColors.Surface)
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
            .padding(horizontal = LiLinkSpacing.Xl, vertical = LiLinkSpacing.Md),
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = LiLinkColors.Ink,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        rows.forEachIndexed { index, (label, value) ->
            if (index > 0) HorizontalDivider(thickness = 1.dp, color = LiLinkColors.Border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = label, fontSize = 13.sp, color = LiLinkColors.InkSecondary, modifier = Modifier.weight(1f))
                Text(text = value, fontSize = 13.sp, color = LiLinkColors.InkMuted)
                Spacer(Modifier.width(4.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = LiLinkColors.InkMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
