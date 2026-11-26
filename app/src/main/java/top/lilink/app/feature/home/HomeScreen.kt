package top.lilink.app.feature.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import top.lilink.app.data.home.HomeCycle
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkCard
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.components.LiLinkSkeletonBlock
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

/** The muted plum the web uses for the countdown numerals. */
private val CountdownInk = Color(0xFF89354F)

private data class GuideStep(val title: String, val caption: String)

private val GUIDE_STEPS = listOf(
    GuideStep("完成匹配资料", "填写基本信息与问卷，这是被匹配的前提。"),
    GuideStep("选择意向并报名", "在报名截止前选定本周意向，可以随时修改。"),
    GuideStep("查看匹配结果", "每周二 21:00 公布，结果只在你的账号里可见。"),
)

/**
 * Home tab, laid out like the web dashboard: greeting, campaign card, the current-cycle card with
 * status / countdown / actions, and the three-step participation guide.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenProfile: () -> Unit,
    onOpenMatch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showGuide by remember { mutableStateOf(false) }
    var showJoinSheet by remember { mutableStateOf(false) }
    var reminderDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.armReminder() else reminderDenied = true
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    Box(modifier.fillMaxSize()) {
        if (state.loading && !state.hasContent) {
            HomeSkeleton()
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
                item("greeting") { Greeting(state) }

                if (state.stale && state.error != null) {
                    item("stale") {
                        LiLinkNotice(
                            text = "当前展示的是缓存内容，联网后会自动更新。",
                            modifier = Modifier.testTag("home-stale"),
                        )
                    }
                }

                item("campaign") {
                    CampaignCarousel(onOpenGuide = { showGuide = true })
                }

                if (state.matchPublished) {
                    item("result") {
                        ResultBanner(
                            onOpenMatch = onOpenMatch,
                            limited = state.matchVisibility == "LIMITED",
                        )
                    }
                }

                item("cycle") {
                    CycleCard(
                        state = state,
                        now = now,
                        reminderDenied = reminderDenied,
                        onJoin = { showJoinSheet = true },
                        onOpenProfile = onOpenProfile,
                        onOpenMatch = onOpenMatch,
                        onRemind = {
                            val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.armReminder()
                            }
                        },
                    )
                }

                item("guide") {
                    GuideSection(activeStep = activeStep(state), onOpenGuide = { showGuide = true })
                }

                item("footer") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.syncedAt?.let { "上次同步：${shortDateTime(it)}" } ?: "尚未同步",
                            fontSize = 12.sp,
                            color = LiLinkColors.InkMuted,
                            modifier = Modifier.weight(1f).testTag("home-synced"),
                        )
                        Text(
                            text = if (state.refreshing) "同步中…" else "刷新",
                            fontSize = 12.sp,
                            color = LiLinkColors.Brand,
                            modifier = Modifier
                                .testTag("home-refresh")
                                .clickable(enabled = !state.refreshing) { viewModel.refresh() }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (showGuide) {
        GuideDialog(onDismiss = { showGuide = false })
    }

    if (showJoinSheet) {
        JoinIntentSheet(
            current = state.intent,
            submitting = state.joining,
            error = null,
            onDismiss = { showJoinSheet = false },
            onConfirm = { intent ->
                showJoinSheet = false
                viewModel.join(intent)
            },
        )
    }
}

@Composable
private fun Greeting(state: HomeUiState) {
    Column {
        Text(
            text = "你好，${greetingName(state.user)}",
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 26.sp,
            lineHeight = 34.sp,
            color = LiLinkColors.Ink,
            modifier = Modifier.testTag("home-greeting"),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "在这里报名每周匹配，查看参与状态和结果。",
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = LiLinkColors.InkSecondary,
        )
    }
}

@Composable
private fun CycleCard(
    state: HomeUiState,
    now: Long,
    reminderDenied: Boolean,
    onJoin: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenMatch: () -> Unit,
    onRemind: () -> Unit,
) {
    val cycle = state.cycle
    val parts = cycle?.let { countdownParts(it.revealAt, now) }
    val reminderAt = state.reminderAt

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(LiLinkColors.Surface)
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
            .padding(LiLinkSpacing.Xl)
            .testTag("home-cycle"),
    ) {
        Text(
            text = cycleStatusText(state),
            fontSize = 13.sp,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = cycleTitleText(state),
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 22.sp,
            lineHeight = 30.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = cycleDescriptionText(state),
            fontSize = 13.sp,
            lineHeight = 22.sp,
            color = LiLinkColors.InkSecondary,
        )

        if (cycle != null && parts != null) {
            Spacer(Modifier.height(LiLinkSpacing.Lg))
            Text(
                text = "距离匹配结果公布",
                fontSize = 12.sp,
                color = LiLinkColors.InkMuted,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.testTag("home-countdown"),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm),
            ) {
                CountdownUnit(parts.days, "天")
                CountdownUnit(parts.hours, "时")
                CountdownUnit(parts.minutes, "分")
                CountdownUnit(parts.seconds, "秒")
            }
            if (cycle.optedIn) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "本轮匹配成功后，结果公布时会向双方发送邮件。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = LiLinkColors.InkMuted,
                )
            }
        }

        if (state.joinError != null) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            LiLinkNotice(
                text = state.joinError,
                tone = NoticeTone.Danger,
                modifier = Modifier.testTag("home-join-error"),
            )
        }

        Spacer(Modifier.height(LiLinkSpacing.Xl))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                cycle == null -> Unit

                state.cycleLocked -> Unit

                // The server refuses intent changes until the questionnaire is submitted, so the
                // incomplete-profile branch has to come first — offering 「修改意向」 here would only
                // produce a rejection.
                state.questionnaireDoneAt == null -> LiLinkButton(
                    text = "去完成匹配资料",
                    onClick = onOpenProfile,
                    modifier = Modifier.weight(1f).testTag("home-open-profile"),
                )

                cycle.optedIn -> LiLinkButton(
                    text = if (state.joining) "提交中…" else "修改匹配意向",
                    onClick = onJoin,
                    enabled = !state.joining,
                    modifier = Modifier.weight(1f).testTag("home-join"),
                )

                else -> LiLinkButton(
                    text = if (state.joining) "提交中…" else "选择意向并报名",
                    onClick = onJoin,
                    enabled = !state.joining,
                    modifier = Modifier.weight(1f).testTag("home-join"),
                )
            }

            if (cycle == null || state.cycleLocked) {
                Text(
                    text = "结果公布后会在这里出现",
                    fontSize = 12.sp,
                    color = LiLinkColors.InkMuted,
                )
            }
        }

        if (cycle != null && cycle.optedIn && cycle.revealAt > now) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            val label = when {
                reminderDenied -> "提醒未开启：请在系统设置中允许通知"
                reminderAt != null -> "已开启揭晓提醒 · ${shortDateTime(reminderAt)}"
                else -> "开启揭晓提醒（提前 10 分钟，不含对方信息）"
            }
            Text(
                text = label,
                fontSize = 12.sp,
                color = when {
                    reminderDenied -> LiLinkColors.Danger
                    reminderAt != null -> LiLinkColors.Success
                    else -> LiLinkColors.Brand
                },
                modifier = Modifier
                    .testTag("home-reminder")
                    .clickable(enabled = reminderAt == null && !reminderDenied, onClick = onRemind)
                    .padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun CountdownUnit(value: Long, unit: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = value.toString().padStart(2, '0'),
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 26.sp,
            color = CountdownInk,
        )
        Text(
            text = unit,
            fontSize = 12.sp,
            color = CountdownInk.copy(alpha = 0.85f),
            modifier = Modifier.padding(start = 1.dp, bottom = 3.dp),
        )
    }
}

@Composable
private fun GuideSection(activeStep: Int, onOpenGuide: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "如何参加匹配",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 19.sp,
                color = LiLinkColors.Ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "参与说明 →",
                fontSize = 12.sp,
                color = LiLinkColors.Brand,
                modifier = Modifier
                    .testTag("home-guide-link")
                    .clickable(onClick = onOpenGuide)
                    .padding(4.dp),
            )
        }
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        GUIDE_STEPS.forEachIndexed { index, step ->
            StepRow(
                number = index + 1,
                step = step,
                active = index + 1 == activeStep,
                last = index == GUIDE_STEPS.lastIndex,
            )
        }
    }
}

@Composable
private fun StepRow(number: Int, step: GuideStep, active: Boolean, last: Boolean) {
    Row(Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (active) LiLinkColors.Brand else LiLinkColors.SurfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = number.toString(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (active) LiLinkColors.OnBrand else LiLinkColors.InkSecondary,
                )
            }
            if (!last) {
                Box(
                    Modifier
                        .width(1.dp)
                        .height(38.dp)
                        .background(LiLinkColors.Border),
                )
            }
        }
        Spacer(Modifier.width(LiLinkSpacing.Md))
        Column(Modifier.padding(bottom = if (last) 0.dp else 4.dp)) {
            Text(
                text = step.title,
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                color = if (active) LiLinkColors.Ink else LiLinkColors.InkSecondary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = step.caption,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = LiLinkColors.InkMuted,
            )
        }
    }
}

@Composable
private fun GuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiLinkColors.Surface,
        title = {
            Text(
                text = "如何参加匹配",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontSize = 20.sp,
                color = LiLinkColors.Ink,
            )
        },
        text = {
            Column {
                Text(
                    text = "完成这三步，就能参与本周匹配：",
                    fontSize = 13.sp,
                    color = LiLinkColors.InkSecondary,
                )
                Spacer(Modifier.height(LiLinkSpacing.Md))
                GUIDE_STEPS.forEachIndexed { index, step ->
                    Text(
                        text = "${index + 1}. ${step.title} —— ${step.caption}",
                        fontSize = 13.sp,
                        lineHeight = 21.sp,
                        color = LiLinkColors.InkSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(4.dp))
                LiLinkNotice(
                    text = "进入匹配锁定期前，可以更换意向或取消报名；本轮也可能暂未匹配到合适的同学。",
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("guide-dismiss")) {
                Text("我知道了", color = LiLinkColors.Brand)
            }
        },
    )
}

/**
 * Reveal banner, shown above the cycle card. The card below keeps describing this week's sign-up, so
 * a member who already received last week's letter still sees whether they need to opt in again.
 */
