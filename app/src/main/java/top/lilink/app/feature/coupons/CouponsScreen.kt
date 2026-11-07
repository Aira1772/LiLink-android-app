package top.lilink.app.feature.coupons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.lilink.app.data.coupons.Coupon
import top.lilink.app.ui.components.LiLinkCard
import top.lilink.app.ui.components.LiLinkEmpty
import top.lilink.app.ui.components.LiLinkError
import top.lilink.app.ui.components.LiLinkLoading
import top.lilink.app.ui.components.LiLinkNotice
import top.lilink.app.ui.components.LiLinkSecondaryButton
import top.lilink.app.ui.components.LiLinkTopBar
import top.lilink.app.ui.components.NoticeTone
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Focused page (no tab bar), mirroring `/dashboard/coupons`: one overview request paints the
 * available and history partitions, and the code dialog is the only place a TOTP secret exists.
 */
@Composable
fun CouponsScreen(
    viewModel: CouponsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<Coupon?>(null) }

    // The badge clears once the list has been on screen for a moment; see CouponsViewModel.
    LaunchedEffect(state.available.size) {
        if (state.available.isNotEmpty()) viewModel.onListShown()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LiLinkColors.Canvas),
    ) {
        LiLinkTopBar(title = "我的优惠券", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = LiLinkSizes.ScreenPadding,
                end = LiLinkSizes.ScreenPadding,
                top = LiLinkSpacing.Xs,
                bottom = LiLinkSpacing.Xxxl,
            ),
            verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Lg),
        ) {
            item { Intro(onRefresh = viewModel::refresh, refreshing = state.refreshing) }

            when {
                state.loading -> item { LiLinkLoading(text = "加载中……") }
                state.error != null && !state.hasContent -> item {
                    LiLinkError(message = state.error!!, onRetry = viewModel::refresh)
                }
                else -> {
                    state.error?.let { message ->
                        item { LiLinkNotice(text = message, tone = NoticeTone.Danger) }
                    }

                    item {
                        PanelHead(
                            title = "可用优惠券",
                            description = "到店消费时，向商家出示下方核销码即可抵扣",
                            count = state.available.size,
                        )
                    }
                    if (state.available.isEmpty()) {
                        item {
                            LiLinkEmpty(
                                title = "暂无可用优惠券",
                                description = "完善资料并报名匹配周期后，系统会自动为你发放商家优惠。",
                            )
                        }
                    } else {
                        items(state.available, key = { it.id }) { coupon ->
                            CouponCard(coupon = coupon, onShowCode = { selected = coupon })
                        }
                    }
                    if (state.availableCursor != null) {
                        item {
                            LiLinkSecondaryButton(
                                text = "加载更多可用优惠券",
                                loading = state.loadingMoreAvailable,
                                onClick = { viewModel.loadMore("available") },
                            )
                        }
                    }

                    if (state.history.isNotEmpty()) {
                        item {
                            Spacer(Modifier.padding(top = LiLinkSpacing.Sm))
                            PanelHead(
                                title = "历史记录",
                                description = "已使用或过期的优惠券",
                                count = state.history.size,
                            )
                        }
                        items(state.history, key = { it.id }) { coupon ->
                            CouponCard(coupon = coupon, archived = true)
                        }
                        if (state.historyCursor != null) {
                            item {
                                LiLinkSecondaryButton(
                                    text = "加载更多历史优惠券",
                                    loading = state.loadingMoreHistory,
                                    onClick = { viewModel.loadMore("history") },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val coupon = selected
    if (coupon != null) {
        CouponCodeDialog(coupon = coupon, viewModel = viewModel, onClose = { selected = null })
    }
}

@Composable
private fun Intro(onRefresh: () -> Unit, refreshing: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md)) {
        Text(
            text = "商家优惠",
            style = MaterialTheme.typography.labelLarge,
            color = LiLinkColors.InkMuted,
        )
        Text(
            text = "向商家出示核销码即可使用",
            style = MaterialTheme.typography.bodyLarge,
            color = LiLinkColors.InkSecondary,
        )
        LiLinkSecondaryButton(
            text = if (refreshing) "正在更新…" else "刷新优惠券",
            loading = refreshing,
            onClick = onRefresh,
        )
    }
}

@Composable
private fun PanelHead(title: String, description: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleLarge, color = LiLinkColors.Ink)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = LiLinkColors.InkMuted,
                modifier = Modifier.padding(top = LiLinkSpacing.Xs),
            )
        }
        Text(
            text = "已显示 $count 张",
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkMuted,
        )
    }
}

@Composable
private fun CouponCard(coupon: Coupon, archived: Boolean = false, onShowCode: (() -> Unit)? = null) {
    val showBenefit = !archived && coupon.benefitText != null && coupon.benefitText != coupon.title
    LiLinkCard(
        modifier = if (onShowCode != null) {
            Modifier
                .testTag("coupon-${coupon.id}")
                .clickable(onClick = onShowCode)
        } else {
            Modifier.testTag("coupon-${coupon.id}")
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Md),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = coupon.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (archived) LiLinkColors.InkSecondary else LiLinkColors.Ink,
                )
                Text(
                    text = if (archived) {
                        coupon.merchantName
                    } else {
                        "${coupon.merchantName} · ${couponExpiryLabel(coupon.expiresAt)}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkMuted,
                    modifier = Modifier.padding(top = LiLinkSpacing.Xs),
                )
                if (showBenefit) {
                    Text(
                        text = coupon.benefitText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiLinkColors.InkSecondary,
                        modifier = Modifier.padding(top = LiLinkSpacing.Sm),
                    )
                }
            }
            StatusBadge(text = couponBadgeLabel(coupon), muted = archived)
        }
        if (onShowCode != null) {
            Spacer(Modifier.width(LiLinkSpacing.Md))
            Text(
                text = "查看核销码",
                style = MaterialTheme.typography.labelLarge,
                color = LiLinkColors.Brand,
                modifier = Modifier
                    .padding(top = LiLinkSpacing.Md)
                    .fillMaxWidth(),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun StatusBadge(text: String, muted: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
        color = if (muted) LiLinkColors.InkMuted else LiLinkColors.BrandInk,
        modifier = Modifier
            .background(
                color = if (muted) LiLinkColors.SurfaceMuted else LiLinkColors.BrandTint,
                shape = RoundedCornerShape(LiLinkRadius.Pill),
            )
            .padding(horizontal = LiLinkSpacing.Md, vertical = LiLinkSpacing.Xs),
    )
}
