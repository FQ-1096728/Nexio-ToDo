package com.youxu.todo.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.youxu.todo.data.TodoRepository

/** 开机 / 应用更新 / 系统时间变化后，重新排程所有提醒。 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> {
                val repository = TodoRepository.get(context)
                ReminderScheduler.syncAll(context, repository.data.value)
            }
        }
    }
}
