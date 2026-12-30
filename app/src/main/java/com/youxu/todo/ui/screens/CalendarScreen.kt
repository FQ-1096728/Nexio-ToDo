package com.youxu.todo.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Stopwatch
import com.haooz.nexioui.icon.extended.Weeks
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.AppData
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.HabitStats
import com.youxu.todo.data.Task
import com.youxu.todo.data.TaskKind
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.ui.components.EmptyStateCard
import com.youxu.todo.ui.components.LongTermCard
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.components.TaskBatchActionBar
import com.youxu.todo.ui.components.TaskCard
import com.youxu.todo.ui.components.TaskTagRow
import com.youxu.todo.ui.components.rememberTaskBatchState
import com.youxu.todo.ui.sheets.DatePickerDialog
import com.youxu.todo.ui.theme.AppMotion
import com.youxu.todo.ui.theme.appShadow
import java.time.LocalDate
import java.time.YearMonth

private val CalendarExpandedHeight = 328.dp
// 折叠态：月份标题(56) + 星期行(24) + 当周一行(40) + 底部留白(8)
private val CalendarCollapsedHeight = 128.dp

/**
 * 日历页：上方为随下方列表手势收起 / 展开的月历卡片（上划列表收起、顶部下拉展开），
 * 下方为选中日期的任务、长期目标与打卡习惯；点击月份标题可快速选择年月日。
 */
