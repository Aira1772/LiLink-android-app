package top.lilink.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.lilink.app.R
import top.lilink.app.data.auth.AuthUser
import top.lilink.app.ui.navigation.TabDestination
import top.lilink.app.ui.theme.LiLinkColors

/**
 * The signed-in shell: a 60dp brand header with the account menu and the four-tab bottom bar.
 *
 * Layout mirrors `apps/web/src/app/dashboard/_components/AppShell`, but sizes and colors use our own
 * tokens instead of copying the web's pixel values.
 */
@Composable
fun DashboardScaffold(
    user: AuthUser?,
    selected: TabDestination,
    onSelectTab: (TabDestination) -> Unit,
    onResetPassword: () -> Unit,
    onLogout: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = LiLinkColors.Canvas,
        topBar = {
            AppHeader(
                user = user,
                onResetPassword = onResetPassword,
                onLogout = onLogout,
            )
        },
        bottomBar = { AppTabBar(selected = selected, onSelectTab = onSelectTab) },
        // Bars own their insets, so the content padding must not add them a second time.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        content = content,
    )
}

@Composable
private fun AppHeader(
    user: AuthUser?,
    onResetPassword: () -> Unit,
    onLogout: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LiLinkColors.Canvas),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.brand_glyph),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(30.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "LiLink",
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontWeight = FontWeight.Medium,
                fontSize = 19.sp,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.weight(1f))
            AccountAvatar(user = user, onResetPassword = onResetPassword, onLogout = onLogout)
        }
        HorizontalDivider(thickness = 1.dp, color = LiLinkColors.Border)
    }
}

@Composable
private fun AccountAvatar(
    user: AuthUser?,
    onResetPassword: () -> Unit,
    onLogout: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val initial = remember(user) { avatarInitial(user) }

    Box {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(LiLinkColors.Coral, LiLinkColors.Accent),
                    ),
                )
                .clickable { menuOpen = true }
                .testTag("header-avatar"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                color = LiLinkColors.OnBrand,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
            )
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = LiLinkColors.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, LiLinkColors.Border),
            shadowElevation = 8.dp,
        ) {
            DropdownMenuItem(
                text = { Text("修改密码", fontSize = 14.sp, color = LiLinkColors.Ink) },
                onClick = {
                    menuOpen = false
                    onResetPassword()
                },
                modifier = Modifier.testTag("menu-reset-password"),
            )
            HorizontalDivider(thickness = 1.dp, color = LiLinkColors.Border)
            DropdownMenuItem(
                text = { Text("退出登录", fontSize = 14.sp, color = LiLinkColors.Ink) },
                onClick = {
                    menuOpen = false
                    onLogout()
                },
                modifier = Modifier.testTag("menu-logout"),
            )
        }
    }
}

@Composable
private fun AppTabBar(
    selected: TabDestination,
    onSelectTab: (TabDestination) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LiLinkColors.Surface)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 1.dp, color = LiLinkColors.Border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabDestination.entries.forEach { tab ->
                val active = tab == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelectTab(tab) }
                        .testTag("tab-${tab.route}"),
                    contentAlignment = Alignment.Center,
                ) {
                    // The pill hugs the icon and label (like the web), while the tap target stays the
                    // whole cell so a near-miss on the edge still switches tabs.
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) LiLinkColors.BrandTint else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painter = painterResource(tab.icon),
                            contentDescription = null,
                            tint = if (active) LiLinkColors.Brand else LiLinkColors.InkMuted,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            color = if (active) LiLinkColors.Brand else LiLinkColors.InkMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** First character of the display name, else of the email: the same fallback the web avatar uses. */
internal fun avatarInitial(user: AuthUser?): String {
    val source = user?.displayName?.takeIf { it.isNotBlank() } ?: user?.email.orEmpty()
    val char = source.trim().firstOrNull()
    return char?.uppercaseChar()?.toString() ?: "L"
}

@Composable
internal fun PreviewSurface(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(LiLinkColors.Canvas)) {
        MaterialTheme(content = content)
    }
}
