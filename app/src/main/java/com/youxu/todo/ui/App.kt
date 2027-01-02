package com.youxu.todo.ui

import android.Manifest
import android.content.Context
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.LocalMaterialNoneEnabled
import com.haooz.nexioui.material.LocalUseFakeProgressiveBlur
import com.haooz.nexioui.navigationback.LocalNexioPredictiveBackEnabled
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.bottombar.BottomBar
import com.haooz.nexioui.bottombar.BottomBarDefaults
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.All
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.Settings
import com.haooz.nexioui.icon.extended.Weeks
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.motion.ArcBendAxis
import com.haooz.nexioui.motion.ArcBendShape
import com.haooz.nexioui.motion.arcBend
import com.haooz.nexioui.navstack.MainLayerTransition
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.Task
import com.youxu.todo.data.TaskKind
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.data.UpdateCheckResult
import com.youxu.todo.data.UpdateChecker
import com.youxu.todo.data.UpdateSource
import com.youxu.todo.data.hapticFeedbackEnabled
import com.youxu.todo.data.predictiveBackEnabled
import com.youxu.todo.diag.CrashDiagnostics
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.diag.StartupNotice
import com.youxu.todo.reminder.ReminderScheduler
import com.youxu.todo.ui.components.BlurredTopBar
import com.youxu.todo.ui.components.HorizontalPageSwitch
import com.youxu.todo.ui.components.StartupNoticeDialog
import com.youxu.todo.ui.components.rememberPageSwitchState
import com.youxu.todo.ui.components.UpdateFoundDialog
import com.youxu.todo.ui.screens.CalendarDayOverlay
import com.youxu.todo.ui.screens.CalendarScreen
import com.youxu.todo.ui.screens.OnboardingScreen
import com.youxu.todo.ui.screens.SettingsPage
import com.youxu.todo.ui.screens.SettingsScreen
import com.youxu.todo.ui.screens.TasksScreen
import com.youxu.todo.ui.screens.TodayScreen
import com.youxu.todo.ui.sheets.HabitEditorRequest
import com.youxu.todo.ui.sheets.HabitEditorSheet
import com.youxu.todo.ui.sheets.TagManagerSheet
import com.youxu.todo.ui.sheets.TaskEditorRequest
import com.youxu.todo.ui.sheets.TaskEditorSheet
import com.youxu.todo.ui.theme.AppDarkColorScheme
import com.youxu.todo.ui.theme.AppGlass
import com.youxu.todo.ui.theme.AppMotion
import com.youxu.todo.ui.theme.appBackgroundBrush
import com.youxu.todo.ui.theme.appContentBackdrop
import com.youxu.todo.ui.theme.isAppDark
import com.youxu.todo.ui.theme.rememberAppThemeColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.sin

private const val SETTINGS_ROUTE = "settings"

/**
 * 应用根组合：
 * - 最外层 [NexioTheme]（深浅色由设置决定，支持跟随系统）；
 * - 页面内容采样层 backdrop 只包「背景 + 当前页内容」，玻璃浮层（顶栏按钮 / 底栏 / 新建按钮 / 弹层）在层外采样；
 * - 页面内联玻璃（分段控件、全部页按标签查看按钮）采纯背景层 baseBackdrop，避免采到包含自己的内容层造成 RenderNode 自引用；
 * - 主页面为 NexioUI [Scaffold]：折叠顶栏 + 玻璃底栏（右侧融合新建按钮）+ 「今日 / 全部 / 日历」三页签横向页面切换（底栏点击与左右滑动使用两套独立动画）；
 * - 设置页通过 NexioUI [NexioNavStack] 推入 / 返回，使用独立采样层 settingsBackdrop；
 * - 任务 / 习惯编辑器、标签管理弹窗与嵌套选择弹窗都声明在 Scaffold 内容槽内，注册进它的弹层宿主，保证盖住底栏与顶栏。
 */
