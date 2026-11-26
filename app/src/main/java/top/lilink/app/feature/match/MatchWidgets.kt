package top.lilink.app.feature.match

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import top.lilink.app.R
import top.lilink.app.data.home.HomeHistory
import top.lilink.app.data.home.MatchDetail
import top.lilink.app.data.home.MatchParticipant
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

/** Small all-caps-ish label above a card, e.g. 「上一轮结果 · 桂花轮」. */
@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = LiLinkColors.InkSecondary,
        modifier = modifier,
    )
}

@Composable
internal fun SurfaceCard(
    modifier: Modifier = Modifier,
    background: androidx.compose.ui.graphics.Color = LiLinkColors.Surface,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(background, RoundedCornerShape(LiLinkRadius.Card))
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
            .padding(LiLinkSpacing.Xl),
    ) {
        content()
    }
}

/**
 * The letter itself: who wrote it, four facts, and the one contact channel the server decided to
 * introduce. Everything here comes from `latestMatch.participants[]`; when the round is LIMITED the
 * server sends an empty list and this composable is never reached.
 */
@Composable
internal fun LetterCard(
    match: MatchDetail,
    counterpart: MatchParticipant,
    reportLabel: String?,
    onReport: () -> Unit,
) {
    val name = counterpart.displayName?.takeIf { it.isNotBlank() } ?: "TA"
    val contact = match.introducedAt?.let { counterpart.publicContact() }
    val clipboard = LocalClipboardManager.current
    var copied by remember(contact?.value) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LiLinkColors.Surface, RoundedCornerShape(LiLinkRadius.Card))
            .border(1.dp, LiLinkColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(LiLinkRadius.Card))
            .padding(LiLinkSpacing.Xl)
            .testTag("match-letter"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                    fontSize = 26.sp,
                    color = LiLinkColors.Ink,
                    modifier = Modifier.testTag("match-counterpart"),
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (counterpart.vipActive) Badge(text = "VIP", gold = true)
                    if (counterpart.educationVerified) Badge(text = "学历已认证", gold = false)
                }
            }
            Text(
                text = "A letter\nto you",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = LiLinkColors.InkMuted,
            )
        }

        Spacer(Modifier.height(LiLinkSpacing.Lg))
        HorizontalDivider(color = LiLinkColors.Border)
        Spacer(Modifier.height(LiLinkSpacing.Lg))

        Text(
            text = "嗨！我是$name。",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = counterpart.introLine?.takeIf { it.isNotBlank() } ?: "很高兴在这里认识你。",
            fontSize = 15.sp,
            lineHeight = 24.sp,
            color = LiLinkColors.InkSecondary,
            modifier = Modifier.testTag("match-intro"),
        )

        Spacer(Modifier.height(LiLinkSpacing.Xl))
        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg)) {
            Fact(label = "性别", value = counterpart.gender ?: "性别未填写", modifier = Modifier.weight(1f))
            Fact(label = "本轮意向", value = intentSubtitle(counterpart.weeklyIntent), modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(LiLinkSpacing.Md))
        Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg)) {
            Fact(label = "期待", value = partnerGendersLine(counterpart.partnerGenders), modifier = Modifier.weight(1f))
            Fact(label = "学校", value = counterpart.schoolName ?: "学校未填写", modifier = Modifier.weight(1f))
        }

        scoreLabel(match.score)?.let { label ->
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Text(text = label, fontSize = 12.sp, color = LiLinkColors.Gold)
        }

        Spacer(Modifier.height(LiLinkSpacing.Xl))
        HorizontalDivider(color = LiLinkColors.Border)
        Spacer(Modifier.height(LiLinkSpacing.Lg))

        Text(
            text = "联系方式",
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = 17.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(LiLinkSpacing.Sm))

        if (contact == null) {
            Text(
                text = if (match.introducedAt == null) "揭晓后才会公开对方的联系方式。" else "对方暂无可公开的联系方式。",
                fontSize = 13.sp,
                lineHeight = 21.sp,
                color = LiLinkColors.InkSecondary,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = contact.label,
                    fontSize = 12.sp,
                    color = LiLinkColors.InkMuted,
                )
                Spacer(Modifier.width(LiLinkSpacing.Sm))
                Text(
                    text = contact.value,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = LiLinkColors.Ink,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("match-contact"),
                )
            }
            Spacer(Modifier.height(LiLinkSpacing.Md))
            LiLinkSecondaryButton(
                text = if (copied) "已复制" else "复制${contact.label}",
                onClick = {
                    clipboard.setText(AnnotatedString(contact.value))
                    copied = true
                },
                modifier = Modifier.testTag("match-copy"),
            )
            Text(
                text = "介绍成功后才会展示，本轮结束后仍然可见。",
                fontSize = 11.sp,
                color = LiLinkColors.InkMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "请尊重彼此的交流意愿",
                fontSize = 11.sp,
                color = LiLinkColors.InkMuted,
                modifier = Modifier.weight(1f),
            )
            if (reportLabel != null) {
                Text(text = reportLabel, fontSize = 11.sp, color = LiLinkColors.InkMuted)
            } else {
                Text(
                    text = "举报",
                    fontSize = 11.sp,
                    color = LiLinkColors.InkSecondary,
                    modifier = Modifier
                        .testTag("match-report")
                        .clickable(onClick = onReport)
                        .padding(4.dp),
                )
            }
        }
    }
}

