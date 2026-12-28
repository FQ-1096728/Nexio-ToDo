package com.youxu.todo.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** 日期 / 时间展示与换算工具（全部基于设备本地时区）。 */
object DateUtils {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun today(): LocalDate = LocalDate.now()

    fun dateKey(date: LocalDate): String = date.toString()

    fun parseDateKey(key: String): LocalDate? = try {
        LocalDate.parse(key)
    } catch (_: Exception) {
        null
    }

    fun startOfDay(date: LocalDate): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun toLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun toLocalDateTime(millis: Long): LocalDateTime =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()

    fun toMillis(date: LocalDate, hour: Int, minute: Int): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    fun daysBetween(from: LocalDate, to: LocalDate): Long = ChronoUnit.DAYS.between(from, to)

    fun two(n: Int): String = if (n < 10) "0$n" else "$n"

    fun formatTime(hour: Int, minute: Int): String = "${two(hour)}:${two(minute)}"

    /** 完整日期时间：yyyy-MM-dd HH:mm（详情展开时展示创建 / 截止时间）。 */
    fun formatDateTime(millis: Long): String {
        val dt = toLocalDateTime(millis)
        return "${dt.year}-${two(dt.monthValue)}-${two(dt.dayOfMonth)} ${two(dt.hour)}:${two(dt.minute)}"
    }

    /** 完整日期：yyyy-MM-dd。 */
    fun formatDate(millis: Long): String {
        val date = toLocalDate(millis)
        return "${date.year}-${two(date.monthValue)}-${two(date.dayOfMonth)}"
    }

    fun weekdayShort(isoDay: Int): String =
        listOf("一", "二", "三", "四", "五", "六", "日")[(isoDay - 1).coerceIn(0, 6)]

    fun weekdayLong(isoDay: Int): String = "周" + weekdayShort(isoDay)

    /** 本周周一到周日。 */
    fun weekDates(today: LocalDate): List<LocalDate> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0L..6L).map { monday.plusDays(it) }
    }

    fun greeting(hour: Int): String = when (hour) {
        in 5..10 -> "早上好"
        in 11..13 -> "中午好"
        in 14..17 -> "下午好"
        in 18..22 -> "晚上好"
        else -> "夜深了"
    }

    fun fullTodayLabel(today: LocalDate): String =
        "${today.monthValue}月${today.dayOfMonth}日 ${weekdayLong(today.dayOfWeek.value)}"

    fun formatDue(millis: Long, hasTime: Boolean): String {
        val dt = toLocalDateTime(millis)
        return if (hasTime) {
            "${dt.monthValue}月${dt.dayOfMonth}日 ${two(dt.hour)}:${two(dt.minute)}"
        } else {
            "${dt.monthValue}月${dt.dayOfMonth}日"
        }
    }

    /** 单次任务的截止时间文案，例如「今天 18:00」「已逾期 2 天」「明天 09:00」。 */
    fun dueLabel(
        dueAt: Long?,
        hasTime: Boolean,
        completed: Boolean,
        today: LocalDate,
        now: Long,
    ): String {
        if (dueAt == null) return "无截止时间"
        val dueDate = toLocalDate(dueAt)
        val dueTime = toLocalDateTime(dueAt)
        val timePart = if (hasTime) " ${formatTime(dueTime.hour, dueTime.minute)}" else ""
        if (completed) return formatDue(dueAt, hasTime)
        val diff = daysBetween(today, dueDate)
        return when {
            diff < 0L -> "已逾期 ${-diff} 天"
            diff == 0L -> if (hasTime && dueAt < now) "已逾期 · 原定今天$timePart" else "今天$timePart"
            diff == 1L -> "明天$timePart"
            diff in 2..6 -> "${weekdayLong(dueDate.dayOfWeek.value)}$timePart"
            else -> "${dueDate.monthValue}月${dueDate.dayOfMonth}日$timePart"
        }
    }

    /** 长期目标截止日期文案，例如「1月15日 · 剩余 12 天」。 */
    fun deadlineLabel(dueAt: Long?, today: LocalDate, fallback: String = "未设置截止日期"): String {
        if (dueAt == null) return fallback
        val dueDate = toLocalDate(dueAt)
        val diff = daysBetween(today, dueDate)
        val dateText = "${dueDate.monthValue}月${dueDate.dayOfMonth}日"
        return when {
            diff < 0L -> "$dateText · 已逾期 ${-diff} 天"
            diff == 0L -> "$dateText · 今天截止"
            else -> "$dateText · 剩余 $diff 天"
        }
    }
}
