package top.lilink.app.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.lilink.app.R
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Visual atoms for the profile editor. The web draws every group as a hairline card with a small
 * caps title; pickers are native selects there and become modal lists here, because a 111-item
 * wheel is easier to use than a dropdown on a phone.
 */

@Composable
fun ProfileCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(LiLinkColors.Surface)
            .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Card))
            .padding(LiLinkSpacing.Xl),
        content = content,
    )
}

@Composable
fun GroupTitle(text: String, hint: String? = null) {
    Text(
        text = text,
        fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
        fontSize = 17.sp,
        fontWeight = FontWeight.Medium,
        color = LiLinkColors.Ink,
    )
    if (hint != null) {
        Spacer(Modifier.height(2.dp))
        Text(text = hint, fontSize = 12.sp, lineHeight = 18.sp, color = LiLinkColors.InkSecondary)
    }
    Spacer(Modifier.height(LiLinkSpacing.Md))
}

@Composable
fun ProfileTabs(
    selected: ProfileTab,
    onSelect: (ProfileTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm),
    ) {
        ProfileTab.entries.forEach { tab ->
            val active = tab == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(LiLinkRadius.Pill))
                    .background(if (active) LiLinkColors.Brand else LiLinkColors.Surface)
                    .border(
                        width = 1.dp,
                        color = if (active) LiLinkColors.Brand else LiLinkColors.Border,
                        shape = RoundedCornerShape(LiLinkRadius.Pill),
                    )
                    .clickable { onSelect(tab) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tab.label,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = if (active) LiLinkColors.OnBrand else LiLinkColors.InkSecondary,
                )
            }
        }
    }
}

/** Multi- or single-select chip group; the selected state uses the brand tint, never a side bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceChips(
    options: List<String>,
    selected: List<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    labels: (String) -> String = { it },
    enabled: Boolean = true,
    limit: Int? = null,
    tagPrefix: String? = null,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(LiLinkSpacing.Sm),
    ) {
        options.forEachIndexed { index, option ->
            val active = option in selected
            val blocked = !active && limit != null && selected.size >= limit
            Box(
                modifier = Modifier
                    .then(if (tagPrefix != null) Modifier.testTag("$tagPrefix-$index") else Modifier)
                    .clip(RoundedCornerShape(LiLinkRadius.Pill))
                    .background(if (active) LiLinkColors.BrandTint else LiLinkColors.Surface)
                    .border(
                        width = 1.dp,
                        color = if (active) LiLinkColors.Brand else LiLinkColors.Border,
                        shape = RoundedCornerShape(LiLinkRadius.Pill),
                    )
                    .clickable(enabled = enabled && !blocked) { onToggle(option) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = labels(option),
                    fontSize = 13.sp,
                    color = when {
                        !enabled -> LiLinkColors.InkMuted
                        active -> LiLinkColors.BrandInk
                        blocked -> LiLinkColors.InkMuted
                        else -> LiLinkColors.InkSecondary
                    },
                )
            }
        }
    }
}

/** A tappable field that opens [PickerDialog]; used for every enum/number choice. */
@Composable
fun PickerField(
    label: String,
    value: String,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    suffix: String = "",
    tag: String? = null,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = LiLinkColors.InkSecondary,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Row(
            modifier = Modifier
                .then(if (tag != null) Modifier.testTag(tag) else Modifier)
                .fillMaxWidth()
                .clip(RoundedCornerShape(LiLinkRadius.Field))
                .background(if (enabled) LiLinkColors.Surface else LiLinkColors.SurfaceMuted)
                .border(1.dp, LiLinkColors.Border, RoundedCornerShape(LiLinkRadius.Field))
                // A locked (non-VIP) field still has to receive the tap: it is what opens the
                // upgrade dialog, so only the styling is muted here.
                .clickable(onClick = onClick)
                .padding(horizontal = LiLinkSpacing.Md, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value.ifBlank { placeholder } + if (value.isBlank()) "" else suffix,
                fontSize = 15.sp,
                color = if (value.isBlank()) LiLinkColors.InkMuted else LiLinkColors.Ink,
                // Three of these share a row on a 320dp phone; wrapping turned "1994 年" into two
                // lines and pushed every field below it out of line, so keep the value on one line.
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = LiLinkColors.InkMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun PickerDialog(
    title: String,
    options: List<String>,
    selected: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    labels: (String) -> String = { it },
) {
    val listState = rememberLazyListState()
    val initialIndex = remember(options, selected) {
        options.indexOf(selected).coerceAtLeast(0)
    }
    LaunchedEffect(initialIndex) {
        if (options.isNotEmpty()) listState.scrollToItem((initialIndex - 3).coerceAtLeast(0))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiLinkColors.Surface,
        shape = RoundedCornerShape(LiLinkRadius.Sheet),
        title = {
            Text(
                text = title,
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                fontSize = 19.sp,
                color = LiLinkColors.Ink,
            )
        },
        text = {
            LazyColumn(
                state = listState,
                modifier = Modifier.heightIn(max = 380.dp),
            ) {
                items(options, key = { it }) { option ->
                    val active = option == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LiLinkRadius.Field))
                            .background(if (active) LiLinkColors.BrandTint else Color.Transparent)
                            .clickable {
                                onPick(option)
                                onDismiss()
                            }
                            .padding(horizontal = LiLinkSpacing.Md, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = labels(option),
                            fontSize = 15.sp,
                            color = if (active) LiLinkColors.BrandInk else LiLinkColors.Ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (active) {
                            Text("已选", fontSize = 12.sp, color = LiLinkColors.Brand)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", style = MaterialTheme.typography.labelLarge, color = LiLinkColors.InkSecondary)
            }
        },
    )
}

/** Single-select row with a radio dot; the whole row is the target. */
@Composable
fun RadioOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tag: String? = null,
) {
    Row(
        modifier = modifier
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Field))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 5.dp else 1.5.dp,
                    color = when {
                        selected -> LiLinkColors.Brand
                        enabled -> LiLinkColors.Border
                        else -> LiLinkColors.Border
                    },
                    shape = CircleShape,
                ),
        )
        Spacer(Modifier.width(LiLinkSpacing.Md))
        Text(
            text = label,
            fontSize = 14.sp,
            color = if (enabled) LiLinkColors.Ink else LiLinkColors.InkMuted,
        )
    }
}