@Composable
fun CalendarScreen(
    data: AppData,
    repository: TodoRepository,
    listState: LazyListState,
    behavior: SharedScrollBehavior,
    contentPadding: PaddingValues,
    backdrop: GlassBackdrop,
    inlineBackdrop: GlassBackdrop,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onEditTask: (Task) -> Unit,
    onEditHabit: (Habit) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val today = DateUtils.today()
    val now = System.currentTimeMillis()
    val density = LocalDensity.current
    // 本页（所选日期）任务批量编辑
    val batch = rememberTaskBatchState()

    var monthEpochDay by rememberSaveable {
        mutableLongStateOf(YearMonth.from(selectedDate).atDay(1).toEpochDay())
    }
    val visibleMonth = YearMonth.from(LocalDate.ofEpochDay(monthEpochDay))
    var showDatePicker by remember { mutableStateOf(false) }

    // 收起进度：0 = 完整展开，1 = 默认折叠为仅显示当周日期。
    // 只由下方任务列表的滑动手势驱动（NestedScrollConnection），松手后按速度 / 过半弹性吸附到 0 / 1。
    var collapse by remember { mutableFloatStateOf(1f) }
    var listDragging by remember { mutableStateOf(false) }
    var listReleaseVelocity by remember { mutableFloatStateOf(0f) }
    var calendarSettleTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(calendarSettleTick, listDragging) {
        if (!listDragging && calendarSettleTick > 0) {
            val velocity = listReleaseVelocity
            val target = when {
                velocity < -350f -> 1f
                velocity > 350f -> 0f
                collapse >= 0.5f -> 1f
                else -> 0f
            }
            val anim = Animatable(collapse)
            // 使用 NexioUI 弹簧（folmeSpring）驱动日历收起 / 展开吸附
            anim.animateTo(
                targetValue = target,
                animationSpec = AppMotion.settle(),
            ) {
                collapse = value
            }
        }
    }
    // 手势判定区间缩短为 56dp：轻扫上划即可收起、轻扫下滑即可展开（视觉高度仍按完整区间平滑插值）
    val gestureRangePx = with(density) { minOf((CalendarExpandedHeight - CalendarCollapsedHeight).toPx(), 56.dp.toPx()) }
    val collapsed = collapse > 0.5f
    val currentHeight = CalendarExpandedHeight -
        (CalendarExpandedHeight - CalendarCollapsedHeight) * collapse

    // 列表滑动 → 日历收起 / 展开：列表上滑优先把日历收到底，再继续滚动列表；
    // 列表已在顶部继续下拉时优先把日历展开回完整高度。
    val calendarScrollConnection = remember(gestureRangePx, listState) {
        object : NestedScrollConnection {
            private fun atListTop(): Boolean =
                listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0f) {
                    val current = collapse
                    if (current >= 1f) return Offset.Zero
                    val next = (current - available.y / gestureRangePx).coerceIn(0f, 1f)
                    collapse = next
                    val consumedY = -(next - current) * gestureRangePx
                    return Offset(0f, consumedY)
                }
                if (available.y > 0f) {
                    val current = collapse
                    if (current <= 0f || !atListTop()) return Offset.Zero
                    val next = (current - available.y / gestureRangePx).coerceIn(0f, 1f)
                    collapse = next
                    val consumedY = (current - next) * gestureRangePx
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                val current = collapse
                if (current <= 0f) return Offset.Zero
                val next = (current - available.y / gestureRangePx).coerceIn(0f, 1f)
                collapse = next
                val consumedY = (current - next) * gestureRangePx
                return Offset(0f, consumedY)
            }
        }
    }

    val goToMonth: (YearMonth) -> Unit = { target ->
        if (target != visibleMonth) {
            monthEpochDay = target.atDay(1).toEpochDay()
            if (YearMonth.from(selectedDate) != target) {
                val candidate = if (YearMonth.from(today) == target) today else target.atDay(1)
                onSelectDate(candidate)
            }
        }
    }

    val leadingBlanks = visibleMonth.atDay(1).dayOfWeek.value - 1
    val daysInMonth = visibleMonth.lengthOfMonth()
    // 有任务的截止日期或已打卡记录的日子，在日历格子里显示小圆点
    val markedDays: Set<LocalDate> = remember(data.tasks, data.habits) {
        buildSet {
            data.tasks.forEach { task ->
                task.dueAt?.let { add(DateUtils.toLocalDate(it)) }
            }
            data.habits.forEach { habit ->
                habit.checkIns.forEach { key ->
                    DateUtils.parseDateKey(key)?.let { add(it) }
                }
            }
        }
    }

    val dayTasks = data.tasks
        .filter {
            it.kind == TaskKind.SIMPLE && it.dueAt != null &&
                DateUtils.toLocalDate(it.dueAt) == selectedDate
        }
        .sortedWith(
            compareBy<Task> { if (it.completed) 1 else 0 }
                .thenBy { it.priority.ordinal }
                .thenBy { it.dueAt }
        )
    val dayLongTerms = data.tasks
        .filter {
            it.isLongTerm && it.dueAt != null &&
                DateUtils.toLocalDate(it.dueAt) == selectedDate
        }
        .sortedWith(compareBy<Task> { if (it.completed) 1 else 0 }.thenBy { it.priority.ordinal })
    val dayHabits = data.habits
        .filter { HabitStats.isScheduled(it, selectedDate) }
        .sortedWith(
            compareBy<Habit> { if (HabitStats.isChecked(it, selectedDate)) 1 else 0 }
                .thenBy { it.name }
        )
    val dayTotal = dayTasks.size + dayLongTerms.size + dayHabits.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
    ) {
        Spacer(Modifier.height(8.dp))
        val weekStart = selectedDate.minusDays((selectedDate.dayOfWeek.value - 1).toLong())
        val weekDates = (0L..6L).map { weekStart.plusDays(it) }
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .appShadow(cornerRadius = 20.dp, elevation = 6.dp),
            insideMargin = PaddingValues(0.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(currentHeight)
                    .continuousClip(24.dp)
                    .padding(horizontal = 12.dp),
            ) {
                // ── 月份切换 + 收起提示 ─────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 左右切换月份按钮：NexioUI 玻璃图标按钮（内联采样纯背景层，SoftGlass 渲染）
                    IconButton(
                        onClick = { goToMonth(visibleMonth.minusMonths(1)) },
                        backdrop = inlineBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "上个月",
                        buttonHeight = 38.dp,
                        iconSize = 18.dp,
                        iconTint = scheme.onSurface,
                        performHapticFeedback = false,
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .continuousClip(18.dp)
                            .clickable(role = Role.Button) { showDatePicker = true }
                            .padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        NexioText(
                            text = "${visibleMonth.year}年${visibleMonth.monthValue}月",
                            style = NexioTheme.textStyles.title4,
                            color = scheme.primary,
                            maxLines = 1,
                        )
                        NexioText(
                            text = if (collapsed) {
                                "已选 ${selectedDate.monthValue}月${selectedDate.dayOfMonth}日"
                            } else {
                                "选择日期"
                            },
                            style = NexioTheme.textStyles.footnote2,
                            color = if (collapsed) scheme.primary else scheme.onSurfaceVariantSummary,
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        onClick = { goToMonth(visibleMonth.plusMonths(1)) },
                        backdrop = inlineBackdrop,
                        icon = NexioIcons.ChevronForward,
                        contentDescription = "下个月",
                        buttonHeight = 38.dp,
                        iconSize = 18.dp,
                        iconTint = scheme.onSurface,
                        performHapticFeedback = false,
                    )
                }

                // ── 星期标题 ───────────────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp),
                ) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { index, label ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = label,
                                style = NexioTheme.textStyles.footnote2,
                                color = if (index >= 5) {
                                    scheme.primary
                                } else {
                                    scheme.onSurfaceVariantSummary
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }

                // ── 日历网格：展开显示整月固定 6 行，折叠仅显示所选日期所在的一周 ──
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = (1f - collapse).coerceIn(0f, 1f) },
                    ) {
                        for (row in 0 until 6) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                for (col in 0 until 7) {
                                    val cellIndex = row * 7 + col
                                    val dayNumber = cellIndex - leadingBlanks + 1
                                    if (dayNumber in 1..daysInMonth) {
                                        CalendarDayCell(
                                            date = visibleMonth.atDay(dayNumber),
                                            selectedDate = selectedDate,
                                            today = today,
                                            markedDays = markedDays,
                                            onClick = onSelectDate,
                                            interactive = !collapsed,
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .graphicsLayer { alpha = collapse.coerceIn(0f, 1f) },
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        weekDates.forEach { date ->
                            CalendarDayCell(
                                date = date,
                                selectedDate = selectedDate,
                                today = today,
                                markedDays = markedDays,
                                onClick = { picked ->
                                    val targetMonth = YearMonth.from(picked)
                                    if (targetMonth != visibleMonth) {
                                        monthEpochDay = targetMonth.atDay(1).toEpochDay()
                                    }
                                    onSelectDate(picked)
                                },
                                interactive = collapsed,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(6.dp))

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                // 只观察列表区域的手指按下 / 抬起，不消费事件：松手时用速度与当前进度决定收起或展开
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        listDragging = true
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            tracker.addPosition(change.uptimeMillis, change.position)
                            if (!change.pressed) break
                        }
                        listReleaseVelocity = tracker.calculateVelocity().y
                        listDragging = false
                        calendarSettleTick += 1
                    }
                }
                .nestedScroll(calendarScrollConnection)
                .scrollEdge(listState, behavior)
                .nestedScroll(behavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "day-header") {
                SectionHeader(
                    title = "${selectedDate.monthValue}月${selectedDate.dayOfMonth}日 " +
                        DateUtils.weekdayLong(selectedDate.dayOfWeek.value) +
                        if (selectedDate == today) " · 今天" else "",
                    summary = if (dayTotal == 0) {
                        null
                    } else {
                        "任务 ${dayTasks.size} · 目标 ${dayLongTerms.size} · 打卡 ${dayHabits.size}"
                    },
                )
            }
            if (dayTotal == 0) {
                item(key = "day-empty") {
                    EmptyStateCard(
                        icon = NexioIcons.Weeks,
                        title = "这一天没有安排",
                        summary = "点右下角 + 新建",
                    )
                }
            }
            if (dayTasks.isNotEmpty()) {
                item(key = "day-task-header") {
                    SectionHeader(title = "单次任务", summary = "${dayTasks.size} 项")
                }
                items(items = dayTasks, key = { "day-task-${it.id}" }) { task ->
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
            if (dayLongTerms.isNotEmpty()) {
                item(key = "day-long-header") {
                    SectionHeader(title = "长期目标", summary = "${dayLongTerms.size} 个")
                }
                items(items = dayLongTerms, key = { "day-long-${it.id}" }) { task ->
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
            if (dayHabits.isNotEmpty()) {
                item(key = "day-habit-header") {
                    val checkedHabits = dayHabits.count { HabitStats.isChecked(it, selectedDate) }
                    SectionHeader(
                        title = "打卡习惯",
                        summary = "已打卡 $checkedHabits / ${dayHabits.size}",
                    )
                }
                items(items = dayHabits, key = { "day-habit-${it.id}" }) { habit ->
                    CalendarHabitCard(
                        habit = habit,
                        date = selectedDate,
                        onToggle = { repository.toggleCheckIn(habit.id, selectedDate) },
                        onClick = { onEditHabit(habit) },
                    )
                }
            }
        }

        // 本页（所选日期）任务批量编辑操作栏：玻璃按钮悬浮在底部导航栏上方
        TaskBatchActionBar(
            state = batch,
            allTaskIds = (dayTasks + dayLongTerms).map { it.id }.distinct(),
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

    // 点击顶部「xxxx年x月」弹出的年月日快速选择器：允许回看过去日期，确认后直接跳到所选日期
    DatePickerDialog(
        show = showDatePicker,
        title = "选择日期",
        initialDate = selectedDate,
        backdrop = backdrop,
        allowPast = true,
        onDismissRequest = { showDatePicker = false },
        onConfirm = { picked ->
            showDatePicker = false
            val pickedMonth = YearMonth.from(picked)
            if (pickedMonth != visibleMonth) {
                monthEpochDay = pickedMonth.atDay(1).toEpochDay()
            }
            onSelectDate(picked)
        },
    )
}

/** 日历单个日期格子：选中 / 今天底色 + 日期数字 + 有任务或打卡记录时的小圆点。 */
@Composable
private fun RowScope.CalendarDayCell(
    date: LocalDate,
    selectedDate: LocalDate,
    today: LocalDate,
    markedDays: Set<LocalDate>,
    onClick: (LocalDate) -> Unit,
    interactive: Boolean,
) {
    val scheme = NexioTheme.colorScheme
    val isSelected = date == selectedDate
    val isToday = date == today
    val background = when {
        isSelected -> scheme.primary
        isToday -> scheme.primary.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .continuousClip(13.dp)
                .continuousBackground(background, 13.dp)
                .then(
                    if (interactive) {
                        Modifier.clickable { onClick(date) }
                    } else {
                        Modifier
                    },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            NexioText(
                text = date.dayOfMonth.toString(),
                style = NexioTheme.textStyles.footnote1,
                color = when {
                    isSelected -> scheme.onPrimary
                    isToday -> scheme.primary
                    else -> scheme.onSurface
                },
                maxLines = 1,
            )
            Spacer(Modifier.height(1.dp))
            if (date in markedDays) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .continuousBackground(
                            if (isSelected) scheme.onPrimary else scheme.primary,
                            2.dp,
                        ),
                )
            } else {
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

/** 日历选中日期的打卡习惯卡片：按钮直接对选中日期打卡 / 取消打卡。 */
@Composable
private fun CalendarHabitCard(
    habit: Habit,
    date: LocalDate,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val muted = scheme.onSurfaceVariantSummary
    val checked = HabitStats.isChecked(habit, date)
    val streak = HabitStats.currentStreak(habit, date)

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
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
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                NexioText(
                    text = habit.name,
                    style = NexioTheme.textStyles.title4,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.size(3.dp))
                NexioText(
                    text = if (streak > 0) "连续 $streak ${habit.period.streakUnit}" else "按计划坚持打卡",
                    style = NexioTheme.textStyles.footnote1,
                    color = if (streak > 0) scheme.primary else muted,
                    maxLines = 1,
                )
            }
        }
        if (habit.note.isNotBlank()) {
            Spacer(Modifier.size(8.dp))
            NexioText(
                text = habit.note,
                style = NexioTheme.textStyles.body2,
                color = muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (habit.tags.isNotEmpty()) {
            Spacer(Modifier.size(8.dp))
            TaskTagRow(tags = habit.tags)
        }
        Spacer(Modifier.size(12.dp))
        Button(
            onClick = onToggle,
            modifier = Modifier.fillMaxWidth(),
            colors = if (checked) {
                ButtonDefaults.buttonColors()
            } else {
                ButtonDefaults.buttonColorsPrimary()
            },
        ) {
            Icon(
                imageVector = if (checked) NexioIcons.Basic.Check else NexioIcons.Alarm,
                contentDescription = null,
                tint = LocalContentColor.current,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(6.dp))
            NexioText(
                text = if (checked) "已打卡" else "打卡",
                style = NexioTheme.textStyles.button,
                color = LocalContentColor.current,
            )
        }
    }
}
