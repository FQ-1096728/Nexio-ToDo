package com.youxu.todo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Stopwatch
import com.haooz.nexioui.progressindicator.LinearProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.data.AppData
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.HabitStats
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.ui.components.EmptyStateCard
import com.youxu.todo.ui.components.HabitCard
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.theme.appShadow

/** 打卡页：今日打卡进度、本周累计次数与每个习惯的本周 7 天打卡格。 */
@Composable
fun HabitsScreen(
    data: AppData,
    repository: TodoRepository,
    listState: LazyListState,
    behavior: SharedScrollBehavior,
    contentPadding: PaddingValues,
    onEditHabit: (Habit) -> Unit,
    onAddHabit: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val today = DateUtils.today()
    val habits = data.habits
    val scheduledToday = habits.filter { HabitStats.isScheduled(it, today) }
    val checkedToday = scheduledToday.count { HabitStats.isChecked(it, today) }
    val weekKeys = DateUtils.weekDates(today).map { DateUtils.dateKey(it) }.toSet()
    val weekTotal = habits.sumOf { habit -> habit.checkIns.count { it in weekKeys } }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .scrollEdge(listState, behavior)
            .nestedScroll(behavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "habit-summary") {
            HabitSummaryCard(
                checkedToday = checkedToday,
                scheduledToday = scheduledToday.size,
                weekTotal = weekTotal,
                totalHabits = habits.size,
            )
        }
        if (habits.isEmpty()) {
            item(key = "habit-empty") {
                EmptyStateCard(
                    icon = NexioIcons.Stopwatch,
                    title = "还没有打卡习惯",
                    summary = "设定打卡周期与提醒，按周期坚持打卡",
                    action = {
                        Button(
                            onClick = onAddHabit,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Icon(
                                imageVector = NexioIcons.Add,
                                contentDescription = null,
                                tint = LocalContentColor.current,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            NexioText(
                                text = "新建打卡习惯",
                                style = NexioTheme.textStyles.button,
                                color = LocalContentColor.current,
                            )
                        }
                    },
                )
            }
        } else {
            item(key = "habit-list-header") {
                SectionHeader(
                    title = "我的习惯",
                    summary = "${habits.size} 个",
                )
            }
            items(items = habits, key = { "habit-${it.id}" }) { habit ->
                HabitCard(
                    habit = habit,
                    today = today,
                    compact = false,
                    onToggleDate = { date -> repository.toggleCheckIn(habit.id, date) },
                    onClick = { onEditHabit(habit) },
                )
            }
        }
    }
}

@Composable
private fun HabitSummaryCard(
    checkedToday: Int,
    scheduledToday: Int,
    weekTotal: Int,
    totalHabits: Int,
) {
    val scheme = NexioTheme.colorScheme
    val progress = if (scheduledToday == 0) 0f else checkedToday.toFloat() / scheduledToday.toFloat()
    Card(
        modifier = Modifier.fillMaxWidth().appShadow(),
        insideMargin = PaddingValues(18.dp),
        colors = CardDefaults.defaultColors(
            color = scheme.tertiaryContainer,
            contentColor = scheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                NexioText(
                    text = "今日打卡进度",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(4.dp))
                NexioText(
                    text = if (scheduledToday == 0) "今天没有计划内的习惯" else "$checkedToday / $scheduledToday 已完成",
                    style = NexioTheme.textStyles.title4,
                    color = scheme.onSurface,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .continuousBackground(scheme.primary.copy(alpha = 0.16f), 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = NexioIcons.Stopwatch,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = progress,
            modifier = Modifier.fillMaxWidth(),
            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                foregroundColor = scheme.primary,
                backgroundColor = scheme.surfaceContainer.copy(alpha = 0.6f),
            ),
            height = 8.dp,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = "本周累计打卡 $weekTotal 次",
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = "共 $totalHabits 个习惯",
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
        }
    }
}
