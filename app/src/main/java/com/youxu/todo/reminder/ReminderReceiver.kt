package com.youxu.todo.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.HabitStats
import com.youxu.todo.data.TodoRepository

/** 接收应用内到点提醒广播：发通知、续排下一次打卡提醒、处理通知上的「立即打卡」。 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_ID) ?: return
        val repository = TodoRepository.get(context)
        when (action) {
            ReminderScheduler.ACTION_TASK_REMIND -> {
                val task = repository.data.value.tasks.firstOrNull { it.id == id } ?: return
                if (!task.alarmEnabled || task.completed) return
                ReminderNotifications.showTaskReminder(context, task)
            }

            ReminderScheduler.ACTION_HABIT_REMIND -> {
                val habit = repository.data.value.habits.firstOrNull { it.id == id } ?: return
                val today = DateUtils.today()
                if (habit.reminderHour != null && HabitStats.isScheduled(habit, today) && !HabitStats.isChecked(habit, today)) {
                    ReminderNotifications.showHabitReminder(context, habit)
                }
                // 排下一次（明天或下一个计划日）
                ReminderScheduler.scheduleHabit(context, habit)
            }

            ReminderScheduler.ACTION_HABIT_CHECK -> {
                val habit = repository.data.value.habits.firstOrNull { it.id == id } ?: return
                val today = DateUtils.today()
                if (!HabitStats.isChecked(habit, today)) {
                    repository.toggleCheckIn(id, today)
                }
                // 广播接收器返回后进程随时可能被回收，立即落盘本次打卡
                repository.flushNow()
                ReminderNotifications.cancel(context, ReminderNotifications.habitKey(id))
            }
        }
    }
}
