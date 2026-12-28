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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.dropdown.DropdownDefaults
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.DropdownMaskMode
import com.haooz.nexioui.dropdown.DropdownPanelDragSelectState
import com.haooz.nexioui.dropdown.OverlayDropdownPopup
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.ArrowUpDown
import com.haooz.nexioui.icon.extended.Notes
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.data.AppData
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.HabitStats
import com.youxu.todo.data.Priority
import com.youxu.todo.data.Task
import com.youxu.todo.data.TaskKind
import com.youxu.todo.data.TaskStats
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.ui.components.EmptyStateCard
import com.youxu.todo.ui.components.HabitCard
import com.youxu.todo.ui.components.LongTermCard
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.components.StatTile
import com.youxu.todo.ui.components.TaskCard
import java.time.LocalDate

/**
 * 今日页的三种排列方式，合并到一个可展开选择按钮中切换。
 * @param label 下拉面板里的完整模式名称
 * @param shortLabel 椭圆触发按钮上的简短名称，保持按钮紧凑
 * @param description 下拉面板里的说明
 */
private enum class TodayArrange(val label: String, val shortLabel: String, val description: String) {
    GROUP_PRIORITY(
        label = "按任务优先级分组",
        shortLabel = "优先级分组",
        description = "把逾期的任务、今天到期的任务与长期目标按 P0 → P3 分组",
    ),
    GROUP_KIND(
        label = "按任务类型分组",
        shortLabel = "类型分组",
        description = "分成单次任务、长期目标（含长期目标卡片）与打卡习惯三类展示",
    ),
    SMART(
        label = "智能排序",
        shortLabel = "智能排序",
        description = "已逾期优先，其次是今天到期、今日打卡与长期目标",
    ),
}

