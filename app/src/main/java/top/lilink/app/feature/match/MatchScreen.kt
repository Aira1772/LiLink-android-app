package top.lilink.app.feature.match

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.lilink.app.feature.home.HomeUiState
import top.lilink.app.feature.home.HomeViewModel
import top.lilink.app.feature.home.JoinIntentSheet
import top.lilink.app.feature.home.intentLabel
import top.lilink.app.feature.home.shortDateTime
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkError
import top.lilink.app.ui.components.LiLinkLoading
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * The match tab: this week's participation, last Tuesday's letter, and the recent history.
 *
 * Everything is rendered from the shared [HomeViewModel] — the same `/me/page-bootstrap/home`
 * answer that feeds the home tab, so the two screens can never disagree about the current round.
 * The letter itself is never cached (see `HomeSnapshot`), which is why a cold start shows the
 * pending card until the network answers.
 */
@Composable
internal fun MatchScreen(
    viewModel: HomeViewModel,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var sheetOpen by remember { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }
    var expandedCycleId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val current = viewModel.state.value
        if (current.matchPending || current.stale || current.error != null) viewModel.refresh()
    }

    if (state.loading && !state.hasContent) {
        LiLinkLoading(modifier, text = "正在读取匹配记录…")
        return
    }
    state.error?.takeIf { !state.hasContent }?.let { message ->
        LiLinkError(message = message, modifier = modifier, onRetry = viewModel::refresh)
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = LiLinkSizes.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg),
    ) {
        item {
            Spacer(Modifier.height(LiLinkSpacing.Sm))
            Text(text = "上一轮来信", fontSize = 12.sp, color = LiLinkColors.Brand)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "我的匹配",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontSize = 30.sp,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "每周二 21:00 揭晓，结果只在你这里可见。",
                fontSize = 13.sp,
                lineHeight = 21.sp,
                color = LiLinkColors.InkSecondary,
            )
        }

        item {
            ParticipationCard(
                state = state,
                onJoin = { sheetOpen = true },
                onOpenProfile = onOpenProfile,
            )
        }

        item {
            val match = state.match
            val counterpart = match?.counterpart(state.user?.id)
            when {
                state.matchPending -> MatchPendingCard(
                    refreshing = state.refreshing,
                    error = state.error,
                    onRetry = viewModel::refresh,
                )

                match != null && state.matchVisibility == "LIMITED" -> LimitedMatchCard(
                    match = match,
                    limitedReason = state.matchLimitedReason,
                    reportLabel = reportHandlingLabel(match.reportStatus),
                )

                match != null && counterpart != null -> LetterCard(
                    match = match,
                    counterpart = counterpart,
                    reportLabel = reportHandlingLabel(match.reportStatus),
                    onReport = { reportOpen = true },
                )

                else -> WelcomeCard(
                    title = welcomeTitle(state),
                    body = welcomeBody(state),
                )
            }
        }

        item { SectionLabel(text = "最近的相遇") }

        item {
            HistorySection(
                history = state.history,
                historyMatches = state.historyMatches,
                currentUserId = state.user?.id,
                expandedCycleId = expandedCycleId,
                onToggleExpanded = { id -> expandedCycleId = if (expandedCycleId == id) null else id },
            )
        }

        item { Spacer(Modifier.height(LiLinkSpacing.Xxl)) }
    }

    if (sheetOpen) {
        JoinIntentSheet(
            current = state.intent,
            submitting = state.joining,
            error = state.joinError,
            onDismiss = {
                sheetOpen = false
                viewModel.dismissJoinError()
            },
            onConfirm = { intent ->
                sheetOpen = false
                viewModel.join(intent)
            },
        )
    }

    if (reportOpen) {
        val matchId = state.match?.id
        ReportDialog(
            reporting = state.reporting,
            error = state.reportError,
            onSubmit = { reason, details ->
                if (matchId != null) {
                    reportOpen = false
                    viewModel.submitReport(matchId, reason, details)
                }
            },
            onDismiss = {
                reportOpen = false
                viewModel.dismissReportError()
            },
        )
    }
}

/**
 * This week's status. Copy and button order follow the web `ParticipationStrip`, with the extra
 * branch for a member who has not submitted the questionnaire yet.
 */
@Composable
private fun ParticipationCard(
    state: HomeUiState,
    onJoin: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val cycle = state.cycle
    val reveal = cycle?.let { shortDateTime(it.revealAt) }
    val editable = cycle != null && !state.cycleLocked && cycle.status == "OPEN"

    val (title, body) = when {
        cycle == null -> "本轮尚未开放" to "下一轮开放后，这里会出现报名入口。"
        cycle.optedIn -> "本轮已参与" to listOfNotNull(
            cycle.codename,
            reveal?.let { "$it 揭晓" },
            "意向：${intentLabel(state.intent)}",
        ).joinToString(" · ")
        !editable -> "本轮报名已截止" to listOfNotNull(
            reveal?.let { "$it 揭晓" },
            "每轮需重新确认参与，不会自动续报。",
        ).joinToString(" · ")
        state.questionnaireDoneAt == null -> "完善资料后参与本轮" to "提交匹配问卷后才能报名。"
        else -> "本轮尚未参与" to "每轮需重新确认参与，不会自动续报。"
    }

    SurfaceCard(modifier = Modifier.testTag("match-participation")) {
        Text(
            text = title,
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = 19.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(text = body, fontSize = 12.sp, lineHeight = 19.sp, color = LiLinkColors.InkSecondary)

        val cta = when {
            cycle == null -> null
            state.questionnaireDoneAt == null -> "完善资料" to onOpenProfile
            cycle.optedIn && editable -> "调整意向" to onJoin
            cycle.optedIn -> null
            !editable -> null
            else -> "确认参与本轮" to onJoin
        }

        if (cta != null) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            LiLinkButton(
                text = cta.first,
                onClick = cta.second,
                enabled = !state.joining,
                loading = state.joining,
                modifier = Modifier.testTag(
                    if (state.questionnaireDoneAt == null) "match-profile" else "match-join",
                ),
            )
        }

        state.joinError?.let {
            Spacer(Modifier.height(LiLinkSpacing.Sm))
            Text(text = it, fontSize = 12.sp, color = LiLinkColors.Danger)
        }
    }
}

/** Copy for the round without a letter, following the web's four branches. */
private fun welcomeTitle(state: HomeUiState): String {
    val last = state.lastRound
    return when {
        last == null -> "下一封来信，值得期待"
        last.participationStatus == "OPTED_OUT" -> "上一轮，你暂未参与"
        last.participationStatus == "OPTED_IN" && !last.matched -> "合拍的人，值得再等一等"
        else -> "下一封来信，值得期待"
    }
}

private fun welcomeBody(state: HomeUiState): String {
    val last = state.lastRound
    return when {
        last == null -> "报名本周匹配后，周二晚上会在这里收到结果。"
        last.participationStatus == "OPTED_OUT" -> "每一轮都需要重新确认参与。下一轮开放时记得报名。"
        last.participationStatus == "OPTED_IN" && !last.matched ->
            "这一轮没有找到足够合拍的人。我们会继续为你寻找，下一轮别忘了重新报名。"

        else -> "报名本周匹配后，周二晚上会在这里收到结果。"
    }
}
