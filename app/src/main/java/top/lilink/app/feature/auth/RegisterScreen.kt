package top.lilink.app.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import top.lilink.app.core.WebLinks
import top.lilink.app.core.openExternal
import top.lilink.app.data.auth.SchoolOption
import top.lilink.app.ui.components.keyboardPadding
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkCodeField
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkPasswordField
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.components.LiLinkTextButton
import top.lilink.app.ui.components.LiLinkTextField
import top.lilink.app.ui.components.LiLinkTopBar
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing

@Composable
fun RegisterScreen(
    viewModel: RegisterViewModel,
    onRegistered: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var showSchoolPicker by remember { mutableStateOf(false) }

    // Opaque on purpose: the push animation slides this page over the login page, and a transparent
    // root would let the page underneath show through every gap between the fields.
    Column(modifier = Modifier.fillMaxSize().background(LiLinkColors.Canvas)) {
        LiLinkTopBar(title = "注册", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .keyboardPadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = LiLinkSizes.ScreenPadding),
        ) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Text(
                text = "使用学校邮箱注册，系统会自动完成教育认证。",
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
            )
            Spacer(Modifier.height(LiLinkSpacing.Xl))

            LiLinkTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = "学校邮箱",
                placeholder = "you@school.edu.cn",
                enabled = !state.submitting,
                keyboardType = KeyboardType.Email,
                modifier = Modifier.testTag("register-email"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Md))
            LiLinkSecondaryButton(
                text = when {
                    state.resendInSeconds > 0 -> "${state.resendInSeconds} 秒后可重新获取"
                    state.codeSent -> "重新获取验证码"
                    else -> "获取验证码"
                },
                onClick = viewModel::sendCode,
                enabled = !state.sendingCode && state.resendInSeconds == 0 && !state.submitting,
                loading = state.sendingCode,
                modifier = Modifier.testTag("register-send-code"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Lg))

            LiLinkCodeField(
                value = state.code,
                onValueChange = viewModel::onCodeChange,
                enabled = !state.submitting,
                modifier = Modifier.testTag("register-code"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Lg))

            LiLinkPasswordField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                label = "密码",
                hint = "至少 8 位，需包含字母与数字",
                enabled = !state.submitting,
                modifier = Modifier.testTag("register-password"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Lg))

            LiLinkPasswordField(
                value = state.confirmPassword,
                onValueChange = viewModel::onConfirmPasswordChange,
                label = "确认密码",
                enabled = !state.submitting,
                imeAction = ImeAction.Done,
                modifier = Modifier.testTag("register-password-confirm"),
            )

            if (state.requiresReferral) {
                Spacer(Modifier.height(LiLinkSpacing.Lg))
                LiLinkTextField(
                    value = state.referralCode,
                    onValueChange = viewModel::onReferralCodeChange,
                    label = "邀请码",
                    placeholder = "8 位邀请码",
                    hint = "该邮箱不在学校域名名单内，需要有效邀请码",
                    enabled = !state.submitting,
                )
                Spacer(Modifier.height(LiLinkSpacing.Lg))
                Text(
                    text = "学校",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkSecondary,
                    modifier = Modifier.padding(bottom = LiLinkSpacing.Sm),
                )
                LiLinkSecondaryButton(
                    text = state.selectedSchool?.name ?: "选择学校",
                    onClick = { showSchoolPicker = true },
                    enabled = !state.submitting,
                )
            }

            if (state.info != null) {
                Spacer(Modifier.height(LiLinkSpacing.Lg))
                LiLinkNotice(text = state.info!!, modifier = Modifier.testTag("register-info"))
            }
            if (state.error != null) {
                Spacer(Modifier.height(LiLinkSpacing.Lg))
                LiLinkNotice(
                    text = state.error!!,
                    tone = NoticeTone.Danger,
                    modifier = Modifier.testTag("register-error"),
                )
            }

            Spacer(Modifier.height(LiLinkSpacing.Xl))
            TermsRow(
                checked = state.acceptedTerms,
                onCheckedChange = viewModel::onTermsChange,
                onOpenUrl = { url -> openExternal(context, url) },
            )

            Spacer(Modifier.height(LiLinkSpacing.Xl))
            LiLinkButton(
                text = "注册并登录",
                onClick = { viewModel.submit(onRegistered) },
                loading = state.submitting,
                enabled = !state.submitting,
                modifier = Modifier.testTag("register-submit"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Md))
            LiLinkTextButton(text = "已有账号？返回登录", onClick = onBack)
            Spacer(Modifier.height(32.dp))
        }
    }

    if (showSchoolPicker) {
        SchoolPickerDialog(
            schools = state.schools,
            onDismiss = { showSchoolPicker = false },
            onSelect = { school ->
                viewModel.onSchoolSelected(school)
                showSchoolPicker = false
            },
        )
    }
}

@Composable
private fun TermsRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    Row(verticalAlignment = Alignment.Top) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag("register-terms"),
        )
        Column(modifier = Modifier.padding(top = 12.dp)) {
            Text(
                text = "我已阅读并同意",
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkSecondary,
            )
            Row {
                Text(
                    text = "《服务条款》",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.Brand,
                    modifier = Modifier.clickable { onOpenUrl(WebLinks.TERMS) },
                )
                Text(
                    text = "与",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkSecondary,
                )
                Text(
                    text = "《隐私政策》",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.Brand,
                    modifier = Modifier.clickable { onOpenUrl(WebLinks.PRIVACY) },
                )
            }
        }
    }
}

@Composable
private fun SchoolPickerDialog(
    schools: List<SchoolOption>,
    onDismiss: () -> Unit,
    onSelect: (SchoolOption) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, schools) {
        if (query.isBlank()) schools else schools.filter { it.name.contains(query.trim()) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        title = { Text("选择学校") },
        text = {
            Column {
                LiLinkTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "搜索",
                    placeholder = "输入学校名称",
                )
                Spacer(Modifier.height(LiLinkSpacing.Md))
                if (filtered.isEmpty()) {
                    Text(
                        text = if (schools.isEmpty()) "加载中…" else "没有匹配的学校",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiLinkColors.InkMuted,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.id }) { school ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(school) }
                                    .padding(vertical = LiLinkSpacing.Md),
                            ) {
                                Text(
                                    text = school.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LiLinkColors.Ink,
                                )
                                if (school.description != null) {
                                    Text(
                                        text = school.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LiLinkColors.InkMuted,
                                    )
                                }
                            }
                            HorizontalDivider(color = LiLinkColors.Border)
                        }
                    }
                }
            }
        },
    )
}
