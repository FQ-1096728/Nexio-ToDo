package com.youxu.todo.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.haooz.softglass.backdrop.GlassBackdrop
import com.youxu.todo.data.MAX_TAG_LENGTH
import com.youxu.todo.ui.components.FieldLabel
import com.youxu.todo.ui.components.SelectableChip

/**
 * 任务 / 打卡编辑器里的标签选择卡片：
 * 上方为全部标签（含预设标签）的多选胶囊，长按任意标签进入批量选择，确认后从所有事项移除；
 * 下方为「自定义标签」输入框与添加按钮。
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
    backdrop: GlassBackdrop? = null,
    onDeleteTags: ((List<String>) -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    val canDelete = onDeleteTags != null
    var selecting by remember { mutableStateOf(false) }
    var deleteSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDelete by remember { mutableStateOf<Set<String>?>(null) }
    val activeSelection = remember(deleteSelection, availableTags) {
        deleteSelection.filter { it in availableTags }.toSet()
    }

    Box(modifier = modifier) {
        EditorCard {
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
                            selected = if (selecting) tag in activeSelection else tag in selectedTags,
                            onClick = {
                                if (selecting) {
                                    deleteSelection = if (tag in activeSelection) {
                                        activeSelection - tag
                                    } else {
                                        activeSelection + tag
                                    }
                                } else {
                                    onToggleTag(tag)
                                }
                            },
                            onLongClick = if (canDelete) {
                                {
                                    if (!selecting) {
                                        selecting = true
                                        deleteSelection = setOf(tag)
                                    } else {
                                        deleteSelection = if (tag in activeSelection) {
                                            activeSelection - tag
                                        } else {
                                            activeSelection + tag
                                        }
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
                if (selecting) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NexioText(
                            text = "已选 ${activeSelection.size} 个",
                            style = NexioTheme.textStyles.footnote1,
                            color = scheme.onSurfaceVariantSummary,
                            modifier = Modifier.weight(1f),
                        )
                        FlatTextButton(
                            text = "取消",
                            onClick = {
                                selecting = false
                                deleteSelection = emptySet()
                            },
                            minWidth = 48.dp,
                            minHeight = 36.dp,
                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        )
                        FlatTextButton(
                            text = if (activeSelection.size == availableTags.size) "清空" else "全选",
                            onClick = {
                                deleteSelection = if (activeSelection.size == availableTags.size) {
                                    emptySet()
                                } else {
                                    availableTags.toSet()
                                }
                            },
                            minWidth = 48.dp,
                            minHeight = 36.dp,
                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        )
                        FlatTextButton(
                            text = "删除${if (activeSelection.isEmpty()) "" else "(${activeSelection.size})"}",
                            onClick = { if (activeSelection.isNotEmpty()) pendingDelete = activeSelection },
                            enabled = activeSelection.isNotEmpty(),
                            minWidth = 48.dp,
                            minHeight = 36.dp,
                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            colors = ButtonDefaults.textButtonColors(textColor = scheme.error),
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
        ConfirmDialog(
            show = pendingDelete != null,
            title = "删除所选标签？",
            summary = "选中的 ${pendingDelete?.size ?: 0} 个标签将从所有事项上移除，事项本身不受影响。",
            confirmText = "删除",
            backdrop = backdrop,
            onDismissRequest = { pendingDelete = null },
            onConfirm = {
                val targets = pendingDelete.orEmpty().toList()
                pendingDelete = null
                selecting = false
                deleteSelection = emptySet()
                if (targets.isNotEmpty()) onDeleteTags?.invoke(targets)
            },
        )
    }
}
