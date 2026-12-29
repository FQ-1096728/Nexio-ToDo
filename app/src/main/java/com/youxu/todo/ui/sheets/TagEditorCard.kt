package com.youxu.todo.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.youxu.todo.data.MAX_TAG_LENGTH
import com.youxu.todo.ui.components.FieldLabel
import com.youxu.todo.ui.components.SelectableChip

/**
 * 任务 / 打卡编辑器里的标签选择卡片：
 * 上方为预设与自定义标签的多选胶囊，下方为「自定义标签」输入框与添加按钮。
 * 所有状态由调用方持有，便于把输入内容一并纳入底部弹窗的内容录制键。
 */
@Composable
fun TagEditorCard(
    selectedTags: List<String>,
    availableTags: List<String>,
    input: String,
    error: String?,
    onInputChange: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onAddTag: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "标签（可选，可多选）",
    chipSpacing: Dp = 8.dp,
) {
    val scheme = NexioTheme.colorScheme
    EditorCard(modifier = modifier) {
        FieldLabel(text = title)
        if (availableTags.isEmpty()) {
            NexioText(
                text = "暂无标签",
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(chipSpacing),
            ) {
                availableTags.forEach { tag ->
                    SelectableChip(
                        text = "#$tag",
                        selected = tag in selectedTags,
                        onClick = { onToggleTag(tag) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                value = input,
                onValueChange = { value ->
                    if (value.length <= MAX_TAG_LENGTH + 2) onInputChange(value)
                },
                modifier = Modifier.weight(1f),
                insideMargin = DpSize(12.dp, 10.dp),
                cornerRadius = 14.dp,
                label = "新建标签（≤$MAX_TAG_LENGTH 字）",
                useLabelAsPlaceholder = true,
                singleLine = true,
                textStyle = NexioTheme.textStyles.body2,
            )
            FlatTextButton(
                text = "添加",
                onClick = onAddTag,
                minWidth = 64.dp,
                minHeight = 44.dp,
                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }

        if (error != null) {
            NexioText(
                text = error,
                style = NexioTheme.textStyles.footnote1,
                color = scheme.error,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else {
            NexioText(
                text = if (selectedTags.isEmpty()) {
                    "未选择标签"
                } else {
                    "已选 ${selectedTags.size} 个：" + selectedTags.joinToString(" ") { "#$it" }
                },
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}
