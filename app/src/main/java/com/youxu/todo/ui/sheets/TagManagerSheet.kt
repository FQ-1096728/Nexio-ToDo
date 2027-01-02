package com.youxu.todo.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.blurbottomsheet.BackdropHolder
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.youxu.todo.data.MAX_TAG_LENGTH
import com.youxu.todo.data.cleanTagName
import com.youxu.todo.ui.components.FieldLabel
import com.youxu.todo.ui.components.SelectableChip

/**
 * 「按标签查看」底部弹窗：
 * - 点选任意标签即可关闭弹窗并在「全部」页按该标签筛选；
 * - 长按任意标签（含预设标签）进入批量选择，确认后移除所选标签，
 *   移除时所有事项上的该标签也会一并清理。
 */
@Composable
fun TagManagerSheet(
    show: Boolean,
    tags: List<String>,
    selectedTag: String?,
    backdrop: GlassBackdrop,
    onDismissRequest: () -> Unit,
    onSelectTag: (String?) -> Unit,
    onAddTag: (String) -> Boolean,
    onDeleteTags: (List<String>) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var selecting by remember { mutableStateOf(false) }
    var deleteSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDelete by remember { mutableStateOf<Set<String>?>(null) }
    val activeSelection = remember(deleteSelection, tags) {
        deleteSelection.filter { it in tags }.toSet()
    }

    LaunchedEffect(show) {
        if (!show) {
            input = ""
            error = null
            selecting = false
            deleteSelection = emptySet()
            pendingDelete = null
        }
    }

    val addTag: () -> Unit = {
        val name = cleanTagName(input)
        when {
            name.isEmpty() -> error = "请输入标签名称"
            tags.any { it.equals(name, ignoreCase = true) } -> error = "标签已存在"
            !onAddTag(name) -> error = "标签添加失败，请重试"
            else -> {
                input = ""
                error = null
            }
        }
    }

    val holder = remember { BackdropHolder() }
    val scroll = rememberScrollState()

    BlurBottomSheet(
        show = show,
        title = "按标签查看",
        dimBackground = true,
        // 不再强制全程展开：默认停在内容自然高度（正好包住标签与新建卡片），上滑才展开到全高
        isAlwaysExpanded = false,
        onDismissRequest = onDismissRequest,
        onSheetContentBackdropCreated = { holder.value = it },
        liquidGlassBackdrop = backdrop,
        startAction = { SheetCloseAction(onClose = onDismissRequest, backdrop = backdrop) },
        contentRecordKey = listOf(
            tags, selectedTag, input, error, pendingDelete,
            selecting, deleteSelection, show,
        ),
        contentMustRecord = { scroll.isScrollInProgress },
    ) {
        // 高度按内容自适应（上限 440dp）：内容少时底部不留大片空白，标签很多时可在卡片内滚动
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 440.dp)
                .scrollEdge(state = scroll, behavior = null)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(top = 84.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EditorCard {
                FieldLabel(text = "选择标签筛选全部页")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelectableChip(
                        text = "全部标签",
                        selected = !selecting && selectedTag == null,
                        onClick = {
                            selecting = false
                            deleteSelection = emptySet()
                            onSelectTag(null)
                            onDismissRequest()
                        },
                    )
                    tags.forEach { tag ->
                        SelectableChip(
                            text = "#$tag",
                            selected = if (selecting) tag in activeSelection else selectedTag == tag,
                            onClick = {
                                if (selecting) {
                                    deleteSelection = if (tag in activeSelection) {
                                        activeSelection - tag
                                    } else {
                                        activeSelection + tag
                                    }
                                } else {
                                    onSelectTag(tag)
                                    onDismissRequest()
                                }
                            },
                            onLongClick = {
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
                            text = if (activeSelection.size == tags.size) "清空" else "全选",
                            onClick = {
                                deleteSelection = if (activeSelection.size == tags.size) {
                                    emptySet()
                                } else {
                                    tags.toSet()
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

            EditorCard {
                FieldLabel(text = "新建自定义标签")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = input,
                        onValueChange = { value ->
                            if (value.length <= MAX_TAG_LENGTH + 2) {
                                input = value
                                if (error != null) error = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                        insideMargin = DpSize(12.dp, 10.dp),
                        cornerRadius = 14.dp,
                        label = "标签名称（≤$MAX_TAG_LENGTH 字）",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        textStyle = NexioTheme.textStyles.body2,
                    )
                    FlatTextButton(
                        text = "添加",
                        onClick = addTag,
                        minWidth = 64.dp,
                        minHeight = 44.dp,
                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
                if (error != null) {
                    NexioText(
                        text = error.orEmpty(),
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.error,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                } else {
                    NexioText(
                        text = "共 ${tags.size} 个标签 · 长按可批量删除",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            Spacer(Modifier.size(4.dp))
        }
    }

    ConfirmDialog(
        show = pendingDelete != null,
        title = "删除所选标签？",
        summary = "选中的 ${pendingDelete?.size ?: 0} 个标签将从所有事项上移除，事项本身不受影响。",
        confirmText = "删除",
        backdrop = holder.value ?: backdrop,
        onDismissRequest = { pendingDelete = null },
        onConfirm = {
            val targets = pendingDelete.orEmpty().toList()
            pendingDelete = null
            selecting = false
            deleteSelection = emptySet()
            if (targets.isNotEmpty()) onDeleteTags(targets)
        },
    )
}
