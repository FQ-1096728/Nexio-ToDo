package com.youxu.todo.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.blurbottomsheet.BackdropHolder
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.HabitPeriod
import com.youxu.todo.data.cleanTagName
import com.youxu.todo.data.newId

/** 打卡习惯编辑器（底部玻璃弹窗）：名称、备注、打卡周期、提醒时间与系统闹钟联动。 */
@Composable
fun HabitEditorSheet(
    show: Boolean,
    request: HabitEditorRequest,
    backdrop: GlassBackdrop,
    onDismissRequest: () -> Unit,
    onSave: (Habit) -> Unit,
    onDelete: (String) -> Unit,
    availableTags: List<String>,
    onAddTag: (String) -> Boolean,
    onDeleteTags: (List<String>) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val existing = request.habit

    var name by remember(request) { mutableStateOf(existing?.name ?: "") }
    var note by remember(request) { mutableStateOf(existing?.note ?: "") }
    var period by remember(request) { mutableStateOf(existing?.period ?: HabitPeriod.DAILY) }
    var reminderEnabled by remember(request) { mutableStateOf(existing?.reminderHour != null) }
    var hour by remember(request) { mutableIntStateOf(existing?.reminderHour ?: 20) }
    var minute by remember(request) { mutableIntStateOf(existing?.reminderMinute ?: 0) }
    var linkSystemAlarm by remember(request) { mutableStateOf(existing?.linkSystemAlarm ?: false) }

    var nameError by remember(request) { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var selectedTags by remember(request) { mutableStateOf(existing?.tags ?: emptyList()) }
    var tagInput by remember(request) { mutableStateOf("") }
    var tagError by remember(request) { mutableStateOf<String?>(null) }

    val addTagFromInput: () -> Unit = {
        val name = cleanTagName(tagInput)
        when {
            name.isEmpty() -> tagError = "请输入标签名称"
            availableTags.any { it.equals(name, ignoreCase = true) } -> tagError = "标签已存在"
            !onAddTag(name) -> tagError = "标签添加失败，请重试"
            else -> {
                selectedTags = selectedTags + name
                tagInput = ""
                tagError = null
            }
        }
    }
    val deleteTags: (List<String>) -> Unit = { tags ->
        val removed = tags.toSet()
        selectedTags = selectedTags.filterNot { it in removed }
        if (tagError != null) tagError = null
        onDeleteTags(tags)
    }

    LaunchedEffect(show) {
        if (!show) {
            showTimePicker = false
            showDeleteConfirm = false
        }
    }

    val holder = remember { BackdropHolder() }
    val scroll = rememberScrollState()
    val sheetTitle = if (existing == null) "新建打卡习惯" else "编辑打卡习惯"
    val timeText = DateUtils.formatTime(hour, minute)
    val periodSummary = period.summary

    val onSaveClick: () -> Unit = {
        val trimmedName = name.trim()
        nameError = trimmedName.isEmpty()
        if (!nameError) {
            val habit = Habit(
                id = existing?.id ?: newId(),
                name = trimmedName,
                note = note.trim(),
                period = period,
                reminderHour = if (reminderEnabled) hour else null,
                reminderMinute = if (reminderEnabled) minute else (existing?.reminderMinute ?: 0),
                linkSystemAlarm = reminderEnabled && linkSystemAlarm,
                createdAt = existing?.createdAt?.takeIf { it > 0L } ?: System.currentTimeMillis(),
                checkIns = existing?.checkIns ?: emptyList(),
                tags = selectedTags,
            )
            onSave(habit)
        }
    }

    val actionBounds = rememberSheetActionBounds()
    val contentKey = listOf(
        name, note, period, reminderEnabled, hour, minute, linkSystemAlarm,
        nameError, showTimePicker, showDeleteConfirm, show,
        selectedTags, availableTags, tagInput, tagError,
    )

    BlurBottomSheet(
        show = show,
        title = sheetTitle,
        dimBackground = true,
        isAlwaysExpanded = true,
        onDismissRequest = onDismissRequest,
        onSheetContentBackdropCreated = { holder.value = it },
        liquidGlassBackdrop = backdrop,
        // 顶部渐进模糊改由内容层自绘（精确限制到保存按钮下方 30px），关闭按钮常驻玻璃底
        startAction = {
            SheetCloseAction(onClose = onDismissRequest, backdrop = backdrop, alwaysGlass = true)
        },
        endAction = {
            // 保存按钮固定在标题栏右上角
            FlatTextButton(
                text = if (existing == null) "创建" else "保存",
                onClick = onSaveClick,
                modifier = Modifier
                    .padding(end = 18.dp)
                    .trackSheetActionBounds(actionBounds),
                minWidth = 52.dp,
                minHeight = 34.dp,
                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        },
        contentRecordKey = contentKey,
        contentMustRecord = { scroll.isScrollInProgress },
    ) {
        SheetFormContent(
            actionBounds = actionBounds,
            scroll = scroll,
            recordKey = contentKey,
        ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── 习惯信息 ─────────────────────────────────────────────
            EditorCard {
                TextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= 40) {
                            name = it
                            if (nameError && it.isNotBlank()) nameError = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "习惯名称（必填）",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                )
                if (nameError) {
                    NexioText(
                        text = "请先填写习惯名称，再保存",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.error,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                TextField(
                    value = note,
                    onValueChange = { if (it.length <= 120) note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "备注（可选）",
                    useLabelAsPlaceholder = true,
                    minLines = 2,
                    maxLines = 3,
                )
            }

            // ── 标签 ─────────────────────────────────────────────────
            TagEditorCard(
                selectedTags = selectedTags,
                availableTags = availableTags,
                input = tagInput,
                error = tagError,
                onInputChange = {
                    tagInput = it
                    if (tagError != null) tagError = null
                },
                onToggleTag = { tag ->
                    selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag
                },
                onAddTag = addTagFromInput,
                backdrop = holder.value ?: backdrop,
                onDeleteTags = deleteTags,
            )

            // ── 打卡周期 ─────────────────────────────────────────────
            EditorCard {
                HabitPeriodSelector(
                    period = period,
                    onSelect = { period = it },
                    backdrop = holder.value ?: backdrop,
                )
                NexioText(
                    text = periodSummary,
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            // ── 提醒设置 ─────────────────────────────────────────────
            EditorCard {
                EditorSwitchRow(
                    title = "打卡提醒",
                    summary = if (reminderEnabled) "计划日 $timeText 提醒" else "到点提醒打卡",
                    checked = reminderEnabled,
                    onCheckedChange = { checked ->
                        reminderEnabled = checked
                        if (!checked) linkSystemAlarm = false
                    },
                )
                if (reminderEnabled) {
                    SheetPickerRow(
                        label = "提醒时间",
                        value = timeText,
                        onClick = { showTimePicker = true },
                        accent = true,
                    )
                    EditorSwitchRow(
                        title = "同步到系统闹钟",
                        summary = "写入系统时钟 $timeText 闹钟",
                        checked = linkSystemAlarm,
                        onCheckedChange = { linkSystemAlarm = it },
                    )
                }
            }

            // ── 操作按钮 ─────────────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = onSaveClick,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Icon(
                        imageVector = NexioIcons.Basic.Check,
                        contentDescription = null,
                        tint = LocalContentColor.current,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    NexioText(
                        text = if (existing == null) "创建打卡习惯" else "保存修改",
                        style = NexioTheme.textStyles.button,
                        color = LocalContentColor.current,
                    )
                }
                if (existing != null) {
                    FlatTextButton(
                        text = "删除打卡习惯",
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(textColor = scheme.error),
                    )
                }
            }
        }
        }
    }

    TimePickerDialog(
        show = showTimePicker,
        title = "选择提醒时间",
        initialHour = hour,
        initialMinute = minute,
        backdrop = holder.value ?: backdrop,
        onDismissRequest = { showTimePicker = false },
        onConfirm = { pickedHour, pickedMinute ->
            hour = pickedHour
            minute = pickedMinute
            showTimePicker = false
        },
    )

    ConfirmDialog(
        show = showDeleteConfirm,
        title = "删除打卡习惯？",
        summary = "删除后无法恢复，打卡记录与提醒将一并清除。",
        confirmText = "删除",
        backdrop = holder.value ?: backdrop,
        onDismissRequest = { showDeleteConfirm = false },
        onConfirm = {
            showDeleteConfirm = false
            existing?.let { onDelete(it.id) }
            onDismissRequest()
        },
    )
}
