package com.youxu.todo.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Backup
import com.haooz.nexioui.icon.extended.Clear
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.icon.extended.Theme
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.icon.extended.Update
import com.haooz.nexioui.icon.extended.WorldClock
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.youxu.todo.data.AppData
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.data.UpdateSource
import com.youxu.todo.data.WebDavClient
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.reminder.ReminderNotifications
import com.youxu.todo.reminder.ReminderScheduler
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.components.TagChip
import com.youxu.todo.ui.sheets.ConfirmDialog

internal enum class SettingsDialog { ClearCompleted, ClearAll }

/**
 * 设置一级菜单：
 * - 应用个性化 / 备份与同步 / 软件更新 / 关于应用四个一级入口（点击进入各自二级页面）；
 * - 提醒与系统联动（通知、精确闹钟、系统闹钟联动说明）；
 * - 数据管理（清除已完成、清空全部数据）。
 */
@Composable
internal fun SettingsMainPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onOpenPage: (SettingsPage) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val settings = data.settings
    val listState = rememberLazyListState()

    var notificationGranted by remember { mutableStateOf(ReminderNotifications.hasNotificationPermission(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(ReminderScheduler.canScheduleExactAlarms(context)) }
    var askedNotificationOnce by rememberSaveable { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationGranted = granted
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationGranted = ReminderNotifications.hasNotificationPermission(context)
        exactAlarmAllowed = ReminderScheduler.canScheduleExactAlarms(context)
    }

    fun requestNotificationPermission() {
        if (notificationGranted) {
            openNotificationSettings(context)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedNotificationOnce) {
            askedNotificationOnce = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openNotificationSettings(context)
        }
    }

    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    val completedCount = data.tasks.count { it.completed }
    val clearCompletedDialog = dialog == SettingsDialog.ClearCompleted
    val clearAllDialog = dialog == SettingsDialog.ClearAll

    SettingsPageScaffold(
        title = "设置",
        backdrop = backdrop,
        onBack = onBack,
        backContentDescription = "返回",
    ) { padding, behavior, layoutDirection ->
        Box(modifier = Modifier.fillMaxSize()) {
            SettingsPageLayer(
                backdrop = backdrop,
                recordKey = listOf("settings-main", data, notificationGranted, exactAlarmAllowed, NexioTheme.isDark),
                mustRecord = { listState.isScrollInProgress },
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEdge(listState, behavior)
                        .nestedScroll(behavior.nestedScrollConnection),
                    contentPadding = settingsContentPadding(padding, layoutDirection),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // ── 一级菜单 ─────────────────────────────────────────────
                    item(key = "menu-header") {
                        SectionHeader(title = "应用", summary = "个性化外观、备份同步、软件更新与应用信息")
                    }
                    item(key = "menu-card") {
                        SettingsCard {
                            ArrowPreference(
                                title = "应用个性化",
                                summary = "主题模式（浅色 / 深色预览、跟随系统）与玻璃材质",
                                startAction = { SettingIcon(NexioIcons.Theme, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = { onOpenPage(SettingsPage.PERSONALIZATION) },
                            )
                            SettingsDivider()
                            ArrowPreference(
                                title = "备份与同步",
                                summary = backupMenuSummary(settings.webDavUrl),
                                startAction = { SettingIcon(NexioIcons.Backup, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = { onOpenPage(SettingsPage.BACKUP) },
                            )
                            SettingsDivider()
                            ArrowPreference(
                                title = "软件更新",
                                summary = "当前 $APP_VERSION · 更新源：${UpdateSource.fromKey(settings.updateSourceKey).label}",
                                startAction = { SettingIcon(NexioIcons.Update, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = { onOpenPage(SettingsPage.UPDATE) },
                            )
                            SettingsDivider()
                            ArrowPreference(
                                title = "关于应用",
                                summary = "应用语言、特别致谢、项目仓库、开源协议、隐私政策与功能日志",
                                startAction = { SettingIcon(NexioIcons.Info, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = { onOpenPage(SettingsPage.ABOUT) },
                            )
                        }
                    }

                    // ── 提醒与系统联动 ────────────────────────────────────────
                    item(key = "reminder-header") {
                        SectionHeader(title = "提醒与系统联动", summary = "到点通知、精确闹钟与系统时钟写入")
                    }
                    item(key = "reminder-card") {
                        SettingsCard {
                            BasicComponent(
                                title = "通知权限",
                                summary = if (notificationGranted) {
                                    "已允许：任务到点提醒与打卡提醒会以通知形式弹出，点击可前往系统通知设置"
                                } else {
                                    "未允许：到点提醒无法弹出，点击开启通知权限"
                                },
                                startAction = {
                                    SettingIcon(
                                        icon = NexioIcons.Alarm,
                                        tint = if (notificationGranted) scheme.primary else scheme.error,
                                    )
                                },
                                endActions = {
                                    TagChip(
                                        text = if (notificationGranted) "已开启" else "去开启",
                                        color = if (notificationGranted) scheme.primary else scheme.error,
                                    )
                                },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = { requestNotificationPermission() },
                            )
                            SettingsDivider()
                            BasicComponent(
                                title = "精确闹钟权限",
                                summary = if (exactAlarmAllowed) {
                                    "已允许：提醒会在设定时刻准点触发"
                                } else {
                                    "未允许：提醒可能延迟几分钟，点击开启「闹钟和提醒」权限"
                                },
                                startAction = {
                                    SettingIcon(
                                        icon = NexioIcons.Timer,
                                        tint = if (exactAlarmAllowed) scheme.primary else scheme.error,
                                    )
                                },
                                endActions = {
                                    TagChip(
                                        text = if (exactAlarmAllowed) "已开启" else "去开启",
                                        color = if (exactAlarmAllowed) scheme.primary else scheme.error,
                                    )
                                },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = if (exactAlarmAllowed) null else ({ openExactAlarmSettings(context) }),
                            )
                            SettingsDivider()
                            BasicComponent(
                                title = "联动系统闹钟",
                                summary = "新建或编辑任务 / 打卡习惯时打开「同步到系统闹钟」，保存后会把同一时刻的闹钟写入系统「时钟」，由系统时钟负责响铃；设备上没有时钟应用时不会创建。",
                                startAction = { SettingIcon(NexioIcons.WorldClock, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    // ── 数据管理 ─────────────────────────────────────────────
                    item(key = "data-header") {
                        SectionHeader(title = "数据管理", summary = "所有数据仅保存在本机，可在「备份与同步」中导出或恢复")
                    }
                    item(key = "data-card") {
                        SettingsCard {
                            BasicComponent(
                                title = "清除已完成任务",
                                summary = if (completedCount > 0) {
                                    "移除 $completedCount 项已完成的任务或长期目标，进行中的内容不受影响"
                                } else {
                                    "目前没有已完成的任务"
                                },
                                startAction = {
                                    SettingIcon(
                                        icon = NexioIcons.Clear,
                                        tint = if (completedCount > 0) scheme.primary else scheme.onSurfaceVariantSummary,
                                    )
                                },
                                endActions = {
                                    TagChip(
                                        text = "清除",
                                        color = if (completedCount > 0) scheme.primary else scheme.onSurfaceVariantSummary,
                                    )
                                },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = if (completedCount > 0) ({ dialog = SettingsDialog.ClearCompleted }) else null,
                                enabled = completedCount > 0,
                            )
                            SettingsDivider()
                            BasicComponent(
                                title = "清空全部数据",
                                summary = "删除全部 ${data.tasks.size} 项任务 / 长期目标与 ${data.habits.size} 个打卡习惯，并取消全部提醒；主题、备份与同步设置会保留",
                                startAction = { SettingIcon(NexioIcons.Delete, scheme.error) },
                                endActions = {
                                    TagChip(text = "清空", color = scheme.error)
                                },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = { dialog = SettingsDialog.ClearAll },
                            )
                        }
                    }

                    item(key = "footer") {
                        NexioText(
                            text = "Nexio待办 · 基于 Kotlin、Jetpack Compose 与 NexioUI 构建",
                            style = NexioTheme.textStyles.footnote2,
                            color = scheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 4.dp),
                        )
                    }
                }
            }

            ConfirmDialog(
                show = clearCompletedDialog,
                title = "清除已完成任务？",
                summary = "将移除 $completedCount 项已完成的任务与长期目标，进行中的内容不受影响。此操作无法恢复。",
                confirmText = "清除",
                backdrop = backdrop,
                onDismissRequest = { dialog = null },
                onConfirm = {
                    dialog = null
                    repository.clearCompletedTasks()
                    FeatureLogRecorder.log("清除已完成任务（$completedCount 项）")
                },
            )
            ConfirmDialog(
                show = clearAllDialog,
                title = "清空全部数据？",
                summary = "将删除全部任务、长期目标与打卡习惯，并取消所有提醒；主题、备份与同步设置会保留。此操作无法恢复。",
                confirmText = "清空",
                backdrop = backdrop,
                onDismissRequest = { dialog = null },
                onConfirm = {
                    dialog = null
                    repository.clearAllData()
                    FeatureLogRecorder.log("清空全部数据")
                },
            )
        }
    }
}

private fun backupMenuSummary(webDavUrl: String): String =
    if (webDavUrl.isBlank()) {
        "JSON 导入导出、备份文件夹、立即备份与 WebDAV 云同步"
    } else {
        "本地备份与恢复 · 已配置 WebDAV：$webDavUrl"
    }

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        openAppDetailsSettings(context)
    }
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val intent = Intent(
        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
        Uri.parse("package:${context.packageName}"),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        openAppDetailsSettings(context)
    }
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}"),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        // 系统没有对应设置页时静默忽略
    }
}
