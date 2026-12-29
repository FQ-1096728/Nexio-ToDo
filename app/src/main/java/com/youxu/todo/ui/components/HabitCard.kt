package com.youxu.todo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Stopwatch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.HabitStats
import com.youxu.todo.ui.theme.appShadow
import java.time.LocalDate

/**
 * 打卡习惯卡片。
 * [compact] 为 true 时（今日页）只保留连续天数与今日打卡按钮；完整模式展示本周 7 天格子，可点击过去日期补打卡。
 */
@Composable
fun HabitCard(
    habit: Habit,
    today: LocalDate,
    compact: Boolean,
    onToggleDate: (LocalDate) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val scheduledToday = HabitStats.isScheduled(habit, today)
    val checkedToday = HabitStats.isChecked(habit, today)
    val streak = HabitStats.currentStreak(habit, today)
    val best = HabitStats.bestStreak(habit)
    val weekDates = DateUtils.weekDates(today)

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().appShadow(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .continuousBackground(scheme.primary.copy(alpha = 0.14f), 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (habit.hasReminder) NexioIcons.Alarm else NexioIcons.Stopwatch,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                NexioText(
                    text = habit.name,
                    style = NexioTheme.textStyles.title4,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NexioText(
                        text = if (streak > 0) "连续 $streak 天" else "今天开始打卡",
                        style = NexioTheme.textStyles.footnote1,
                        color = if (streak > 0) scheme.primary else muted,
                        maxLines = 1,
                    )
                    if (best > streak && best > 0) {
                        NexioText(
                            text = "最佳 $best 天",
                            style = NexioTheme.textStyles.footnote1,
                            color = muted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (habit.hasReminder || habit.linkSystemAlarm) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                habit.reminderHour?.let { hour ->
                    TagChip(
                        text = "${DateUtils.formatTime(hour, habit.reminderMinute)} 提醒",
                        color = scheme.primary,
                        icon = NexioIcons.Alarm,
                    )
                }
                if (habit.linkSystemAlarm && habit.reminderHour != null) {
                    TagChip(text = "同步系统闹钟", color = scheme.onSurfaceVariant)
                }
            }
        }

        if (habit.note.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            NexioText(
                text = habit.note,
                style = NexioTheme.textStyles.body2,
                color = muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (habit.tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            TaskTagRow(tags = habit.tags)
        }

        if (!compact) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                weekDates.forEach { date ->
                    val scheduled = HabitStats.isScheduled(habit, date)
                    val checked = HabitStats.isChecked(habit, date)
                    val isToday = date == today
                    val canToggle = scheduled && !date.isAfter(today)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .continuousClip(12.dp)
                            .then(
                                if (canToggle) {
                                    Modifier.clickable { onToggleDate(date) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        NexioText(
                            text = DateUtils.weekdayShort(date.dayOfWeek.value),
                            style = NexioTheme.textStyles.footnote2,
                            color = if (isToday) scheme.primary else muted,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(
                                    color = when {
                                        checked -> scheme.primary
                                        scheduled -> scheme.secondaryContainer
                                        else -> Color.Transparent
                                    },
                                    shape = ContinuousCapsule,
                                )
                                .then(
                                    if (!checked && scheduled) {
                                        Modifier.border(1.dp, scheme.primary.copy(alpha = 0.35f), ContinuousCapsule)
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (checked) {
                                Icon(
                                    imageVector = NexioIcons.Basic.Check,
                                    contentDescription = "已打卡",
                                    tint = scheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else if (scheduled) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(if (isToday) scheme.primary else muted, ContinuousCapsule),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { onToggleDate(today) },
            enabled = scheduledToday,
            modifier = Modifier.fillMaxWidth(),
            colors = if (checkedToday) {
                ButtonDefaults.buttonColors()
            } else {
                ButtonDefaults.buttonColorsPrimary()
            },
        ) {
            Icon(
                imageVector = if (checkedToday) NexioIcons.Basic.Check else NexioIcons.Alarm,
                contentDescription = null,
                tint = LocalContentColor.current,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            NexioText(
                text = when {
                    checkedToday -> "今日已打卡"
                    !scheduledToday -> "今天不在计划内"
                    else -> "今日打卡"
                },
                style = NexioTheme.textStyles.button,
                color = LocalContentColor.current,
            )
        }
    }
}