/** 今日页：概览、分组 / 排序切换、逾期与今日到期任务、今日打卡与长期目标。 */
@Composable
fun TodayScreen(
    data: AppData,
    repository: TodoRepository,
    listState: LazyListState,
    behavior: SharedScrollBehavior,
    contentPadding: PaddingValues,
    backdrop: GlassBackdrop,
    onEditTask: (Task) -> Unit,
    onEditHabit: (Habit) -> Unit,
) {
    val today = DateUtils.today()
    val now = System.currentTimeMillis()
    val greeting = DateUtils.greeting(DateUtils.toLocalDateTime(now).hour)
    var arrangeIndex by rememberSaveable { mutableIntStateOf(TodayArrange.SMART.ordinal) }
    val arrange = TodayArrange.entries[arrangeIndex.coerceIn(0, TodayArrange.entries.lastIndex)]
    val scheme = NexioTheme.colorScheme

    val activeSimple = data.tasks.filter { it.kind == TaskKind.SIMPLE && !it.completed && it.dueAt != null }
    val overdueTasks = activeSimple
        .filter { TaskStats.isOverdue(it, today, now) }
        .sortedBy { it.dueAt }
    val todayTasks = activeSimple
        .filter { !TaskStats.isOverdue(it, today, now) && TaskStats.isDueToday(it, today) }
        .sortedWith(compareBy<Task> { it.priority.ordinal }.thenBy { it.dueAt })
    // 今天需要处理的单次任务：逾期的排在今天到期的前面
    val todayTaskItems = overdueTasks + todayTasks
    val todayHabits = data.habits.filter { HabitStats.isScheduled(it, today) }
    val checkedHabits = todayHabits.count { HabitStats.isChecked(it, today) }
    val longTerms = data.tasks
        .filter { it.isLongTerm && !it.completed }
        .sortedWith(compareBy<Task> { it.dueAt ?: Long.MAX_VALUE }.thenBy { it.priority.ordinal })
    val priorityGroups = Priority.entries.map { priority ->
        priority to (
            todayTaskItems.filter { it.priority == priority } +
                longTerms.filter { it.priority == priority }
            )
    }
    val nothingToday = todayTaskItems.isEmpty() && todayHabits.isEmpty() && longTerms.isEmpty()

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
        item(key = "hero") {
            TodayHeroCard(
                today = today,
                greeting = greeting,
                todayCount = todayTasks.size,
                overdueCount = overdueTasks.size,
                checkedHabits = checkedHabits,
                totalHabits = todayHabits.size,
            )
        }
        item(key = "arrange") {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                TodayArrangeButton(
                    arrange = arrange,
                    onSelect = { mode -> arrangeIndex = mode.ordinal },
                    backdrop = backdrop,
                )
            }
        }
        if (nothingToday) {
            item(key = "empty") {
                EmptyStateCard(
                    icon = NexioIcons.Ok,
                    title = "今天没有待办事项",
                    summary = "点击右下角 + 新建任务，安排今天要做的事。",
                )
            }
        } else {
            when (arrange) {
                TodayArrange.SMART -> {
                    if (overdueTasks.isNotEmpty()) {
                        item(key = "overdue-header") {
                            SectionHeader(
                                title = "已逾期",
                                summary = "${overdueTasks.size} 项已超过截止时间，建议优先处理",
                                tint = scheme.error,
                            )
                        }
                        items(items = overdueTasks, key = { "overdue-${it.id}" }) { task ->
                            TaskCard(
                                task = task,
                                today = today,
                                now = now,
                                onToggle = { repository.toggleTaskCompleted(task.id) },
                                onClick = { onEditTask(task) },
                            )
                        }
                    }
                    if (todayTasks.isNotEmpty()) {
                        item(key = "today-header") {
                            SectionHeader(title = "今天到期", summary = "${todayTasks.size} 项待办")
                        }
                        items(items = todayTasks, key = { "today-${it.id}" }) { task ->
                            TaskCard(
                                task = task,
                                today = today,
                                now = now,
                                onToggle = { repository.toggleTaskCompleted(task.id) },
                                onClick = { onEditTask(task) },
                            )
                        }
                    }
                    if (todayHabits.isNotEmpty()) {
                        item(key = "habit-header") {
                            SectionHeader(
                                title = "今日打卡",
                                summary = "已完成 $checkedHabits / ${todayHabits.size}",
                            )
                        }
                        items(items = todayHabits, key = { "today-habit-${it.id}" }) { habit ->
                            HabitCard(
                                habit = habit,
                                today = today,
                                compact = true,
                                onToggleDate = { date -> repository.toggleCheckIn(habit.id, date) },
                                onClick = { onEditHabit(habit) },
                            )
                        }
                    }
                    if (longTerms.isNotEmpty()) {
                        item(key = "long-header") {
                            SectionHeader(
                                title = "长期目标",
                                summary = "保持节奏，稳步推进 ${longTerms.size} 个目标",
                            )
                        }
                        items(items = longTerms, key = { "today-long-${it.id}" }) { task ->
                            LongTermCard(
                                task = task,
                                today = today,
                                onToggleMilestone = { milestoneId -> repository.toggleMilestone(task.id, milestoneId) },
                                onClick = { onEditTask(task) },
                                onToggleCompleted = { repository.toggleLongTermCompleted(task.id) },
                            )
                        }
                    }
                }

                TodayArrange.GROUP_PRIORITY -> {
                    priorityGroups.forEach { (priority, tasks) ->
                        if (tasks.isNotEmpty()) {
                            item(key = "prio-header-${priority.name}") {
                                SectionHeader(
                                    title = "P${priority.ordinal} · ${priority.label}",
                                    summary = "${priority.desc} · ${tasks.size} 项",
                                    tint = if (priority == Priority.P0) scheme.error else scheme.onSurface,
                                )
                            }
                            val simpleList = tasks.filter { !it.isLongTerm }
                            val longList = tasks.filter { it.isLongTerm }
                            if (simpleList.isNotEmpty()) {
                                items(items = simpleList, key = { "prio-${priority.name}-task-${it.id}" }) { task ->
                                    TaskCard(
                                        task = task,
                                        today = today,
                                        now = now,
                                        onToggle = { repository.toggleTaskCompleted(task.id) },
                                        onClick = { onEditTask(task) },
                                    )
                                }
                            }
                            if (longList.isNotEmpty()) {
                                items(items = longList, key = { "prio-${priority.name}-long-${it.id}" }) { task ->
                                    LongTermCard(
                                        task = task,
                                        today = today,
                                        onToggleMilestone = { milestoneId ->
                                            repository.toggleMilestone(task.id, milestoneId)
                                        },
                                        onClick = { onEditTask(task) },
                                        onToggleCompleted = { repository.toggleLongTermCompleted(task.id) },
                                    )
                                }
                            }
                        }
                    }
                    if (todayHabits.isNotEmpty()) {
                        item(key = "prio-habit-header") {
                            SectionHeader(
                                title = "今日打卡",
                                summary = "已完成 $checkedHabits / ${todayHabits.size} · 打卡习惯不参与优先级分组",
                            )
                        }
                        items(items = todayHabits, key = { "prio-habit-${it.id}" }) { habit ->
                            HabitCard(
                                habit = habit,
                                today = today,
                                compact = true,
                                onToggleDate = { date -> repository.toggleCheckIn(habit.id, date) },
                                onClick = { onEditHabit(habit) },
                            )
                        }
                    }
                }

                TodayArrange.GROUP_KIND -> {
                    if (todayTaskItems.isNotEmpty()) {
                        item(key = "kind-simple-header") {
                            SectionHeader(
                                title = "单次任务",
                                summary = "已逾期 ${overdueTasks.size} 项 · 今天到期 ${todayTasks.size} 项",
                            )
                        }
                        items(items = todayTaskItems, key = { "kind-simple-${it.id}" }) { task ->
                            TaskCard(
                                task = task,
                                today = today,
                                now = now,
                                onToggle = { repository.toggleTaskCompleted(task.id) },
                                onClick = { onEditTask(task) },
                            )
                        }
                    }
                    if (longTerms.isNotEmpty()) {
                        item(key = "kind-long-header") {
                            SectionHeader(
                                title = "长期目标",
                                summary = "${longTerms.size} 个进行中的目标",
                            )
                        }
                        items(items = longTerms, key = { "kind-long-${it.id}" }) { task ->
                            LongTermCard(
                                task = task,
                                today = today,
                                onToggleMilestone = { milestoneId -> repository.toggleMilestone(task.id, milestoneId) },
                                onClick = { onEditTask(task) },
                                onToggleCompleted = { repository.toggleLongTermCompleted(task.id) },
                            )
                        }
                    }
                    if (todayHabits.isNotEmpty()) {
                        item(key = "kind-habit-header") {
                            SectionHeader(
                                title = "打卡习惯",
                                summary = "已完成 $checkedHabits / ${todayHabits.size}",
                            )
                        }
                        items(items = todayHabits, key = { "kind-habit-${it.id}" }) { habit ->
                            HabitCard(
                                habit = habit,
                                today = today,
                                compact = true,
                                onToggleDate = { date -> repository.toggleCheckIn(habit.id, date) },
                                onClick = { onEditHabit(habit) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHeroCard(
    today: LocalDate,
    greeting: String,
    todayCount: Int,
    overdueCount: Int,
    checkedHabits: Int,
    totalHabits: Int,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(18.dp),
        colors = CardDefaults.defaultColors(
            color = scheme.tertiaryContainer,
            contentColor = scheme.onSurface,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                NexioText(
                    text = "${today.monthValue}月${today.dayOfMonth}日 · ${DateUtils.weekdayLong(today.dayOfWeek.value)}",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(4.dp))
                NexioText(
                    text = "$greeting，今天也要有序",
                    style = NexioTheme.textStyles.title3,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                NexioText(
                    text = when {
                        overdueCount > 0 -> "有 $overdueCount 项任务已逾期，记得优先处理"
                        todayCount > 0 -> "今天还有 $todayCount 项任务待完成"
                        else -> "今天的任务都已安排妥当"
                    },
                    style = NexioTheme.textStyles.body2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .continuousBackground(scheme.primary.copy(alpha = 0.16f), 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = NexioIcons.Notes,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatTile(
                label = "今日待办",
                value = todayCount.toString(),
                valueColor = scheme.primary,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "已逾期",
                value = overdueCount.toString(),
                valueColor = if (overdueCount > 0) scheme.error else scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "今日打卡",
                value = "$checkedHabits/$totalHabits",
                valueColor = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * 今日页分组与排序切换：NexioUI [Button] 缩小成椭圆形胶囊触发器，
 * 弹层使用 NexioUI [OverlayDropdownPopup]（与下拉菜单同为原位形变长出的玻璃面板）。
 */
@Composable
private fun TodayArrangeButton(
    arrange: TodayArrange,
    onSelect: (TodayArrange) -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    // 触发内容只在弹层彻底退场后显示（与 OptionDropdownMenu 一致，避免与收起态内容叠字）
    var popupFullyDismissed by remember { mutableStateOf(true) }
    var triggerSize by remember { mutableStateOf(IntSize.Zero) }
    val dragSelectState = remember {
        DropdownPanelDragSelectState(maskMode = DropdownMaskMode.Sliding)
    }
    LaunchedEffect(expanded) {
        if (expanded) {
            // 展开后延后两帧再隐藏触发内容：先让收起态内容在弹层里画出来
            repeat(2) { withFrameNanos { } }
            popupFullyDismissed = false
        }
    }
    val triggerAlpha = if (popupFullyDismissed) 1f else 0f
    val entry = DropdownEntry(
        items = TodayArrange.entries.map { mode ->
            DropdownItem(
                text = mode.label,
                summary = mode.description,
                selected = mode == arrange,
                onClick = { onSelect(mode) },
            )
        },
    )
    Box(
        modifier = modifier.onSizeChanged { triggerSize = it },
        contentAlignment = Alignment.Center,
    ) {
        Button(
            onClick = { expanded = !expanded },
            // 传入远超半高的圆角，ContinuousRoundedRectangle 会按短边一半收敛成胶囊 / 椭圆
            cornerRadius = 48.dp,
            minWidth = 0.dp,
            minHeight = 34.dp,
            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
            colors = ButtonDefaults.buttonColors(),
        ) {
            ArrangeTriggerContent(
                arrange = arrange,
                contentColor = LocalContentColor.current.copy(alpha = triggerAlpha),
            )
        }
        OverlayDropdownPopup(
            entries = listOf(entry),
            show = expanded,
            onDismiss = { expanded = false },
            onDismissFinished = { popupFullyDismissed = true },
            maxHeight = null,
            dropdownColors = DropdownDefaults.dropdownColors(),
            renderInRootScaffold = true,
            collapseOnSelection = true,
            liquidGlassBackdrop = backdrop,
            collapseSize = triggerSize,
            collapseExtra = DpSize(14.dp, 10.dp),
            collapseContent = {
                ArrangeTriggerContent(
                    arrange = arrange,
                    contentColor = NexioTheme.colorScheme.onSurfaceVariantActions,
                )
            },
            dragSelectState = dragSelectState,
        )
    }
}

/** 椭圆按钮与下拉面板收起态共用的触发内容：箭头图标 + 当前分组 / 排序简称。 */
@Composable
private fun ArrangeTriggerContent(arrange: TodayArrange, contentColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = NexioIcons.Basic.ArrowUpDown,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        NexioText(
            text = arrange.shortLabel,
            style = NexioTheme.textStyles.footnote1,
            color = contentColor,
            maxLines = 1,
        )
    }
}
