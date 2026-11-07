package top.lilink.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.lilink.app.data.auth.SchoolOption
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Searchable school list shared by registration and education verification. Both flows send the
 * same `schoolId`, so one dialog keeps the two pickers from drifting apart.
 */
@Composable
fun SchoolPickerDialog(
    schools: List<SchoolOption>,
    onDismiss: () -> Unit,
    onSelect: (SchoolOption) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, schools) {
        if (query.isBlank()) schools else schools.filter { it.name.contains(query.trim()) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // Without this the dialog picks up the tonal surface derived from the maroon primary and
        // reads pink against the cream app.
        containerColor = LiLinkColors.Surface,
        titleContentColor = LiLinkColors.Ink,
        textContentColor = LiLinkColors.InkSecondary,
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        title = { Text("选择学校") },
        text = {
            Column {
                LiLinkTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "搜索",
                    placeholder = "输入学校名称",
                )
                Spacer(Modifier.height(LiLinkSpacing.Md))
                if (filtered.isEmpty()) {
                    Text(
                        text = if (schools.isEmpty()) "加载中…" else "没有匹配的学校",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiLinkColors.InkMuted,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.id }) { school ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(school) }
                                    .padding(vertical = LiLinkSpacing.Md),
                            ) {
                                Text(
                                    text = school.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LiLinkColors.Ink,
                                )
                                if (school.description != null) {
                                    Text(
                                        text = school.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LiLinkColors.InkMuted,
                                    )
                                }
                            }
                            HorizontalDivider(color = LiLinkColors.Border)
                        }
                    }
                }
            }
        },
    )
}
