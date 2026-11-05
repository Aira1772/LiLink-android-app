package top.lilink.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.lilink.app.data.auth.AuthUser
import top.lilink.app.data.auth.SessionRepository
import top.lilink.app.ui.components.LiLinkCard
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Placeholder for the P1 skeleton: proves the session survives navigation and gives QA a stable
 * target (email + logout) while the real home screen lands in P2.
 */
@Composable
fun HomePlaceholderScreen(
    session: SessionRepository,
    onLoggedOut: () -> Unit,
) {
    val user by session.user.collectAsState()
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = LiLinkSizes.ScreenPadding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "已登录",
            style = MaterialTheme.typography.headlineMedium,
            color = LiLinkColors.Ink,
        )
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        LiLinkCard {
            Text(
                text = user?.email ?: "（未获取到账号信息）",
                style = MaterialTheme.typography.bodyLarge,
                color = LiLinkColors.Ink,
                modifier = Modifier.testTag("home-email"),
            )
            Spacer(Modifier.height(LiLinkSpacing.Sm))
            Text(
                text = user?.displayName ?: "资料待完善",
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
            )
        }
        Spacer(Modifier.height(LiLinkSpacing.Lg))
        LiLinkNotice(
            text = "首页、匹配、资料将在后续阶段实现；当前版本用于验证登录与导航链路。",
            tone = NoticeTone.Info,
        )
        Spacer(Modifier.height(LiLinkSpacing.Xl))
        LiLinkSecondaryButton(
            text = "退出登录",
            onClick = {
                scope.launch {
                    session.logout()
                    onLoggedOut()
                }
            },
            modifier = Modifier.testTag("home-logout"),
        )
    }
}

private fun AuthUser.displayLabel(): String = displayName ?: email
