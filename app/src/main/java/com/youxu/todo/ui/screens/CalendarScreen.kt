package com.youxu.todo.ui.screens

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.divider.VerticalDivider
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.ExpandMore
import com.haooz.nexioui.icon.extended.Months
import com.haooz.nexioui.icon.extended.Stopwatch
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.motion.morphContentAlpha
import com.haooz.nexioui.motion.morphPage
import com.haooz.nexioui.motion.rememberMorphTransition
import com.haooz.nexioui.surface.Surface
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.window.ScreenCornerRadiiPx
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.AppData
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.HabitStats
import com.youxu.todo.data.LunarDate
import com.youxu.todo.data.Task
import com.youxu.todo.data.TaskKind
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.ui.components.LongTermCard
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.components.TaskBatchActionBar
import com.youxu.todo.ui.components.TaskCard
import com.youxu.todo.ui.components.TaskTagRow
import com.youxu.todo.ui.components.priorityColor
import com.youxu.todo.ui.components.rememberTaskBatchState
import com.youxu.todo.ui.sheets.DatePickerDialog
import com.youxu.todo.ui.theme.AppMotion
import com.youxu.todo.ui.theme.appGlassSurface
import com.youxu.todo.ui.theme.appShadow
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

// 月份横向翻页范围：2000-01 ~ 2119-12（共 1440 个月）
private val MONTH_ANCHOR = YearMonth.of(2000, 1)
private const val MONTH_PAGE_COUNT = 120 * 12

// 日期横向翻页范围：1970-01-01 ~ 2100-12-31（约 4.8 万天）
private val DAY_ANCHOR: LocalDate = LocalDate.of(1970, 1, 1)
private val DAY_ANCHOR_EPOCH: Long = DAY_ANCHOR.toEpochDay()
private const val DAY_PAGE_COUNT = 47847

// 单日展开卡片固定尺寸（px）：宽 1087、高 1793
private const val DAY_CARD_WIDTH_PX = 1087f
private const val DAY_CARD_HEIGHT_PX = 1793f

private fun monthPageIndex(month: YearMonth): Int =
    ((month.year - MONTH_ANCHOR.year) * 12 + (month.monthValue - MONTH_ANCHOR.monthValue))
        .coerceIn(0, MONTH_PAGE_COUNT - 1)

private fun monthFromPage(page: Int): YearMonth = MONTH_ANCHOR.plusMonths(page.toLong())

private fun dayPageIndex(date: LocalDate): Int =
    (date.toEpochDay() - DAY_ANCHOR_EPOCH).toInt().coerceIn(0, DAY_PAGE_COUNT - 1)

private fun dateFromDayPage(page: Int): LocalDate = DAY_ANCHOR.plusDays(page.toLong())

/**
 * 日历页：
 * - 全屏月历，横向滑动切换月份；顶部居中椭圆玻璃按钮显示当前日期数字，点击弹出年月日选择器；
 * - 日期格子以分割线分隔；点击任意日期由根层 [CalendarDayOverlay] 通过 NexioUI 形态转场展开缩短的单日卡片；
 * - 非今天时底部导航栏上方滑出与导航栏同材质渲染的「今天」玻璃胶囊。
 */
