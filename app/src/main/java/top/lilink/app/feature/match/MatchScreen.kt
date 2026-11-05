package top.lilink.app.feature.match

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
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
import top.lilink.app.feature.home.intentLabel
import top.lilink.app.feature.home.shortDateTime
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Match tab. Until the reveal pipeline lands (P3) this shows participation state, the "no letter
 * yet" empty state, and the past-rounds list, which is the same structure the web renders.
 */
@Composable
fun MatchScreen(
    viewModel: HomeViewModel,
    onOpenProfile: () -> Unit,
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
                    text = "我的匹配",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 26.sp,
                    color = LiLinkColors.Ink,
                    modifier = Modifier.testTag("match-title"),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "每一轮只会认识一个人，结果只在你的账号里可见。",
                    fontSize = 13.sp,
                    color = LiLinkColors.InkSecondary,
                )
            }
        }

        item("participation") { ParticipationStrip(state = state, onOpenProfile = onOpenProfile) }

        item("latest") {
            Column {
                Text(
                    text = "上一轮结果 · 暂无来信",
                    fontSize = 13.sp,
                    color = LiLinkColors.InkSecondary,
                )
                Spacer(Modifier.height(LiLinkSpacing.Md))
                LetterCard(state = state)
            }
        }

        item("history") { HistorySection(state = state) }
    }
}

@Composable
private fun ParticipationStrip(state: HomeUiState, onOpenProfile: () -> Unit) {
    val cycle = state.cycle
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(LiLinkColors.SurfaceMuted)
            .padding(horizontal = LiLinkSpacing.Lg, vertical = LiLinkSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_calendar),
            contentDescription = null,
            tint = LiLinkColors.InkSecondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(LiLinkSpacing.Sm))
        Column(Modifier.weight(1f)) {
            Text(
                text = when {
                    cycle == null -> "本周尚未开放报名"
                    cycle.optedIn -> "本周已报名"
                    else -> "本周尚未报名"
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = LiLinkColors.Ink,
            )
            Text(
                text = when {
                    cycle == null -> "每周二 21:00 公布结果"
                    cycle.optedIn -> "意向：${intentLabel(state.intent)} · 结果 ${shortDateTime(cycle.revealAt)}"
                    else -> "报名截止 ${cycle.deadline?.let { shortDateTime(it) } ?: "待定"}"
                },
                fontSize = 12.sp,
                color = LiLinkColors.InkSecondary,
            )
        }
        Text(
            text = "查看资料",
            fontSize = 12.sp,
            color = LiLinkColors.Brand,
            modifier = Modifier
                .clickable(onClick = onOpenProfile)
                .padding(4.dp),
        )
    }
}

@Composable
private fun LetterCard(state: HomeUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(LiLinkColors.Surface)
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
            .padding(LiLinkSpacing.Xl)
            .testTag("match-letter"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.matchPublished) {
            Text(
                text = "有一位同学，想认识你",
                fontFamily = FontFamily.Serif,
                fontSize = 22.sp,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.height(LiLinkSpacing.Sm))
            Text(
                text = "这封信会在 P3 阶段打开，届时可以看到对方的资料与联系方式。",
                fontSize = 13.sp,
                lineHeight = 22.sp,
                color = LiLinkColors.InkSecondary,
            )
            Spacer(Modifier.height(LiLinkSpacing.Lg))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                Image(
                    painter = painterResource(R.drawable.match_letter),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                Image(
                    painter = painterResource(R.drawable.match_letter),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(LiLinkSpacing.Lg))
            Text(
                text = "下一封来信，值得期待",
                fontFamily = FontFamily.Serif,
                fontSize = 20.sp,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "这里会保留最近一轮的结果；如果这一轮匹配成功，你会在这里看到对方写给你的内容。",
                fontSize = 13.sp,
                lineHeight = 22.sp,
                color = LiLinkColors.InkSecondary,
            )
        }
    }
}

@Composable
private fun HistorySection(state: HomeUiState) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "过往匹配记录",
                fontFamily = FontFamily.Serif,
                fontSize = 19.sp,
                color = LiLinkColors.Ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "最近 ${state.history.size} 轮",
                fontSize = 12.sp,
                color = LiLinkColors.InkMuted,
            )
        }
        Spacer(Modifier.height(LiLinkSpacing.Md))
        if (state.history.isEmpty()) {
            Text(
                text = "还没有往期记录，参加过一轮之后这里会保留最近的结果。",
                fontSize = 13.sp,
                lineHeight = 22.sp,
                color = LiLinkColors.InkMuted,
            )
        } else {
            state.history.forEach { round ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = round.codename,
                            fontSize = 14.sp,
                            color = LiLinkColors.Ink,
                        )
                        Text(
                            text = round.revealAt?.let { shortDateTime(it) } ?: "时间未知",
                            fontSize = 12.sp,
                            color = LiLinkColors.InkMuted,
                        )
                    }
                    Text(
                        text = if (round.matched) "已匹配" else "未匹配",
                        fontSize = 12.sp,
                        color = if (round.matched) LiLinkColors.Success else LiLinkColors.InkMuted,
                    )
                }
            }
        }
    }
}
