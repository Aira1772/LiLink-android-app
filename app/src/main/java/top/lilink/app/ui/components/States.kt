package top.lilink.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

enum class NoticeTone { Info, Danger, Success }

/** Full-area placeholder while the first payload is in flight. */
@Composable
fun LiLinkLoading(
    modifier: Modifier = Modifier,
    text: String = "加载中…",
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(LiLinkSpacing.Xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md),
    ) {
        CircularProgressIndicator(
            strokeWidth = 2.dp,
            color = LiLinkColors.Brand,
            modifier = Modifier.padding(4.dp),
        )
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = LiLinkColors.InkMuted)
    }
}

@Composable
fun LiLinkEmpty(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = LiLinkSpacing.Xxxl, horizontal = LiLinkSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = LiLinkColors.Ink,
            textAlign = TextAlign.Center,
        )
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Box(Modifier.padding(top = LiLinkSpacing.Md)) { action() }
        }
    }
}

@Composable
fun LiLinkError(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = LiLinkSpacing.Xxl, horizontal = LiLinkSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = LiLinkColors.Danger,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            LiLinkTextButton(text = "重试", onClick = onRetry)
        }
    }
}

/** Inline status strip: form-level errors, offline banners, success confirmations. */
@Composable
fun LiLinkNotice(
    text: String,
    modifier: Modifier = Modifier,
    tone: NoticeTone = NoticeTone.Info,
) {
    val background = when (tone) {
        NoticeTone.Info -> LiLinkColors.SurfaceMuted
        NoticeTone.Danger -> LiLinkColors.DangerSoft
        NoticeTone.Success -> LiLinkColors.SuccessSoft
    }
    val foreground = when (tone) {
        NoticeTone.Info -> LiLinkColors.InkSecondary
        NoticeTone.Danger -> LiLinkColors.Danger
        NoticeTone.Success -> LiLinkColors.Success
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(background, RoundedCornerShape(LiLinkRadius.Field))
            .padding(horizontal = LiLinkSpacing.Lg, vertical = LiLinkSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = foreground)
    }
}

/**
 * Transient confirmation, one line, floating above the tab bar. Used for actions whose result is
 * otherwise invisible (opting in, withdrawing) so the card never has to grow a success banner.
 */
@Composable
fun LiLinkSnackbar(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(LiLinkRadius.Field),
            containerColor = LiLinkColors.Ink,
            contentColor = LiLinkColors.OnBrand,
            actionColor = LiLinkColors.BrandSoft,
            modifier = Modifier.padding(horizontal = LiLinkSpacing.Lg, vertical = LiLinkSpacing.Md),
        )
    }
}
