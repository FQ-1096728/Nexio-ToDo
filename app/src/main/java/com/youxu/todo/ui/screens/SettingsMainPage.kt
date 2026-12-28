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
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Clear
import com.haooz.nexioui.icon.extended.CloudFill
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
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.reminder.ReminderNotifications
import com.youxu.todo.reminder.ReminderScheduler
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.components.TagChip
import com.youxu.todo.ui.sheets.ConfirmDialog

internal enum class SettingsDialog { ClearCompleted, ClearAll }

/**
 * 设置一级菜单（参考 Nexio Schedule 的分组列表与菜单图标）：
 * 应用（应用个性化 / 备份与同步 / 软件更新 / 关于应用）、提醒、数据管理。
 * 每个条目使用 28dp 彩色圆角图标底座 + 标题 + 简短摘要/状态 + 右侧箭头或标签。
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
    val updateSource = UpdateSource.fromKey(settings.updateSourceKey)

    SettingsPageScaffold(
        title = "设置",
        backdrop = backdrop,
        onBack = onBack,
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
                    // ── 应用 ─────────────────────────────────────────────
                    item(key = "menu-header") {
                        SectionHeader(title = "应用")
                    }
                    item(key = "menu-card") {
                        SettingsCard {
                            SettingsEntryRow(
                                title = "应用个性化",
                                summary = "主题与玻璃材质",
                                icon = NexioIcons.Theme,
                                onClick = { onOpenPage(SettingsPage.PERSONALIZATION) },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "备份与同步",
                                summary = if (settings.webDavUrl.isBlank()) "本地备份与 WebDAV" else "WebDAV 已配置",
                                icon = NexioIcons.CloudFill,
                                onClick = { onOpenPage(SettingsPage.BACKUP) },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "软件更新",
                                summary = "$APP_VERSION · ${updateSource.chip}",
                                icon = NexioIcons.Update,
                                iconTint = scheme.error,
                                onClick = { onOpenPage(SettingsPage.UPDATE) },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "关于应用",
                                summary = "开源 · 隐私 · 致谢",
                                icon = NexioIcons.Info,
                                onClick = { onOpenPage(SettingsPage.ABOUT) },
                            )
                        }
                    }

                    // ── 提醒 ─────────────────────────────────────────────
                    item(key = "reminder-header") {
                        SectionHeader(title = "提醒")
                    }
                    item(key = "reminder-card") {
                        SettingsCard {
                            SettingsEntryRow(
                                title = "通知权限",
                                summary = if (notificationGranted) "已开启" else "未开启，点击开启",
                                icon = NexioIcons.Alarm,
                                iconTint = if (notificationGranted) scheme.primary else scheme.error,
                                onClick = { requestNotificationPermission() },
                                trailingIcon = null,
                                trailing = {
                                    TagChip(
                                        text = if (notificationGranted) "已开启" else "去开启",
                                        color = if (notificationGranted) scheme.primary else scheme.error,
                                    )
                                },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "精确闹钟权限",
                                summary = if (exactAlarmAllowed) "已开启" else "未开启，提醒可能延迟",
                                icon = NexioIcons.Timer,
                                iconTint = if (exactAlarmAllowed) scheme.primary else scheme.error,
                                onClick = if (exactAlarmAllowed) null else ({ openExactAlarmSettings(context) }),
                                trailingIcon = null,
                                trailing = {
                                    TagChip(
                                        text = if (exactAlarmAllowed) "已开启" else "去开启",
                                        color = if (exactAlarmAllowed) scheme.primary else scheme.error,
                                    )
                                },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "联动系统闹钟",
                                summary = "保存时可写入系统时钟",
                                icon = NexioIcons.WorldClock,
                            )
                        }
                    }

                    // ── 数据 ─────────────────────────────────────────────
                    item(key = "data-header") {
                        SectionHeader(title = "数据")
                    }
                    item(key = "data-card") {
                        SettingsCard {
                            SettingsEntryRow(
                                title = "清除已完成任务",
                                summary = if (completedCount > 0) "$completedCount 项" else "暂无已完成",
                                icon = NexioIcons.Clear,
                                iconTint = if (completedCount > 0) scheme.primary else scheme.onSurfaceVariantSummary,
                                enabled = completedCount > 0,
                                onClick = if (completedCount > 0) ({ dialog = SettingsDialog.ClearCompleted }) else null,
                                trailingIcon = null,
                                trailing = {
                                    TagChip(
                                        text = "清除",
                                        color = if (completedCount > 0) scheme.primary else scheme.onSurfaceVariantSummary,
                                    )
                                },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "清空全部数据",
                                summary = "不可恢复",
                                icon = NexioIcons.Delete,
                                iconTint = scheme.error,
                                onClick = { dialog = SettingsDialog.ClearAll },
                                trailingIcon = null,
                                trailing = {
                                    TagChip(text = "清空", color = scheme.error)
                                },
                            )
                        }
                    }

                    item(key = "footer") {
                        NexioText(
                            text = "Nexio待办 $APP_VERSION",
                            style = NexioTheme.textStyles.footnote2,
                            color = scheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 4.dp),
                        )
                    }
                }
            }

            ConfirmDialog(
                show = clearCompletedDialog,
                title = "清除已完成任务？",
                summary = "将移除 $completedCount 项已完成内容，无法恢复。",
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
                summary = "将删除全部任务与打卡习惯并取消提醒，设置会保留。无法恢复。",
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