/** Shown instead of the letter when the server hid the counterpart (report / block / deactivation). */
@Composable
internal fun LimitedMatchCard(
    match: MatchDetail,
    limitedReason: String?,
    reportLabel: String?,
) {
    val body = when (limitedReason) {
        "ACCOUNT_DEACTIVATED" -> "对方已注销账号，不再展示相关资料与联系方式。"
        "REPORTED" -> "你已举报上一轮匹配对象，对方的可识别信息已被隐藏，系统已将该对象从你后续轮次中隔离。"
        else -> "你与上一轮匹配对象之间存在屏蔽关系，对方的可识别信息已被隐藏。"
    }
    SurfaceCard(modifier = Modifier.testTag("match-limited"), background = LiLinkColors.SurfaceMuted) {
        Text(
            text = "上一轮匹配已受限",
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = 22.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(text = "对方的可识别信息已隐藏", fontSize = 12.sp, color = LiLinkColors.InkMuted)
        Spacer(Modifier.height(LiLinkSpacing.Md))
        Text(text = body, fontSize = 13.sp, lineHeight = 22.sp, color = LiLinkColors.InkSecondary)
        scoreLabel(match.score)?.let { label ->
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Text(text = label, fontSize = 12.sp, color = LiLinkColors.InkMuted)
        }
        if (reportLabel != null) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Text(text = reportLabel, fontSize = 12.sp, color = LiLinkColors.InkSecondary)
        }
    }
}

/** The sealed envelope: the name is hidden until the user taps, mirroring the web's 拆信 step. */
@Composable
internal fun TeaserCard(
    counterpartName: String?,
    opening: Boolean,
    onOpen: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LiLinkColors.Surface, RoundedCornerShape(LiLinkRadius.Card))
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
            .clickable(enabled = !opening, onClick = onOpen)
            .padding(LiLinkSpacing.Xl)
            .testTag("match-teaser"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .background(LiLinkColors.SurfaceTinted, RoundedCornerShape(LiLinkRadius.Field)),
        ) {
            androidx.compose.foundation.Image(
                painter = painterResource(R.drawable.match_letter),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(150.dp),
            )
        }
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Text(
            text = "有一位同学，想认识你",
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = 21.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (counterpartName == null) {
                "这封信里有对方的资料与联系方式。"
            } else {
                "这封信里有对方的资料与联系方式。"
            },
            fontSize = 13.sp,
            lineHeight = 21.sp,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Text(
            text = if (opening) "正在打开…" else "拆开来信 →",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = LiLinkColors.Brand,
            modifier = Modifier.testTag("match-open"),
        )
    }
}

