package top.lilink.app.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import top.lilink.app.ui.components.keyboardPadding
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkCodeField
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkPasswordField
import top.lilink.app.ui.components.LiLinkTextButton
import top.lilink.app.ui.components.LiLinkTextField
import top.lilink.app.ui.components.LiLinkTopBar
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing

@Composable
fun ResetPasswordScreen(
    viewModel: ResetPasswordViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    // Opaque for the same reason as the register page: it slides in on top of login during a push.
    Column(modifier = Modifier.fillMaxSize().background(LiLinkColors.Canvas)) {
        LiLinkTopBar(title = "重置密码", onBack = onBack)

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
                text = if (state.step == 1) {
                    "输入注册邮箱，我们会发送一次性验证码。"
                } else {
                    "输入收到的验证码，并设置新密码。重置后你会在本机直接登录。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
            )
            Spacer(Modifier.height(LiLinkSpacing.Xl))

            if (state.step == 1) {
                LiLinkTextField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    label = "邮箱",
                    placeholder = "you@school.edu.cn",
                    enabled = !state.submitting,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.testTag("reset-email"),
                )
            } else {
                LiLinkCodeField(
                    value = state.code,
                    onValueChange = viewModel::onCodeChange,
                    enabled = !state.submitting,
                    modifier = Modifier.testTag("reset-code"),
                )
                Spacer(Modifier.height(LiLinkSpacing.Md))
                LiLinkTextButton(
                    text = if (state.resendInSeconds > 0) {
                        "${state.resendInSeconds} 秒后可重新获取"
                    } else {
                        "重新获取验证码"
                    },
                    onClick = viewModel::requestCode,
                    enabled = state.resendInSeconds == 0 && !state.submitting,
                )
                Spacer(Modifier.height(LiLinkSpacing.Lg))
                LiLinkPasswordField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = "新密码",
                    hint = "至少 8 位，需包含字母与数字",
                    enabled = !state.submitting,
                    modifier = Modifier.testTag("reset-password"),
                )
                Spacer(Modifier.height(LiLinkSpacing.Lg))
                LiLinkPasswordField(
                    value = state.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    label = "确认新密码",
                    enabled = !state.submitting,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.testTag("reset-password-confirm"),
                )
            }

            if (state.info != null) {
                Spacer(Modifier.height(LiLinkSpacing.Lg))
                LiLinkNotice(text = state.info!!, modifier = Modifier.testTag("reset-info"))
            }
            if (state.error != null) {
                Spacer(Modifier.height(LiLinkSpacing.Lg))
                LiLinkNotice(
                    text = state.error!!,
                    tone = NoticeTone.Danger,
                    modifier = Modifier.testTag("reset-error"),
                )
            }

            Spacer(Modifier.height(LiLinkSpacing.Xxl))
            LiLinkButton(
                text = if (state.step == 1) "获取验证码" else "重置并登录",
                onClick = {
                    if (state.step == 1) viewModel.requestCode() else viewModel.submit(onDone)
                },
                loading = state.submitting,
                enabled = !state.submitting,
                modifier = Modifier.testTag("reset-submit"),
            )

            if (state.step == 2) {
                Spacer(Modifier.height(LiLinkSpacing.Md))
                LiLinkTextButton(text = "换一个邮箱", onClick = viewModel::backToEmail)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
