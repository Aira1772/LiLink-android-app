package top.lilink.app.feature.education

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkCard
import top.lilink.app.ui.components.LiLinkCodeField
import top.lilink.app.ui.components.LiLinkError
import top.lilink.app.ui.components.LiLinkLoading
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkTextButton
import top.lilink.app.ui.components.LiLinkTextField
import top.lilink.app.ui.components.LiLinkTopBar
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.components.SchoolPickerDialog
import top.lilink.app.ui.components.SectionTitle
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Education verification, mirroring the web dialog. Both methods are inline on one page instead of
 * a dialog stack: on a phone the form is already the topmost surface. The login email never changes.
 */
@Composable
fun EducationScreen(
    viewModel: EducationViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LiLinkColors.Canvas),
    ) {
        LiLinkTopBar(title = "教育认证", onBack = onBack)
        when {
            state.loading && state.status == null -> LiLinkLoading(
                modifier = Modifier.padding(top = LiLinkSpacing.Xxl),
                text = "正在读取认证状态…",
            )
            state.status == null -> LiLinkError(
                message = state.error ?: "认证状态加载失败，请重试。",
                onRetry = viewModel::load,
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(
                        start = LiLinkSpacing.Xl,
                        end = LiLinkSpacing.Xl,
                        top = LiLinkSpacing.Lg,
                        bottom = LiLinkSpacing.Xxxl,
                    ),
                verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg),
            ) {
                if (state.verified) {
                    VerifiedCard(state, onDone = onBack)
                } else {
                    IntroCard(state)
                    ModeSelector(state.mode, viewModel::selectMode)
                    when (state.mode) {
                        EducationMode.INVITE -> InviteForm(state, viewModel)
                        EducationMode.EMAIL -> EmailForm(state, viewModel)
                    }
                }
                state.notice?.let { LiLinkNotice(text = it, tone = NoticeTone.Success) }
                state.formError?.let { LiLinkNotice(text = it, tone = NoticeTone.Danger) }
            }
        }
    }

    if (state.pickerOpen) {
        SchoolPickerDialog(
            schools = state.schools,
            onDismiss = viewModel::dismissPicker,
            onSelect = viewModel::selectSchool,
        )
    }
}

@Composable
private fun VerifiedCard(state: EducationUiState, onDone: () -> Unit) {
    LiLinkCard {
        Text(
            text = "已通过教育认证",
            style = MaterialTheme.typography.titleLarge,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(LiLinkSpacing.Sm))
        Text(
            text = state.status?.schoolName?.let { "认证学校：$it" } ?: "认证学校：未记录",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(LiLinkSpacing.Xs))
        Text(
            text = "享有教育用户匹配优先权，原登录邮箱保持不变。",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
        )
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        LiLinkButton(text = "返回用户中心", onClick = onDone)
    }
}

@Composable
private fun IntroCard(state: EducationUiState) {
    LiLinkCard {
        Text(
            text = "认证教育身份，享有优先匹配",
            style = MaterialTheme.typography.titleLarge,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(LiLinkSpacing.Sm))
        Text(
            text = if (state.status?.schoolName != null) {
                "当前认证学校：${state.status.schoolName}"
            } else {
                "支持教育邮箱或邀请码认证"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(LiLinkSpacing.Xs))
        Text(
            text = "认证后成为教育用户，原登录邮箱保持不变。",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
        )
    }
}

@Composable
private fun ModeSelector(mode: EducationMode, onSelect: (EducationMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md)) {
        ModeChip("邀请码认证", selected = mode == EducationMode.INVITE) {
            onSelect(EducationMode.INVITE)
        }
        ModeChip("教育邮箱认证", selected = mode == EducationMode.EMAIL) {
            onSelect(EducationMode.EMAIL)
        }
    }
}

@Composable
private fun ModeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(LiLinkRadius.Pill),
        color = if (selected) LiLinkColors.Brand else LiLinkColors.Surface,
        border = if (selected) null else BorderStroke(1.dp, LiLinkColors.Border),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (selected) LiLinkColors.OnBrand else LiLinkColors.InkSecondary,
            modifier = Modifier.padding(horizontal = LiLinkSpacing.Lg, vertical = LiLinkSpacing.Sm),
        )
    }
}

@Composable
private fun InviteForm(state: EducationUiState, viewModel: EducationViewModel) {
    LiLinkCard {
        SectionTitle("使用邀请码认证")
        Spacer(Modifier.height(LiLinkSpacing.Md))
        LiLinkTextField(
            value = state.referralCode,
            onValueChange = viewModel::updateReferralCode,
            label = "邀请码",
            placeholder = "填写同学的邀请码",
            enabled = !state.submitting,
        )
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Text(
            text = "认证学校",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkSecondary,
        )
        Spacer(Modifier.height(LiLinkSpacing.Sm))
        Surface(
            shape = RoundedCornerShape(LiLinkRadius.Field),
            color = LiLinkColors.Surface,
            border = BorderStroke(1.dp, LiLinkColors.Border),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !state.submitting, onClick = viewModel::openPicker),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = LiLinkSpacing.Lg, vertical = LiLinkSpacing.Lg),
            ) {
                Text(
                    text = state.school?.name
                        ?: if (state.schoolsLoading) "正在加载学校…" else "请选择你的学校",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (state.school != null) LiLinkColors.Ink else LiLinkColors.InkMuted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "选择",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.Brand,
                )
            }
        }
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        LiLinkButton(
            text = "确认邀请码认证",
            onClick = viewModel::submitInvite,
            loading = state.submitting,
            enabled = !state.submitting,
        )
    }
}

@Composable
private fun EmailForm(state: EducationUiState, viewModel: EducationViewModel) {
    LiLinkCard {
        SectionTitle("认证教育邮箱")
        Spacer(Modifier.height(LiLinkSpacing.Md))
        LiLinkTextField(
            value = state.email,
            onValueChange = viewModel::updateEmail,
            label = "教育邮箱",
            placeholder = "you@school.edu.cn",
            hint = "使用合作高校邮箱验证，原来的登录邮箱不变。",
            enabled = !state.submitting,
            keyboardType = KeyboardType.Email,
        )
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        Row(verticalAlignment = Alignment.Bottom) {
            LiLinkCodeField(
                value = state.code,
                onValueChange = viewModel::updateCode,
                label = "认证验证码",
                enabled = !state.submitting,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            LiLinkTextButton(
                text = when {
                    state.sending -> "发送中…"
                    state.cooldown > 0 -> "${state.cooldown}s 后重发"
                    else -> "发送验证码"
                },
                onClick = viewModel::sendCode,
                enabled = !state.sending && state.cooldown == 0,
            )
        }
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        LiLinkButton(
            text = "完成教育邮箱认证",
            onClick = viewModel::submitEmail,
            loading = state.submitting,
            enabled = !state.submitting,
        )
    }
}
