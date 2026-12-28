package com.youxu.todo.data

import java.time.LocalDate

/** 任务统计与筛选。 */
object TaskStats {
    /** 已过截止时间（单次任务按日期 / 时间判断）。 */
    fun isOverdue(task: Task, today: LocalDate, now: Long): Boolean {
        if (task.completed || task.dueAt == null) return false
        return if (task.hasTime) {
            task.dueAt < now
        } else {
            DateUtils.toLocalDate(task.dueAt).isBefore(today)
        }
    }

    fun isDueOn(task: Task, date: LocalDate): Boolean =
        task.dueAt != null && DateUtils.toLocalDate(task.dueAt) == date

    fun isDueToday(task: Task, today: LocalDate): Boolean = isDueOn(task, today)

    /** 「今日」列表：今天到期或已经逾期的未完成单次任务，按优先级、时间排序。 */
    fun todayList(tasks: List<Task>, today: LocalDate, now: Long): List<Task> =
        tasks.asSequence()
            .filter {
                !it.completed && it.kind == TaskKind.SIMPLE && it.dueAt != null &&
                    (isDueToday(it, today) || isOverdue(it, today, now))
            }
            .sortedWith(
                compareBy<Task> { it.priority.ordinal }
                    .thenBy { if (it.dueAt == null) Long.MAX_VALUE else it.dueAt }
            )
            .toList()

    fun overdueCount(tasks: List<Task>, today: LocalDate, now: Long): Int =
        tasks.count { it.kind == TaskKind.SIMPLE && isOverdue(it, today, now) }

    /** 按优先级分组（保持 P0 → P3 顺序）。 */
    fun groupByPriority(tasks: List<Task>): List<Pair<Priority, List<Task>>> =
        Priority.entries.map { p -> p to tasks.filter { it.priority == p } }
}

/** 打卡 / 连续天数统计。 */
object HabitStats {
    fun isScheduled(habit: Habit, date: LocalDate): Boolean =
        habit.weekdays.contains(date.dayOfWeek.value)

    fun isChecked(habit: Habit, date: LocalDate): Boolean =
        habit.checkIns.contains(DateUtils.dateKey(date))

    /**
     * 当前连续打卡次数：只统计计划内的日子。
     * 如果今天在计划内且还没打卡，从昨天开始往前数，避免当天早上连续记录被清零。
     */
    fun currentStreak(habit: Habit, today: LocalDate): Int {
        var cursor = if (isScheduled(habit, today) && !isChecked(habit, today)) {
            today.minusDays(1)
        } else {
            today
        }
        var streak = 0
        var guard = 0
        while (guard++ < 3700) {
            if (isScheduled(habit, cursor)) {
                if (isChecked(habit, cursor)) streak++ else break
            }
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /** 历史最长连续打卡次数。 */
    fun bestStreak(habit: Habit): Int {
        val dates = habit.checkIns.mapNotNull { DateUtils.parseDateKey(it) }.sorted()
        if (dates.isEmpty()) return 0
        val checked = dates.toSet()
        var best = 0
        var current = 0
        var cursor = dates.first()
        var guard = 0
        while (!cursor.isAfter(dates.last()) && guard++ < 20000) {
            if (isScheduled(habit, cursor)) {
                if (cursor in checked) {
                    current++
                    if (current > best) best = current
                } else {
                    current = 0
                }
            }
            cursor = cursor.plusDays(1)
        }
        return best
    }
}