/** No letter this round: copy depends on whether the user took part and whether a match was found. */
@Composable
internal fun WelcomeCard(title: String, body: String) {
    SurfaceCard(modifier = Modifier.testTag("match-welcome")) {
        Text(
            text = title,
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = 21.sp,
            lineHeight = 29.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(text = body, fontSize = 13.sp, lineHeight = 22.sp, color = LiLinkColors.InkSecondary)
    }
}

/** A reveal exists but the details are not in memory yet (cold start / offline). */
@Composable
internal fun MatchPendingCard(refreshing: Boolean, error: String?, onRetry: () -> Unit) {
    SurfaceCard(modifier = Modifier.testTag("match-pending")) {
        Text(
            text = if (refreshing) "正在读取上一轮结果…" else "上一轮结果还没有加载出来",
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = 19.sp,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = error ?: "联网后会自动显示对方的资料与联系方式。",
            fontSize = 13.sp,
            lineHeight = 21.sp,
            color = if (error == null) LiLinkColors.InkSecondary else LiLinkColors.Danger,
        )
        if (!refreshing) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Text(
                text = "重新加载",
                fontSize = 13.sp,
                color = LiLinkColors.Brand,
                modifier = Modifier
                    .testTag("match-retry")
                    .clickable(onClick = onRetry)
                    .padding(vertical = 4.dp),
            )
        }
    }
}

private fun scoreLabel(score: Double?): String? =
    score?.let { "匹配度 ${it.coerceIn(0.0, 100.0).roundToInt()}%" }

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(text = label, fontSize = 11.sp, color = LiLinkColors.InkMuted)
        Spacer(Modifier.height(2.dp))
        Text(text = value, fontSize = 13.sp, lineHeight = 19.sp, color = LiLinkColors.Ink)
    }
}

@Composable
private fun Badge(text: String, gold: Boolean) {
    Text(
        text = text,
        fontSize = 10.sp,
        color = if (gold) LiLinkColors.BrandInk else LiLinkColors.InkSecondary,
        modifier = Modifier
            .background(
                if (gold) LiLinkColors.GoldSoft else LiLinkColors.SurfaceMuted,
                RoundedCornerShape(LiLinkRadius.Pill),
            )
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/**
 * Past rounds. Each row is a summary; a matched round can be expanded in place to show the
 * counterpart and their (already introduced) contact channel.
 */
@Composable
internal fun HistorySection(
    history: List<HomeHistory>,
    historyMatches: Map<String, MatchDetail>,
    currentUserId: String?,
    expandedCycleId: String?,
    onToggleExpanded: (String) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "过往匹配记录",
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontSize = 19.sp,
                color = LiLinkColors.Ink,
                modifier = Modifier.weight(1f),
            )
            Text(text = "最近 ${history.size} 轮", fontSize = 11.sp, color = LiLinkColors.InkMuted)
        }
        Spacer(Modifier.height(4.dp))
        Text(text = "留下每一次相遇的记录。", fontSize = 12.sp, color = LiLinkColors.InkMuted)

        if (history.isEmpty()) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Text(
                text = "暂无历史记录。等你参与并经过几轮揭晓后，这里会出现最近几次匹配。",
                fontSize = 13.sp,
                lineHeight = 21.sp,
                color = LiLinkColors.InkMuted,
            )
            return@Column
        }

        history.forEach { round ->
            val expanded = round.cycleId == expandedCycleId
            val detail = historyMatches[round.cycleId]
            HistoryRow(
                round = round,
                detail = detail,
                currentUserId = currentUserId,
                expanded = expanded,
                onToggle = { onToggleExpanded(round.cycleId) },
            )
        }
    }
}

