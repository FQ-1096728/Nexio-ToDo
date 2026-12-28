package com.youxu.todo.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.youxu.todo.MainActivity
import com.youxu.todo.R
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.Task

/** 到点提醒通知。 */
object ReminderNotifications {
    const val CHANNEL_ID = "youxu_reminders"

    fun taskKey(taskId: String): String = "task:$taskId"
    fun habitKey(habitId: String): String = "habit:$habitId"

    fun hasNotificationPermission(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "待办与打卡提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "任务到点提醒、长期目标截止提醒与习惯打卡提醒"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun showTaskReminder(context: Context, task: Task) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dueText = task.dueAt?.let { DateUtils.formatDue(it, task.hasTime) } ?: "未设置截止时间"
        val titleText = if (task.isLongTerm) "长期目标提醒 · ${task.priority.label}" else "待办提醒 · ${task.priority.label}"
        val body = buildString {
            append(task.title)
            if (task.notes.isNotBlank()) append("\n").append(task.notes)
            append("\n截止：").append(dueText)
            append(" · 优先级 ").append(task.priority.label)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_task)
            .setContentTitle(titleText)
            .setContentText(task.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, taskKey(task.id)))
            .build()
        manager.notify(taskKey(task.id), notificationId(taskKey(task.id)), notification)
    }

    fun showHabitReminder(context: Context, habit: Habit) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val timeText = DateUtils.formatTime(habit.reminderHour ?: 0, habit.reminderMinute)
        val body = buildString {
            append(habit.name)
            if (habit.note.isNotBlank()) append("\n").append(habit.note)
            append("\n计划时间 ").append(timeText)
        }
        val checkIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_HABIT_CHECK
            data = Uri.parse("youxu://reminder/check/${habit.id}")
            putExtra(ReminderScheduler.EXTRA_ID, habit.id)
        }
        val checkPendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            checkIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_task)
            .setContentTitle("打卡提醒 · $timeText")
            .setContentText(habit.name)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, habitKey(habit.id)))
            .addAction(R.drawable.ic_stat_task, "立即打卡", checkPendingIntent)
            .build()
        manager.notify(habitKey(habit.id), notificationId(habitKey(habit.id)), notification)
    }

    fun cancel(context: Context, key: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(key, notificationId(key))
    }

    private fun openAppPendingIntent(context: Context, key: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = Uri.parse("youxu://open/$key")
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun notificationId(key: String): Int = (key.hashCode() and 0x7FFFFFFF).let { if (it == 0) 1 else it }
}
