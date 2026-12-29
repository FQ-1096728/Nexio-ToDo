package com.youxu.todo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.icon.extended.SelectAll
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.youxu.todo.ui.sheets.ConfirmDialog
import com.youxu.todo.ui.theme.AppMotion
import com.youxu.todo.ui.theme.appShadow

/** 本页任务批量编辑状态：长按任务卡片进入，单击卡片 / 勾选框切换选中。 */
@Stable
class TaskBatchState {
    var active by mutableStateOf(false)
        private set
    private val selectedMap = mutableStateMapOf<String, Boolean>()

    val selectedIds: Set<String> get() = selectedMap.keys
    val count: Int get() = selectedMap.size

    fun isSelected(id: String): Boolean = selectedMap.containsKey(id)

    /** 长按进入批量编辑并选中该任务。 */
    fun enterWith(id: String) {
        selectedMap.clear()
        selectedMap[id] = true
        active = true
    }

    fun toggle(id: String) {
        if (selectedMap.containsKey(id)) selectedMap.remove(id) else selectedMap[id] = true
    }

    fun selectAll(ids: Collection<String>) {
        ids.forEach { selectedMap[it] = true }
    }

    fun clearSelection() = selectedMap.clear()

    fun retainAll(ids: Collection<String>) {
        val keep = ids.toSet()
        selectedMap.keys.filterNot { it in keep }.forEach { selectedMap.remove(it) }
    }

    fun exit() {
        active = false
        selectedMap.clear()
    }
}

@Composable
fun rememberTaskBatchState(): TaskBatchState = remember { TaskBatchState() }

/**
 * 本页任务批量编辑操作栏（悬浮在底部导航栏上方）：
 * - 四个操作按钮均为 NexioUI 玻璃图标按钮（SoftGlass 渲染，采样传入的玻璃底层）；
 * - 出现 / 退出使用 NexioUI 弹簧（AppMotion.springy / exit）驱动滑入淡入。
 */
@Composable
fun TaskBatchActionBar(
    state: TaskBatchState,
    allTaskIds: List<String>,
    backdrop: GlassBackdrop,
    onSetCompleted: (Set<String>) -> Unit,
    onDelete: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    var confirmDelete by remember { mutableStateOf(false) }
    val selectedIds = state.selectedIds
    val count = selectedIds.size
    val allSelected = allTaskIds.isNotEmpty() && allTaskIds.all { state.isSelected(it) }

    // 本页任务列表变化（删除 / 切换筛选）后自动剔除不存在的选中项
    LaunchedEffect(allTaskIds, state.active) {
        if (state.active) state.retainAll(allTaskIds)
    }

    AnimatedVisibility(
        visible = state.active,
        modifier = modifier,
        enter = slideInVertically(animationSpec = AppMotion.springy()) { it } +
            fadeIn(animationSpec = AppMotion.enter()),
        exit = slideOutVertically(animationSpec = AppMotion.exit()) { it } +
            fadeOut(animationSpec = AppMotion.exit()),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().appShadow(),
            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NexioText(
                    text = if (count > 0) "已选 $count 项" else "选择要批量编辑的任务",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BatchGlassAction(
                        icon = NexioIcons.Close,
                        label = "退出",
                        backdrop = backdrop,
                        onClick = { state.exit() },
                    )
                    BatchGlassAction(
                        icon = NexioIcons.SelectAll,
                        label = if (allSelected) "取消全选" else "全选",
                        backdrop = backdrop,
                        enabled = allTaskIds.isNotEmpty(),
                        onClick = {
                            if (allSelected) state.clearSelection() else state.selectAll(allTaskIds)
                        },
                    )
                    BatchGlassAction(
                        icon = NexioIcons.Ok,
                        label = "完成",
                        backdrop = backdrop,
                        enabled = count > 0,
                        onClick = { onSetCompleted(selectedIds) },
                    )
                    BatchGlassAction(
                        icon = NexioIcons.Delete,
                        label = "删除",
                        backdrop = backdrop,
                        enabled = count > 0,
                        iconTint = scheme.error,
                        onClick = { confirmDelete = true },
                    )
                }
            }
        }
    }

    ConfirmDialog(
        show = confirmDelete && state.active,
        title = "删除所选任务？",
        summary = "将删除 $count 项任务并取消相关提醒，无法恢复。",
        confirmText = "删除",
        backdrop = backdrop,
        onDismissRequest = { confirmDelete = false },
        onConfirm = {
            confirmDelete = false
            onDelete(selectedIds)
        },
    )
}

/** 批量操作栏中的单个动作：NexioUI 玻璃图标按钮 + 下方小字标签。 */
@Composable
private fun BatchGlassAction(
    icon: ImageVector,
    label: String,
    backdrop: GlassBackdrop,
    onClick: () -> Unit,
    enabled: Boolean = true,
    iconTint: Color = NexioTheme.colorScheme.onSurface,
) {
    val scheme = NexioTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            backdrop = backdrop,
            icon = icon,
            contentDescription = label,
            iconSize = 20.dp,
            buttonHeight = 44.dp,
            iconTint = if (enabled) iconTint else scheme.disabledOnSurface,
            enabled = enabled,
        )
        Spacer(Modifier.height(2.dp))
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote2,
            color = if (enabled) scheme.onSurfaceVariantSummary else scheme.disabledOnSurface,
            maxLines = 1,
        )
    }
}
