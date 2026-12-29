package com.youxu.todo.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.youxu.todo.data.AppData
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.Task
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.TimeZone

/**
 * 提醒调度：
 * 1. 应用内提醒 —— 通过 AlarmManager 在到点时发出通知；
 * 2. 系统闹钟联动 —— 通过 AlarmClock.ACTION_SET_ALARM 把最近一次提醒写入系统「时钟」应用。
 *
 * 省电策略：
 * - 仅「到点提醒」的任务使用精确闹钟；打卡习惯按天重复，使用非精确的 setAndAllowWhileIdle，由系统合并唤醒；
 * - 通过登记的已排程 id 集合判断是否需要真正调用 AlarmManager：无提醒的任务勾选 / 取消不会触碰系统服务；
 * - 用数据 + 时区指纹判断 AlarmManager 是否已与本地数据对齐，进程被广播拉起时不重复全量重排。
 */
object ReminderScheduler {
    const val ACTION_TASK_REMIND = "com.youxu.todo.action.TASK_REMIND"
    const val ACTION_HABIT_REMIND = "com.youxu.todo.action.HABIT_REMIND"
    const val ACTION_HABIT_CHECK = "com.youxu.todo.action.HABIT_CHECK"
    const val EXTRA_ID = "extra_id"

    private const val SCHEME = "youxu"
    private const val STATE_PREFS = "youxu_todo_reminder_state"
    private const val KEY_TRACKED_TASKS = "tracked_task_alarms"
    private const val KEY_TRACKED_HABITS = "tracked_habit_alarms"
    private const val KEY_SYNC_FINGERPRINT = "sync_fingerprint"

    /** 数据 + 时区的同步指纹：一致说明当前 AlarmManager 已与本地数据对齐。 */
    private fun fingerprint(data: AppData): String =
        data.tasks.hashCode().toString() + ":" + data.habits.hashCode().toString() + ":" + TimeZone.getDefault().id

    fun isSynced(context: Context, data: AppData): Boolean =
        statePrefs(context).getString(KEY_SYNC_FINGERPRINT, null) == fingerprint(data)

    /** 标记本地数据已与系统闹钟对齐，避免下次进程启动（含广播拉起）时无谓地全量重排。 */
    fun markSynced(context: Context, data: AppData) {
        statePrefs(context).edit().putString(KEY_SYNC_FINGERPRINT, fingerprint(data)).apply()
    }

    /** 按当前数据全量对账提醒（开机 / 应用更新 / 系统时间或时区变化 / 首次启动时调用）。 */
    fun syncAll(context: Context, data: AppData) {
        val am = alarmManager(context)
        val now = System.currentTimeMillis()

        val taskAlarmIds = HashSet<String>()
        data.tasks.forEach { task ->
            val triggerAt = task.dueAt
            if (task.alarmEnabled && triggerAt != null && !task.completed && triggerAt > now) {
                setAlarm(am, triggerAt, taskPendingIntent(context, task.id), exact = true)
                taskAlarmIds.add(task.id)
            } else {
                am.cancel(taskPendingIntent(context, task.id))
            }
        }
        val taskIdsInData = data.tasks.mapTo(HashSet()) { it.id }
        trackedIds(context, KEY_TRACKED_TASKS)
            .filterNot { it in taskIdsInData }
            .forEach { am.cancel(taskPendingIntent(context, it)) }

        val habitAlarmIds = HashSet<String>()
        data.habits.forEach { habit ->
            val triggerAt = nextHabitTriggerMillis(habit)
            if (habit.reminderHour != null && habit.weekdays.isNotEmpty() && triggerAt != null) {
                setAlarm(am, triggerAt, habitPendingIntent(context, habit.id), exact = false)
                habitAlarmIds.add(habit.id)
            } else {
                am.cancel(habitPendingIntent(context, habit.id))
            }
        }
        val habitIdsInData = data.habits.mapTo(HashSet()) { it.id }
        trackedIds(context, KEY_TRACKED_HABITS)
            .filterNot { it in habitIdsInData }
            .forEach { am.cancel(habitPendingIntent(context, it)) }

        statePrefs(context).edit()
            .putStringSet(KEY_TRACKED_TASKS, taskAlarmIds)
            .putStringSet(KEY_TRACKED_HABITS, habitAlarmIds)
            .putString(KEY_SYNC_FINGERPRINT, fingerprint(data))
            .apply()
    }

