package com.youxu.todo.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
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
import com.haooz.softglass.shape.ContinuousCapsule
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Habit
import com.youxu.todo.data.cleanTagName
import com.youxu.todo.data.newId
import com.youxu.todo.ui.components.FieldLabel
import com.youxu.todo.ui.components.SelectableChip

/** 打卡习惯编辑器（底部玻璃弹窗）：名称、备注、每周计划日、提醒时间与系统闹钟联动。 */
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
) {
    val scheme = NexioTheme.colorScheme
    val existing = request.habit

    var name by remember(request) { mutableStateOf(existing?.name ?: "") }
    var note by remember(request) { mutableStateOf(existing?.note ?: "") }
    var weekdays by remember(request) {
        mutableStateOf(existing?.weekdays?.toSet() ?: setOf(1, 2, 3, 4, 5, 6, 7))
    }
    var reminderEnabled by remember(request) { mutableStateOf(existing?.reminderHour != null) }
    var hour by remember(request) { mutableIntStateOf(existing?.reminderHour ?: 20) }
    var minute by remember(request) { mutableIntStateOf(existing?.reminderMinute ?: 0) }
    var linkSystemAlarm by remember(request) { mutableStateOf(existing?.linkSystemAlarm ?: false) }

    var nameError by remember(request) { mutableStateOf(false) }
    var weekdayError by remember(request) { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var selectedTags by remember(request) { mutableStateOf(existing?.tags ?: emptyList()) }
    var tagInput by remember(request) { mutableStateOf("") }
    var tagError by remember(request) { mutableStateOf<String?>(null) }

    val addTagFromInput: () -> Unit = {
        val name = cleanTagName(tagInput)
        when {
            name.isEmpty() -> tagError = "请输入标签名称"
            availableTags.any { it.equals(name, ignoreCase = true) } -> tagError = "标签「$name」已存在，直接在上方选择即可"
            !onAddTag(name) -> tagError = "标签添加失败，请重试"
            else -> {
                selectedTags = selectedTags + name
                tagInput = ""
                tagError = null
            }
        }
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
    val weekdaySummary = if (weekdays.isEmpty()) {
        "未选择任何一天"
    } else {
        "每周 " + weekdays.sorted().joinToString("、") { "周" + DateUtils.weekdayShort(it) } + " 打卡"
    }

    val onSaveClick: () -> Unit = {
        val trimmedName = name.trim()
        nameError = trimmedName.isEmpty()
        weekdayError = weekdays.isEmpty()
        if (!nameError && !weekdayError) {
            val habit = Habit(
                id = existing?.id ?: newId(),
                name = trimmedName,
                note = note.trim(),
                weekdays = weekdays.sorted(),
                reminderHour = if (reminderEnabled) hour else null,
                reminderMinute = if (reminderEnabled) minute else (existing?.reminderMinute ?: 0),
                linkSystemAlarm = reminderEnabled && linkSystemAlarm,
                createdAt = existing?.createdAt ?: 0L,
                checkIns = existing?.checkIns ?: emptyList(),
                tags = selectedTags,
            )
            onSave(habit)
        }
    }

    val actionBounds = rememberSheetActionBounds()
    val contentKey = listOf(
        name, note, weekdays, reminderEnabled, hour, minute, linkSystemAlarm,
        nameError, weekdayError, showTimePicker, showDeleteConfirm, show,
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
            )

            // ── 每周计划 ─────────────────────────────────────────────
            EditorCard {
                FieldLabel(text = "每周打卡日")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    (1..7).forEach { day ->
                        val selected = day in weekdays
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    color = if (selected) scheme.primary else scheme.secondaryContainer,
                                    shape = ContinuousCapsule,
                                )
                                .clip(ContinuousCapsule)
                                .clickable(role = Role.Checkbox) {
                                    weekdays = if (selected) weekdays - day else weekdays + day
                                    if (weekdays.isNotEmpty()) weekdayError = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = DateUtils.weekdayShort(day),
                                style = NexioTheme.textStyles.subtitle,
                                color = if (selected) scheme.onPrimary else scheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelectableChip(
                        text = "每天",
                        selected = weekdays.size == 7,
                        onClick = {
                            weekdays = (1..7).toSet()
                            weekdayError = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SelectableChip(
                        text = "工作日",
                        selected = weekdays == (1..5).toSet(),
                        onClick = {
                            weekdays = (1..5).toSet()
                            weekdayError = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SelectableChip(
                        text = "周末",
                        selected = weekdays == setOf(6, 7),
                        onClick = {
                            weekdays = setOf(6, 7)
                            weekdayError = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                NexioText(
                    text = weekdaySummary,
                    style = NexioTheme.textStyles.footnote1,
                    color = if (weekdayError) scheme.error else scheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                if (weekdayError) {
                    NexioText(
                        text = "至少选择一天作为打卡日",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.error,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            // ── 提醒设置 ─────────────────────────────────────────────
            EditorCard {
                EditorSwitchRow(
                    title = "打卡提醒",
                    summary = if (reminderEnabled) {
                        "计划日 $timeText 发送打卡提醒通知"
                    } else {
                        "开启后在计划日的设定时间提醒你打卡"
                    },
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
                        summary = "保存后在系统「时钟」创建 $timeText 的闹钟，由系统时钟响铃（需设备带时钟应用）",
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
        summary = "删除后无法恢复，「${existing?.name.orEmpty()}」的打卡记录与提醒也会一并清除。",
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
