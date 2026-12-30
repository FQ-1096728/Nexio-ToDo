package com.youxu.todo.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Search
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Layers
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.nativetextfield.NativeTextField
import com.haooz.nexioui.navigationback.NavigationBackHandlerFor
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousClip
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
import com.youxu.todo.ui.components.TaskBatchActionBar
import com.youxu.todo.ui.components.TaskCard
import com.youxu.todo.ui.components.rememberTaskBatchState
import com.youxu.todo.ui.theme.AppMotion
import com.youxu.todo.ui.theme.appGlassSurface
import com.youxu.todo.ui.theme.appShadow

/**
 * 全部页：搜索、完成状态筛选与「按标签查看」，统一展示单次任务、长期目标与打卡习惯。
 *
 * 顶部控制区（需求：搜索栏改按钮并弹性展开、标签按钮放大成卡片）：
 * - 收起态一行并排：玻璃搜索按钮 + 玻璃标签按钮 + 待完成 / 已完成 分段选项；
 * - 点击搜索按钮：搜索栏由 NexioUI [CardExpand] 在顶部弹性展开，搜索按钮宽度弹簧收缩为 0，
 *   标签按钮与状态选项被挤到搜索栏下方；关闭或按返回键收起并清空关键词；
 * - 点击标签按钮：其下方由 [CardExpand] 弹性展开标签选择卡片（全部标签 + 各标签芯片 + 管理标签入口）。
 *
 * 任务卡片：单击展开详情、长按进入本页批量编辑（底部玻璃操作栏）。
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
    onSelectTag: (String?) -> Unit,
    onOpenTagSheet: () -> Unit,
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
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var tagExpanded by rememberSaveable { mutableStateOf(false) }
    val batch = rememberTaskBatchState()
    val keyword = query.trim()

    fun collapseSearch() {
        query = ""
        searchExpanded = false
    }

    // 搜索展开时，系统返回键先收起搜索栏
    NavigationBackHandlerFor(
        enabled = searchExpanded,
        onBackCompleted = { collapseSearch() },
        onBackCancelled = {},
    )

    val allTasks = data.tasks
    val simpleTasks = allTasks.filter { it.kind == TaskKind.SIMPLE }
    val longTerms = allTasks.filter { it.isLongTerm }
    val habits = data.habits
    val hasAnyData = simpleTasks.isNotEmpty() || longTerms.isNotEmpty() || habits.isNotEmpty()

    // 状态分段仅保留「待完成 / 已完成」：待完成不展示已完成事项，已完成只展示已完成事项
    val effectiveStatusIndex = statusIndex.coerceIn(0, 1)
    fun matchStatus(completed: Boolean): Boolean = when (effectiveStatusIndex) {
        0 -> !completed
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
    // 汇总统计按当前标签 / 关键词范围计算，不受「待完成 / 已完成」分段影响
    val scopeSimple = simpleTasks.filter { matchTag(it.tags) && matchKeyword(it.title, it.notes, it.tags) }
    val scopeLong = longTerms.filter { matchTag(it.tags) && matchKeyword(it.title, it.notes, it.tags) }
    val scopeHabits = habits.filter { matchTag(it.tags) && matchKeyword(it.name, it.note, it.tags) }
    val pendingCount = scopeSimple.count { !it.completed } +
        scopeLong.count { !it.completed } +
        scopeHabits.count { !HabitStats.isChecked(it, today) }
    val doneCount = scopeSimple.count { it.completed } +
        scopeLong.count { it.completed } +
        scopeHabits.count { HabitStats.isChecked(it, today) }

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
    // 本页可批量编辑的任务：当前筛选下展示的单次任务与长期目标（打卡习惯不参与）
    val pageTaskIds = (filteredSimple + filteredLong).map { it.id }.distinct()

    Box(modifier = Modifier.fillMaxSize()) {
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
            // ── 顶部控制区：搜索按钮 / 标签按钮 / 状态分段 ──────────────
            item(key = "controls") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 搜索栏：NexioUI CardExpand 弹性展开（高度弹簧 + 模糊淡入），输入区使用 SoftGlass 玻璃胶囊
                    CardExpand(visible = searchExpanded) {
                        val searchBarShape = remember { ContinuousRoundedRectangle(24.dp) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .appShadow(cornerRadius = 24.dp, elevation = 4.dp)
                                    .appGlassSurface(
                                        backdrop = backdrop,
                                        shape = searchBarShape,
                                        containerColor = scheme.surfaceContainer.copy(alpha = 0.66f),
                                    )
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = NexioIcons.Basic.Search,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                NativeTextField(
                                    value = query,
                                    onValueChange = { if (it.length <= 40) query = it },
                                    modifier = Modifier.weight(1f),
                                    hint = "搜索标题、备注或标签",
                                    textStyle = NexioTheme.textStyles.body1.copy(color = scheme.onSurface),
                                    singleLine = true,
                                    requestFocus = searchExpanded,
                                )
                            }
                            FlatIconButton(
                                onClick = { collapseSearch() },
                                backgroundColor = scheme.secondaryContainer,
                                modifier = Modifier.size(44.dp),
                                minWidth = 44.dp,
                                minHeight = 44.dp,
                                content = {
                                    Icon(
                                        imageVector = NexioIcons.Close,
                                        contentDescription = "关闭搜索",
                                        tint = scheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // 玻璃搜索按钮：展开时宽度用 NexioUI 弹簧收缩为 0，把右侧两个控件挤到搜索栏下方
                        val searchButtonWidth by animateDpAsState(
                            targetValue = if (searchExpanded) 0.dp else 44.dp,
                            animationSpec = AppMotion.springy(),
                            label = "searchButtonWidth",
                        )
                        if (searchButtonWidth > 0.5.dp) {
                            Box(
                                modifier = Modifier
                                    .width(searchButtonWidth)
                                    .graphicsLayer { alpha = (searchButtonWidth / 44.dp).coerceIn(0f, 1f) },
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                // 固定 44dp 内容宽度并裁剪到圆形范围内：按压放大 / 高光反馈不超出按钮边界
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .continuousClip(22.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    IconButton(
                                        onClick = { searchExpanded = true },
                                        backdrop = backdrop,
                                        icon = NexioIcons.Basic.Search,
                                        contentDescription = "搜索",
                                        iconSize = 21.dp,
                                        buttonHeight = 44.dp,
                                        iconTint = if (keyword.isNotEmpty()) scheme.primary else scheme.onSurface,
                                    )
                                }
                            }
                        }
                        // 玻璃标签按钮：点击后在下方弹性放大为标签选择卡片
                        IconButton(
                            onClick = { tagExpanded = !tagExpanded },
                            backdrop = backdrop,
                            icon = NexioIcons.Layers,
                            contentDescription = "按标签查看",
                            iconSize = 21.dp,
                            buttonHeight = 44.dp,
                            iconTint = if (tagExpanded || selectedTag != null) scheme.primary else scheme.onSurface,
                        )
                        // 待完成 / 已完成（NexioUI 玻璃分段控件，已移除「全部」选项）
                        SegmentedControl(
                            options = listOf("待完成", "已完成"),
                            selectedIndex = effectiveStatusIndex,
                            onSelect = { statusIndex = it.coerceIn(0, 1) },
                            backdrop = backdrop,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // 标签卡片：NexioUI CardExpand 从按钮下方弹性展开
                    CardExpand(visible = tagExpanded) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .appShadow(),
                            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SelectableChip(
                                    text = "全部标签",
                                    selected = selectedTag == null,
                                    onClick = { onSelectTag(null) },
                                )
                                data.tags.forEach { tag ->
                                    SelectableChip(
                                        text = "#$tag",
                                        selected = selectedTag == tag,
                                        onClick = { onSelectTag(tag) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                FlatTextButton(
                                    text = "管理标签",
                                    onClick = onOpenTagSheet,
                                    minHeight = 34.dp,
                                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.textButtonColors(textColor = scheme.primary, alpha = 0.14f),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "summary") {
                NexioText(
                    text = if (!hasAnyData) {
                        "还没有任何事项"
                    } else {
                        "待完成 $pendingCount · 已完成 $doneCount" +
                            (selectedTag?.let { " · #$it" } ?: "")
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
                            title = "还没有事项",
                            summary = "点击下方按钮新建",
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
                            summary = "更换关键词、状态或标签",
                        )
                    }
                }

                else -> {
                    // 单次任务：按优先级 P0 → P3 分组展示
                    groups.forEach { (priority, tasks) ->
                        if (tasks.isNotEmpty()) {
                            item(key = "header-${priority.name}") {
                                SectionHeader(
                                    title = "P${priority.ordinal} · ${priority.label}",
                                    summary = "${tasks.size} 项",
                                    tint = if (priority == Priority.P0) scheme.error else scheme.onSurface,
                                )
                            }
                            items(items = tasks, key = { "task-${it.id}" }) { task ->
                                TaskCard(
                                    task = task,
                                    today = today,
                                    now = now,
                                    onToggle = { repository.toggleTaskCompleted(task.id) },
                                    onEdit = { onEditTask(task) },
                                    batchMode = batch.active,
                                    batchSelected = batch.isSelected(task.id),
                                    onLongClick = {
                                        if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id)
                                    },
                                    onSelectToggle = { batch.toggle(task.id) },
                                )
                            }
                        }
                    }

                    if (sortedLongTerms.isNotEmpty()) {
                        item(key = "long-header") {
                            SectionHeader(
                                title = "长期目标",
                                summary = "${sortedLongTerms.count { !it.completed }} 进行中",
                            )
                        }
                        items(items = sortedLongTerms, key = { "long-${it.id}" }) { task ->
                            LongTermCard(
                                task = task,
                                today = today,
                                onToggleMilestone = { milestoneId -> repository.toggleMilestone(task.id, milestoneId) },
                                onEdit = { onEditTask(task) },
                                onToggleCompleted = { repository.toggleLongTermCompleted(task.id) },
                                batchMode = batch.active,
                                batchSelected = batch.isSelected(task.id),
                                onLongClick = {
                                    if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id)
                                },
                                onSelectToggle = { batch.toggle(task.id) },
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
                                    summary = "今日 $checkedToday / ${sortedHabits.size}",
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

        // 本页任务批量编辑操作栏（玻璃按钮，悬浮在底部导航栏上方）
        TaskBatchActionBar(
            state = batch,
            allTaskIds = pageTaskIds,
            backdrop = backdrop,
            onSetCompleted = { ids ->
                repository.setTasksCompleted(ids, true)
                batch.exit()
            },
            onDelete = { ids ->
                repository.deleteTasks(ids)
                batch.exit()
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = contentPadding.calculateBottomPadding() + 8.dp),
        )
    }
}