/** Multi-line field for the one-liner intro; the shared text field is single-line by design. */
@Composable
fun ProfileTextArea(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    hint: String? = null,
    maxLength: Int? = null,
    minLines: Int = 4,
    fieldTag: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                fontSize = 12.sp,
                color = LiLinkColors.InkSecondary,
                modifier = Modifier.weight(1f),
            )
            if (maxLength != null) {
                Text(
                    text = "${value.length} / $maxLength",
                    fontSize = 11.sp,
                    color = if (maxLength - value.length < 20) LiLinkColors.Warning else LiLinkColors.InkMuted,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = { raw -> onValueChange(if (maxLength != null) raw.take(maxLength) else raw) },
            minLines = minLines,
            maxLines = 8,
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = placeholder?.let {
                { Text(text = it, style = MaterialTheme.typography.bodyLarge, color = LiLinkColors.InkMuted) }
            },
            shape = RoundedCornerShape(LiLinkRadius.Field),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = LiLinkColors.Surface,
                unfocusedContainerColor = LiLinkColors.Surface,
                focusedIndicatorColor = LiLinkColors.Brand,
                unfocusedIndicatorColor = LiLinkColors.Border,
                cursorColor = LiLinkColors.Brand,
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Default,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fieldTag != null) Modifier.testTag(fieldTag) else Modifier),
        )
        val supporting = hint
        if (supporting != null) {
            Text(
                text = supporting,
                fontSize = 11.sp,
                color = LiLinkColors.InkMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
fun SaveStatusLine(status: SaveStatus, submitted: Boolean, error: String?, modifier: Modifier = Modifier) {
    val (text, tone) = when {
        error != null -> error to LiLinkColors.Danger
        status is SaveStatus.Failed -> status.message to LiLinkColors.Danger
        status is SaveStatus.Saving -> "正在保存…" to LiLinkColors.InkSecondary
        status is SaveStatus.Pending -> "有修改待保存…" to LiLinkColors.Warning
        status is SaveStatus.Saved && status.submitted -> "已提交 · 资料已保存" to LiLinkColors.Success
        status is SaveStatus.Saved -> "已保存草稿 · 补全后自动提交" to LiLinkColors.Success
        submitted -> "问卷已提交 · 资料已保存" to LiLinkColors.Success
        else -> "修改后自动保存" to LiLinkColors.InkMuted
    }
    Text(
        text = text,
        fontSize = 12.sp,
        color = tone,
        modifier = modifier.padding(horizontal = 2.dp),
    )
}

/**
 * Progress + submission state. Becomes the "you can now join" confirmation once every required
 * question and hard filter is filled in, matching the join gate on the home tab.
 */
@Composable
fun ProgressCard(
    answered: Int,
    total: Int,
    submitted: Boolean,
    complete: Boolean,
    modifier: Modifier = Modifier,
) {
    val headline = when {
        submitted -> "问卷已提交"
        complete -> "资料已填完，正在提交…"
        else -> "资料完成度 $answered / $total"
    }
    val body = when {
        submitted -> "本周可以报名匹配。之后随时回来修改，修改会在下一轮生效。"
        complete -> "正在为你提交，提交后就能报名本周匹配。"
        else -> "补全所有必填项后会自动提交；提交后才能报名本周匹配。"
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LiLinkRadius.Card))
            .background(if (submitted) LiLinkColors.SuccessSoft else LiLinkColors.BrandTint)
            .padding(LiLinkSpacing.Lg),
    ) {
        Text(
            text = headline,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = if (submitted) LiLinkColors.Success else LiLinkColors.BrandInk,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = if (submitted) LiLinkColors.Success else LiLinkColors.InkSecondary,
        )
        if (!submitted && total > 0) {
            Spacer(Modifier.height(LiLinkSpacing.Md))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(LiLinkRadius.Pill))
                    .background(LiLinkColors.Surface),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = answered.toFloat() / total)
                        .height(6.dp)
                        .clip(RoundedCornerShape(LiLinkRadius.Pill))
                        .background(LiLinkColors.Brand),
                )
            }
        }
    }
}

/** Small "VIP" marker used on the gated partner filters. */
@Composable
fun VipBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(LiLinkRadius.Pill),
        color = LiLinkColors.Gold.copy(alpha = 0.16f),
        modifier = modifier,
    ) {
        Text(
            text = "VIP",
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = LiLinkColors.Gold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun LockedHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        color = LiLinkColors.InkMuted,
        modifier = modifier.padding(top = 8.dp),
    )
}
