package top.lilink.app.feature.coupons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.lilink.app.core.WebLinks
import top.lilink.app.core.coupon.CouponTotp
import top.lilink.app.core.net.ApiException
import top.lilink.app.core.net.NetworkException
import top.lilink.app.core.net.inlineMessage
import top.lilink.app.data.coupons.Coupon
import top.lilink.app.data.coupons.CouponStatus
import top.lilink.app.ui.components.LiLinkButton
import top.lilink.app.ui.components.LiLinkLoading
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.components.LiLinkTextButton
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.components.QrCodeImage
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSpacing
import top.lilink.app.ui.theme.LocalAppFont

/**
 * Full-screen-ish modal that mints the TOTP token locally from the per-coupon secret and polls the
 * server for the redemption result. The secret never leaves memory: it is fetched when the dialog
 * opens and dropped when it closes.
 */
private sealed interface CodePhase {
    data object Loading : CodePhase
    data class Failure(val message: String) : CodePhase
    data object NotRedeemable : CodePhase
    data class Active(val code: String, val token: String, val seconds: Int) : CodePhase
    data object Redeemed : CodePhase
    data class Unusable(val expired: Boolean, val groupUsed: Boolean) : CodePhase
}

@Composable
fun CouponCodeDialog(coupon: Coupon, viewModel: CouponsViewModel, onClose: () -> Unit) {
    var phase by remember(coupon.id) { mutableStateOf<CodePhase>(CodePhase.Loading) }
    var pollNote by remember(coupon.id) { mutableStateOf<String?>(null) }
    var attempt by remember(coupon.id) { mutableIntStateOf(0) }
    val currentViewModel by rememberUpdatedState(viewModel)

    LaunchedEffect(coupon.id, attempt) {
        phase = CodePhase.Loading
        pollNote = null
        val secret = try {
            currentViewModel.redeemSecret(coupon.id)
        } catch (error: ApiException) {
            phase = when (error.status) {
                404 -> CodePhase.NotRedeemable
                401 -> CodePhase.Failure(SESSION_EXPIRED)
                else -> CodePhase.Failure(error.inlineMessage() ?: LOAD_FAILED)
            }
            return@LaunchedEffect
        } catch (error: NetworkException) {
            phase = CodePhase.Failure(error.message ?: LOAD_FAILED)
            return@LaunchedEffect
        }

        var failures = 0
        var nextPollAt = 0L
        while (isActive) {
            val now = System.currentTimeMillis()
            phase = CodePhase.Active(
                code = secret.code,
                token = CouponTotp.token(secret.secret, now),
                seconds = CouponTotp.secondsRemaining(now),
            )
            if (now >= nextPollAt) {
                nextPollAt = now + minOf(MAX_POLL_BACKOFF_MS, 2_500L shl failures)
                try {
                    val snapshot = currentViewModel.pollStatus(coupon.id)
                    failures = 0
                    pollNote = null
                    if (snapshot.status != CouponStatus.ISSUED) {
                        currentViewModel.applyStatus(coupon.id, snapshot)
                        phase = when (snapshot.status) {
                            CouponStatus.REDEEMED -> CodePhase.Redeemed
                            CouponStatus.EXPIRED -> CodePhase.Unusable(expired = true, groupUsed = false)
                            else -> CodePhase.Unusable(
                                expired = false,
                                groupUsed = snapshot.voidReason == GROUP_USED,
                            )
                        }
                        return@LaunchedEffect
                    }
                } catch (error: ApiException) {
                    if (error.status == 401) return@LaunchedEffect
                    if (error.status == 404) {
                        phase = CodePhase.NotRedeemable
                        return@LaunchedEffect
                    }
                    failures = (failures + 1).coerceAtMost(3)
                    pollNote = COUPON_POLL_RETRY_NOTE
                } catch (_: NetworkException) {
                    failures = (failures + 1).coerceAtMost(3)
                    pollNote = COUPON_POLL_RETRY_NOTE
                }
            }
            delay(1_000L)
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = LiLinkColors.Surface,
            modifier = Modifier
                .padding(horizontal = LiLinkSpacing.Xl)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(LiLinkSpacing.Xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md),
            ) {
                Text(
                    text = coupon.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = LiLinkColors.Ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = coupon.merchantName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkMuted,
                )

                when (val current = phase) {
                    CodePhase.Loading -> LiLinkLoading(text = "加载中……")

                    is CodePhase.Failure -> {
                        Text(
                            text = current.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiLinkColors.Danger,
                            textAlign = TextAlign.Center,
                        )
                        LiLinkButton(text = "重新加载核销码", onClick = { attempt++ })
                        LiLinkTextButton(text = "关闭", onClick = onClose)
                    }

                    CodePhase.NotRedeemable -> {
                        Text(
                            text = NOT_REDEEMABLE_HINT,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiLinkColors.InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                        LiLinkButton(text = "关闭", onClick = onClose)
                    }

                    is CodePhase.Active -> {
                        if (pollNote != null) {
                            LiLinkNotice(text = pollNote!!, tone = NoticeTone.Info)
                        }
                        QrCodeImage(
                            content = "${WebLinks.BASE}/r/${current.code}#t=${current.token}",
                            size = 200.dp,
                            modifier = Modifier.padding(top = LiLinkSpacing.Xs),
                        )
                        Text(
                            text = "核销码",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiLinkColors.InkMuted,
                        )
                        Text(
                            text = CouponTotp.redeemCode(current.code, current.token),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = LocalAppFont.current.codeFamily,
                                fontSize = 22.sp,
                                letterSpacing = 1.5.sp,
                            ),
                            color = LiLinkColors.Ink,
                            modifier = Modifier
                                .background(
                                    color = LiLinkColors.SurfaceMuted,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .padding(horizontal = LiLinkSpacing.Lg, vertical = LiLinkSpacing.Md),
                        )
                        Text(
                            text = "${current.seconds} 秒后刷新",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiLinkColors.Brand,
                        )
                        Text(
                            text = COUPON_CODE_HINT,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiLinkColors.InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                        LiLinkButton(text = "完成", onClick = onClose)
                    }

                    CodePhase.Redeemed -> {
                        Text(
                            text = "优惠券已核销。",
                            style = MaterialTheme.typography.bodyLarge,
                            color = LiLinkColors.Success,
                            textAlign = TextAlign.Center,
                        )
                        LiLinkButton(text = "完成", onClick = onClose)
                    }

                    is CodePhase.Unusable -> {
                        Text(
                            text = "⏰".takeIf { current.expired } ?: "🚫",
                            style = MaterialTheme.typography.displaySmall,
                        )
                        Text(
                            text = when {
                                current.expired -> "优惠券已过期"
                                current.groupUsed -> "已使用同组其他优惠"
                                else -> "优惠券已作废"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = LiLinkColors.Ink,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "该优惠券无法再使用，请关闭。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiLinkColors.InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                        LiLinkSecondaryButton(text = "关闭", onClick = onClose)
                    }
                }
            }
        }
    }
}

private const val MAX_POLL_BACKOFF_MS = 20_000L
private const val SESSION_EXPIRED = "登录状态已失效，请重新登录。"
private const val LOAD_FAILED = "核销码加载失败，请重试。"
