package com.youxu.todo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.icon.extended.Months
import com.haooz.nexioui.progressindicator.LinearProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Task
import com.youxu.todo.data.TaskStats
import com.youxu.todo.ui.theme.appShadow
import java.time.LocalDate

/**
 * 单次任务卡片：
 * - 单击：用 NexioUI [CardExpand]（高度弹簧 + 模糊淡入）展开 / 收起详情（完整备注、创建 / 截止时间、提醒方式与「编辑」按钮）；
 * - 长按：进入本页批量编辑并选中本卡片；批量模式下单击切换选中；
 * - 完成勾选框仍可直接切换完成状态。
 */
@Composable
fun TaskCard(
    task: Task,
    today: LocalDate,
    now: Long,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    batchMode: Boolean = false,
    batchSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onSelectToggle: (() -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    val overdue = TaskStats.isOverdue(task, today, now)
    val dueLabel = DateUtils.dueLabel(task.dueAt, task.hasTime, task.completed, today, now)
    val dueColor = when {
        task.completed -> scheme.onSurfaceVariantSummary
        overdue -> scheme.error
        TaskStats.isDueToday(task, today) -> scheme.primary
        else -> scheme.onSurfaceVariantSummary
    }
    val titleColor = if (task.completed) scheme.onSurfaceVariantSummary else scheme.onSurface

    Card(
        onClick = {
            if (batchMode) onSelectToggle?.invoke() else expanded = !expanded
        },
        onLongPress = onLongClick,
        modifier = modifier.fillMaxWidth().appShadow(),
        colors = CardDefaults.defaultColors(
            color = if (batchSelected) scheme.tertiaryContainer else scheme.surfaceContainer,
            contentColor = scheme.onSurfaceContainer,
        ),
        insideMargin = PaddingValues(start = 8.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            // 批量模式下左侧勾选框改为选择框，避免误触完成
            Checkbox(
                state = if (if (batchMode) batchSelected else task.completed) ToggleableState.On else ToggleableState.Off,
                onClick = if (batchMode) onSelectToggle else onToggle,
            )
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PriorityBadge(task.priority)
                    if (task.isLongTerm) {
                        TagChip(
                            text = if (task.completed) "已完成" else "长期",
                            color = scheme.primary,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (task.alarmEnabled && task.dueAt != null) {
                        TagChip(
                            text = when {
                                task.isLongTerm -> "截止提醒"
                                task.linkSystemAlarm -> "系统闹钟"
                                else -> "到点提醒"
                            },
                            color = if (task.completed) scheme.onSurfaceVariant else scheme.primary,
                            icon = NexioIcons.Alarm,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                NexioText(
                    text = task.title,
                    style = NexioTheme.textStyles.title4,
                    color = titleColor,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                // 收起态仅显示两行备注预览；展开后在详情区完整显示
                if (task.notes.isNotBlank() && !expanded) {
                    Spacer(Modifier.height(3.dp))
                    NexioText(
                        text = task.notes,
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (task.tags.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    TaskTagRow(tags = task.tags)
                }
                if (task.dueAt != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = NexioIcons.Alarm,
                            contentDescription = null,
                            tint = dueColor,
                            modifier = Modifier.size(13.dp),
                        )
                        NexioText(
                            text = dueLabel,
                            style = NexioTheme.textStyles.footnote1,
                            color = dueColor,
                            maxLines = 1,
                        )
                    }
                }
                // 详情展开：NexioUI CardExpand（高度弹簧 + 模糊淡入）
                CardExpand(visible = expanded && !batchMode) {
                    TaskDetailSection(task = task, dueLabel = dueLabel, onEdit = onEdit)
                }
            }
        }
    }
}

/** 任务详情区：完整备注、创建 / 截止 / 提醒信息与编辑按钮（CardExpand 内使用）。 */
@Composable
private fun TaskDetailSection(
    task: Task,
    dueLabel: String,
    onEdit: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = scheme.dividerLine)
        Spacer(Modifier.height(8.dp))
        if (task.notes.isNotBlank()) {
            NexioText(
                text = task.notes,
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        if (task.createdAt > 0L) {
            DetailInfoRow(label = "创建", value = DateUtils.formatDateTime(task.createdAt))
        }
        if (task.dueAt != null) {
            DetailInfoRow(
                label = "截止",
                value = if (task.hasTime) DateUtils.formatDateTime(task.dueAt) else DateUtils.formatDate(task.dueAt),
            )
            DetailInfoRow(label = "日程", value = dueLabel)
        }
        if (task.alarmEnabled && task.dueAt != null) {
            DetailInfoRow(
                label = "提醒",
                value = when {
                    task.isLongTerm -> "截止日提醒"
                    task.linkSystemAlarm -> "到点提醒 · 系统闹钟"
                    else -> "到点提醒"
                },
            )
        }
        if (task.isLongTerm) {
            DetailInfoRow(
                label = "里程碑",
                value = if (task.milestones.isEmpty()) "未拆解" else "${task.doneMilestones}/${task.milestones.size}",
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Button(
                onClick = onEdit,
                minHeight = 38.dp,
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Icon(
                    imageVector = NexioIcons.Edit,
                    contentDescription = null,
                    tint = LocalContentColor.current,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                NexioText(
                    text = "编辑",
                    style = NexioTheme.textStyles.body1,
                    color = LocalContentColor.current,
                )
            }
        }
    }
}

/** 详情中的一行「标签 + 值」。 */
@Composable
private fun DetailInfoRow(label: String, value: String) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            color = scheme.onSurfaceVariantSummary,
            modifier = Modifier.width(44.dp),
        )
        NexioText(
            text = value,
            style = NexioTheme.textStyles.footnote1,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * 长期目标卡片：
 * - 收起态：优先级、标题、标签、截止倒计时与进度条；
 * - 单击用 NexioUI [CardExpand] 展开详情：完整备注、创建 / 截止信息、可勾选的里程碑列表、编辑与完成按钮；
 * - 长按进入本页批量编辑并选中本卡片；批量模式下单击切换选中。
 */
@Composable
fun LongTermCard(
    task: Task,
    today: LocalDate,
    onToggleMilestone: (String) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleCompleted: (() -> Unit)? = null,
    batchMode: Boolean = false,
    batchSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onSelectToggle: (() -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    val overdue = task.dueAt != null && !task.completed && DateUtils.toLocalDate(task.dueAt).isBefore(today)
    val deadlineText = DateUtils.deadlineLabel(task.dueAt, today)
    val deadlineColor = when {
        task.completed -> scheme.onSurfaceVariantSummary
        overdue -> scheme.error
        else -> scheme.onSurfaceVariantSummary
    }
    val muted = scheme.onSurfaceVariantSummary

    Card(
        onClick = {
            if (batchMode) onSelectToggle?.invoke() else expanded = !expanded
        },
        onLongPress = onLongClick,
        modifier = modifier.fillMaxWidth().appShadow(),
        colors = CardDefaults.defaultColors(
            color = if (batchSelected) scheme.tertiaryContainer else scheme.surfaceContainer,
            contentColor = scheme.onSurfaceContainer,
        ),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (batchMode) {
                Checkbox(
                    state = if (batchSelected) ToggleableState.On else ToggleableState.Off,
                    onClick = onSelectToggle,
                )
            }
            PriorityBadge(task.priority)
            if (task.completed) {
                TagChip(text = "已完成", color = scheme.primary, icon = NexioIcons.Basic.Check)
            }
            Spacer(Modifier.weight(1f))
            if (task.alarmEnabled && task.dueAt != null) {
                TagChip(
                    text = "截止提醒",
                    color = if (task.completed) scheme.onSurfaceVariant else scheme.primary,
                    icon = NexioIcons.Alarm,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        NexioText(
            text = task.title,
            style = NexioTheme.textStyles.title4,
            color = if (task.completed) muted else scheme.onSurface,
            textDecoration = if (task.completed) TextDecoration.LineThrough else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (task.tags.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            TaskTagRow(tags = task.tags)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = NexioIcons.Months,
                contentDescription = null,
                tint = deadlineColor,
                modifier = Modifier.size(13.dp),
            )
            NexioText(
                text = deadlineText,
                style = NexioTheme.textStyles.footnote1,
                color = deadlineColor,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = if (task.milestones.isEmpty()) {
                    "尚未拆解里程碑"
                } else {
                    "${task.doneMilestones}/${task.milestones.size} 个里程碑"
                },
                style = NexioTheme.textStyles.footnote1,
                color = muted,
                modifier = Modifier.weight(1f),
            )
            NexioText(
                text = "${task.progressPercent}%",
                style = NexioTheme.textStyles.subtitle,
                color = if (task.completed) muted else scheme.primary,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = task.progress,
            modifier = Modifier.fillMaxWidth(),
            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                foregroundColor = if (task.completed) muted else scheme.primary,
                backgroundColor = scheme.secondaryContainer,
            ),
            height = 6.dp,
        )

        // 详情展开：NexioUI CardExpand
        CardExpand(visible = expanded && !batchMode) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = scheme.dividerLine)
                Spacer(Modifier.height(8.dp))
                if (task.notes.isNotBlank()) {
                    NexioText(
                        text = task.notes,
                        style = NexioTheme.textStyles.body2,
                        color = muted,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                if (task.createdAt > 0L) {
                    DetailInfoRow(label = "创建", value = DateUtils.formatDateTime(task.createdAt))
                }
                if (task.dueAt != null) {
                    DetailInfoRow(label = "截止", value = DateUtils.formatDate(task.dueAt))
                }
                if (task.alarmEnabled && task.dueAt != null) {
                    DetailInfoRow(label = "提醒", value = "截止日提醒")
                }
                if (task.milestones.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    task.milestones.forEach { milestone ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .continuousClip(12.dp)
                                .toggleable(
                                    value = milestone.done,
                                    role = Role.Checkbox,
                                    onValueChange = { onToggleMilestone(milestone.id) },
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                state = if (milestone.done) ToggleableState.On else ToggleableState.Off,
                                onClick = null,
                            )
                            Spacer(Modifier.width(6.dp))
                            NexioText(
                                text = milestone.title,
                                style = NexioTheme.textStyles.body2,
                                color = if (milestone.done) muted else scheme.onSurface,
                                textDecoration = if (milestone.done) TextDecoration.LineThrough else null,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f),
                        minHeight = 38.dp,
                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Icon(
                            imageVector = NexioIcons.Edit,
                            contentDescription = null,
                            tint = LocalContentColor.current,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        NexioText(
                            text = "编辑",
                            style = NexioTheme.textStyles.body1,
                            color = LocalContentColor.current,
                        )
                    }
                    if (onToggleCompleted != null) {
                        FlatTextButton(
                            text = if (task.completed) "恢复进行中" else "标记完成",
                            onClick = onToggleCompleted,
                            modifier = Modifier.weight(1f),
                            minHeight = 38.dp,
                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            colors = ButtonDefaults.textButtonColors(
                                textColor = if (task.completed) scheme.onSurface else scheme.primary,
                                alpha = 0.14f,
                            ),
                        )
                    }
                }
            }
        }
    }
}