    /**
     * 合并窗口到期后批量同步受影响 id 的最新提醒状态。
     * 仅对确实需要新增 / 取消的 id 调用 AlarmManager，其余（例如无提醒的任务）直接跳过。
     */
    fun applyChanges(context: Context, data: AppData, taskIds: Collection<String>, habitIds: Collection<String>) {
        if (taskIds.isNotEmpty()) {
            val tasksById = data.tasks.associateBy { it.id }
            taskIds.distinct().forEach { id ->
                val task = tasksById[id]
                if (task != null) scheduleTask(context, task) else cancelTask(context, id)
            }
        }
        if (habitIds.isNotEmpty()) {
            val habitsById = data.habits.associateBy { it.id }
            habitIds.distinct().forEach { id ->
                val habit = habitsById[id]
                if (habit != null) scheduleHabit(context, habit) else cancelHabit(context, id)
            }
        }
    }

    fun scheduleTask(context: Context, task: Task) {
        val alarmManager = alarmManager(context)
        val triggerAt = task.dueAt
        if (!task.alarmEnabled || triggerAt == null || task.completed || triggerAt <= System.currentTimeMillis()) {
            cancelTask(context, task.id)
            return
        }
        setAlarm(alarmManager, triggerAt, taskPendingIntent(context, task.id), exact = true)
        setTracked(context, KEY_TRACKED_TASKS, task.id, true)
    }

    fun cancelTask(context: Context, taskId: String) {
        // 只有之前确实排过闹钟才调用系统取消，避免无关操作反复触碰 AlarmManager
        if (!setTracked(context, KEY_TRACKED_TASKS, taskId, false)) return
        alarmManager(context).cancel(taskPendingIntent(context, taskId))
    }

    fun scheduleHabit(context: Context, habit: Habit) {
        val alarmManager = alarmManager(context)
        val triggerAt = nextHabitTriggerMillis(habit)
        if (habit.reminderHour == null || habit.weekdays.isEmpty() || triggerAt == null) {
            cancelHabit(context, habit.id)
            return
        }
        // 打卡提醒按天重复，无需精确到秒：走非精确允许休眠闹钟，由系统合并唤醒以降低后台唤醒频率
        setAlarm(alarmManager, triggerAt, habitPendingIntent(context, habit.id), exact = false)
        setTracked(context, KEY_TRACKED_HABITS, habit.id, true)
    }

    fun cancelHabit(context: Context, habitId: String) {
        if (!setTracked(context, KEY_TRACKED_HABITS, habitId, false)) return
        alarmManager(context).cancel(habitPendingIntent(context, habitId))
    }

    /** 下一次需要提醒的打卡时间（毫秒）；没有可提醒时段时返回 null。 */
    fun nextHabitTriggerMillis(habit: Habit, now: LocalDateTime = LocalDateTime.now()): Long? {
        val hour = habit.reminderHour ?: return null
        if (habit.weekdays.isEmpty()) return null
        for (offset in 0L..7L) {
            val date = now.toLocalDate().plusDays(offset)
            if (!habit.weekdays.contains(date.dayOfWeek.value)) continue
            val candidate = date.atTime(hour, habit.reminderMinute)
            if (candidate.isAfter(now)) {
                return candidate.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }
        return null
    }

    /** 是否已获得「闹钟和提醒」精确闹钟权限（Android 12+ 需要）。 */
    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = alarmManager(context)
        return am.canScheduleExactAlarms()
    }

    /**
     * 把一次提醒写入系统时钟应用。
     * 使用 ACTION_SET_ALARM + EXTRA_SKIP_UI，系统时钟会在最近一次 [hour]:[minute] 响铃。
     * @return 是否成功拉起系统时钟应用
     */
    fun placeSystemAlarm(context: Context, hour: Int, minute: Int, message: String): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    // ───────────────────────────── 系统日历同步 ─────────────────────────────

