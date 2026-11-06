package top.lilink.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.lilink.app.R
import top.lilink.app.data.auth.AuthUser
import top.lilink.app.ui.navigation.TabDestination
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * The drawer travels its whole width: it starts a panel-width to the left of the screen edge and
 * ends flush at x = 0. The previous one-quarter offset made the panel appear already on screen, so
 * the motion read as a pop instead of a slide.
 *
 * Opening uses an emphasized decelerate curve — fast off the mark, then a long settle. Closing runs
 * at a constant speed and is shorter still: once the user has dismissed the drawer there is nothing
 * to admire, so the panel just leaves, without the accelerate curve's slow start.
 */
private const val DrawerOpenMillis = 300
private const val DrawerCloseMillis = 180
private val DrawerOpenEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val DrawerCloseEasing = LinearEasing

/** The scrim follows the panel: it darkens while the panel arrives and clears as it leaves. */
private const val ScrimFadeInMillis = 260
private const val ScrimFadeOutMillis = 180

/**
 * The signed-in shell: a 60dp brand header with the account avatar, plus a slide-in drawer that
 * carries the three main tabs vertically. Tapping the "LiLink" word in the header opens the drawer;
 * tapping the avatar opens the user center. The drawer takes three quarters of the screen width and
 * the tabs stack in its top rows.
 */
@Composable
fun DashboardScaffold(
    user: AuthUser?,
    selected: TabDestination,
    onSelectTab: (TabDestination) -> Unit,
    onOpenUserCenter: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable (PaddingValues) -> Unit,
) {
    var drawerOpen by remember { mutableStateOf(false) }
    val screenWidth = rememberScreenWidth()
    val drawerWidth = (screenWidth * 0.75f).toInt()

    // Without this, the system back key closes the whole app while the drawer is up — the drawer is
    // an overlay the user expects to dismiss first.
    BackHandler(enabled = drawerOpen) {
        drawerOpen = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = LiLinkColors.Canvas,
            topBar = {
                AppHeader(
                    user = user,
                    onOpenDrawer = { drawerOpen = true },
                    onOpenUserCenter = onOpenUserCenter,
                    userCenterActive = selected == TabDestination.CENTER,
                )
            },
            // The tabs live in the drawer now, so the content spans the full screen.
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { LiLinkSnackbar(snackbarHostState) },
            // Every page scrolls, so insetting the viewport is enough: the last row can always be
            // scrolled clear of the navigation bar, which otherwise covers it on three-button
            // devices.
            content = { padding ->
                Box(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                    content(padding)
                }
            },
        )

        // Dim scrim; tapping it closes the drawer. It fades rather than appearing at full opacity,
        // and stays composed for the whole exit so the content does not brighten before the panel
        // has left.
        AnimatedVisibility(
            visible = drawerOpen,
            enter = fadeIn(tween(ScrimFadeInMillis, easing = LinearEasing)),
            exit = fadeOut(tween(ScrimFadeOutMillis, easing = LinearEasing)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LiLinkColors.Ink.copy(alpha = 0.4f))
                    .clickable { drawerOpen = false }
                    .testTag("drawer-scrim"),
            )
        }

        // The drawer slides its full width in and out. The lambda parameter is the measured panel
        // width in px, so `-it` parks the panel exactly one width off-screen at the start.
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally(
                animationSpec = tween(DrawerOpenMillis, easing = DrawerOpenEasing),
            ) { -it },
            exit = slideOutHorizontally(
                animationSpec = tween(DrawerCloseMillis, easing = DrawerCloseEasing),
            ) { -it },
        ) {
            DrawerPanel(
                selected = selected,
                widthDp = drawerWidth,
                onSelectTab = { tab ->
                    drawerOpen = false
                    onSelectTab(tab)
                },
            )
        }
    }
}

/** Full screen width in dp, so the drawer can take a fixed fraction of it. */
@Composable
private fun rememberScreenWidth(): Int {
    val context = LocalContext.current
    val metrics = context.resources.displayMetrics
    return remember(metrics.widthPixels, metrics.density) {
        (metrics.widthPixels / metrics.density).toInt()
    }
}

@Composable
private fun AppHeader(
    user: AuthUser?,
    onOpenDrawer: () -> Unit,
    onOpenUserCenter: () -> Unit,
    userCenterActive: Boolean,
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
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenDrawer)
                    .testTag("header-brand")
                    .padding(horizontal = 8.dp, vertical = 6.dp),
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
            }
            Spacer(Modifier.weight(1f))
            AccountAvatar(
                user = user,
                active = userCenterActive,
                onClick = onOpenUserCenter,
            )
        }
        HorizontalDivider(thickness = 1.dp, color = LiLinkColors.Border)
    }
}

/**
 * The avatar is the user-center entry now: the drawer carries only the three match-flow tabs, so the
 * account tab lives behind the face in the corner. A brand ring marks it while that tab is open,
 * because no drawer row is lit at that point. Password reset and logout moved to that page with it.
 */
@Composable
private fun AccountAvatar(
    user: AuthUser?,
    active: Boolean,
    onClick: () -> Unit,
) {
    val initial = remember(user) { avatarInitial(user) }

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(LiLinkColors.Coral, LiLinkColors.Accent),
                ),
            )
            .then(
                if (active) Modifier.border(2.dp, LiLinkColors.Brand, CircleShape) else Modifier,
            )
            .clickable(onClick = onClick)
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
}

/**
 * The slide-in panel: a header with the wordmark, then the three match-flow tabs stacked as
 * full-width rows. The user center is not here — the header avatar opens it. [widthDp] is the
 * caller's three-quarters-of-screen figure.
 */
@Composable
private fun DrawerPanel(
    selected: TabDestination,
    widthDp: Int,
    onSelectTab: (TabDestination) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(widthDp.dp)
            .background(LiLinkColors.Surface)
            .testTag("drawer"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(
                    start = LiLinkSpacing.Lg,
                    end = LiLinkSpacing.Lg,
                    top = LiLinkSpacing.Lg,
                ),
        ) {
            Text(
                text = "LiLink",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                color = LiLinkColors.Ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "校园里的，认真相遇",
                fontSize = 12.sp,
                color = LiLinkColors.InkMuted,
            )
            Spacer(Modifier.height(LiLinkSpacing.Lg))
            HorizontalDivider(thickness = 1.dp, color = LiLinkColors.Border)
            Spacer(Modifier.height(LiLinkSpacing.Lg))

            // The user center is not a row here: it opens from the avatar in the header.
            TabDestination.entries.filter { it.inDrawer }.forEach { tab ->
                DrawerTabRow(
                    tab = tab,
                    active = tab == selected,
                    onClick = { onSelectTab(tab) },
                )
            }
        }
    }
}

@Composable
private fun DrawerTabRow(
    tab: TabDestination,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) LiLinkColors.BrandTint else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag("drawer-tab-${tab.route}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = LiLinkSpacing.Lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(tab.icon),
                contentDescription = null,
                tint = if (active) LiLinkColors.Brand else LiLinkColors.InkMuted,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(LiLinkSpacing.Md))
            Text(
                text = tab.label,
                fontSize = 15.sp,
                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                color = if (active) LiLinkColors.Brand else LiLinkColors.Ink,
            )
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
