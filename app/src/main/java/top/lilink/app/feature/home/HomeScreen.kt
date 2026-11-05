package top.lilink.app.feature.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.delay
import top.lilink.app.core.reminder.RevealNotifier
import top.lilink.app.data.auth.AuthUser
import top.lilink.app.data.home.HomeCycle
import top.lilink.app.ui.components.LiLinkCard
import top.lilink.app.ui.components.LiLinkEmpty
import top.lilink.app.ui.components.LiLinkError
import top.lilink.app.ui.components.LiLinkLoading
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.components.LiLinkTextButton
import top.lilink.app.ui.components.LiLinkTopBar
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.components.SectionTitle
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * The first real screen: greeting, this week's cycle with a live countdown, and the reveal reminder.
 * It renders the cached snapshot immediately and refreshes underneath, so an offline cold start
 * shows last-known content with a "cached" banner instead of an error page.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onLoggedOut: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var notificationsAllowed by remember { mutableStateOf(RevealNotifier.canPost(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = granted
        if (granted) viewModel.armReminder()
    }

    // A 30-second tick keeps the countdown honest without waking anything up.
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LiLinkTopBar(
            title = "本周",
            actions = {
                LiLinkTextButton(
                    text = "刷新",
                    onClick = viewModel::refresh,
                    modifier = Modifier.testTag("home-refresh"),
                )
                LiLinkTextButton(
                    text = "退出",
                    onClick = { viewModel.logout(onLoggedOut) },
                    modifier = Modifier.testTag("home-logout"),
                )
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LiLinkSizes.ScreenPadding)
                .padding(top = LiLinkSpacing.Lg, bottom = LiLinkSpacing.Xxxl),
        ) {
            Text(
                text = "你好，${greetingName(state.user)}",
                style = MaterialTheme.typography.headlineMedium,
                color = LiLinkColors.Ink,
                modifier = Modifier.testTag("home-greeting"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Sm))
            Text(
                text = "每周二 21:00 揭晓本轮匹配",
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkSecondary,
            )
            Spacer(Modifier.height(LiLinkSpacing.Xl))

            when {
                state.loading && !state.hasContent -> {
                    LiLinkLoading(text = "正在获取本周匹配…")
                }

                else -> {
                    if (state.stale) {
                        LiLinkNotice(
                            text = "当前展示的是缓存内容，联网后会自动更新。",
                            tone = NoticeTone.Info,
                            modifier = Modifier.testTag("home-stale"),
                        )
                        Spacer(Modifier.height(LiLinkSpacing.Lg))
                    }

                    SectionTitle("本周匹配")
                    val cycle = state.cycle
                    if (cycle == null) {
                        LiLinkEmpty(
                            title = "本周还没有开启的匹配",
                            description = "报名开始后，这里会显示揭晓倒计时。",
                            modifier = Modifier.testTag("home-empty"),
                        )
                    } else {
                        CycleCard(
                            cycle = cycle,
                            now = now,
                            reminderAt = state.reminderAt,
                            notificationsAllowed = notificationsAllowed,
                            onArmReminder = {
                                if (!notificationsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.armReminder()
                                }
                            },
                        )
                    }

                    if (state.matchPublished) {
                        Spacer(Modifier.height(LiLinkSpacing.Lg))
                        LiLinkNotice(
                            text = "本轮结果已揭晓，匹配详情将在「匹配」页开放。",
                            tone = NoticeTone.Success,
                            modifier = Modifier.testTag("home-match"),
                        )
                    }

                    if (state.unreadCoupons > 0) {
                        Spacer(Modifier.height(LiLinkSpacing.Lg))
                        LiLinkNotice(
                            text = "你有 ${state.unreadCoupons} 张未查看的优惠券。",
                            tone = NoticeTone.Info,
                            modifier = Modifier.testTag("home-coupons"),
                        )
                    }

                    if (state.error != null && !state.hasContent) {
                        Spacer(Modifier.height(LiLinkSpacing.Lg))
                        LiLinkError(
                            message = state.error.orEmpty(),
                            onRetry = viewModel::refresh,
                            modifier = Modifier.testTag("home-error"),
                        )
                    }

                    state.syncedAt?.let { syncedAt ->
                        Spacer(Modifier.height(LiLinkSpacing.Xxl))
                        Text(
                            text = "上次同步：${shortDateTime(syncedAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LiLinkColors.InkMuted,
                            modifier = Modifier.testTag("home-synced"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleCard(
    cycle: HomeCycle,
    now: Long,
    reminderAt: Long?,
    notificationsAllowed: Boolean,
    onArmReminder: () -> Unit,
) {
    LiLinkCard(modifier = Modifier.testTag("home-cycle")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cycle.codename,
                    style = MaterialTheme.typography.titleLarge,
                    color = LiLinkColors.Ink,
                )
                Spacer(Modifier.height(LiLinkSpacing.Xs))
                Text(
                    text = cycleStatusLabel(cycle.status),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkSecondary,
                )
            }
            CycleTag(text = if (cycle.optedIn) "已报名" else "未报名", highlighted = cycle.optedIn)
        }

        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Text(
            text = countdownLabel(cycle.revealAt, now),
            style = MaterialTheme.typography.headlineMedium,
            color = LiLinkColors.Brand,
            modifier = Modifier.testTag("home-countdown"),
        )
        Spacer(Modifier.height(LiLinkSpacing.Sm))
        Text(
            text = "揭晓时间：${shortDateTime(cycle.revealAt)}",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkSecondary,
            modifier = Modifier.testTag("home-reveal-at"),
        )
        cycle.deadline?.let { deadline ->
            Spacer(Modifier.height(LiLinkSpacing.Xs))
            Text(
                text = "报名截止：${shortDateTime(deadline)}",
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
            )
        }

        if (cycle.optedIn && cycle.revealAt > now) {
            Spacer(Modifier.height(LiLinkSpacing.Xl))
            LiLinkSecondaryButton(
                text = if (reminderAt == null) "提醒我（提前 10 分钟）" else "已开启揭晓提醒",
                onClick = onArmReminder,
                modifier = Modifier.testTag("home-reminder"),
            )
            if (reminderAt != null) {
                Spacer(Modifier.height(LiLinkSpacing.Sm))
                Text(
                    text = "提醒时间：${shortDateTime(reminderAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.Success,
                    modifier = Modifier.testTag("home-reminder-status"),
                )
            }
            if (!notificationsAllowed) {
                Spacer(Modifier.height(LiLinkSpacing.Md))
                LiLinkNotice(
                    text = "系统通知未开启，揭晓提醒只在应用内可见。",
                    tone = NoticeTone.Info,
                    modifier = Modifier.testTag("home-reminder-permission"),
                )
            }
        }
    }
}

@Composable
private fun CycleTag(text: String, highlighted: Boolean) {
    Surface(
        color = if (highlighted) LiLinkColors.BrandSoft else LiLinkColors.SurfaceMuted,
        shape = RoundedCornerShape(LiLinkRadius.Pill),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(
                horizontal = LiLinkSpacing.Md,
                vertical = LiLinkSpacing.Xs,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlighted) LiLinkColors.BrandInk else LiLinkColors.InkMuted,
        )
    }
}

