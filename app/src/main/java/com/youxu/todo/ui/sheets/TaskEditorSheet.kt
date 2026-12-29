package com.youxu.todo.ui.sheets

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.blurbottomsheet.BackdropHolder
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Remove
import com.haooz.nexioui.icon.extended.Tune
import com.haooz.nexioui.nativetextfield.NativeTextField
import com.haooz.nexioui.navigationback.NavigationBackHandlerFor
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.Milestone
import com.youxu.todo.data.Priority
import com.youxu.todo.data.Task
import com.youxu.todo.data.TaskKind
import com.youxu.todo.data.cleanTagName
import com.youxu.todo.data.newId
import com.youxu.todo.ui.components.FieldLabel
import com.youxu.todo.ui.components.SelectableChip
import com.youxu.todo.ui.theme.AppMotion
import java.time.LocalDate
import kotlinx.coroutines.delay

/**
 * 事项编辑器（底部玻璃弹窗），采用「一级主页面 + 高级选项二级页面」两层结构：
 *
 * 一级页面（不可上下滑动，高度由最下方组件距操作导航栏 30px 决定）：
 * - 任务标题输入框（新建时弹出后自动聚焦并唤起键盘）；
 * - 优先级 / 任务类型折叠选择行（NexioUI 弹簧水平伸缩：选中一项后展开选项，另一项缩成圆形图标）；
 * - 「高级选项」入口。
 *
 * 二级页面（可上下滑动，内容最高点位于顶部返回按钮下方 30px）：
 * - 备注、截止日期 / 到点提醒、分组（标签）、里程碑、每周打卡日、打卡提醒等。
 *
 * 所有组件垂直间距统一为 30px（[SheetVerticalGapPx] 按屏幕密度换算为 dp）。
 * 同一份表单承载「新建单次任务」「新建长期目标」「新建打卡任务」「编辑任务」「编辑长期目标」，
 * 通过 [request] 的 token 重置内部状态；关闭时保留旧 request，退出动画期间表单不闪变。
 */