@Composable
private fun ResultBanner(onOpenMatch: () -> Unit, limited: Boolean) {
    LiLinkCard(modifier = Modifier.testTag("home-result")) {
        Text(
            text = "结果已公布",
            fontSize = 11.sp,
            color = LiLinkColors.Brand,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (limited) "上一轮匹配已受限" else "上一轮的来信已经揭晓",
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 20.sp,
            lineHeight = 28.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (limited) {
                "对方的可识别信息已隐藏，可到「我的匹配」查看说明。"
            } else {
                "对方给你写了一封信，去「我的匹配」拆开看看。"
            },
            fontSize = 13.sp,
            lineHeight = 21.sp,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        LiLinkSecondaryButton(
            text = "查看匹配结果",
            onClick = onOpenMatch,
            modifier = Modifier.testTag("home-open-match"),
        )
    }
}

/** Which of the three guide steps the user is currently on. */
private fun activeStep(state: HomeUiState): Int = when {
    state.cycle?.optedIn == true -> 3
    state.questionnaireDoneAt == null -> 1
    else -> 2
}

private fun cycleStatusText(state: HomeUiState): String {
    val cycle = state.cycle
    return when {
        cycle == null -> "报名未开放"
        cycle.optedIn -> "报名成功"
        state.cycleLocked -> "报名未开放"
        else -> "尚未报名"
    }
}

private fun cycleTitleText(state: HomeUiState): String {
    val cycle = state.cycle
    return when {
        cycle == null -> "当前暂无开放的匹配"
        cycle.optedIn -> "你已报名本轮匹配"
        state.cycleLocked -> "本轮报名已截止"
        state.questionnaireDoneAt == null -> "先完成资料，再报名匹配"
        else -> "选择意向，报名本轮匹配"
    }
}

private fun cycleDescriptionText(state: HomeUiState): String {
    val cycle = state.cycle
    return when {
        cycle == null -> "每周二晚公布结果，下一轮开启后这里会出现报名入口。"
        cycle.optedIn -> {
            val intent = intentLabel(state.intent)
            "本轮代号 ${cycle.codename}，结果将在 ${shortDateTime(cycle.revealAt)} 公布。你的匹配意向：$intent"
        }
        state.cycleLocked -> "报名已经截止，结果将在 ${shortDateTime(cycle.revealAt)} 公布。"
        state.questionnaireDoneAt == null -> "完成匹配资料并提交问卷后，就可以选择意向并报名本轮匹配。"
        else -> buildString {
            append("本轮代号 ${cycle.codename}")
            cycle.deadline?.let { append("，报名截止 ${shortDateTime(it)}") }
            append("，结果将在 ${shortDateTime(cycle.revealAt)} 公布。")
        }
    }
}

/**
 * First paint only. A returning user keeps a snapshot on disk (§3.3), so this is the fresh-install
 * state, not a loading spinner for every refresh: the blocks trace the greeting, the campaign strip
 * and the cycle card so the real content lands in the same place.
 */
@Composable
private fun HomeSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = LiLinkSpacing.Xl, vertical = LiLinkSpacing.Lg)
            .testTag("home-skeleton"),
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg),
    ) {
        LiLinkSkeletonBlock(
            modifier = Modifier.fillMaxWidth(0.55f),
            height = 26.dp,
            radius = LiLinkRadius.Field,
        )
        LiLinkSkeletonBlock(modifier = Modifier.fillMaxWidth(0.38f), height = 14.dp)
        LiLinkSkeletonBlock(modifier = Modifier.fillMaxWidth(), height = 150.dp, radius = LiLinkRadius.Card)
        LiLinkSkeletonBlock(modifier = Modifier.fillMaxWidth(), height = 210.dp, radius = LiLinkRadius.Card)
        LiLinkSkeletonBlock(modifier = Modifier.fillMaxWidth(), height = 96.dp, radius = LiLinkRadius.Card)
    }
}
