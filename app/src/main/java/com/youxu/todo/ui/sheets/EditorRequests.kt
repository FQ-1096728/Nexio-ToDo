package com.youxu.todo.ui.sheets

import com.youxu.todo.data.Habit
import com.youxu.todo.data.Task
import com.youxu.todo.data.TaskKind
import java.time.LocalDate

/**
 * 打开任务编辑器的一次请求。
 * [token] 默认取纳秒时间，保证每次点击 + 都以新请求重置编辑器内部状态；
 * 关闭弹窗时保留旧请求，好让退出动画期间内容不被重置。
 */
data class TaskEditorRequest(
    val task: Task? = null,
    val defaultKind: TaskKind = TaskKind.SIMPLE,
    val defaultDate: LocalDate? = null,
    val defaultAlarm: Boolean = false,
    val token: Long = System.nanoTime(),
)

/** 打开打卡习惯编辑器的一次请求，[token] 语义同 [TaskEditorRequest.token]。 */
data class HabitEditorRequest(
    val habit: Habit? = null,
    val token: Long = System.nanoTime(),
)