@Composable
fun TaskEditorSheet(
    show: Boolean,
    request: TaskEditorRequest,
    backdrop: GlassBackdrop,
    onDismissRequest: () -> Unit,
    onSave: (Task) -> Unit,
    onSaveHabit: (Habit) -> Unit,
    onDelete: (String) -> Unit,
    availableTags: List<String>,
    onAddTag: (String) -> Boolean,
) {
    val scheme = NexioTheme.colorScheme
    val existing = request.task
    val today = remember { DateUtils.today() }
    val sheetGap = rememberSheetGap()
    val sheetTopPadding = SheetHeaderActionBottom + sheetGap

    var title by remember(request) { mutableStateOf(existing?.title ?: "") }
    var notes by remember(request) { mutableStateOf(existing?.notes ?: "") }
    var kind by remember(request) { mutableStateOf(existing?.kind ?: request.defaultKind) }
    var priority by remember(request) { mutableStateOf(existing?.priority ?: Priority.P2) }
    var dueDate by remember(request) {
        mutableStateOf(existing?.dueAt?.let { DateUtils.toLocalDate(it) } ?: request.defaultDate)
    }
    var hasTime by remember(request) { mutableStateOf(existing?.hasTime ?: false) }
    var hour by remember(request) {
        mutableIntStateOf(existing?.dueAt?.let { DateUtils.toLocalDateTime(it).hour } ?: 9)
    }
    var minute by remember(request) {
        mutableIntStateOf(existing?.dueAt?.let { DateUtils.toLocalDateTime(it).minute } ?: 0)
    }
    var alarmEnabled by remember(request) { mutableStateOf(existing?.alarmEnabled ?: request.defaultAlarm) }
    var linkSystemAlarm by remember(request) { mutableStateOf(existing?.linkSystemAlarm ?: false) }
    var linkSystemCalendar by remember(request) { mutableStateOf(existing?.linkSystemCalendar ?: false) }
    var milestones by remember(request) {
        mutableStateOf(
            existing?.milestones?.map { milestone ->
                if (milestone.id.isBlank()) milestone.copy(id = newId()) else milestone
            } ?: emptyList()
        )
    }

    var weekdays by remember(request) { mutableStateOf(setOf(1, 2, 3, 4, 5, 6, 7)) }
    var weekdayError by remember(request) { mutableStateOf(false) }

    var showTitleError by remember(request) { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // 0 = 一级主页面；1 = 高级选项二级页面
    var level by remember(request) { mutableIntStateOf(0) }
    var expandedPanel by remember(request) { mutableStateOf(TaskOptionPanel.None) }
    // 新建时按钮先显示通用文字「优先级」「任务类型」；点击展开或编辑已有任务后视为已选择
    var priorityChosen by remember(request) { mutableStateOf(existing != null) }
    var kindChosen by remember(request) { mutableStateOf(existing != null) }
    // 仅新建页首次进入一级界面时自动聚焦标题并唤起键盘；从高级选项返回后不再抢焦点
    var titleAutoFocus by remember(request) { mutableStateOf(existing == null) }

    var selectedTags by remember(request) { mutableStateOf(existing?.tags ?: emptyList()) }
    var tagInput by remember(request) { mutableStateOf("") }
    var tagError by remember(request) { mutableStateOf<String?>(null) }

    val addTagFromInput: () -> Unit = {
        val name = cleanTagName(tagInput)
        when {
            name.isEmpty() -> tagError = "请输入标签名称"
            availableTags.any { it.equals(name, ignoreCase = true) } -> tagError = "标签已存在"
            !onAddTag(name) -> tagError = "标签添加失败，请重试"
            else -> {
                selectedTags = selectedTags + name
                tagInput = ""
                tagError = null
            }
        }
    }

    // 编辑已有任务时不允许切换为打卡任务（类型不同）；新建时可选单次 / 长期 / 打卡三种
    val kinds = remember(existing) {
        if (existing == null) TaskKind.entries.toList() else TaskKind.entries.filter { it != TaskKind.HABIT }
    }
    val isHabit = kind == TaskKind.HABIT
    val isLongTerm = kind == TaskKind.LONG_TERM

    // 关闭后复位子弹窗开关，避免下次打开残留
    LaunchedEffect(show) {
        if (!show) {
            showDatePicker = false
            showTimePicker = false
            showDeleteConfirm = false
        }
    }
    // 切换层级时滚动位置归零（二级页面从顶部开始显示）
    val scroll = rememberScrollState()
    LaunchedEffect(level) {
        scroll.scrollTo(0)
        if (level != 0) titleAutoFocus = false
    }
    // 截止日期被清空时，依赖它的提醒 / 系统闹钟同步失效（打卡任务不依赖截止日期）
    LaunchedEffect(dueDate, isHabit) {
        if (dueDate == null && !isHabit) {
            alarmEnabled = false
            linkSystemAlarm = false
            linkSystemCalendar = false
            hasTime = false
        }
        if (isHabit) {
            linkSystemAlarm = false
            linkSystemCalendar = false
        }
    }
    // 单次任务取消「精确到时间」后不再联动系统闹钟
    LaunchedEffect(hasTime) {
        if (!hasTime) linkSystemAlarm = false
    }

    val holder = remember { BackdropHolder() }
    val sheetTitle = if (existing == null) "新建${kind.label}" else "编辑${kind.label}"
    val dueDateLabel = dueDate?.let { date ->
        if (date.year == today.year) {
            "${date.monthValue}月${date.dayOfMonth}日"
        } else {
            "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
        }
    } ?: "未设置"
    val timeText = DateUtils.formatTime(hour, minute)
    val weekdaySummary = if (weekdays.isEmpty()) {
        "未选择任何一天"
    } else {
        "每周 " + weekdays.sorted().joinToString("、") { "周" + DateUtils.weekdayShort(it) } + " 打卡"
    }

    val onSaveClick: () -> Unit = {
        val trimmedTitle = title.trim()
        showTitleError = trimmedTitle.isEmpty()
        if (isHabit) weekdayError = weekdays.isEmpty()
        when {
            trimmedTitle.isEmpty() -> level = 0
            isHabit && weekdays.isEmpty() -> level = 1
            else -> {
                if (isHabit) {
                    // 「打卡任务」写入打卡习惯列表，之后可在打卡页与今日页打卡，并参与到点提醒
                    onSaveHabit(
                        Habit(
                            id = newId(),
                            name = trimmedTitle,
                            note = notes.trim(),
                            weekdays = weekdays.sorted(),
                            reminderHour = if (alarmEnabled) hour else null,
                            reminderMinute = if (alarmEnabled) minute else 0,
                            linkSystemAlarm = alarmEnabled && linkSystemAlarm,
                            createdAt = 0L,
                            checkIns = emptyList(),
                            tags = selectedTags,
                        ),
                    )
                } else {
                    val base = existing
                    val cleanMilestones = if (isLongTerm) {
                        milestones.mapNotNull { milestone ->
                            val text = milestone.title.trim()
                            if (text.isEmpty()) null else milestone.copy(title = text)
                        }
                    } else {
                        emptyList()
                    }
                    val date = dueDate
                    // 只按日期且开启提醒时，把触发时刻放在当天 09:00，避免午夜响铃
                    val dueAtFinal: Long? = when {
                        date == null -> null
                        isLongTerm -> if (alarmEnabled) DateUtils.toMillis(date, 9, 0) else DateUtils.startOfDay(date)
                        hasTime -> DateUtils.toMillis(date, hour, minute)
                        alarmEnabled -> DateUtils.toMillis(date, 9, 0)
                        else -> DateUtils.startOfDay(date)
                    }
                    val task = Task(
                        id = base?.id ?: newId(),
                        title = trimmedTitle,
                        notes = notes.trim(),
                        priority = priority,
                        kind = kind,
                        dueAt = dueAtFinal,
                        hasTime = !isLongTerm && hasTime,
                        completed = base?.completed ?: false,
                        completedAt = base?.completedAt,
                        createdAt = base?.createdAt ?: 0L,
                        alarmEnabled = alarmEnabled && date != null,
                        linkSystemAlarm = !isLongTerm && hasTime && alarmEnabled && linkSystemAlarm,
                        linkSystemCalendar = date != null && linkSystemCalendar,
                        systemCalendarEventId = base?.systemCalendarEventId,
                        milestones = cleanMilestones,
                        tags = selectedTags,
                    )
                    onSave(task)
                }
            }
        }
    }

    val actionBounds = rememberSheetActionBounds()
    val contentKey = listOf(
        level, title, notes, kind, priority, dueDate, hasTime, hour, minute,
        alarmEnabled, linkSystemAlarm, linkSystemCalendar, milestones, weekdays, showTitleError, weekdayError,
        showDatePicker, showTimePicker, showDeleteConfirm, show,
        selectedTags, availableTags, tagInput, tagError,
        expandedPanel, priorityChosen, kindChosen,
    )

    // 一级主页面 / 二级高级选项切换：以底部为缩放锚点做轻量缩放入场，
    // 避免缩放时底边离开屏幕下沿而露出下方页面
    val levelScale = remember(request) { Animatable(1f) }
    var levelInitialized by remember(request) { mutableStateOf(false) }
    LaunchedEffect(level) {
        if (!levelInitialized) {
            levelInitialized = true
            return@LaunchedEffect
        }
        levelScale.snapTo(0.94f)
        levelScale.animateTo(1f, AppMotion.springy())
    }

    // 新建页弹出前先唤起并等待键盘升到最高位，再让底部弹窗整体跟上，避免弹窗上升中途
    // 键盘高度变化导致分两段跳动。用一个不可见的输入框提前占住焦点，弹窗出现后自动退出。
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    var sheetReady by remember(request) { mutableStateOf(existing != null) }
    var holdImeProxy by remember(request) { mutableStateOf(false) }
    LaunchedEffect(show, existing) {
        if (!show) {
            sheetReady = existing != null
            holdImeProxy = false
            return@LaunchedEffect
        }
        if (existing != null) {
            sheetReady = true
            holdImeProxy = false
            return@LaunchedEffect
        }
        holdImeProxy = true
        val startedAt = SystemClock.uptimeMillis()
        var lastHeight = -1
        var lastChangeAt = startedAt
        while (true) {
            val now = SystemClock.uptimeMillis()
            val height = imeInsets.getBottom(density)
            if (height != lastHeight) {
                lastHeight = height
                lastChangeAt = now
            }
            val settled = height > 0 && now - lastChangeAt >= 90
            if (settled || now - startedAt >= 600) break
            delay(16)
        }
        sheetReady = true
        // 占位输入框继续保留到弹窗关闭：NativeTextField 离开组合时会主动收起输入法并清除焦点，
        // 若此时提前移除会把已交给标题输入框的键盘一并关掉；关闭弹窗时随组合一起释放。
    }
    if (show && existing == null && holdImeProxy) {
        Box(
            modifier = Modifier
                .size(1.dp)
                .graphicsLayer { alpha = 0f },
        ) {
            NativeTextField(
                value = "",
                onValueChange = {},
                requestFocus = true,
                singleLine = true,
            )
        }
    }

    BlurBottomSheet(
        show = show && sheetReady,
        title = if (level == 0) sheetTitle else "高级选项",
        dimBackground = true,
        // 一级页面高度跟随内容（最下方组件距操作导航栏 30px），二级页面超出屏幕时可上下滑动
        isAlwaysExpanded = false,
        onDismissRequest = onDismissRequest,
        onSheetContentBackdropCreated = { holder.value = it },
        liquidGlassBackdrop = backdrop,
        // 顶部渐进模糊改由内容层自绘（精确限制到操作按钮下方 30px），标题栏按钮常驻玻璃底
        startAction = {
            if (level == 0) {
                SheetCloseAction(onClose = onDismissRequest, backdrop = backdrop, alwaysGlass = true)
            } else {
                SheetGlassAction(
                    icon = NexioIcons.ChevronBackward,
                    contentDescription = "返回",
                    onClick = { level = 0 },
                    backdrop = backdrop,
                    modifier = Modifier.padding(start = 18.dp),
                    alwaysGlass = true,
                )
            }
        },
        endAction = {
            // 对勾按钮：与左侧关闭 / 返回按钮同尺寸、同边距，始终关于页面垂直轴对称
            SheetGlassAction(
                icon = NexioIcons.Basic.Check,
                contentDescription = if (existing == null) "完成" else "保存",
                onClick = onSaveClick,
                backdrop = backdrop,
                modifier = Modifier
                    .padding(end = 18.dp)
                    .trackSheetActionBounds(actionBounds),
                alwaysGlass = true,
                iconTint = scheme.primary,
            )
        },
        contentRecordKey = contentKey,
        contentMustRecord = { scroll.isScrollInProgress },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val scale = levelScale.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    scaleX = scale
                    scaleY = scale
                    val progress = ((scale - 0.94f) / 0.06f).coerceIn(0f, 1f)
                    alpha = 0.55f + 0.45f * progress
                },
        ) {
        SheetFormContent(
            actionBounds = actionBounds,
            scroll = scroll,
            recordKey = contentKey,
            spacing = sheetGap,
            topPadding = sheetTopPadding,
            bottomPadding = sheetGap,
            fillHeight = false,
            scrollable = level == 1,
        ) {
            CompositionLocalProvider(LocalEditorSpacing provides sheetGap) {
                if (level == 0) {
                    // ── 一级界面：标题 + 优先级 / 任务类型折叠选择 + 高级选项入口（不可滚动） ──
                    EditorCard {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextField(
                                value = title,
                                onValueChange = {
                                    val maxLength = if (isHabit) 40 else 60
                                    if (it.length <= maxLength) {
                                        title = it
                                        if (showTitleError && it.isNotBlank()) showTitleError = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = if (isHabit) "习惯名称（必填）" else "任务标题（必填）",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                // 新建页弹出后默认聚焦任务标题输入框并唤起键盘
                                requestFocus = show && level == 0 && titleAutoFocus,
                            )
                            if (showTitleError) {
                                NexioText(
                                    text = if (isHabit) "请先填写习惯名称，再保存" else "请先填写任务标题，再保存",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.error,
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                            }
                        }
                    }

                    TaskOptionButtons(
                        kind = kind,
                        kinds = kinds,
                        priority = priority,
                        expanded = expandedPanel,
                        showPriority = !isHabit,
                        priorityChosen = priorityChosen,
                        kindChosen = kindChosen,
                        onExpand = { panel ->
                            expandedPanel = panel
                            if (panel == TaskOptionPanel.Priority) priorityChosen = true
                            if (panel == TaskOptionPanel.Kind) kindChosen = true
                        },
                        onCollapse = { expandedPanel = TaskOptionPanel.None },
                        onPrioritySelect = { selected ->
                            priority = selected
                            priorityChosen = true
                        },
                        onKindSelect = { next ->
                            if (next != kind) {
                                val wasHabit = kind == TaskKind.HABIT
                                kind = next
                                if (next == TaskKind.LONG_TERM) {
                                    hasTime = false
                                    linkSystemAlarm = false
                                }
                                if (next == TaskKind.HABIT) {
                                    hasTime = false
                                    alarmEnabled = false
                                    linkSystemAlarm = false
                                    linkSystemCalendar = false
                                    hour = 20
                                    minute = 0
                                } else if (wasHabit) {
                                    alarmEnabled = false
                                    linkSystemAlarm = false
                                }
                            }
                            kindChosen = true
                            expandedPanel = TaskOptionPanel.Kind
                        },
                        gap = sheetGap,
                    )

                    AdvancedOptionsEntry(onClick = { level = 1 })
                } else {
                    // ── 二级界面：高级选项（可上下滑动） ──────────────────────────
                    EditorCard {
                        TextField(
                            value = notes,
                            onValueChange = { if (it.length <= 300) notes = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = "备注（可选）",
                            useLabelAsPlaceholder = true,
                            minLines = 2,
                            maxLines = 4,
                        )
                    }

                    if (isHabit) {
                        TagEditorCard(
                            selectedTags = selectedTags,
                            availableTags = availableTags,
                            input = tagInput,
                            error = tagError,
                            onInputChange = {
                                tagInput = it
                                if (tagError != null) tagError = null
                            },
                            onToggleTag = { tag ->
                                selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag
                            },
                            onAddTag = addTagFromInput,
                            title = "分组（标签，可选）",
                            chipSpacing = sheetGap,
                        )

                        // ── 每周打卡日 ───────────────────────────────────────
                        EditorCard {
                            FieldLabel(text = "每周打卡日")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                (1..7).forEach { day ->
                                    val selected = day in weekdays
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .continuousBackground(
                                                color = if (selected) scheme.primary else scheme.secondaryContainer,
                                                cornerRadius = 19.dp,
                                            )
                                            .continuousClip(19.dp)
                                            .clickable(role = Role.Checkbox) {
                                                weekdays = if (selected) weekdays - day else weekdays + day
                                                if (weekdays.isNotEmpty()) weekdayError = false
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioText(
                                            text = DateUtils.weekdayShort(day),
                                            style = NexioTheme.textStyles.subtitle,
                                            color = if (selected) scheme.onPrimary else scheme.onSurface,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SelectableChip(
                                    text = "每天",
                                    selected = weekdays.size == 7,
                                    onClick = {
                                        weekdays = (1..7).toSet()
                                        weekdayError = false
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                SelectableChip(
                                    text = "工作日",
                                    selected = weekdays == (1..5).toSet(),
                                    onClick = {
                                        weekdays = (1..5).toSet()
                                        weekdayError = false
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                SelectableChip(
                                    text = "周末",
                                    selected = weekdays == setOf(6, 7),
                                    onClick = {
                                        weekdays = setOf(6, 7)
                                        weekdayError = false
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            NexioText(
                                text = weekdaySummary,
                                style = NexioTheme.textStyles.footnote1,
                                color = if (weekdayError) scheme.error else scheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            if (weekdayError) {
                                NexioText(
                                    text = "至少选择一天作为打卡日",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = scheme.error,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                            }
                        }

                        // ── 打卡提醒 ─────────────────────────────────────────
                        EditorCard {
                            EditorSwitchRow(
                                title = "打卡提醒",
                                summary = if (alarmEnabled) "计划日 $timeText 提醒" else "到点提醒打卡",
                                checked = alarmEnabled,
                                onCheckedChange = { checked ->
                                    alarmEnabled = checked
                                    if (!checked) linkSystemAlarm = false
                                },
                            )
                            if (alarmEnabled) {
                                SheetPickerRow(
                                    label = "提醒时间",
                                    value = timeText,
                                    onClick = { showTimePicker = true },
                                    accent = true,
                                )
                                EditorSwitchRow(
                                    title = "同步到系统闹钟",
                                    summary = "",
                                    checked = linkSystemAlarm,
                                    onCheckedChange = { linkSystemAlarm = it },
                                )
                            }
                        }
                    } else {
                        // ── 截止日期与提醒 ───────────────────────────────────
                        EditorCard {
                            Column(verticalArrangement = Arrangement.spacedBy(sheetGap)) {
                                FieldLabel(text = if (isLongTerm) "截止日期" else "截止时间")
                                SheetPickerRow(
                                    label = if (isLongTerm) "目标截止日期" else "截止日期",
                                    value = dueDateLabel,
                                    onClick = { showDatePicker = true },
                                    accent = dueDate != null,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        "今天" to today,
                                        "明天" to today.plusDays(1),
                                        "3天后" to today.plusDays(3),
                                        "7天后" to today.plusDays(7),
                                    ).forEach { (label, date) ->
                                        SelectableChip(
                                            text = label,
                                            selected = dueDate == date,
                                            onClick = { dueDate = date },
                                        )
                                    }
                                    SelectableChip(
                                        text = "无截止",
                                        selected = dueDate == null,
                                        onClick = { dueDate = null },
                                    )
                                }
                            }

                            if (!isLongTerm) {
                                EditorSwitchRow(
                                    title = "精确到时间",
                                    summary = "",
                                    checked = hasTime,
                                    onCheckedChange = { checked ->
                                        hasTime = checked
                                        if (checked && dueDate == null) dueDate = today
                                    },
                                )
                                if (hasTime) {
                                    SheetPickerRow(
                                        label = "截止时刻",
                                        value = DateUtils.formatTime(hour, minute),
                                        onClick = { showTimePicker = true },
                                        accent = true,
                                    )
                                }
                            }

                            EditorSwitchRow(
                                title = if (isLongTerm) "截止日提醒" else "到点提醒",
                                summary = when {
                                    dueDate == null -> "先设置截止${if (isLongTerm) "日期" else "时间"}"
                                    isLongTerm || !hasTime -> "截止日 09:00 提醒"
                                    else -> "到点 ${DateUtils.formatTime(hour, minute)} 提醒"
                                },
                                checked = alarmEnabled && dueDate != null,
                                onCheckedChange = { checked ->
                                    alarmEnabled = checked
                                    if (!checked) linkSystemAlarm = false
                                },
                                enabled = dueDate != null,
                            )

                            if (!isLongTerm && hasTime) {
                                EditorSwitchRow(
                                    title = "同步到系统闹钟",
                                    summary = "",
                                    checked = linkSystemAlarm && alarmEnabled,
                                    onCheckedChange = { linkSystemAlarm = it },
                                    enabled = alarmEnabled,
                                )
                            }

                            EditorSwitchRow(
                                title = "同步到系统日历",
                                summary = "",
                                checked = linkSystemCalendar && dueDate != null,
                                onCheckedChange = { linkSystemCalendar = it },
                                enabled = dueDate != null,
                            )
                        }

                        // ── 分组（标签） ─────────────────────────────────────
                        TagEditorCard(
                            selectedTags = selectedTags,
                            availableTags = availableTags,
                            input = tagInput,
                            error = tagError,
                            onInputChange = {
                                tagInput = it
                                if (tagError != null) tagError = null
                            },
                            onToggleTag = { tag ->
                                selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag
                            },
                            onAddTag = addTagFromInput,
                            title = "分组（标签，可选）",
                            chipSpacing = sheetGap,
                        )

                        // ── 长期目标：里程碑拆解 ─────────────────────────────
                        if (isLongTerm) {
                            EditorCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FieldLabel(text = "里程碑拆解")
                                    Spacer(Modifier.weight(1f))
                                    NexioText(
                                        text = if (milestones.isEmpty()) {
                                            "还未添加"
                                        } else {
                                            "${milestones.count { it.done }}/${milestones.size} 已完成"
                                        },
                                        style = NexioTheme.textStyles.footnote1,
                                        color = if (milestones.isNotEmpty() && milestones.all { it.done }) {
                                            scheme.primary
                                        } else {
                                            scheme.onSurfaceVariantSummary
                                        },
                                        modifier = Modifier.padding(end = 4.dp),
                                    )
                                }
                                if (milestones.isEmpty()) {
                                    NexioText(
                                        text = "拆成小步骤，勾选即累计进度",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                }
                                milestones.forEachIndexed { index, milestone ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Checkbox(
                                            state = if (milestone.done) ToggleableState.On else ToggleableState.Off,
                                            onClick = {
                                                milestones = milestones.map { item ->
                                                    if (item.id == milestone.id) item.copy(done = !item.done) else item
                                                }
                                            },
                                        )
                                        TextField(
                                            value = milestone.title,
                                            onValueChange = { value ->
                                                if (value.length <= 40) {
                                                    milestones = milestones.map { item ->
                                                        if (item.id == milestone.id) item.copy(title = value) else item
                                                    }
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            insideMargin = DpSize(12.dp, 10.dp),
                                            cornerRadius = 14.dp,
                                            label = "里程碑 ${index + 1}",
                                            useLabelAsPlaceholder = true,
                                            singleLine = true,
                                            textStyle = NexioTheme.textStyles.body2,
                                        )
                                        FlatIconButton(
                                            onClick = {
                                                milestones = milestones.filterNot { it.id == milestone.id }
                                            },
                                            backgroundColor = scheme.secondaryContainer,
                                            modifier = Modifier.size(38.dp),
                                            minWidth = 38.dp,
                                            minHeight = 38.dp,
                                            content = {
                                                Icon(
                                                    imageVector = NexioIcons.Remove,
                                                    contentDescription = "移除里程碑 ${index + 1}",
                                                    tint = scheme.error,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            },
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        milestones = milestones + Milestone(id = newId(), title = "", done = false)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(),
                                ) {
                                    Icon(
                                        imageVector = NexioIcons.Add,
                                        contentDescription = null,
                                        tint = LocalContentColor.current,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    NexioText(
                                        text = "添加里程碑",
                                        style = NexioTheme.textStyles.button,
                                        color = LocalContentColor.current,
                                    )
                                }
                            }
                        }
                    }

                    // ── 删除操作 ────────────────────────────────────────────
                    if (existing != null) {
                        FlatTextButton(
                            text = "删除${if (existing.isLongTerm) "长期目标" else "任务"}",
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(textColor = scheme.error),
                        )
                    }
                }
            }
        }
        }
    }

    // 二级页面时系统返回键先回到一级页面
    NavigationBackHandlerFor(
        enabled = show && level == 1,
        onBackCompleted = { level = 0 },
        onBackCancelled = {},
    )

    DatePickerDialog(
        show = showDatePicker,
        title = "选择截止日期",
        initialDate = dueDate ?: today,
        backdrop = holder.value ?: backdrop,
        onDismissRequest = { showDatePicker = false },
        onConfirm = { picked ->
            dueDate = picked
            showDatePicker = false
        },
    )

    TimePickerDialog(
        show = showTimePicker,
        title = if (isHabit) "选择提醒时间" else "选择截止时刻",
        initialHour = hour,
        initialMinute = minute,
        backdrop = holder.value ?: backdrop,
        onDismissRequest = { showTimePicker = false },
        onConfirm = { pickedHour, pickedMinute ->
            hour = pickedHour
            minute = pickedMinute
            if (dueDate == null) dueDate = today
            showTimePicker = false
        },
    )

    ConfirmDialog(
        show = showDeleteConfirm,
        title = "删除${if (existing?.isLongTerm == true) "长期目标" else "任务"}？",
        summary = "删除后无法恢复，相关提醒也会取消。",
        confirmText = "删除",
        backdrop = holder.value ?: backdrop,
        onDismissRequest = { showDeleteConfirm = false },
        onConfirm = {
            showDeleteConfirm = false
            existing?.let { onDelete(it.id) }
            onDismissRequest()
        },
    )
}

/** 一级页面底部「高级选项」玻璃风格卡片入口：点击进入二级页面。 */
@Composable
private fun AdvancedOptionsEntry(onClick: () -> Unit) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .continuousBackground(scheme.secondaryContainer, cornerRadius = 18.dp)
            .continuousClip(18.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = NexioIcons.Tune,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        NexioText(
            text = "高级选项",
            style = NexioTheme.textStyles.body1,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = NexioIcons.ChevronForward,
            contentDescription = null,
            tint = scheme.onSurfaceVariantSummary,
            modifier = Modifier.size(16.dp),
        )
    }
}