@Composable
fun YouxuApp(
    repository: TodoRepository,
    startupNotice: StartupNotice? = null,
) {
    val context = LocalContext.current
    val data by repository.data.collectAsStateWithLifecycle()
    val isDark = isAppDark(data.settings.themeMode)
    var notice by remember { mutableStateOf(startupNotice) }
    val frameMarker = remember { FirstFrameMarker() }

    // 全局触感反馈开关：关闭后屏蔽全 App 震动（NexioUI 组件同样读 LocalHapticFeedback）
    val systemHaptic = LocalHapticFeedback.current
    val hapticOn = data.settings.hapticFeedbackEnabled
    val gatedHaptic = remember(systemHaptic, hapticOn) {
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                if (hapticOn) systemHaptic.performHapticFeedback(hapticFeedbackType)
            }
        }
    }
    // 配色：默认浅色纯白 / 深色纯黑；开启莫奈取色且 Android 12+ 时使用系统壁纸动态色板
    val themeColors = rememberAppThemeColors(isDark = isDark, monetEnabled = data.settings.monetColor)

    NexioTheme(
        isDark = themeColors.isDark,
        colorScheme = themeColors.colorScheme,
        isDynamicColor = themeColors.isDynamicColor,
    ) {
        val scheme = NexioTheme.colorScheme
        // 读取材质档位：无材质时不挂采样层，省掉整页离屏录制与采样开销
        val glassEffectsOn = NexioMaterial.glassEffectsEnabled()

        // 主页面内容采样层：统一由 AppGlass 创建（SoftGlass 半分辨率录制），只给采样层之外的浮层玻璃使用
        val backdrop = AppGlass.rememberContentBackdrop()
        // 设置页独立的页面内容采样层，避免与仍在组合中的主页面共用同一录制目标
        val settingsBackdrop = AppGlass.rememberContentBackdrop()
        // 页面内联玻璃（分段控件、搜索/标签/批量按钮）的采样层：只录纯背景
        val baseBackdrop = AppGlass.rememberContentBackdrop(recordScale = 1f)
        val overlayBackdrop = overlayDialogBackdrop(backdrop)

        var showSettings by rememberSaveable { mutableStateOf(false) }
        var settingsDirection by remember { mutableStateOf(NavStackDirection.Push) }
        var lastPoppedSettings by remember { mutableStateOf<String?>(null) }
        // 从「发现新版本」弹窗点「前往更新」时，设置页打开后直接进入「软件更新」
        var pendingSettingsPage by remember { mutableStateOf<SettingsPage?>(null) }
        val mainTransition = rememberNavTransitionState(initialValue = if (showSettings) 1f else 0f)
        val navTransition = remember { AppMotion.navTransition() }
        val settingsRoutes = if (showSettings) listOf(SETTINGS_ROUTE) else emptyList()

        val tabs = remember {
            listOf(
                BottomBarItem(icon = NexioIcons.Home, label = "今日", contentDescription = "今日"),
                BottomBarItem(icon = NexioIcons.All, label = "全部", contentDescription = "全部事项"),
                BottomBarItem(icon = NexioIcons.Weeks, label = "日历", contentDescription = "日历"),
            )
        }
        val tabTitles = remember { listOf("今日", "全部", "日历") }
        // 主界面三页签：复刻 Nexio课程表 的 PageSwitchState + HorizontalPageSwitch。
        // - 底栏 / 标签弹窗点击切页：整条页面横带以 SwitchSpecPages（无回弹、stiffness 320）平移到目标页；
        // - 左右滑动切页：独立拖动手势 + 越界阻尼，松手后以 SnapSpecPages（stiffness 300）+ 初速度落页；
        // 两套动画分开制作、互不共用。
        // 默认首页（应用个性化 → 默认首页）：首次进入时定位到用户选择的页面
        val initialPage = remember {
            when (repository.data.value.settings.defaultHomepage) {
                "all" -> 1
                "calendar" -> 2
                else -> 0
            }
        }
        // 先恢复上次选中的页签（rememberSaveable），再用它初始化切页状态，避免重建后页面停留在默认页
        var selectedTab by rememberSaveable { mutableIntStateOf(initialPage) }
        val pageSwitchState = rememberPageSwitchState(selectedTab)
        pageSwitchState.pageCount = tabs.size
        // 主界面风格：沉浸模式隐藏底部导航（应用个性化 → 主界面风格）
        val immersiveMainUi = data.settings.mainUiStyle == "immersive"
        val currentTab = selectedTab
        val scope = rememberCoroutineScope()

        fun selectTab(index: Int) {
            if (index !in tabs.indices) return
            if (index == selectedTab) return
            selectedTab = index
            // 底栏点击：使用 Nexio课程表 同款整页平移弹簧（与左右滑动落页动画独立）
            scope.launch { pageSwitchState.animateTo(index) }
        }

        // 启动时自动检查更新（受「自动检查更新」「更新提醒」设置控制；仅当发现新版本且未被忽略时弹窗）。
        // 后台省电：每天最多自动检查一次；系统省电模式下跳过网络请求，减少无线电唤醒耗电。
        var updatePrompt by remember { mutableStateOf<UpdateCheckResult?>(null) }
        LaunchedEffect(data.settings.onboardingCompleted) {
            val settings = repository.data.value.settings
            if (!settings.onboardingCompleted) return@LaunchedEffect
            if (!settings.updateAutoCheck) return@LaunchedEffect
            val today = DateUtils.today().toString()
            if (settings.updateLastCheckDate == today) return@LaunchedEffect
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (powerManager?.isPowerSaveMode == true) return@LaunchedEffect
            val res = runCatching {
                UpdateChecker.check(
                    context = context,
                    source = UpdateSource.fromKey(settings.updateSourceKey),
                    channel = settings.updateChannel,
                )
            }.getOrNull()
            val latest = repository.data.value.settings
            if (res != null) {
                repository.updateSettings(latest.copy(updateLastCheckDate = today))
            }
            if (res != null && res.hasUpdate && latest.updateAutoCheck && latest.updateReminder &&
                res.info.tagName != latest.updateSkippedTag
            ) {
                updatePrompt = res
            }
        }

        var taskEditorShow by remember { mutableStateOf(false) }
        var taskEditorRequest by remember { mutableStateOf(TaskEditorRequest()) }
        var habitEditorShow by remember { mutableStateOf(false) }
        var habitEditorRequest by remember { mutableStateOf(HabitEditorRequest()) }

        // 全部页的标签筛选与「按标签查看」弹窗
        var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
        var tagSheetShow by remember { mutableStateOf(false) }
        // 日历页当前选中的日期（epochDay），也用于日历页点 + 新建时的默认截止日期
        var calendarEpochDay by rememberSaveable {
            mutableLongStateOf(DateUtils.today().toEpochDay())
        }
        // 日期展开卡片是否可见（根层全屏覆盖顶栏 / 底栏）与源日期格子位置（形态转场起点）
        var calendarDayOpen by rememberSaveable { mutableStateOf(false) }
        var calendarDaySourceRect by remember { mutableStateOf<Rect?>(null) }

        val todayListState = rememberLazyListState()
        val allListState = rememberLazyListState()
        val calendarListState = rememberLazyListState()
        val activeListState = when (currentTab) {
            0 -> todayListState
            1 -> allListState
            else -> calendarListState
        }
        val scrollBehavior = rememberSharedScrollBehavior()

        // 被删除或失效的标签筛选自动清空
        LaunchedEffect(data.tags, selectedTag) {
            if (selectedTag != null && selectedTag !in data.tags) selectedTag = null
        }

        fun openTaskEditor(request: TaskEditorRequest) {
            taskEditorRequest = request
            taskEditorShow = true
        }

        fun openHabitEditor(request: HabitEditorRequest) {
            habitEditorRequest = request
            habitEditorShow = true
        }

        fun openSettings() {
            if (showSettings) return
            settingsDirection = NavStackDirection.Push
            lastPoppedSettings = null
            showSettings = true
            FeatureLogRecorder.log("打开设置")
        }

        fun closeSettings() {
            if (!showSettings) return
            settingsDirection = NavStackDirection.Pop
            lastPoppedSettings = SETTINGS_ROUTE
            showSettings = false
            FeatureLogRecorder.log("关闭设置")
        }

        // 功能日志：记录页签切换（仅用户手动录制日志时写入文件）
        LaunchedEffect(currentTab) {
            FeatureLogRecorder.log("切换页签：${tabTitles.getOrElse(currentTab) { "" }}")
        }

        fun newTaskRequest(kind: TaskKind, defaultDate: LocalDate?): TaskEditorRequest =
            TaskEditorRequest(defaultKind = kind, defaultDate = defaultDate)

        // 写入任务并同步系统闹钟 / 系统日历；日历事件 ID 回写到任务上，便于后续更新或取消
        fun persistTaskAfterCalendar(task: Task, calendarAllowed: Boolean) {
            val finalTask = if (task.linkSystemCalendar && task.dueAt != null) {
                if (calendarAllowed) {
                    val eventId = ReminderScheduler.upsertTaskCalendarEvent(context, task)
                    if (eventId != null) {
                        Toast.makeText(context, "已同步到系统日历", Toast.LENGTH_SHORT).show()
                        task.copy(linkSystemCalendar = true, systemCalendarEventId = eventId)
                    } else {
                        Toast.makeText(context, "未找到可用的系统日历，未能同步", Toast.LENGTH_SHORT).show()
                        task.copy(linkSystemCalendar = false, systemCalendarEventId = null)
                    }
                } else {
                    Toast.makeText(context, "未授予日历权限，未同步到系统日历", Toast.LENGTH_SHORT).show()
                    task.copy(linkSystemCalendar = false, systemCalendarEventId = null)
                }
            } else {
                task.copy(linkSystemCalendar = false, systemCalendarEventId = null)
            }
            repository.upsertTask(finalTask)
            FeatureLogRecorder.log("保存任务：${finalTask.title}")
            if (finalTask.alarmEnabled && finalTask.linkSystemAlarm && finalTask.hasTime && !finalTask.completed) {
                val dueAt = finalTask.dueAt
                if (dueAt != null) {
                    val dateTime = DateUtils.toLocalDateTime(dueAt)
                    val placed = ReminderScheduler.placeSystemAlarm(
                        context = context,
                        hour = dateTime.hour,
                        minute = dateTime.minute,
                        message = "待办：${finalTask.title}",
                    )
                    Toast.makeText(
                        context,
                        if (placed) {
                            "已同步到系统闹钟：${DateUtils.formatTime(dateTime.hour, dateTime.minute)}"
                        } else {
                            "未找到可用的系统时钟应用，未能创建闹钟"
                        },
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
            taskEditorShow = false
        }

        var pendingCalendarTask by remember { mutableStateOf<Task?>(null) }
        val calendarPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { result ->
            val pending = pendingCalendarTask
            pendingCalendarTask = null
            if (pending != null) {
                val granted = ReminderScheduler.hasCalendarPermission(context) ||
                    (result[Manifest.permission.READ_CALENDAR] == true &&
                        result[Manifest.permission.WRITE_CALENDAR] == true)
                persistTaskAfterCalendar(pending, granted)
            }
        }

        // 保存任务：写库并重排该任务的提醒；开启系统闹钟 / 系统日历时写入对应系统应用
        fun handleSaveTask(task: Task) {
            val needsCalendar = task.linkSystemCalendar && task.dueAt != null
            if (needsCalendar && !ReminderScheduler.hasCalendarPermission(context)) {
                pendingCalendarTask = task
                calendarPermissionLauncher.launch(
                    arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                )
                return
            }
            persistTaskAfterCalendar(task, needsCalendar)
        }

        // 保存打卡习惯：写库并重排该习惯的提醒；开启「同步系统闹钟」时，把提醒时刻写入系统时钟应用
        fun handleSaveHabit(habit: Habit) {
            repository.upsertHabit(habit)
            FeatureLogRecorder.log("保存打卡习惯：${habit.name}")
            val hour = habit.reminderHour
            if (habit.linkSystemAlarm && hour != null) {
                val placed = ReminderScheduler.placeSystemAlarm(
                    context = context,
                    hour = hour,
                    minute = habit.reminderMinute,
                    message = "打卡：${habit.name}",
                )
                Toast.makeText(
                    context,
                    if (placed) {
                        "已同步到系统闹钟：${DateUtils.formatTime(hour, habit.reminderMinute)}"
                    } else {
                        "未找到可用的系统时钟应用，未能创建闹钟"
                    },
                    Toast.LENGTH_SHORT,
                ).show()
            }
            habitEditorShow = false
            taskEditorShow = false
        }

        // 底栏右侧的新建按钮：今日默认今天截止，全部默认无截止，日历默认选中日期截止
        val onAddClick: () -> Unit = {
            when (currentTab) {
                0 -> openTaskEditor(newTaskRequest(TaskKind.SIMPLE, DateUtils.today()))
                1 -> openTaskEditor(newTaskRequest(TaskKind.SIMPLE, null))
                else -> openTaskEditor(
                    newTaskRequest(TaskKind.SIMPLE, LocalDate.ofEpochDay(calendarEpochDay))
                )
            }
        }

        // 根容器只负责整屏背景与首帧标记，不挂采样层：
        // layerBackdrop 会把节点子树录进 GraphicsLayer，若子树里含采样该层的玻璃组件，
        // 录层就会包含正在采样自己的玻璃节点 → RenderNode 自引用 → HWUI 渲染线程栈溢出闪退。
        // 因此采样层只包「背景 + 页面内容」，玻璃浮层与页面内容是兄弟 / 更外层关系。
        Box(
            modifier = Modifier
                .fillMaxSize()
                // 等整页内容（含玻璃层）真正绘制完成后再记为“首帧成功”；绘制中抛异常不会走到标记
                .drawWithContent {
                    drawContent()
                    frameMarker.markIfNeeded(context)
                }
                .background(appBackgroundBrush()),
        ) {
            CompositionLocalProvider(
                LocalOverlayDialogBackdrop provides overlayBackdrop,
                LocalHapticFeedback provides gatedHaptic,
                // 无材质时通知 NexioUI 组件退化为实色 / 渐变遮罩，保持行为一致
                LocalMaterialNoneEnabled provides NexioMaterial.isNone(),
                // 渐进模糊样式：默认样式（AGSL 真渐进）/ COUI 样式（两遍可变半径高斯）
                LocalUseFakeProgressiveBlur provides (data.settings.progressiveBlurStyle == "coui"),
                // 预测性返回动画开关（NexioUI 页面栈与返回手势读取该本地值）
                LocalNexioPredictiveBackEnabled provides data.settings.predictiveBackEnabled,
            ) {
                // 纯背景采样层：常驻页面内容下方，页面内联玻璃只采这层背景（无材质时不录制，仅保留纯色背景）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .appContentBackdrop(backdrop = baseBackdrop, recordKey = isDark),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(appBackgroundBrush()),
                    )
                }

                MainLayerTransition(state = mainTransition) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = Color.Transparent,
                        topBar = {
                            // 所有页面顶栏统一经由 BlurredTopBar 开启 NexioUI 渐进模糊（SoftGlass 采样）
                            BlurredTopBar(backdrop = backdrop) {
                                // 大标题上移到顶栏行内（与右侧设置按钮垂直居中对齐），关闭默认的下一行大标题，
                                // 顶栏高度固定为 52dp，页面列表的 contentPadding 随之上移。
                                CollapsibleTopAppBar(
                                    title = "",
                                    showLargeTitle = false,
                                    scrollBehavior = scrollBehavior,
                                    startAction = { _, _ ->
                                        NexioText(
                                            text = tabTitles.getOrElse(currentTab) { "今日" },
                                            style = NexioTheme.textStyles.title1,
                                            color = scheme.onSurface,
                                            modifier = Modifier.padding(start = 12.dp),
                                        )
                                    },
                                    endAction = { backdropAlpha, shadowAlpha ->
                                        IconButton(
                                            onClick = { openSettings() },
                                            backdrop = backdrop,
                                            icon = NexioIcons.Settings,
                                            contentDescription = "设置",
                                            modifier = Modifier.padding(end = 18.dp),
                                            iconSize = 22.dp,
                                            iconTint = scheme.onSurface,
                                            backdropAlpha = backdropAlpha,
                                            shadowAlpha = shadowAlpha,
                                        )
                                    },
                                )
                            }
                        },
                        bottomBar = bottomBar@{
                            if (immersiveMainUi) return@bottomBar
                            val barHeight = BottomBarDefaults.Height
                            val addButtonSize = 52.dp
                            val itemGap = 12.dp
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(barHeight),
                                ) {
                                    // 导航栏胶囊与新建按钮作为一个整体水平居中：
                                    // 胶囊宽度沿用原默认比例，BottomBar 自身宽度收紧为胶囊宽（tabWidthFraction 均分），
                                    // 互动完全交给 NexioUI 原生实现（点按 / 拖动胶囊 / 甩动切换 / 按压高光 / 融球）。
                                    val pillWidth = maxWidth * (BottomBarDefaults.TabWidthFraction * tabs.size)
                                    val restGap = itemGap
                                    // 静止间隙 12dp > reach(11dp) 不粘连；按压放大或向按钮拖动胶囊时自然拉丝成桥
                                    val meltReach = (restGap - 1.dp).coerceIn(2.dp, 16.dp)
                                    GlassMeltGroup(
                                        modifier = Modifier.fillMaxSize(),
                                        config = GlassMeltConfig(
                                            enabled = glassEffectsOn,
                                            reach = meltReach,
                                        ),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Row(
                                                modifier = Modifier.height(barHeight),
                                                horizontalArrangement = Arrangement.spacedBy(itemGap),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                BottomBar(
                                                    items = tabs,
                                                    selectedIndex = currentTab,
                                                    // 点击切页：复刻 Nexio课程表 的整条页面横带平移动画（SwitchSpecPages 弹簧，stiffness 320）。
                                                    onSelect = { index -> selectTab(index) },
                                                    backdrop = backdrop,
                                                    modifier = Modifier.width(pillWidth),
                                                    height = barHeight,
                                                    tabWidthFraction = 1f / tabs.size,
                                                )
                                                // 新建按钮：与底栏同处一个 GlassMeltGroup，按压 / 拖动胶囊时原生融球粘连
                                                IconButton(
                                                    onClick = onAddClick,
                                                    backdrop = backdrop,
                                                    icon = NexioIcons.Add,
                                                    contentDescription = "新建任务",
                                                    iconSize = 26.dp,
                                                    buttonHeight = addButtonSize,
                                                    iconTint = scheme.primary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    ) { padding ->
                        // 页面内容采样层：录「背景 + 页面内容」，只给层外的顶栏 / 底栏 / 新建按钮 /
                        // 弹窗与弹层玻璃采样；仅在列表滑动时逐帧重录，页签切换不做逐帧整页录制。
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .appContentBackdrop(
                                    backdrop = backdrop,
                                    recordKey = listOf(
                                        pageSwitchState.settledPage, isDark, data,
                                    ),
                                    mustRecord = { activeListState.isScrollInProgress },
                                ),
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(appBackgroundBrush()),
                            )
                            // 三页签横向平铺：仅支持底栏点击切页（SwitchSpecPages 整页平移），已删除左右滑动切页
                            HorizontalPageSwitch(
                                state = pageSwitchState,
                                pageCount = tabs.size,
                                modifier = Modifier.fillMaxSize(),
                                swipeEnabled = false,
                            ) { tab ->
                                when (tab) {
                                    0 -> TodayScreen(
                                        data = data,
                                        repository = repository,
                                        listState = todayListState,
                                        behavior = scrollBehavior,
                                        contentPadding = padding,
                                        backdrop = backdrop,
                                        // 页面内联玻璃（分组按钮弹层取值 / 批量操作玻璃按钮）采纯背景层
                                        inlineBackdrop = baseBackdrop,
                                        onEditTask = { task -> openTaskEditor(TaskEditorRequest(task = task)) },
                                        onEditHabit = { habit -> openHabitEditor(HabitEditorRequest(habit = habit)) },
                                    )

                                    1 -> TasksScreen(
                                        data = data,
                                        repository = repository,
                                        listState = allListState,
                                        behavior = scrollBehavior,
                                        contentPadding = padding,
                                        // 页面内联玻璃（搜索 / 标签按钮、分段控件、批量操作栏）采纯背景层，避免采到包含它的内容层
                                        backdrop = baseBackdrop,
                                        selectedTag = selectedTag,
                                        onSelectTag = { selectedTag = it },
                                        onOpenTagSheet = { tagSheetShow = true },
                                        onEditTask = { task -> openTaskEditor(TaskEditorRequest(task = task)) },
                                        onEditHabit = { habit -> openHabitEditor(HabitEditorRequest(habit = habit)) },
                                        onAddTask = { openTaskEditor(newTaskRequest(TaskKind.SIMPLE, null)) },
                                        onAddHabit = { openHabitEditor(HabitEditorRequest()) },
                                    )

                                    else -> CalendarScreen(
                                        data = data,
                                        contentPadding = padding,
                                        backdrop = backdrop,
                                        inlineBackdrop = baseBackdrop,
                                        selectedDate = LocalDate.ofEpochDay(calendarEpochDay),
                                        onSelectDate = { date -> calendarEpochDay = date.toEpochDay() },
                                        onOpenDay = { _, sourceRect ->
                                            calendarDaySourceRect = sourceRect
                                            calendarDayOpen = true
                                        },
                                    )
                                }
                            }
                        }

                        // 习惯编辑器 / 标签管理仍在 Scaffold 内容槽内，注册到该 Scaffold 的弹层宿主
                        HabitEditorSheet(
                            show = habitEditorShow,
                            request = habitEditorRequest,
                            backdrop = backdrop,
                            onDismissRequest = { habitEditorShow = false },
                            onSave = { habit -> handleSaveHabit(habit) },
                            onDelete = { habitId -> repository.deleteHabit(habitId) },
                            availableTags = data.tags,
                            onAddTag = { name -> repository.addTag(name) },
                            onDeleteTags = { tags -> repository.deleteTags(tags) },
                        )
                        TagManagerSheet(
                            show = tagSheetShow,
                            tags = data.tags,
                            selectedTag = selectedTag,
                            backdrop = backdrop,
                            onDismissRequest = { tagSheetShow = false },
                            onSelectTag = { tag ->
                                selectedTag = tag
                                if (tag != null && selectedTab != 1) {
                                    selectTab(1)
                                }
                            },
                            onAddTag = { name -> repository.addTag(name) },
                            onDeleteTags = { tags ->
                                repository.deleteTags(tags)
                                if (selectedTag != null && selectedTag in tags) selectedTag = null
                            },
                        )

                        // 启动异常 / 安全启动提示：首帧阶段也能显示，用户可复制错误信息
                        StartupNoticeDialog(
                            notice = notice,
                            backdrop = overlayBackdrop,
                            onDismiss = {
                                notice = null
                                CrashDiagnostics.dismissNotice(context)
                            },
                        )

                        // 启动自动检查更新发现新版本时的提醒弹窗（忽略本次 / 前往更新）
                        UpdateFoundDialog(
                            result = updatePrompt,
                            currentVersion = UpdateChecker.currentVersion(context),
                            backdrop = overlayBackdrop,
                            onSkipVersion = { tag ->
                                updatePrompt = null
                                repository.updateSettings(
                                    repository.data.value.settings.copy(updateSkippedTag = tag)
                                )
                                FeatureLogRecorder.log("忽略本次更新：$tag")
                            },
                            onGoUpdate = {
                                updatePrompt = null
                                pendingSettingsPage = SettingsPage.UPDATE
                                openSettings()
                            },
                        )
                    }
                }

                // 日历日期展开卡片：仅打开时挂载，由 NexioUI 形态转场从源日期格子展开 / 收起
                if (calendarDayOpen) {
                    CalendarDayOverlay(
                        date = LocalDate.ofEpochDay(calendarEpochDay),
                        sourceRect = calendarDaySourceRect,
                        data = data,
                        repository = repository,
                        inlineBackdrop = baseBackdrop,
                        onDismiss = {
                            calendarDayOpen = false
                            calendarDaySourceRect = null
                        },
                        onDayChanged = { date -> calendarEpochDay = date.toEpochDay() },
                        onEditTask = { task -> openTaskEditor(TaskEditorRequest(task = task)) },
                        onEditHabit = { habit -> openHabitEditor(HabitEditorRequest(habit = habit)) },
                        onAddTask = { date ->
                            openTaskEditor(newTaskRequest(TaskKind.SIMPLE, date))
                        },
                    )
                }

                // 设置页：NexioUI 页面栈推入 / 弹出，主界面按同一视差后退，支持预测性返回手势
                NexioNavStack(
                    routes = settingsRoutes,
                    current = SETTINGS_ROUTE.takeIf { showSettings },
                    direction = settingsDirection,
                    lastPopped = lastPoppedSettings,
                    routeKey = { it },
                    mainTransition = mainTransition,
                    config = navTransition,
                    onBack = { closeSettings() },
                ) { _, _ ->
                    // 进入设置页：在页面栈推入的同时叠加 NexioUI 弧形弯折（随主转场进度起落）
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .arcBend(
                                shape = ArcBendShape.InwardOutward,
                                amplitude = {
                                    val p = mainTransition.value.coerceIn(0f, 1f)
                                    0.35f * sin(PI.toFloat() * p)
                                },
                                axis = ArcBendAxis.Vertical,
                            ),
                    ) {
                        SettingsScreen(
                            data = data,
                            repository = repository,
                            backdrop = settingsBackdrop,
                            onBack = { closeSettings() },
                            pendingPage = pendingSettingsPage,
                            onPendingPageHandled = { pendingSettingsPage = null },
                        )
                    }
                }

                // 新建 / 编辑页：自定义 IME 同步抽屉容器，放在根层最上方以盖住顶栏、底栏与设置页；
                // 测量阶段直接读取 WindowInsets.ime，键盘抬起时抽屉逐帧同步抬高。
                TaskEditorSheet(
                    show = taskEditorShow,
                    request = taskEditorRequest,
                    backdrop = backdrop,
                    onDismissRequest = { taskEditorShow = false },
                    onSave = { task -> handleSaveTask(task) },
                    onSaveHabit = { habit -> handleSaveHabit(habit) },
                    onDelete = { taskId -> repository.deleteTask(taskId) },
                    availableTags = data.tags,
                    onAddTag = { name -> repository.addTag(name) },
                    onDeleteTags = { tags -> repository.deleteTags(tags) },
                )

                // 首次启动引导：NexioUI 流光背景 + 欢迎 / 功能介绍 + 个性化设置 + 权限申请，完成后不再显示
                if (!data.settings.onboardingCompleted) {
                    OnboardingScreen(
                        data = data,
                        repository = repository,
                        onFinish = {
                            val latest = repository.data.value.settings
                            repository.updateSettings(latest.copy(onboardingCompleted = true))
                            FeatureLogRecorder.log("完成首次引导")
                        },
                    )
                }
            }
        }
    }
}

/** 只在本次组合的首帧成功绘制后上报一次，避免每帧写偏好设置。 */
private class FirstFrameMarker {
    private var marked = false

    fun markIfNeeded(context: Context) {
        if (marked) return
        marked = true
        CrashDiagnostics.markFirstFrame(context)
    }
}
