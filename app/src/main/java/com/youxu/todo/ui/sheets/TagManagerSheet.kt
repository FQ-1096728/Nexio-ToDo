package com.youxu.todo.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.youxu.todo.data.MAX_TAG_LENGTH
import com.youxu.todo.data.PresetTags
import com.youxu.todo.data.cleanTagName
import com.youxu.todo.ui.components.FieldLabel
import com.youxu.todo.ui.components.SelectableChip

/**
 * 「按标签查看」底部弹窗：
 * - 点选任意标签即可关闭弹窗并在「全部」页按该标签筛选；
 * - 预设标签不可删除；自定义标签可通过右侧删除按钮确认后移除，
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
    onDeleteTag: (String) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(show) {
        if (!show) {
            input = ""
            error = null
            pendingDelete = null
        }
    }

    val addTag: () -> Unit = {
        val name = cleanTagName(input)
        when {
            name.isEmpty() -> error = "请输入标签名称"
            tags.any { it.equals(name, ignoreCase = true) } -> error = "标签「$name」已存在，可直接在上方选择"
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
        isAlwaysExpanded = true,
        onDismissRequest = onDismissRequest,
        onSheetContentBackdropCreated = { holder.value = it },
        liquidGlassBackdrop = backdrop,
        startAction = { SheetCloseAction(onClose = onDismissRequest, backdrop = backdrop) },
        contentRecordKey = listOf(tags, selectedTag, input, error, pendingDelete, show),
        contentMustRecord = { scroll.isScrollInProgress },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .scrollEdge(state = scroll, behavior = null)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(top = 88.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EditorCard {
                FieldLabel(text = "选择一个标签查看相关事项")
                NexioText(
                    text = "当前展示全部事项的标签视图。点击标签即可筛选「全部」页；预设标签不可删除，自定义标签删除后会从所有事项上移除。",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelectableChip(
                        text = "全部标签",
                        selected = selectedTag == null,
                        onClick = {
                            onSelectTag(null)
                            onDismissRequest()
                        },
                    )
                    tags.forEach { tag ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            SelectableChip(
                                text = "#$tag",
                                selected = selectedTag == tag,
                                onClick = {
                                    onSelectTag(tag)
                                    onDismissRequest()
                                },
                            )
                            if (tag !in PresetTags) {
                                FlatIconButton(
                                    onClick = { pendingDelete = tag },
                                    backgroundColor = scheme.secondaryContainer,
                                    modifier = Modifier.size(34.dp),
                                    minWidth = 34.dp,
                                    minHeight = 34.dp,
                                    content = {
                                        Icon(
                                            imageVector = NexioIcons.Delete,
                                            contentDescription = "删除自定义标签 $tag",
                                            tint = scheme.error,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                        }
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
                        label = "标签名称（最多 $MAX_TAG_LENGTH 字）",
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
                        text = "共 ${tags.size} 个标签：预设 ${PresetTags.size} 个，自定义 ${(tags.size - PresetTags.size).coerceAtLeast(0)} 个。",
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
        title = "删除自定义标签？",
        summary = "删除后，所有事项上的「#${pendingDelete.orEmpty()}」标签也会一并移除，事项本身不受影响。",
        confirmText = "删除",
        backdrop = holder.value ?: backdrop,
        onDismissRequest = { pendingDelete = null },
        onConfirm = {
            val target = pendingDelete
            pendingDelete = null
            if (target != null) onDeleteTag(target)
        },
    )
}
