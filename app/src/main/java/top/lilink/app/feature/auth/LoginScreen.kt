package top.lilink.app.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import top.lilink.app.ui.components.keyboardPadding
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkPasswordField
import top.lilink.app.ui.components.LiLinkTextButton
import top.lilink.app.ui.components.LiLinkTextField
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onLoggedIn: () -> Unit,
    onRegister: () -> Unit,
    onForgotPassword: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    // Opaque so the page stays a solid layer while it drifts aside under a pushed page.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LiLinkColors.Canvas)
            .keyboardPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = LiLinkSizes.ScreenPadding),
    ) {
        Spacer(Modifier.height(48.dp))
        BrandMark()
        Spacer(Modifier.height(LiLinkSpacing.Xxxl))
        AuthHeader(title = "登录", subtitle = "用注册时使用的邮箱继续")
        Spacer(Modifier.height(LiLinkSpacing.Xxl))

        LiLinkTextField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            label = "邮箱",
            placeholder = "you@school.edu.cn",
            enabled = !state.submitting,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
            modifier = Modifier.testTag("login-email"),
        )
        Spacer(Modifier.height(LiLinkSpacing.Lg))

        LiLinkPasswordField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = "密码",
            enabled = !state.submitting,
            imeAction = ImeAction.Done,
            modifier = Modifier.testTag("login-password"),
        )

        if (state.error != null) {
            Spacer(Modifier.height(LiLinkSpacing.Lg))
            LiLinkNotice(text = state.error!!, tone = NoticeTone.Danger, modifier = Modifier.testTag("login-error"))
        }

        Spacer(Modifier.height(LiLinkSpacing.Xxl))
        LiLinkButton(
            text = if (state.retryInSeconds > 0) "${state.retryInSeconds} 秒后可重试" else "登录",
            onClick = { viewModel.submit(onLoggedIn) },
            loading = state.submitting,
            enabled = !state.submitting && state.retryInSeconds == 0,
            modifier = Modifier.testTag("login-submit"),
        )

        Spacer(Modifier.height(LiLinkSpacing.Md))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LiLinkTextButton(
                text = "忘记密码？",
                onClick = onForgotPassword,
                modifier = Modifier.testTag("login-forgot"),
            )
            LiLinkTextButton(
                text = "还没有账号？注册",
                onClick = onRegister,
                modifier = Modifier.testTag("login-register"),
            )
        }

        Spacer(Modifier.height(LiLinkSpacing.Xl))
        Text(
            text = "注册即表示你同意《服务条款》与《隐私政策》，并已知晓本服务仅面向在校学生。",
            style = MaterialTheme.typography.bodySmall,
            color = LiLinkColors.InkMuted,
        )
        Spacer(Modifier.height(32.dp))
    }
}