    /** 是否已同时获得读取与写入系统日历权限。 */
    fun hasCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * 将任务写入系统日历（已存在事件则原地更新，否则插入新事件）。
     * @return 事件 ID；无可用可写日历或未授权时返回 null
     */
    fun upsertTaskCalendarEvent(context: Context, task: Task): Long? {
        if (!hasCalendarPermission(context)) return null
        val dueAt = task.dueAt ?: return null
        val resolver = context.contentResolver
        val dateTime = DateUtils.toLocalDateTime(dueAt)
        val values = ContentValues().apply {
            put(CalendarContract.Events.TITLE, task.title.ifBlank { "待办" })
            put(CalendarContract.Events.DESCRIPTION, task.notes.ifBlank { "来自 Nexio 待办" })
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.HAS_ALARM, 0)
            if (task.hasTime) {
                put(CalendarContract.Events.ALL_DAY, 0)
                put(CalendarContract.Events.DTSTART, dueAt)
                put(CalendarContract.Events.DTEND, dueAt + 60L * 60L * 1000L)
            } else {
                put(CalendarContract.Events.ALL_DAY, 1)
                val startUtc = dateTime.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                put(CalendarContract.Events.DTSTART, startUtc)
                put(CalendarContract.Events.DTEND, startUtc + 24L * 60L * 60L * 1000L)
                put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
            }
        }
        val existingId = task.systemCalendarEventId
        if (existingId != null) {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingId)
            val updated = runCatching { resolver.update(uri, values, null, null) }.getOrDefault(0)
            if (updated > 0) return existingId
        }
        val calendarId = findWritableCalendarId(context) ?: return null
        values.put(CalendarContract.Events.CALENDAR_ID, calendarId)
        return runCatching {
            resolver.insert(CalendarContract.Events.CONTENT_URI, values)?.let { ContentUris.parseId(it) }
        }.getOrNull()
    }

    /** 从系统日历中移除已同步的日程（任务删除 / 关闭同步 / 完成后调用），静默忽略权限或日历缺失。 */
    fun deleteTaskCalendarEvent(context: Context, eventId: Long?) {
        if (eventId == null) return
        runCatching {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            context.contentResolver.delete(uri, null, null)
        }
    }

    private fun findWritableCalendarId(context: Context): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.IS_PRIMARY,
        )
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val args = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())
        return runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                args,
                "${CalendarContract.Calendars.IS_PRIMARY} DESC, ${CalendarContract.Calendars._ID} ASC",
            )?.use { cursor ->
                var fallback: Long? = null
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    if (fallback == null) fallback = id
                    val primary = if (!cursor.isNull(2)) cursor.getInt(2) else 0
                    if (primary == 1) return@use id
                }
                fallback
            }
        }.getOrNull()
    }

    private fun statePrefs(context: Context) =
        context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)

    private fun trackedIds(context: Context, key: String): Set<String> =
        statePrefs(context).getStringSet(key, emptySet()).orEmpty().toSet()

    /**
     * 更新已登记 id 集合；返回登记状态是否发生变化。
     * 取消时只有之前登记过（可能真的存在系统闹钟）才返回 true，调用方据此决定是否调用 AlarmManager.cancel。
     */
    private fun setTracked(context: Context, key: String, id: String, tracked: Boolean): Boolean {
        val prefs = statePrefs(context)
        val current = HashSet(prefs.getStringSet(key, emptySet()).orEmpty())
        val changed = if (tracked) current.add(id) else current.remove(id)
        if (changed) prefs.edit().putStringSet(key, current).apply()
        return changed
    }

    private fun alarmManager(context: Context): AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun setAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        operation: PendingIntent,
        exact: Boolean,
    ) {
        if (exact) {
            val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (exactAllowed) {
                try {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
                    return
                } catch (_: SecurityException) {
                    // 权限在运行中被收回时降级为非精确闹钟
                }
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
    }

    private fun taskPendingIntent(context: Context, taskId: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TASK_REMIND
            data = Uri.parse("$SCHEME://reminder/task/$taskId")
            putExtra(EXTRA_ID, taskId)
        }
        return PendingIntent.getBroadcast(context, 0, intent, PENDING_FLAGS)
    }

    private fun habitPendingIntent(context: Context, habitId: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_HABIT_REMIND
            data = Uri.parse("$SCHEME://reminder/habit/$habitId")
            putExtra(EXTRA_ID, habitId)
        }
        return PendingIntent.getBroadcast(context, 0, intent, PENDING_FLAGS)
    }

    private const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
}
