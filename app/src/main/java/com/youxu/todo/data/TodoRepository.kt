package com.youxu.todo.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import com.youxu.todo.reminder.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * 本地数据仓库：SharedPreferences 持久化（Gson）+ StateFlow 驱动 Compose 刷新。
 *
 * 写库与提醒同步合并（350ms 窗口）：
 * - 第一次变更立即落盘并同步对应提醒；
 * - 随后 350ms 内的连续变更只更新内存 StateFlow（界面仍实时反馈），窗口结束时把最新完整数据
 *   一次性写入，并对去重后的受影响任务 / 打卡 id 各同步一次提醒。
 * 这样连续勾选多条待办只会写一次库（首次已立即写），且无提醒的事项完全不会触碰 AlarmManager。
 */
class TodoRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val _data = MutableStateFlow(loadInitial())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var windowScheduled = false
    private var dataDirty = false
    private val pendingTaskIds = LinkedHashSet<String>()
    private val pendingHabitIds = LinkedHashSet<String>()

    private val windowRunnable = Runnable {
        val hasPending: Boolean
        synchronized(lock) {
            windowScheduled = false
            hasPending = dataDirty || pendingTaskIds.isNotEmpty() || pendingHabitIds.isNotEmpty()
        }
        if (hasPending) flushPending()
    }

    init {
        // 只有本地数据 / 时区与上次同步时不一致才全量重排；正常进程启动与广播拉起不再反复写 AlarmManager
        if (!ReminderScheduler.isSynced(appContext, _data.value)) {
            ReminderScheduler.syncAll(appContext, _data.value)
        }
    }

    private fun loadInitial(): AppData {
        if (!prefs.contains(KEY_DATA)) {
            val seed = seedData()
            prefs.edit().putString(KEY_DATA, gson.toJson(seed)).apply()
            return seed
        }
        val raw = prefs.getString(KEY_DATA, null) ?: return AppData()
        return try {
            normalize(gson.fromJson(raw, AppData::class.java))
        } catch (_: Exception) {
            AppData()
        }
    }

    /**
     * 统一提交入口：立即更新 [MutableStateFlow] 驱动界面实时刷新，并按 350ms 窗口合并写库与提醒同步。
     *
     * @param taskIds 本次变更中提醒状态可能受影响的任务 id（已删除的 id 会在落盘时取消对应提醒）
     * @param habitIds 本次变更中提醒状态可能受影响的打卡习惯 id
     */
    private fun commit(
        newData: AppData,
        taskIds: Collection<String> = emptyList(),
        habitIds: Collection<String> = emptyList(),
    ) {
        val runImmediately: Boolean
        synchronized(lock) {
            _data.value = newData
            dataDirty = true
            pendingTaskIds.addAll(taskIds)
            pendingHabitIds.addAll(habitIds)
            runImmediately = !windowScheduled
            if (runImmediately) {
                windowScheduled = true
                mainHandler.postDelayed(windowRunnable, MERGE_WINDOW_MS)
            }
        }
        // 第一次立即执行；窗口内的后续变更等到窗口结束时合并落盘
        if (runImmediately) flushPending()
    }

    /** 立即落盘并同步尚未合并的变更（例如界面进入后台、提醒广播处理完毕时调用）。 */
    fun flushNow() {
        val hasPending: Boolean
        synchronized(lock) {
            mainHandler.removeCallbacks(windowRunnable)
            windowScheduled = false
            hasPending = dataDirty || pendingTaskIds.isNotEmpty() || pendingHabitIds.isNotEmpty()
        }
        if (hasPending) flushPending()
    }

    /** 把当前最新完整数据写入一次，并只对去重后的受影响 id 同步最新提醒状态。 */
    private fun flushPending() {
        val dataSnapshot: AppData
        val taskIds: List<String>
        val habitIds: List<String>
        val shouldWrite: Boolean
        synchronized(lock) {
            shouldWrite = dataDirty
            dataDirty = false
            dataSnapshot = _data.value
            taskIds = pendingTaskIds.toList()
            habitIds = pendingHabitIds.toList()
            pendingTaskIds.clear()
            pendingHabitIds.clear()
        }
        if (shouldWrite) {
            prefs.edit().putString(KEY_DATA, gson.toJson(dataSnapshot)).apply()
        }
        if (taskIds.isNotEmpty() || habitIds.isNotEmpty()) {
            ReminderScheduler.applyChanges(appContext, dataSnapshot, taskIds, habitIds)
        }
        if (shouldWrite || taskIds.isNotEmpty() || habitIds.isNotEmpty()) {
            // 已与系统闹钟对齐：记录指纹，避免下次进程启动 / 广播拉起时重复全量重排
            ReminderScheduler.markSynced(appContext, dataSnapshot)
        }
    }

    // ───────────────────────── 任务 ─────────────────────────

    fun upsertTask(task: Task) {
        val current = _data.value
        val cleanTags = cleanAssignedTags(task.tags)
        val prepared = if (task.kind == TaskKind.SIMPLE) {
            task.copy(
                milestones = emptyList(),
                completedAt = if (task.completed) (task.completedAt ?: System.currentTimeMillis()) else null,
                tags = cleanTags,
            )
        } else {
            task.copy(tags = cleanTags)
        }
        val value = if (prepared.createdAt == 0L) prepared.copy(createdAt = System.currentTimeMillis()) else prepared
        val existing = current.tasks.firstOrNull { it.id == value.id }
        // 关闭系统日历同步或重新生成事件时，移除旧的系统日历事件
        if (existing?.systemCalendarEventId != null &&
            existing.systemCalendarEventId != value.systemCalendarEventId
        ) {
            ReminderScheduler.deleteTaskCalendarEvent(appContext, existing.systemCalendarEventId)
        }
        val exists = existing != null
        val tasks = if (exists) {
            current.tasks.map { if (it.id == value.id) value else it }
        } else {
            current.tasks + value
        }
        commit(
            newData = current.copy(tasks = tasks, tags = mergeKnownTags(current.tags, cleanTags)),
            taskIds = listOf(value.id),
        )
    }

    fun deleteTask(taskId: String) {
        val current = _data.value
        current.tasks.firstOrNull { it.id == taskId }?.systemCalendarEventId?.let {
            ReminderScheduler.deleteTaskCalendarEvent(appContext, it)
        }
        commit(
            newData = current.copy(tasks = current.tasks.filterNot { it.id == taskId }),
            taskIds = listOf(taskId),
        )
    }

    /** 批量编辑：一次提交把选中的任务 / 长期目标统一设为完成或未完成。 */
    fun setTasksCompleted(taskIds: Collection<String>, completed: Boolean) {
        if (taskIds.isEmpty()) return
        val ids = taskIds.toSet()
        val now = System.currentTimeMillis()
        val current = _data.value
        val tasks = current.tasks.map { task ->
            if (task.id !in ids) task else task.copy(
                completed = completed,
                completedAt = if (completed) (task.completedAt ?: now) else null,
            )
        }
        commit(newData = current.copy(tasks = tasks), taskIds = ids)
    }

    /** 批量编辑：一次提交删除选中的任务 / 长期目标（提醒在落盘时一并取消）。 */
    fun deleteTasks(taskIds: Collection<String>) {
        if (taskIds.isEmpty()) return
        val ids = taskIds.toSet()
        val current = _data.value
        current.tasks.filter { it.id in ids }.forEach { task ->
            ReminderScheduler.deleteTaskCalendarEvent(appContext, task.systemCalendarEventId)
        }
        commit(
            newData = current.copy(tasks = current.tasks.filterNot { it.id in ids }),
            taskIds = ids,
        )
    }

    /** 单次任务：切换完成状态。 */
    fun toggleTaskCompleted(taskId: String) {
        val now = System.currentTimeMillis()
        val current = _data.value
        var updated: Task? = null
        val tasks = current.tasks.map { task ->
            if (task.id != taskId) task else {
                val done = !task.completed
                task.copy(completed = done, completedAt = if (done) now else null).also { updated = it }
            }
        }
        commit(
            newData = current.copy(tasks = tasks),
            taskIds = listOfNotNull(updated?.id),
        )
    }

    /** 长期目标：勾选 / 取消里程碑，全部完成时自动标记目标完成。 */
    fun toggleMilestone(taskId: String, milestoneId: String) {
        val now = System.currentTimeMillis()
        val current = _data.value
        var updated: Task? = null
        val tasks = current.tasks.map { task ->
            if (task.id != taskId) task else {
                val milestones = task.milestones.map { milestone ->
                    if (milestone.id == milestoneId) milestone.copy(done = !milestone.done) else milestone
                }
                val allDone = milestones.isNotEmpty() && milestones.all { it.done }
                task.copy(
                    milestones = milestones,
                    completed = allDone,
                    completedAt = if (allDone) (task.completedAt ?: now) else null,
                ).also { updated = it }
            }
        }
        commit(
            newData = current.copy(tasks = tasks),
            taskIds = listOfNotNull(updated?.id),
        )
    }

    /** 长期目标：手动切换「完成目标」。 */
    fun toggleLongTermCompleted(taskId: String) {
        val now = System.currentTimeMillis()
        val current = _data.value
        var updated: Task? = null
        val tasks = current.tasks.map { task ->
            if (task.id != taskId) task else {
                val done = !task.completed
                task.copy(completed = done, completedAt = if (done) now else null).also { updated = it }
            }
        }
        commit(
            newData = current.copy(tasks = tasks),
            taskIds = listOfNotNull(updated?.id),
        )
    }

    // ───────────────────────── 打卡 ─────────────────────────

    fun upsertHabit(habit: Habit) {
        val current = _data.value
        val cleanTags = cleanAssignedTags(habit.tags)
        val prepared = habit.copy(tags = cleanTags)
        val value = if (prepared.createdAt == 0L) prepared.copy(createdAt = System.currentTimeMillis()) else prepared
        val exists = current.habits.any { it.id == value.id }
        val habits = if (exists) {
            current.habits.map { if (it.id == value.id) value else it }
        } else {
            current.habits + value
        }
        commit(
            newData = current.copy(habits = habits, tags = mergeKnownTags(current.tags, cleanTags)),
            habitIds = listOf(value.id),
        )
    }

    fun deleteHabit(habitId: String) {
        val current = _data.value
        commit(
            newData = current.copy(habits = current.habits.filterNot { it.id == habitId }),
            habitIds = listOf(habitId),
        )
    }

    fun toggleCheckIn(habitId: String, date: LocalDate) {
        val key = DateUtils.dateKey(date)
        val current = _data.value
        val habits = current.habits.map { habit ->
            if (habit.id != habitId) habit else {
                val next = if (key in habit.checkIns) habit.checkIns - key else habit.checkIns + key
                habit.copy(checkIns = next)
            }
        }
        commit(current.copy(habits = habits))
    }

    // ───────────────────────── 标签 ─────────────────────────

    /** 新建自定义标签；名称为空、与已有标签重名或属于预设标签时返回 false。 */
    fun addTag(rawName: String): Boolean {
        val name = cleanTagName(rawName)
        if (name.isEmpty()) return false
        val current = _data.value
        if (current.tags.any { it.equals(name, ignoreCase = true) }) return false
        commit(current.copy(tags = current.tags + name))
        return true
    }

    /** 删除单个标签（预设与自定义均可删除），并同步从所有任务 / 长期目标 / 打卡习惯上移除。 */
    fun deleteTag(tag: String): Boolean {
        if (tag !in _data.value.tags) return false
        deleteTags(listOf(tag))
        return true
    }

    /** 批量删除标签（预设与自定义均可删除），并同步从所有事项 / 打卡习惯上移除。 */
    fun deleteTags(tags: Collection<String>) {
        val current = _data.value
        val targets = tags.filter { it in current.tags }.toSet()
        if (targets.isEmpty()) return
        val tasks = current.tasks.map { task ->
            if (task.tags.any { it in targets }) {
                task.copy(tags = task.tags.filterNot { it in targets })
            } else {
                task
            }
        }
        val habits = current.habits.map { habit ->
            if (habit.tags.any { it in targets }) {
                habit.copy(tags = habit.tags.filterNot { it in targets })
            } else {
                habit
            }
        }
        commit(
            current.copy(
                tasks = tasks,
                habits = habits,
                tags = current.tags.filterNot { it in targets },
            )
        )
    }

    // ───────────────────────── 设置与清理 ─────────────────────────

    fun updateSettings(settings: AppSettings) {
        commit(_data.value.copy(settings = settings))
    }

    fun clearCompletedTasks() {
        val current = _data.value
        val removedIds = current.tasks.filter { it.completed }.map { it.id }
        commit(
            newData = current.copy(tasks = current.tasks.filterNot { it.completed }),
            taskIds = removedIds,
        )
    }

    fun clearAllData() {
        val current = _data.value
        commit(
            newData = AppData(settings = current.settings),
            taskIds = current.tasks.map { it.id },
            habitIds = current.habits.map { it.id },
        )
    }

    /**
     * 用备份数据整体替换本机数据（从 JSON 文件 / 备份文件夹 / WebDAV 恢复时调用）：
     * 先规范化备份内容，再立即落盘，并取消旧提醒、按恢复后的数据全量重排提醒。
     */
    fun replaceAllData(restored: AppData) {
        val current = _data.value
        val normalized = normalize(restored)
        val taskIds = (current.tasks.map { it.id } + normalized.tasks.map { it.id }).distinct()
        val habitIds = (current.habits.map { it.id } + normalized.habits.map { it.id }).distinct()
        commit(
            newData = normalized,
            taskIds = taskIds,
            habitIds = habitIds,
        )
        flushNow()
        ReminderScheduler.syncAll(appContext, normalized)
        ReminderScheduler.markSynced(appContext, normalized)
    }

    // ───────────────────────── 规范化与示例数据 ─────────────────────────

    @Suppress("USELESS_ELVIS", "SENSELESS_COMPARISON", "UNNECESSARY_SAFE_CALL")
    private fun normalize(raw: AppData?): AppData {
        if (raw == null) return AppData()
        val tasks = (raw.tasks ?: emptyList()).map { task ->
            task.copy(
                id = task.id ?: newId(),
                title = task.title ?: "",
                notes = task.notes ?: "",
                priority = task.priority ?: Priority.P2,
                kind = task.kind ?: TaskKind.SIMPLE,
                milestones = (task.milestones ?: emptyList()).map { m ->
                    m.copy(id = m.id ?: newId(), title = m.title ?: "")
                },
                tags = cleanAssignedTags(task.tags),
            )
        }
        val habits = (raw.habits ?: emptyList()).map { habit ->
            val legacyWeekdays = habit.weekdays
            val period = habit.period
                ?: if (legacyWeekdays == null || legacyWeekdays.size >= 7) {
                    HabitPeriod.DAILY
                } else {
                    HabitPeriod.WEEKLY
                }
            habit.copy(
                id = habit.id ?: newId(),
                name = habit.name ?: "",
                note = habit.note ?: "",
                period = period,
                weekdays = null,
                createdAt = (habit.createdAt ?: 0L).takeIf { it > 0L } ?: System.currentTimeMillis(),
                checkIns = (habit.checkIns ?: emptyList()).filterNotNull(),
                tags = cleanAssignedTags(habit.tags),
            )
        }
        // 旧版本数据没有 tags 字段时补齐预设标签；已有标签数据时保留用户删除预设标签的结果；
        // 同时补回事项 / 打卡习惯上仍然引用到的标签
        val baseTags = if (raw.tags == null) PresetTags else raw.tags.cleanTags()
        val referencedTags = tasks.flatMap { it.tags } + habits.flatMap { it.tags }
        val tags = (baseTags + referencedTags).distinct()
        val rawSettings = raw.settings
        val rawMaterial = rawSettings?.materialLevel?.takeIf { it in VALID_MATERIAL_LEVELS }
        val softDefaultApplied = rawSettings?.glassSoftDefaultApplied ?: false
        // 旧版本默认材质为「关闭」：首次升级到默认柔光玻璃的版本时，把仍为默认（未记录迁移标记且值为 none/空）的材质切为 soft
        val materialLevel = when {
            !softDefaultApplied && (rawMaterial == null || rawMaterial == "none") -> "soft"
            rawMaterial == null -> "soft"
            else -> rawMaterial
        }
        val settings = AppSettings(
            themeMode = rawSettings?.themeMode ?: ThemeMode.SYSTEM,
            monetColor = rawSettings?.monetColor ?: false,
            materialLevel = materialLevel,
            progressiveBlurStyle = rawSettings?.progressiveBlurStyle
                ?.takeIf { it == "default" || it == "coui" } ?: "default",
            superIslandGlow = rawSettings?.superIslandGlow ?: false,
            glassSoftDefaultApplied = true,
            languageTag = AppLanguage.fromTag(rawSettings?.languageTag).tag,
            mainUiStyle = rawSettings?.mainUiStyle
                ?.takeIf { it == "default" || it == "immersive" } ?: "default",
            defaultHomepage = rawSettings?.defaultHomepage
                ?.takeIf { it == "today" || it == "all" || it == "calendar" } ?: "today",
            predictiveBack = rawSettings?.predictiveBack,
            hapticFeedback = rawSettings?.hapticFeedback,
            onboardingCompleted = rawSettings?.onboardingCompleted ?: false,
            backupFolderUri = rawSettings?.backupFolderUri ?: "",
            webDavUrl = rawSettings?.webDavUrl ?: "",
            webDavUser = rawSettings?.webDavUser ?: "",
            webDavPassword = rawSettings?.webDavPassword ?: "",
            webDavDir = rawSettings?.webDavDir?.takeIf { it.isNotBlank() } ?: "NexioToDo",
            webDavAutoUpload = rawSettings?.webDavAutoUpload ?: false,
            lastBackupAt = rawSettings?.lastBackupAt ?: 0L,
            updateSourceKey = UpdateSource.fromKey(rawSettings?.updateSourceKey).key,
            updateChannel = rawSettings?.updateChannel
                ?.takeIf { it == "stable" || it == "beta" } ?: "stable",
            updateLastCheckDate = rawSettings?.updateLastCheckDate ?: "",
            updateAutoCheck = rawSettings?.updateAutoCheck ?: true,
            updateReminder = rawSettings?.updateReminder ?: true,
            updateSkippedTag = rawSettings?.updateSkippedTag ?: "",
        )
        return AppData(tasks = tasks, habits = habits, tags = tags, settings = settings)
    }

    /** 清洗单个事项上的标签：去空、去重，并保持首次出现的顺序。 */
    private fun cleanAssignedTags(tags: List<String>?): List<String> =
        tags.orEmpty()
            .mapNotNull { raw -> (raw as String?)?.let(::cleanTagName)?.takeIf { it.isNotEmpty() } }
            .distinct()

    /** 兼容旧数据：list 里的元素可能为 null，过滤后转成非空字符串列表。 */
    private fun List<String>?.cleanTags(): List<String> =
        this.orEmpty()
            .mapNotNull { raw -> (raw as String?)?.let(::cleanTagName)?.takeIf { it.isNotEmpty() } }
            .distinct()

    /** 保存事项时确保其引用的标签都存在于 [AppData.tags] 中（不强行补回已删除的预设标签）。 */
    private fun mergeKnownTags(known: List<String>, assigned: List<String>): List<String> =
        (known + assigned).distinct()

    private fun seedData(): AppData {
        val now = System.currentTimeMillis()
        val today = DateUtils.today()
        return AppData(
            tasks = listOf(
                Task(
                    id = newId(),
                    title = "整理本周工作计划",
                    notes = "按优先级梳理本周任务，先处理重要且紧急的事项。",
                    priority = Priority.P0,
                    dueAt = DateUtils.startOfDay(today),
                    hasTime = false,
                    createdAt = now,
                    tags = listOf("工作"),
                ),
                Task(
                    id = newId(),
                    title = "预约年度体检",
                    notes = "选择工作日上午的体检套餐。",
                    priority = Priority.P1,
                    dueAt = DateUtils.startOfDay(today.plusDays(2)),
                    hasTime = false,
                    createdAt = now,
                    tags = listOf("健康"),
                ),
                Task(
                    id = newId(),
                    title = "整理书桌与文件归档",
                    notes = "把散落的纸质资料分类收纳。",
                    priority = Priority.P3,
                    createdAt = now,
                    tags = listOf("生活"),
                ),
                Task(
                    id = newId(),
                    title = "读完《深度工作》",
                    notes = "每天至少阅读一个章节，并记录三点收获。",
                    priority = Priority.P1,
                    kind = TaskKind.LONG_TERM,
                    dueAt = DateUtils.startOfDay(today.plusDays(30)),
                    hasTime = false,
                    createdAt = now,
                    milestones = listOf(
                        Milestone(id = newId(), title = "读完前三分之一", done = true),
                        Milestone(id = newId(), title = "整理读书笔记", done = false),
                        Milestone(id = newId(), title = "完成读后总结", done = false),
                    ),
                    tags = listOf("学习"),
                ),
            ),
            habits = listOf(
                Habit(
                    id = newId(),
                    name = "每日阅读 30 分钟",
                    note = "睡前放下手机，读纸质书。",
                    period = HabitPeriod.DAILY,
                    reminderHour = 21,
                    reminderMinute = 30,
                    createdAt = now,
                    tags = listOf("学习"),
                ),
                Habit(
                    id = newId(),
                    name = "晨间拉伸",
                    note = "起床后拉伸 10 分钟。",
                    period = HabitPeriod.WEEKLY,
                    reminderHour = 7,
                    reminderMinute = 30,
                    createdAt = now,
                    tags = listOf("健康"),
                ),
            ),
            tags = PresetTags,
            settings = AppSettings(),
        )
    }

    companion object {
        private const val PREFS_NAME = "youxu_todo_store"
        private const val KEY_DATA = "app_data_v1"
        /** 连续操作合并窗口：首次立即执行，窗口内的后续变化合并成一次落盘与提醒同步。 */
        private const val MERGE_WINDOW_MS = 350L
        private val VALID_MATERIAL_LEVELS = setOf("soft", "liquid", "frosted", "none")

        @Volatile
        private var instance: TodoRepository? = null

        fun get(context: Context): TodoRepository =
            instance ?: synchronized(this) {
                instance ?: TodoRepository(context.applicationContext).also { instance = it }
            }
    }
}
