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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Months
import com.haooz.nexioui.progressindicator.LinearProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Task
import com.youxu.todo.data.TaskStats
import java.time.LocalDate

/** 单次任务卡片：优先级徽标、到点提醒 / 系统闹钟标记、截止时间与备注。 */
@Composable
fun TaskCard(
    task: Task,
    today: LocalDate,
    now: Long,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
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
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(start = 8.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Checkbox(
                state = if (task.completed) ToggleableState.On else ToggleableState.Off,
                onClick = onToggle,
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
                if (task.notes.isNotBlank()) {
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
            }
        }
    }
}

/** 长期目标卡片：截止倒计时、里程碑进度条与可勾选的里程碑列表；底部可手动标记目标完成。 */
@Composable
fun LongTermCard(
    task: Task,
    today: LocalDate,
    onToggleMilestone: (String) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleCompleted: (() -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    val overdue = task.dueAt != null && !task.completed && DateUtils.toLocalDate(task.dueAt).isBefore(today)
    val deadlineText = DateUtils.deadlineLabel(task.dueAt, today)
    val deadlineColor = when {
        task.completed -> scheme.onSurfaceVariantSummary
        overdue -> scheme.error
        else -> scheme.onSurfaceVariantSummary
    }
    val muted = scheme.onSurfaceVariantSummary

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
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
        if (task.notes.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            NexioText(
                text = task.notes,
                style = NexioTheme.textStyles.footnote1,
                color = muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
        if (onToggleCompleted != null) {
            Spacer(Modifier.height(6.dp))
            FlatTextButton(
                text = if (task.completed) "恢复为进行中" else "标记目标已完成",
                onClick = onToggleCompleted,
                modifier = Modifier.fillMaxWidth(),
                colors = if (task.completed) {
                    ButtonDefaults.textButtonColors()
                } else {
                    ButtonDefaults.textButtonColors(textColor = scheme.primary, alpha = 0.14f)
                },
            )
        }
    }
}
