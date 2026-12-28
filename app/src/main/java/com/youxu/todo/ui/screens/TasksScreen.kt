package com.youxu.todo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Search
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Layers
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.youxu.todo.data.AppData
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.HabitStats
import com.youxu.todo.data.Priority
import com.youxu.todo.data.Task
import com.youxu.todo.data.TaskKind
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.ui.components.EmptyStateCard
import com.youxu.todo.ui.components.HabitCard
import com.youxu.todo.ui.components.LongTermCard
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.components.SelectableChip
import com.youxu.todo.ui.components.TaskCard

/**
 * 全部页：搜索、完成状态筛选与「按标签查看」入口，统一展示单次任务、长期目标与打卡习惯。
 * 不再提供优先级筛选（优先级分组保留在任务列表中作为展示顺序）。
 */
@Composable
fun TasksScreen(
    data: AppData,
    repository: TodoRepository,
    listState: LazyListState,
    behavior: SharedScrollBehavior,
    contentPadding: PaddingValues,
    backdrop: GlassBackdrop,
    selectedTag: String?,
    onOpenTagSheet: () -> Unit,
    onClearTag: () -> Unit,
    onEditTask: (Task) -> Unit,
    onEditHabit: (Habit) -> Unit,
    onAddTask: () -> Unit,
    onAddHabit: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val today = DateUtils.today()
    val now = System.currentTimeMillis()

    var query by rememberSaveable { mutableStateOf("") }
    var statusIndex by rememberSaveable { mutableIntStateOf(0) }
    val keyword = query.trim()

    val allTasks = data.tasks
    val simpleTasks = allTasks.filter { it.kind == TaskKind.SIMPLE }
    val longTerms = allTasks.filter { it.isLongTerm }
    val habits = data.habits
    val hasAnyData = simpleTasks.isNotEmpty() || longTerms.isNotEmpty() || habits.isNotEmpty()

    fun matchStatus(completed: Boolean): Boolean = when (statusIndex) {
        0 -> true
        1 -> !completed
        else -> completed
    }

    fun matchTag(tags: List<String>): Boolean =
        selectedTag == null || selectedTag in tags

    fun matchKeyword(title: String, notes: String, tags: List<String>): Boolean =
        keyword.isEmpty() ||
            title.contains(keyword, ignoreCase = true) ||
            notes.contains(keyword, ignoreCase = true) ||
            tags.any { it.contains(keyword, ignoreCase = true) }

    val filteredSimple = simpleTasks.filter { task ->
        matchStatus(task.completed) && matchTag(task.tags) &&
            matchKeyword(task.title, task.notes, task.tags)
    }
    val filteredLong = longTerms.filter { task ->
        matchStatus(task.completed) && matchTag(task.tags) &&
            matchKeyword(task.title, task.notes, task.tags)
    }
    val filteredHabits = habits.filter { habit ->
        val checkedToday = HabitStats.isChecked(habit, today)
        matchStatus(checkedToday) && matchTag(habit.tags) &&
            matchKeyword(habit.name, habit.note, habit.tags)
    }

    val filteredTotal = filteredSimple.size + filteredLong.size + filteredHabits.size
    val pendingCount = filteredSimple.count { !it.completed } +
        filteredLong.count { !it.completed } +
        filteredHabits.count { !HabitStats.isChecked(it, today) }
    val doneCount = filteredTotal - pendingCount

    val groups = Priority.entries.map { priority ->
        val tasks = filteredSimple
            .filter { it.priority == priority }
            .sortedWith(
                compareBy<Task> { if (it.completed) 1 else 0 }
                    .thenBy { it.dueAt ?: Long.MAX_VALUE }
                    .thenByDescending { it.createdAt }
            )
        priority to tasks
    }
    val sortedLongTerms = filteredLong.sortedWith(
        compareBy<Task> { if (it.completed) 1 else 0 }
            .thenBy { it.dueAt ?: Long.MAX_VALUE }
            .thenBy { it.priority.ordinal }
    )
    val sortedHabits = filteredHabits.sortedWith(
        compareBy<Habit> { if (HabitStats.isChecked(it, today)) 1 else 0 }
            .thenBy { it.name }
    )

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
        item(key = "search") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextField(
                    value = query,
                    onValueChange = { if (it.length <= 40) query = it },
                    modifier = Modifier.weight(1f),
                    label = "搜索标题、备注或标签",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = NexioIcons.Basic.Search,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
                // 「按标签查看」：与设置按钮同款的玻璃圆形按钮
                IconButton(
                    onClick = onOpenTagSheet,
                    backdrop = backdrop,
                    icon = NexioIcons.Layers,
                    contentDescription = "按标签查看",
                    iconSize = 22.dp,
                    iconTint = if (selectedTag != null) scheme.primary else scheme.onSurface,
                )
            }
        }
        if (selectedTag != null) {
            item(key = "tag-filter") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SelectableChip(
                        text = "标签 #$selectedTag",
                        selected = true,
                        onClick = onOpenTagSheet,
                    )
                    Spacer(Modifier.weight(1f))
                    FlatTextButton(
                        text = "清除标签筛选",
                        onClick = onClearTag,
                        minHeight = 34.dp,
                        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.textButtonColors(),
                    )
                }
            }
        }
        item(key = "status-filter") {
            SegmentedControl(
                options = listOf("全部", "待完成", "已完成"),
                selectedIndex = statusIndex,
                onSelect = { statusIndex = it },
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "summary") {
            NexioText(
                text = if (!hasAnyData) {
                    "还没有任何事项"
                } else {
                    "共 $filteredTotal 项 · 待完成 $pendingCount · 已完成 $doneCount" +
                        (selectedTag?.let { " · 标签 #$it" } ?: "")
                },
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        when {
            !hasAnyData -> {
                item(key = "empty-all") {
                    EmptyStateCard(
                        icon = NexioIcons.Tasks,
                        title = "还没有任何事项",
                        summary = "把要做的事记下来：支持单次任务、长期目标与打卡习惯，还可以给事项加上标签。",
                        action = {
                            Button(
                                onClick = onAddTask,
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
                                    text = "新建任务",
                                    style = NexioTheme.textStyles.button,
                                    color = LocalContentColor.current,
                                )
                            }
                        },
                    )
                }
            }

            filteredTotal == 0 -> {
                item(key = "empty-filter") {
                    EmptyStateCard(
                        icon = NexioIcons.Basic.Search,
                        title = "没有符合条件的事项",
                        summary = "试试更换关键词、切换完成状态" +
                            (if (selectedTag != null) "，或清除标签筛选。" else "。"),
                    )
                }
            }

            else -> {
                // 单次任务：按优先级 P0 → P3 分组展示（筛选行已不再提供优先级选项）
                groups.forEach { (priority, tasks) ->
                    if (tasks.isNotEmpty()) {
                        item(key = "header-${priority.name}") {
                            SectionHeader(
                                title = "P${priority.ordinal} · ${priority.label}",
                                summary = "${priority.desc} · 单次任务 ${tasks.size} 项",
                                tint = if (priority == Priority.P0) scheme.error else scheme.onSurface,
                            )
                        }
                        items(items = tasks, key = { "task-${it.id}" }) { task ->
                            TaskCard(
                                task = task,
                                today = today,
                                now = now,
                                onToggle = { repository.toggleTaskCompleted(task.id) },
                                onClick = { onEditTask(task) },
                            )
                        }
                    }
                }

                if (sortedLongTerms.isNotEmpty()) {
                    item(key = "long-header") {
                        SectionHeader(
                            title = "长期目标",
                            summary = "${sortedLongTerms.count { !it.completed }} 个进行中 · 共 ${sortedLongTerms.size} 个",
                        )
                    }
                    items(items = sortedLongTerms, key = { "long-${it.id}" }) { task ->
                        LongTermCard(
                            task = task,
                            today = today,
                            onToggleMilestone = { milestoneId -> repository.toggleMilestone(task.id, milestoneId) },
                            onClick = { onEditTask(task) },
                            onToggleCompleted = { repository.toggleLongTermCompleted(task.id) },
                        )
                    }
                }

                if (sortedHabits.isNotEmpty()) {
                    val checkedToday = sortedHabits.count { HabitStats.isChecked(it, today) }
                    item(key = "habit-header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionHeader(
                                title = "打卡习惯",
                                summary = "共 ${sortedHabits.size} 个 · 今日已打卡 $checkedToday 个",
                                modifier = Modifier.weight(1f),
                            )
                            FlatTextButton(
                                text = "新建打卡习惯",
                                onClick = onAddHabit,
                                minHeight = 34.dp,
                                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.textButtonColors(textColor = scheme.primary, alpha = 0.14f),
                            )
                        }
                    }
                    items(items = sortedHabits, key = { "habit-${it.id}" }) { habit ->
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
    }
}
