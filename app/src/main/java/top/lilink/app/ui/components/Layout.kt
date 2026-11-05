package top.lilink.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSizes
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * The web system draws cards with a hairline border and no shadow (`--border`, `--radius-lg`);
 * Material elevation would look heavier than the brand, so keep elevation at 0.
 */
@Composable
fun LiLinkCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = RoundedCornerShape(LiLinkRadius.Card),
        colors = CardDefaults.cardColors(containerColor = LiLinkColors.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, LiLinkColors.Border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(LiLinkSpacing.Xl), content = content)
    }
}

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = LiLinkColors.Ink,
        modifier = modifier.padding(bottom = LiLinkSpacing.Md),
    )
}

/**
 * Screen header used by auth and focused pages: optional back affordance plus a serif title.
 * Rendered inside the status-bar inset so edge-to-edge content never slides under it.
 */
@Composable
fun LiLinkTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm),
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = LiLinkSpacing.Md, vertical = LiLinkSpacing.Sm),
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack) {
                Text(
                    text = "返回",
                    style = MaterialTheme.typography.labelLarge,
                    color = LiLinkColors.Brand,
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
            color = LiLinkColors.Ink,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/**
 * Standard auth/landing column: 20dp gutters, capped width so a tablet does not stretch forms
 * to an absurd line length (the web caps at 720px for the narrow container).
 */
@Composable
fun ScreenColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LiLinkSizes.ScreenPadding, vertical = LiLinkSpacing.Xl),
        content = content,
    )
}
