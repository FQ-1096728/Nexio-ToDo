package com.youxu.todo.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.numberpicker.NumberPicker
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.youxu.todo.data.DateUtils
import com.youxu.todo.ui.components.SelectableChip
import java.time.LocalDate
import java.time.YearMonth

/** 时 / 分选择弹窗：两列 NumberPicker，取消 / 确定。 */
@Composable
fun TimePickerDialog(
    show: Boolean,
    title: String,
    initialHour: Int,
    initialMinute: Int,
    backdrop: GlassBackdrop?,
    onDismissRequest: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    var hour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
    LaunchedEffect(show) {
        if (show) {
            hour = initialHour.coerceIn(0, 23)
            minute = initialMinute.coerceIn(0, 59)
        }
    }
    OverlayDialog(
        show = show,
        title = title,
        liquidGlassBackdrop = backdrop,
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NexioText(
                        text = "时",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantActions,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                    )
                    NumberPicker(
                        value = hour,
                        onValueChange = { hour = it },
                        range = 0..23,
                        label = { DateUtils.two(it) },
                        visibleItemCount = 3,
                        itemHeight = 48.dp,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NexioText(
                        text = "分",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantActions,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                    )
                    NumberPicker(
                        value = minute,
                        onValueChange = { minute = it },
                        range = 0..59,
                        label = { DateUtils.two(it) },
                        visibleItemCount = 3,
                        itemHeight = 48.dp,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlatTextButton(
                    text = "取消",
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f),
                )
                FlatTextButton(
                    text = "确定",
                    onClick = { onConfirm(hour, minute) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

/**
 * 年 / 月 / 日选择弹窗：三列 NumberPicker + 今天 / 明天 / 一周后快捷选择。
 *
 * @param allowPast true 时允许选择过去日期（日历页回看用），年份范围放宽为今天前后各 10 年；
 *   false 时保持截止日期选择语义：不早于今天，年份范围为今天起 6 年。
 */
@Composable
fun DatePickerDialog(
    show: Boolean,
    title: String,
    initialDate: LocalDate,
    backdrop: GlassBackdrop?,
    onDismissRequest: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
    minDate: LocalDate? = null,
    allowPast: Boolean = false,
) {
    val scheme = NexioTheme.colorScheme
    val today = remember { DateUtils.today() }
    val startYear = if (allowPast) today.year - 10 else today.year
    val endYear = today.year + (if (allowPast) 10 else 6)
    val earliest = if (allowPast) LocalDate.of(startYear, 1, 1) else today

    var year by remember { mutableIntStateOf(initialDate.year.coerceIn(startYear, endYear)) }
    var month by remember { mutableIntStateOf(initialDate.monthValue.coerceIn(1, 12)) }
    var day by remember { mutableIntStateOf(initialDate.dayOfMonth.coerceIn(1, 28)) }

    LaunchedEffect(show) {
        if (show) {
            var base = if (initialDate.isBefore(earliest)) earliest else initialDate
            if (minDate != null && base.isBefore(minDate)) base = minDate
            val clampedYear = base.year.coerceIn(startYear, endYear)
            val clampedMonth = base.monthValue.coerceIn(1, 12)
            year = clampedYear
            month = clampedMonth
            day = base.dayOfMonth.coerceIn(1, YearMonth.of(clampedYear, clampedMonth).lengthOfMonth())
        }
    }
    val daysInMonth = remember(year, month) { YearMonth.of(year, month).lengthOfMonth() }
    LaunchedEffect(year, month) {
        if (day > daysInMonth) day = daysInMonth
    }
    val safeDay = day.coerceIn(1, daysInMonth)
    val picked = LocalDate.of(year, month, safeDay)
    val valid = minDate == null || !picked.isBefore(minDate)

    fun setQuickDate(target: LocalDate) {
        var clamped = when {
            target.isAfter(LocalDate.of(endYear, 12, 31)) -> LocalDate.of(endYear, 12, 31)
            target.isBefore(earliest) -> earliest
            else -> target
        }
        if (minDate != null && clamped.isBefore(minDate)) clamped = minDate
        year = clamped.year
        month = clamped.monthValue
        day = clamped.dayOfMonth
    }

    OverlayDialog(
        show = show,
        title = title,
        liquidGlassBackdrop = backdrop,
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                val quickOptions = listOf(
                    "今天" to today,
                    "明天" to today.plusDays(1),
                    "一周后" to today.plusDays(7),
                )
                quickOptions.forEach { (label, target) ->
                    SelectableChip(
                        text = label,
                        selected = picked == target,
                        onClick = { setQuickDate(target) },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(
                    modifier = Modifier.weight(1.15f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NexioText(
                        text = "年",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantActions,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    NumberPicker(
                        value = year,
                        onValueChange = { year = it },
                        range = startYear..endYear,
                        label = { "${it}年" },
                        visibleItemCount = 3,
                        itemHeight = 48.dp,
                        textStyle = NexioTheme.textStyles.title3,
                    )
                }
                Column(
                    modifier = Modifier.weight(0.9f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NexioText(
                        text = "月",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantActions,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    NumberPicker(
                        value = month,
                        onValueChange = { month = it },
                        range = 1..12,
                        label = { "${it}月" },
                        visibleItemCount = 3,
                        itemHeight = 48.dp,
                        textStyle = NexioTheme.textStyles.title3,
                    )
                }
                Column(
                    modifier = Modifier.weight(0.9f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NexioText(
                        text = "日",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantActions,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    NumberPicker(
                        value = safeDay,
                        onValueChange = { day = it },
                        range = 1..daysInMonth,
                        label = { "${it}日" },
                        visibleItemCount = 3,
                        itemHeight = 48.dp,
                        textStyle = NexioTheme.textStyles.title3,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlatTextButton(
                    text = "取消",
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f),
                )
                FlatTextButton(
                    text = "确定",
                    onClick = { if (valid) onConfirm(picked) },
                    enabled = valid,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

/** 通用二次确认弹窗（删除任务 / 习惯、清空数据）。 */
@Composable
fun ConfirmDialog(
    show: Boolean,
    title: String,
    summary: String,
    confirmText: String,
    backdrop: GlassBackdrop?,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
    cancelText: String = "取消",
    danger: Boolean = true,
) {
    val scheme = NexioTheme.colorScheme
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        liquidGlassBackdrop = backdrop,
        onDismissRequest = onDismissRequest,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlatTextButton(
                text = cancelText,
                onClick = onDismissRequest,
                modifier = Modifier.weight(1f),
            )
            FlatTextButton(
                text = confirmText,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                colors = if (danger) {
                    ButtonDefaults.textButtonColors(
                        color = scheme.error,
                        textColor = scheme.error,
                    )
                } else {
                    ButtonDefaults.textButtonColorsPrimary()
                },
            )
        }
    }
}
