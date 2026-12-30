package com.youxu.todo.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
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
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousBorder
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.R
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
import com.youxu.todo.ui.components.TaskBatchActionBar
import com.youxu.todo.ui.components.TaskCard
import com.youxu.todo.ui.components.rememberTaskBatchState
import com.youxu.todo.ui.theme.appGlassSurface
import com.youxu.todo.ui.theme.appShadow
import com.youxu.todo.ui.theme.todayDecorPalette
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
        description = "按 P0 → P3 分组",
    ),
    GROUP_KIND(
        label = "按任务类型分组",
        shortLabel = "类型分组",
        description = "任务 / 长期目标 / 打卡",
    ),
    SMART(
        label = "智能排序",
        shortLabel = "智能排序",
        description = "逾期优先",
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
    inlineBackdrop: GlassBackdrop,
    onEditTask: (Task) -> Unit,
    onEditHabit: (Habit) -> Unit,
) {
    val today = DateUtils.today()
    val now = System.currentTimeMillis()
    val greeting = DateUtils.greeting(DateUtils.toLocalDateTime(now).hour)
    var arrangeIndex by rememberSaveable { mutableIntStateOf(TodayArrange.SMART.ordinal) }
    val arrange = TodayArrange.entries[arrangeIndex.coerceIn(0, TodayArrange.entries.lastIndex)]
    val scheme = NexioTheme.colorScheme
    // 本页任务批量编辑（长按任务卡片进入，操作栏按钮为玻璃材质）
    val batch = rememberTaskBatchState()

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
    // 总结卡片右侧进度圈：今日到期任务（含已完成）与今日打卡习惯的综合完成进度
    val todayAllTasks = data.tasks.filter {
        it.kind == TaskKind.SIMPLE && it.dueAt != null && TaskStats.isDueToday(it, today)
    }
    val todayProgressTotal = todayAllTasks.size + todayHabits.size
    val todayProgressDone = todayAllTasks.count { it.completed } + checkedHabits
    val todayProgress = if (todayProgressTotal > 0) {
        todayProgressDone.toFloat() / todayProgressTotal
    } else {
        0f
    }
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
    // 本页可批量编辑的任务：今日任务（逾期 + 今天到期）+ 进行中的长期目标
    val pageTaskIds = (todayTaskItems + longTerms).map { it.id }.distinct()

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
        item(key = "hero") {
            TodayHeroCard(
                today = today,
                greeting = greeting,
                todayCount = todayTasks.size,
                overdueCount = overdueTasks.size,
                checkedHabits = checkedHabits,
                totalHabits = todayHabits.size,
                progress = todayProgress,
                backdrop = inlineBackdrop,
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
                    title = "今天没有待办",
                    summary = "点击右下角 + 新建",
                )
            }
        } else {
            when (arrange) {
                TodayArrange.SMART -> {
                    if (overdueTasks.isNotEmpty()) {
                        item(key = "overdue-header") {
                            SectionHeader(
                                title = "已逾期",
                                summary = "${overdueTasks.size} 项",
                                tint = scheme.error,
                            )
                        }
                        items(items = overdueTasks, key = { "overdue-${it.id}" }) { task ->
                            TaskCard(
                                task = task,
                                today = today,
                                now = now,
                                onToggle = { repository.toggleTaskCompleted(task.id) },
                                onEdit = { onEditTask(task) },
                                batchMode = batch.active,
                                batchSelected = batch.isSelected(task.id),
                                onLongClick = { if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id) },
                                onSelectToggle = { batch.toggle(task.id) },
                            )
                        }
                    }
                    if (todayTasks.isNotEmpty()) {
                        item(key = "today-header") {
                            SectionHeader(title = "今天到期", summary = "${todayTasks.size} 项")
                        }
                        items(items = todayTasks, key = { "today-${it.id}" }) { task ->
                            TaskCard(
                                task = task,
                                today = today,
                                now = now,
                                onToggle = { repository.toggleTaskCompleted(task.id) },
                                onEdit = { onEditTask(task) },
                                batchMode = batch.active,
                                batchSelected = batch.isSelected(task.id),
                                onLongClick = { if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id) },
                                onSelectToggle = { batch.toggle(task.id) },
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
                                summary = "${longTerms.size} 个",
                            )
                        }
                        items(items = longTerms, key = { "today-long-${it.id}" }) { task ->
                            LongTermCard(
                                task = task,
                                today = today,
                                onToggleMilestone = { milestoneId -> repository.toggleMilestone(task.id, milestoneId) },
                                onEdit = { onEditTask(task) },
                                onToggleCompleted = { repository.toggleLongTermCompleted(task.id) },
                                batchMode = batch.active,
                                batchSelected = batch.isSelected(task.id),
                                onLongClick = { if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id) },
                                onSelectToggle = { batch.toggle(task.id) },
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
                                    summary = "${tasks.size} 项",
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
                                        onEdit = { onEditTask(task) },
                                        batchMode = batch.active,
                                        batchSelected = batch.isSelected(task.id),
                                        onLongClick = { if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id) },
                                        onSelectToggle = { batch.toggle(task.id) },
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
                                        onEdit = { onEditTask(task) },
                                        onToggleCompleted = { repository.toggleLongTermCompleted(task.id) },
                                        batchMode = batch.active,
                                        batchSelected = batch.isSelected(task.id),
                                        onLongClick = { if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id) },
                                        onSelectToggle = { batch.toggle(task.id) },
                                    )
                                }
                            }
                        }
                    }
                    if (todayHabits.isNotEmpty()) {
                        item(key = "prio-habit-header") {
                            SectionHeader(
                                title = "今日打卡",
                                summary = "已完成 $checkedHabits / ${todayHabits.size}",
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
                                summary = "${todayTaskItems.size} 项",
                            )
                        }
                        items(items = todayTaskItems, key = { "kind-simple-${it.id}" }) { task ->
                            TaskCard(
                                task = task,
                                today = today,
                                now = now,
                                onToggle = { repository.toggleTaskCompleted(task.id) },
                                onEdit = { onEditTask(task) },
                                batchMode = batch.active,
                                batchSelected = batch.isSelected(task.id),
                                onLongClick = { if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id) },
                                onSelectToggle = { batch.toggle(task.id) },
                            )
                        }
                    }
                    if (longTerms.isNotEmpty()) {
                        item(key = "kind-long-header") {
                            SectionHeader(
                                title = "长期目标",
                                summary = "${longTerms.size} 个",
                            )
                        }
                        items(items = longTerms, key = { "kind-long-${it.id}" }) { task ->
                            LongTermCard(
                                task = task,
                                today = today,
                                onToggleMilestone = { milestoneId -> repository.toggleMilestone(task.id, milestoneId) },
                                onEdit = { onEditTask(task) },
                                onToggleCompleted = { repository.toggleLongTermCompleted(task.id) },
                                batchMode = batch.active,
                                batchSelected = batch.isSelected(task.id),
                                onLongClick = { if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id) },
                                onSelectToggle = { batch.toggle(task.id) },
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
        TaskBatchActionBar(
            state = batch,
            allTaskIds = pageTaskIds,
            backdrop = inlineBackdrop,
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

@Composable
private fun TodayHeroCard(
    today: LocalDate,
    greeting: String,
    todayCount: Int,
    overdueCount: Int,
    checkedHabits: Int,
    totalHabits: Int,
    progress: Float,
    backdrop: GlassBackdrop,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val palette = todayDecorPalette()
    val heroShape = remember { ContinuousRoundedRectangle(20.dp) }
    // 浅色：纯白毛玻璃 + 橙色弥散圆；深色：纯黑底 + 月面图片 + 整卡深度毛玻璃蒙版
    val cardModifier = Modifier
        .fillMaxWidth()
        .appShadow(cornerRadius = 20.dp, elevation = 7.dp)
        .appGlassSurface(
            backdrop = backdrop,
            shape = heroShape,
            containerColor = palette.cardBackground.copy(alpha = if (isDark) 0.90f else 0.62f),
            cornerRadius = 20.dp,
        )
    Card(
        modifier = cardModifier,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(
            color = Color.Transparent,
            contentColor = scheme.onSurface,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .continuousClip(20.dp),
        ) {
            if (isDark) {
                // 深色模式：月面图片按比例缩放居中，叠整卡毛玻璃模糊蒙版
                Box(modifier = Modifier.matchParentSize()) {
                    Image(
                        painter = painterResource(R.drawable.moon_dark_side),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.87f)
                            .aspectRatio(16f / 9f),
                    )
                    LunarDarkFrostOverlay(modifier = Modifier.matchParentSize())
                }
            } else {
                // 浅色模式右上角橙色（#FFBF52）弥散模糊圆
                TodayHeroDecor(modifier = Modifier.matchParentSize())
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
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
                            text = greeting,
                            style = NexioTheme.textStyles.title3,
                            color = scheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        NexioText(
                            text = when {
                                overdueCount > 0 -> "已逾期 $overdueCount 项"
                                todayCount > 0 -> "今日待办 $todayCount 项"
                                else -> "今日无待办"
                            },
                            style = NexioTheme.textStyles.body2,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    // 透明中心进度圈：加宽 NexioUI 圆形进度条 + 完成百分比（无底膜，中心透出卡片背景）
                    Box(
                        modifier = Modifier.size(52.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            progress = progress.coerceIn(0f, 1f),
                            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                foregroundColor = scheme.primary,
                                backgroundColor = scheme.primary.copy(alpha = 0.18f),
                            ),
                            strokeWidth = 7.dp,
                            size = 52.dp,
                        )
                        NexioText(
                            text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                            style = NexioTheme.textStyles.footnote2,
                            color = scheme.primary,
                            maxLines = 1,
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
            if (isDark) {
                // 玻璃边缘内高光（细亮边，保留毛玻璃边缘层次）
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .continuousBorder(
                            width = 1.dp,
                            color = palette.lunarHighland.copy(alpha = 0.10f),
                            cornerRadius = 20.dp,
                        ),
                )
            }
        }
    }
}

/**
 * 今日页总结卡片浅色模式背景装饰：右上角橙色（#FFBF52）圆，径向渐变向四周弥散淡出。
 * 只使用主题层 [todayDecorPalette] 提供的配色与圆心位置。
 */
@Composable
private fun TodayHeroDecor(modifier: Modifier = Modifier) {
    val palette = todayDecorPalette()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val base = minOf(w, h)
        val center = Offset(w * palette.circleCenterX, h * palette.circleCenterY)
        val radius = base * 0.80f
        // 径向渐变 + 多段透明衰减模拟弥散模糊圆
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to palette.diffuseCircle.copy(alpha = 0.95f),
                0.30f to palette.diffuseCircle.copy(alpha = 0.82f),
                0.58f to palette.diffuseCircle.copy(alpha = 0.42f),
                0.82f to palette.diffuseCircle.copy(alpha = 0.12f),
                1.00f to palette.diffuseCircle.copy(alpha = 0f),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

/**
 * 今日页总结卡片深色模式整卡毛玻璃蒙版：
 * 月面图片本身已预模糊（API 26+ 统一深度模糊效果），此处叠加暗色磨砂着色、
 * 左上柔光与右下压暗，形成整张背景的毛玻璃模糊蒙版（非单独圆圈）。
 * 配色只取自主题层 [todayDecorPalette]。
 */
@Composable
private fun LunarDarkFrostOverlay(modifier: Modifier = Modifier) {
    val palette = todayDecorPalette()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val light = palette.lunarHighland
        val shadow = palette.lunarMaria
        val tint = palette.lunarTint
        val diagonal = maxOf(w, h)
        // 左上柔光：毛玻璃表面受光
        drawRect(
            brush = Brush.radialGradient(
                0.00f to light.copy(alpha = 0.13f),
                0.46f to Color.Transparent,
                1.00f to Color.Transparent,
                center = Offset(w * 0.10f, -h * 0.18f),
                radius = diagonal * 1.25f,
            ),
        )
        // 右下压暗：保留更多黑色月暗面
        drawRect(
            brush = Brush.radialGradient(
                0.00f to shadow.copy(alpha = 0.60f),
                0.60f to Color.Transparent,
                1.00f to Color.Transparent,
                center = Offset(w * 0.94f, h * 1.08f),
                radius = diagonal * 1.15f,
            ),
        )
        // 整卡暗色磨砂着色：左上微亮 → 中部 → 右下接近纯黑
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to tint.copy(alpha = 0.56f),
                    0.46f to tint.copy(alpha = 0.64f),
                    1.00f to shadow.copy(alpha = 0.80f),
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )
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
            modifier = Modifier
                .graphicsLayer { alpha = triggerAlpha }
                .appShadow(cornerRadius = 17.dp, elevation = 3.dp),
            // 传入远超半高的圆角，ContinuousRoundedRectangle 会按短边一半收敛成胶囊 / 椭圆
            cornerRadius = 48.dp,
            minWidth = 0.dp,
            minHeight = 34.dp,
            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
            colors = ButtonDefaults.buttonColors(),
        ) {
            // 展开后整个触发按钮整体隐藏（仅保留尺寸占位，避免列表跳动），弹层收起后淡回
            ArrangeTriggerContent(
                arrange = arrange,
                contentColor = LocalContentColor.current,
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