@Composable
private fun HistoryRow(
    round: HomeHistory,
    detail: MatchDetail?,
    currentUserId: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val counterpart = detail?.counterpart(currentUserId)
    val contact = if (detail?.introducedAt != null) counterpart?.publicContact() else null
    val expandable = round.result == "MATCHED" && round.visibility != "LIMITED" && counterpart != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = LiLinkSpacing.Sm)
            .background(LiLinkColors.Surface, RoundedCornerShape(LiLinkRadius.Card))
            .border(
                width = 1.dp,
                color = if (expanded) LiLinkColors.Brand.copy(alpha = 0.35f) else LiLinkColors.Border,
                shape = RoundedCornerShape(LiLinkRadius.Card),
            )
            .then(if (expandable) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(LiLinkSpacing.Lg)
            .testTag("match-history-${round.cycleId}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = round.codename,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = LiLinkColors.Ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = historyResultLabel(round.result, round.visibility),
                fontSize = 11.sp,
                color = when {
                    round.result != "MATCHED" -> LiLinkColors.InkMuted
                    round.visibility == "LIMITED" -> LiLinkColors.InkMuted
                    else -> LiLinkColors.Success
                },
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = listOfNotNull(
                round.revealAt?.let { top.lilink.app.feature.home.shortDateTime(it) },
                if (round.result == "NOT_PARTICIPATED") "未参加" else "已参加",
            ).joinToString(" · "),
            fontSize = 11.sp,
            color = LiLinkColors.InkMuted,
        )

        historyDescription(round.result, round.visibility, round.limitedReason)?.let {
            Spacer(Modifier.height(6.dp))
            Text(text = it, fontSize = 12.sp, lineHeight = 20.sp, color = LiLinkColors.InkSecondary)
        }

        if (expanded && counterpart != null) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            HorizontalDivider(color = LiLinkColors.Border)
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = counterpart.displayName ?: "TA",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = LiLinkColors.Ink,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = counterpart.schoolName ?: "学校未填写",
                    fontSize = 12.sp,
                    color = LiLinkColors.InkMuted,
                    modifier = Modifier.weight(1f),
                )
                scoreLabel(detail?.score)?.let { label ->
                    Text(text = label, fontSize = 11.sp, color = LiLinkColors.Gold)
                }
            }
            counterpart.introLine?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(6.dp))
                Text(text = "对方介绍：$it", fontSize = 12.sp, lineHeight = 20.sp, color = LiLinkColors.InkSecondary)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (contact != null) {
                    "联系方式：${contact.label} ${contact.value}"
                } else {
                    "对方暂无可公开的联系方式。"
                },
                fontSize = 12.sp,
                lineHeight = 20.sp,
                color = LiLinkColors.InkSecondary,
            )
            reportHandlingLabel(detail.reportStatus)?.let {
                Spacer(Modifier.height(6.dp))
                Text(text = it, fontSize = 11.sp, color = LiLinkColors.InkMuted)
            }
        } else if (expandable) {
            Spacer(Modifier.height(6.dp))
            Text(text = "查看对方资料 →", fontSize = 12.sp, color = LiLinkColors.Brand)
        }
    }
}

/** Reason picker + optional details. Mirrors the web `ReportForm`. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ReportDialog(
    reporting: Boolean,
    error: String?,
    onSubmit: (reason: String, details: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by remember { mutableStateOf(REPORT_REASONS.first()) }
    var details by remember { mutableStateOf("") }
    val submit: () -> Unit = {
        if (!reporting) onSubmit(reason, details.trim().takeIf { it.length >= 2 })
    }

    AlertDialog(
        onDismissRequest = { if (!reporting) onDismiss() },
        title = { Text("举报本次匹配") },
        text = {
            Column(modifier = Modifier.semantics { testTagsAsResourceId = true }) {
                Text(
                    text = "举报后对方的可识别信息会被立即隐藏，我们会在审核后处理。",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = LiLinkColors.InkSecondary,
                )
                Spacer(Modifier.height(LiLinkSpacing.Md))
                REPORT_REASONS.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !reporting) { reason = option }
                            .padding(vertical = 7.dp)
                            .testTag("report-reason-$option"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .border(
                                    width = if (option == reason) 5.dp else 1.dp,
                                    color = if (option == reason) LiLinkColors.Brand else LiLinkColors.Border,
                                    shape = RoundedCornerShape(9.dp),
                                ),
                        )
                        Spacer(Modifier.width(LiLinkSpacing.Md))
                        Text(text = option, fontSize = 14.sp, color = LiLinkColors.Ink)
                    }
                }
                Spacer(Modifier.height(LiLinkSpacing.Sm))
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= REPORT_DETAILS_MAX_LENGTH) details = it },
                    placeholder = { Text("补充说明（可选）", fontSize = 13.sp) },
                    // The keyboard's action key submits: on Android 7–10 a floating dialog does not
                    // shrink for the IME, so 提交举报 can sit under the keyboard while typing.
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report-details"),
                )
                if (error != null) {
                    Spacer(Modifier.height(LiLinkSpacing.Sm))
                    Text(text = error, fontSize = 12.sp, color = LiLinkColors.Danger)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !reporting,
                onClick = { onSubmit(reason, details.trim().takeIf { it.length >= 2 }) },
                modifier = Modifier.testTag("report-submit"),
            ) {
                Text(text = if (reporting) "提交中…" else "提交举报", color = LiLinkColors.Brand)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !reporting) {
                Text("取消", color = LiLinkColors.InkSecondary)
            }
        },
        containerColor = LiLinkColors.Surface,
    )
}