@Composable
fun CalendarScreen(
    data: AppData,
    contentPadding: PaddingValues,
    backdrop: GlassBackdrop,
    inlineBackdrop: GlassBackdrop,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onOpenDay: (LocalDate, Rect?) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val today = remember { DateUtils.today() }
    var showDatePicker by remember { mutableStateOf(false) }

    val monthPagerState = rememberPagerState(
        initialPage = monthPageIndex(YearMonth.from(selectedDate)),
    ) { MONTH_PAGE_COUNT }
    val visibleMonth = monthFromPage(monthPagerState.currentPage)
    val selectedMonth = YearMonth.from(selectedDate)

    // 月份翻页落定后同步选中日期：切到包含今天的月份选今天，其余选 1 号
    val latestSelectedDate by rememberUpdatedState(selectedDate)
    val latestOnSelectDate by rememberUpdatedState(onSelectDate)
    LaunchedEffect(monthPagerState) {
        snapshotFlow { monthPagerState.settledPage }.collect { page ->
            val month = monthFromPage(page)
            if (YearMonth.from(latestSelectedDate) != month) {
                val candidate = if (month == YearMonth.from(today)) today else month.atDay(1)
                latestOnSelectDate(candidate)
            }
        }
    }
    // 外部日期变化（日期选择器 / 日期卡片滑动 / 回到今天）时把月份页滑到对应月份
    LaunchedEffect(selectedMonth) {
        val target = monthPageIndex(selectedMonth)
        if (target != monthPagerState.currentPage && !monthPagerState.isScrollInProgress) {
            monthPagerState.animateScrollToPage(target, animationSpec = AppMotion.settle())
        }
    }

    val tasksByDate = remember(data.tasks) {
        data.tasks
            .filter { it.dueAt != null }
            .groupBy { DateUtils.toLocalDate(it.dueAt!!) }
            .mapValues { (_, list) ->
                list.sortedWith(
                    compareBy<Task> { if (it.completed) 1 else 0 }
                        .thenBy { it.priority.ordinal }
                        .thenBy { it.dueAt ?: Long.MAX_VALUE }
                )
            }
    }
    val dateLabel = remember(selectedDate) {
        "${selectedDate.year}.${DateUtils.two(selectedDate.monthValue)}.${DateUtils.two(selectedDate.dayOfMonth)}"
    }
    val showToday = visibleMonth != YearMonth.from(today) || selectedDate != today
    val glassContainerColor = scheme.surfaceContainer.copy(alpha = 0.68f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding())
            .padding(bottom = contentPadding.calculateBottomPadding()),
    ) {
        // ── 居中椭圆日期按钮（显示日期数字，点击选择年月日） ─────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .appShadow(cornerRadius = 19.dp, elevation = 4.dp)
                    .continuousClip(19.dp)
                    .clickable(role = Role.Button) { showDatePicker = true },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .appGlassSurface(
                            backdrop = inlineBackdrop,
                            shape = ContinuousCapsule(),
                            containerColor = glassContainerColor,
                        ),
                )
                NexioText(
                    text = dateLabel,
                    style = NexioTheme.textStyles.title4,
                    color = scheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }

        // ── 星期标题（周日在前，周末主色） ─────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .padding(horizontal = 10.dp),
        ) {
            listOf("日", "一", "二", "三", "四", "五", "六").forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = label,
                        style = NexioTheme.textStyles.footnote2,
                        color = if (index == 0 || index == 6) {
                            scheme.primary
                        } else {
                            scheme.onSurfaceVariantSummary
                        },
                        maxLines = 1,
                    )
                }
            }
        }

        // ── 月份网格横向翻页 ─────────────────────────────────────────
        HorizontalPager(
            state = monthPagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            beyondViewportPageCount = 1,
        ) { page ->
            val month = monthFromPage(page)
            val monthHabitDays = remember(data.habits, month) {
                val days = buildSet {
                    for (day in 1..month.lengthOfMonth()) {
                        val date = month.atDay(day)
                        if (data.habits.any { HabitStats.isScheduled(it, date) }) add(date)
                    }
                }
                days
            }
            MonthGrid(
                month = month,
                selectedDate = selectedDate,
                today = today,
                tasksByDate = tasksByDate,
                habitDays = monthHabitDays,
                onDayClick = { date, bounds ->
                    onSelectDate(date)
                    onOpenDay(date, bounds)
                },
            )
        }

        // ── 底部「今天」玻璃胶囊：从底部导航栏后方滑出，渲染与导航栏一致 ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = showToday,
                enter = fadeIn(animationSpec = AppMotion.enter()) +
                    slideInVertically(animationSpec = AppMotion.springy()) { it },
                exit = fadeOut(animationSpec = AppMotion.exit()) +
                    slideOutVertically(animationSpec = AppMotion.exit()) { it },
            ) {
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .appShadow(cornerRadius = 20.dp, elevation = 4.dp)
                        .continuousClip(20.dp)
                        .clickable(role = Role.Button) { onSelectDate(today) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .appGlassSurface(
                                backdrop = inlineBackdrop,
                                shape = ContinuousCapsule(),
                                containerColor = glassContainerColor,
                            ),
                    )
                    NexioText(
                        text = "今天",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.primary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 22.dp),
                    )
                }
            }
        }
    }

    // 原有的年月日选择器：允许回看过去日期，确认后跳转到所选日期所在月份并选中
    DatePickerDialog(
        show = showDatePicker,
        title = "选择日期",
        initialDate = selectedDate,
        backdrop = backdrop,
        allowPast = true,
        onDismissRequest = { showDatePicker = false },
        onConfirm = { picked ->
            showDatePicker = false
            onSelectDate(picked)
        },
    )
}
/** 单月 6 行 × 7 列日历网格，格子之间使用 NexioUI 分割线。 */
@Composable
private fun MonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    tasksByDate: Map<LocalDate, List<Task>>,
    habitDays: Set<LocalDate>,
    onDayClick: (LocalDate, Rect?) -> Unit,
) {
    val daysInMonth = month.lengthOfMonth()
    // 周日在第一列：DayOfWeek.value 周一=1..周日=7
    val leadingBlanks = month.atDay(1).dayOfWeek.value % 7
    Column(modifier = Modifier.fillMaxSize()) {
        for (row in 0 until 6) {
            if (row > 0) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                for (col in 0 until 7) {
                    if (col > 0) {
                        VerticalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    }
                    val dayNumber = row * 7 + col - leadingBlanks + 1
                    if (dayNumber in 1..daysInMonth) {
                        val date = month.atDay(dayNumber)
                        CalendarMonthCell(
                            date = date,
                            selected = date == selectedDate,
                            today = date == today,
                            tasks = tasksByDate[date].orEmpty(),
                            hasHabit = date in habitDays,
                            onClick = { bounds -> onDayClick(date, bounds) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

/** 月历日期格子：选中 / 今天圆圈 + 农历 + 任务小条 / 习惯圆点。 */
@Composable
private fun CalendarMonthCell(
    date: LocalDate,
    selected: Boolean,
    today: Boolean,
    tasks: List<Task>,
    hasHabit: Boolean,
    onClick: (Rect?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val lunar = remember(date) { LunarDate.of(date) }
    val weekend = date.dayOfWeek.value == 6 || date.dayOfWeek.value == 7
    val dayColor = when {
        selected -> scheme.onPrimary
        today || weekend -> scheme.primary
        else -> scheme.onSurface
    }
    val boundsHolder = remember { arrayOfNulls<Rect>(1) }
    Box(modifier = modifier.padding(2.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { boundsHolder[0] = it.boundsInRoot() }
                .continuousClip(12.dp)
                .clickable(role = Role.Button) { onClick(boundsHolder[0]) }
                .padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .continuousBackground(
                        color = when {
                            selected -> scheme.primary
                            today -> scheme.primary.copy(alpha = 0.14f)
                            else -> Color.Transparent
                        },
                        cornerRadius = 13.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = date.dayOfMonth.toString(),
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = if (selected || today) FontWeight.Medium else FontWeight.Normal,
                    color = dayColor,
                    maxLines = 1,
                )
            }
            NexioText(
                text = lunar?.shortLabel ?: if (date.dayOfMonth == 1) "${date.monthValue}月" else "",
                style = NexioTheme.textStyles.footnote2,
                color = if (selected) scheme.primary else scheme.onSurfaceVariantSummary,
                maxLines = 1,
                modifier = Modifier.padding(top = 1.dp),
            )
            if (tasks.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    tasks.take(2).forEach { task ->
                        val taskColor = if (task.completed) {
                            scheme.onSurfaceVariantSummary
                        } else {
                            priorityColor(task.priority)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .continuousBackground(taskColor.copy(alpha = 0.15f), 4.dp)
                                .padding(horizontal = 3.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            NexioText(
                                text = task.title,
                                style = NexioTheme.textStyles.footnote2,
                                color = taskColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else if (hasHabit) {
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .continuousBackground(
                            if (selected) scheme.onPrimary else scheme.primary,
                            2.dp,
                        ),
                )
            }
        }
    }
}
/**
 * 日期展开卡片（挂在根层，覆盖顶栏 / 底栏）：
 * - 通过 NexioUI [rememberMorphTransition] 从被点击的日期格子形变展开为固定 1087 × 1793 px 的单日卡片；
 * - 卡内横向翻页切换相邻日期；关闭按钮 / 点击卡片外遮罩关闭（不接管左右返回手势）。
 */
@Composable
fun CalendarDayOverlay(
    date: LocalDate,
    sourceRect: Rect?,
    data: AppData,
    repository: TodoRepository,
    inlineBackdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onDayChanged: (LocalDate) -> Unit,
    onEditTask: (Task) -> Unit,
    onEditHabit: (Habit) -> Unit,
    onAddTask: (LocalDate) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val scheme = NexioTheme.colorScheme
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        // 单日展开卡片固定尺寸 1087 × 1793 px，在屏幕中水平 / 垂直居中
        val cardWidthPx = DAY_CARD_WIDTH_PX
        val cardHeightPx = DAY_CARD_HEIGHT_PX
        val cardLeftPx = (widthPx - cardWidthPx) / 2f
        val cardTopPx = (heightPx - cardHeightPx) / 2f
        val cornerPx = with(density) { 28.dp.toPx() }
        val screenCorners = remember(cornerPx) { ScreenCornerRadiiPx.uniform(cornerPx) }
        // 形变坐标系以目标卡片左上角为原点，源日期格子的根坐标需换算到卡片局部坐标
        val localSource = remember(sourceRect, cardLeftPx, cardTopPx) {
            sourceRect?.let { r ->
                Rect(
                    left = r.left - cardLeftPx,
                    top = r.top - cardTopPx,
                    right = r.right - cardLeftPx,
                    bottom = r.bottom - cardTopPx,
                )
            }
        }
        val morph = rememberMorphTransition(
            cardLeft = localSource?.left ?: 0f,
            cardTop = localSource?.top ?: 0f,
            cardWidth = localSource?.width ?: cardWidthPx,
            cardHeight = localSource?.height ?: cardHeightPx,
            screenWidth = cardWidthPx,
            screenHeight = cardHeightPx,
            screenCornerRadius = screenCorners,
            startCornerRadiusDp = 12f,
            onBackStart = {},
            onBack = onDismiss,
            // 关闭方式限定为「点击卡片外区域」与卡片内关闭按钮：禁用左右返回手势的预测性收起，
            // 并在系统返回完成时拦截为回弹（settleBack），不触发收起转场
            interceptBack = { true },
            predictiveBackEnabled = { false },
            sourceBounds = { localSource },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = morph.state.value.bgAlpha.coerceIn(0f, 0.5f)
                    if (alpha > 0f) drawRect(Color.Black.copy(alpha = alpha))
                },
        ) {
            // 卡片外遮罩区域：单击关闭卡片（卡片自身会拦截点击，不会穿透到这里）
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(morph) {
                        detectTapGestures(onTap = { morph.close() })
                    },
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(
                        width = with(density) { cardWidthPx.toDp() },
                        height = with(density) { cardHeightPx.toDp() },
                    )
                    .morphPage(morph)
                    .background(scheme.surface, ContinuousRoundedRectangle(28.dp))
                    // 拦截卡片内的点击（含空白区域），避免穿透到外层遮罩触发关闭
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .morphContentAlpha(morph),
                ) {
                    DayOverlayContent(
                        initialDate = date,
                        data = data,
                        repository = repository,
                        inlineBackdrop = inlineBackdrop,
                        onDismiss = { morph.close() },
                        onDayChanged = onDayChanged,
                        onEditTask = onEditTask,
                        onEditHabit = onEditHabit,
                        onAddTask = onAddTask,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayOverlayContent(
    initialDate: LocalDate,
    data: AppData,
    repository: TodoRepository,
    inlineBackdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onDayChanged: (LocalDate) -> Unit,
    onEditTask: (Task) -> Unit,
    onEditHabit: (Habit) -> Unit,
    onAddTask: (LocalDate) -> Unit,
) {
    val today = remember { DateUtils.today() }
    val scope = rememberCoroutineScope()
    val dayPagerState = rememberPagerState(
        initialPage = dayPageIndex(initialDate),
    ) { DAY_PAGE_COUNT }
    val latestOnDayChanged by rememberUpdatedState(onDayChanged)
    LaunchedEffect(dayPagerState) {
        snapshotFlow { dayPagerState.settledPage }.collect { page ->
            latestOnDayChanged(dateFromDayPage(page))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = dayPagerState,
            modifier = Modifier.fillMaxSize(),
            pageSpacing = 0.dp,
            beyondViewportPageCount = 1,
        ) { page ->
            val pageDate = dateFromDayPage(page)
            DayCardPage(
                date = pageDate,
                today = today,
                data = data,
                repository = repository,
                inlineBackdrop = inlineBackdrop,
                onDismiss = onDismiss,
                onGoToday = {
                    scope.launch {
                        dayPagerState.animateScrollToPage(
                            dayPageIndex(today),
                            animationSpec = AppMotion.settle(),
                        )
                    }
                },
                onEditTask = onEditTask,
                onEditHabit = onEditHabit,
                onAddTask = onAddTask,
                modifier = Modifier
                    .fillMaxSize()
                    // 相邻日期卡片缩小 / 淡出一点点，形成侧边露出的层叠观感（仅读绘制阶段，不触发重组）
                    .graphicsLayer {
                        val pageOffset = (
                            (dayPagerState.currentPage - page) + dayPagerState.currentPageOffsetFraction
                            ).absoluteValue.coerceIn(0f, 1f)
                        val scale = 1f - pageOffset * 0.05f
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - pageOffset * 0.35f
                    },
            )
        }
    }
}
/** 单日全屏卡片：大日期标题 + 农历 / 今天入口 + 当天任务 / 目标 / 习惯列表 + 新建按钮。 */
@Composable
private fun DayCardPage(
    date: LocalDate,
    today: LocalDate,
    data: AppData,
    repository: TodoRepository,
    inlineBackdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onGoToday: () -> Unit,
    onEditTask: (Task) -> Unit,
    onEditHabit: (Habit) -> Unit,
    onAddTask: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val now = System.currentTimeMillis()
    val batch = rememberTaskBatchState()
    val lunar = remember(date) { LunarDate.of(date) }

    val dayTasks = remember(date, data.tasks) {
        data.tasks
            .filter {
                it.kind == TaskKind.SIMPLE && it.dueAt != null &&
                    DateUtils.toLocalDate(it.dueAt) == date
            }
            .sortedWith(
                compareBy<Task> { if (it.completed) 1 else 0 }
                    .thenBy { it.priority.ordinal }
                    .thenBy { it.dueAt ?: Long.MAX_VALUE }
            )
    }
    val dayLongTerms = remember(date, data.tasks) {
        data.tasks
            .filter {
                it.isLongTerm && it.dueAt != null &&
                    DateUtils.toLocalDate(it.dueAt) == date
            }
            .sortedWith(compareBy<Task> { if (it.completed) 1 else 0 }.thenBy { it.priority.ordinal })
    }
    val dayHabits = remember(date, data.habits) {
        data.habits
            .filter { HabitStats.isScheduled(it, date) }
            .sortedWith(
                compareBy<Habit> { if (HabitStats.isChecked(it, date)) 1 else 0 }
                    .thenBy { it.name }
            )
    }
    val dayTotal = dayTasks.size + dayLongTerms.size + dayHabits.size

    Card(
        modifier = modifier.appShadow(cornerRadius = 28.dp, elevation = 12.dp),
        cornerRadius = 28.dp,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = scheme.surface, contentColor = scheme.onSurface),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 卡片头部：日期 + 今天胶囊 / 入口 + 农历 + 关闭按钮 ─────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NexioText(
                            text = "${DateUtils.two(date.monthValue)}月${DateUtils.two(date.dayOfMonth)}日 " +
                                DateUtils.weekdayLong(date.dayOfWeek.value),
                            style = NexioTheme.textStyles.title3,
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                        if (date == today) {
                            Box(
                                modifier = Modifier
                                    .continuousBackground(scheme.primary, 12.dp)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                            ) {
                                NexioText(
                                    text = "今天",
                                    style = NexioTheme.textStyles.footnote2,
                                    color = scheme.onPrimary,
                                    maxLines = 1,
                                )
                            }
                        } else {
                            FlatTextButton(
                                text = "今天",
                                onClick = onGoToday,
                                minWidth = 44.dp,
                                minHeight = 28.dp,
                                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                textStyle = NexioTheme.textStyles.footnote1,
                            )
                        }
                    }
                    if (lunar != null) {
                        NexioText(
                            text = lunar.fullLabel,
                            style = NexioTheme.textStyles.footnote1,
                            color = scheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                FlatIconButton(
                    onClick = onDismiss,
                    backgroundColor = scheme.secondaryContainer,
                    modifier = Modifier.size(38.dp),
                    minWidth = 38.dp,
                    minHeight = 38.dp,
                    content = {
                        Icon(
                            imageVector = NexioIcons.Close,
                            contentDescription = "关闭",
                            tint = scheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (dayTotal == 0) {
                    DayEmptyContent(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "day-summary") {
                            NexioText(
                                text = "任务 ${dayTasks.size} · 目标 ${dayLongTerms.size} · 打卡 ${dayHabits.size}",
                                style = NexioTheme.textStyles.footnote1,
                                color = scheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(start = 4.dp),
                            )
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
                                    onLongClick = {
                                        if (batch.active) batch.toggle(task.id) else batch.enterWith(task.id)
                                    },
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
                                    onToggleMilestone = { milestoneId ->
                                        repository.toggleMilestone(task.id, milestoneId)
                                    },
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
                        if (dayHabits.isNotEmpty()) {
                            item(key = "day-habit-header") {
                                val checkedHabits = dayHabits.count { HabitStats.isChecked(it, date) }
                                SectionHeader(
                                    title = "打卡习惯",
                                    summary = "已打卡 $checkedHabits / ${dayHabits.size}",
                                )
                            }
                            items(items = dayHabits, key = { "day-habit-${it.id}" }) { habit ->
                                CalendarHabitCard(
                                    habit = habit,
                                    date = date,
                                    onToggle = { repository.toggleCheckIn(habit.id, date) },
                                    onClick = { onEditHabit(habit) },
                                )
                            }
                        }
                    }
                }

                if (batch.active) {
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
                            .padding(bottom = 14.dp),
                    )
                } else {
                    // 新建按钮：主题主色圆形悬浮按钮（与截图中的橙色 + 按钮对应）
                    Surface(
                        onClick = { onAddTask(date) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp, bottom = 18.dp)
                            .size(52.dp)
                            .appShadow(cornerRadius = 26.dp, elevation = 6.dp),
                        shape = ContinuousRoundedRectangle(26.dp),
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = NexioIcons.Add,
                                contentDescription = "新建任务",
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 当天没有事项时的空状态（居中图标 + 提示文案）。 */
@Composable
private fun DayEmptyContent(modifier: Modifier = Modifier) {
    val scheme = NexioTheme.colorScheme
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .continuousBackground(scheme.primary.copy(alpha = 0.12f), 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NexioIcons.Tasks,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        NexioText(
            text = "当前无任务",
            style = NexioTheme.textStyles.title4,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        NexioText(
            text = "点击右下角 + 创建任务",
            style = NexioTheme.textStyles.body2,
            color = scheme.onSurfaceVariantSummary,
        )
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
