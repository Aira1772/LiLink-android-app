package top.lilink.app.feature.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import top.lilink.app.R
import top.lilink.app.ui.theme.LiLinkColors

/** Background of the campaign card, matching the warm tint the web uses behind the illustration. */
private val CampaignBackground = Color(0xFFF1E9E3)

private data class Campaign(
    val label: String,
    val title: String,
    val action: String,
    val image: Int,
)

private val CAMPAIGNS = listOf(
    Campaign(
        label = "每周一次",
        title = "在校园里，认真遇见一个人",
        action = "了解如何匹配",
        image = R.drawable.campaign_campus,
    ),
    Campaign(
        label = "一对一",
        title = "不做滑动，只做认真介绍",
        action = "看看匹配流程",
        image = R.drawable.campaign_couple,
    ),
    Campaign(
        label = "傍晚的校园",
        title = "把心意交给同一个人",
        action = "阅读参与说明",
        image = R.drawable.campaign_evening,
    ),
)

/**
 * The home hero: a slow auto-advancing carousel of campaign cards, illustration bleeding off the
 * right edge. Tapping the card opens the participation guide, like the web's campaign link.
 */
@Composable
internal fun CampaignCarousel(
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { CAMPAIGNS.size })

    LaunchedEffect(pagerState) {
        while (true) {
            delay(5_000)
            if (pagerState.isScrollInProgress) continue
            pagerState.animateScrollToPage((pagerState.currentPage + 1) % CAMPAIGNS.size)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(CampaignBackground),
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val campaign = CAMPAIGNS[page]
            Box(Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(campaign.image),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .fillMaxWidth(0.5f),
                )
                // Fade the illustration into the card color so the copy never fights the artwork and
                // the picture's left edge never shows as a seam.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0f to CampaignBackground,
                                0.52f to CampaignBackground,
                                0.74f to CampaignBackground.copy(alpha = 0.55f),
                                1f to Color.Transparent,
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.72f)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = campaign.label,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                        color = LiLinkColors.BrandInk.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = campaign.title,
                        fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 19.sp,
                        lineHeight = 27.sp,
                        color = LiLinkColors.Ink,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = campaign.action,
                        fontSize = 12.sp,
                        color = LiLinkColors.Brand,
                        modifier = Modifier.clickable(onClick = onOpenGuide),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(CAMPAIGNS.size) { index ->
                val active = index == pagerState.currentPage
                val dotWidth by animateDpAsState(if (active) 18.dp else 6.dp, label = "dot")
                Box(
                    Modifier
                        .height(6.dp)
                        .width(dotWidth)
                        .clip(CircleShape)
                        .background(if (active) LiLinkColors.Brand else LiLinkColors.Ink.copy(alpha = 0.18f)),
                )
            }
        }
    }
}
