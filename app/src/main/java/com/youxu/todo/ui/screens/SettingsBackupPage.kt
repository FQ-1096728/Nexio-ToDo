package com.youxu.todo.ui.screens

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.bottombar.BottomBarDefaults
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Backup
import com.haooz.nexioui.icon.extended.CloudFill
import com.haooz.nexioui.icon.extended.Download
import com.haooz.nexioui.icon.extended.Folder
import com.haooz.nexioui.icon.extended.Import
import com.haooz.nexioui.icon.extended.Link
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.icon.extended.Reset
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.youxu.todo.data.AppData
import com.youxu.todo.data.AppSettings
import com.youxu.todo.data.BackupManager
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.data.WebDavClient
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.components.TagChip
import com.youxu.todo.ui.sheets.ConfirmDialog
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 等待用户确认的恢复操作：已解析出的备份数据 + 来源描述。 */
private data class PendingRestore(val data: AppData, val source: String)

/**
 * 备份与同步二级页：
 * - 本地备份：选择备份文件夹（默认手机 Download 文件夹）、导出 JSON、从文件恢复、恢复备份文件夹中最近一次备份；
 * - 底部仿导航栏外观的玻璃「立即备份」按钮（画在内容采样层之外，采页面内容层）；
 * - WebDAV 云同步：配置服务器 / 账号 / 远程目录，测试连接、上传、从云端恢复、立即备份后自动上传。
 */
@Composable
internal fun BackupSettingsPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val settings = data.settings
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<PendingRestore?>(null) }
    var showWebDavDialog by remember { mutableStateOf(false) }

    val lastBackupLabel = remember(settings.lastBackupAt) {
        if (settings.lastBackupAt > 0L) {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(settings.lastBackupAt))
        } else {
            "尚未备份"
        }
    }
    val webDavConfigured = WebDavClient.isConfigured(settings)

    // ── 立即备份（当前文件夹或默认 Download；开启自动上传时同时上传 WebDAV） ──
    fun performBackup() {
        if (busy) return
        scope.launch {
            busy = true
            status = "正在备份…"
            val snapshot = repository.data.value
            runCatching { BackupManager.createBackup(context, snapshot.settings, snapshot) }
                .onSuccess { result ->
                    repository.updateSettings(
                        repository.data.value.settings.copy(lastBackupAt = System.currentTimeMillis())
                    )
                    val latestSettings = repository.data.value.settings
                    if (latestSettings.webDavAutoUpload && WebDavClient.isConfigured(latestSettings)) {
                        status = "本地已备份：${result.location}/${result.fileName}，正在上传到 WebDAV…"
                        runCatching { WebDavClient.upload(latestSettings, snapshot) }
                            .onSuccess { remote ->
                                status = "备份完成并已上传云端：$remote"
                                toast(context, "备份完成，已上传到 WebDAV 云端")
                                FeatureLogRecorder.log("立即备份并自动上传：${result.fileName} → $remote")
                            }
                            .onFailure { error ->
                                status = "本地备份成功：${result.location}/${result.fileName}；云端上传失败：${error.message ?: "未知错误"}"
                                toast(context, "本地备份成功，云端上传失败")
                                FeatureLogRecorder.log("立即备份成功，自动上传失败：${error.message}")
                            }
                    } else {
                        status = "已备份到 ${result.location}/${result.fileName}"
                        toast(context, "已备份：${result.fileName}")
                        FeatureLogRecorder.log("立即备份：${result.fileName} → ${result.location}")
                    }
                }
                .onFailure { error ->
                    val message = error.message ?: "未知错误"
                    status = "备份失败：$message"
                    toast(context, "备份失败：$message")
                    FeatureLogRecorder.log("立即备份失败：$message")
                }
            busy = false
        }
    }

    // Android 8–9 写公共 Download 文件夹需要旧版存储权限；未授权时自动回退到应用专属 Download 目录
    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) toast(context, "未授予存储权限，将备份到应用专属 Download 目录")
        performBackup()
    }

    // 导出 JSON：系统「另存为」文件选择器
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                runCatching { BackupManager.exportToUri(context, uri, repository.data.value) }
                    .onSuccess { name ->
                        status = "已导出 JSON 文件：$name"
                        toast(context, "已导出：$name")
                        FeatureLogRecorder.log("导出 JSON 文件：$name")
                    }
                    .onFailure { error ->
                        val message = error.message ?: "未知错误"
                        status = "导出失败：$message"
                        toast(context, "导出失败：$message")
                        FeatureLogRecorder.log("导出 JSON 失败：$message")
                    }
                busy = false
            }
        }
    }

    // 从文件恢复：系统文件选择器挑一个 JSON 备份文件
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                status = "正在读取所选文件…"
                runCatching { BackupManager.readFromUri(context, uri) }
                    .onSuccess { restored ->
                        val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "所选文件"
                        pendingRestore = PendingRestore(restored, "文件 $name")
                        status = ""
                    }
                    .onFailure { error ->
                        val message = error.message ?: "未知错误"
                        status = "读取备份失败：$message"
                        toast(context, message)
                        FeatureLogRecorder.log("读取备份文件失败：$message")
                    }
                busy = false
            }
        }
    }

    // 选择备份文件夹：SAF 目录授权，持久化读写权限
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
            val write = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val persisted = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, read or write)
            }.recoverCatching {
                context.contentResolver.takePersistableUriPermission(uri, read)
            }.isSuccess
            if (persisted) {
                val next = repository.data.value.settings.copy(backupFolderUri = uri.toString())
                repository.updateSettings(next)
                val label = BackupManager.folderLabel(next)
                status = "备份文件夹已设置为：$label"
                toast(context, "备份文件夹已设置：$label")
                FeatureLogRecorder.log("选择备份文件夹：$label")
            } else {
                toast(context, "无法保存文件夹授权，请重试")
            }
        }
    }

    fun restoreLatestBackup() {
        if (busy) return
        scope.launch {
            busy = true
            status = "正在读取备份文件夹中最近一次备份…"
            runCatching { BackupManager.latestBackup(context, repository.data.value.settings) }
                .onSuccess { latest ->
                    if (latest == null) {
                        status = "备份文件夹中还没有备份文件，请先点击底部「立即备份」"
                        toast(context, "还没有可恢复的备份")
                    } else {
                        pendingRestore = PendingRestore(latest.data, "最近备份 ${latest.fileName}")
                        status = ""
                    }
                }
                .onFailure { error ->
                    val message = error.message ?: "未知错误"
                    status = "读取最近备份失败：$message"
                    toast(context, message)
                }
            busy = false
        }
    }

    fun testWebDav() {
        if (busy) return
        scope.launch {
            busy = true
            status = "正在测试 WebDAV 连接…"
            val current = repository.data.value.settings
            runCatching { WebDavClient.test(current) }
                .onSuccess { message ->
                    status = "WebDAV：$message"
                    toast(context, message)
                    FeatureLogRecorder.log("WebDAV 测试连接成功")
                }
                .onFailure { error ->
                    val message = error.message ?: "未知错误"
                    status = "WebDAV 测试失败：$message"
                    toast(context, "测试失败：$message")
                    FeatureLogRecorder.log("WebDAV 测试连接失败：$message")
                }
            busy = false
        }
    }

    fun uploadWebDav() {
        if (busy) return
        scope.launch {
            busy = true
            status = "正在上传到 WebDAV 云端…"
            val snapshot = repository.data.value
            runCatching { WebDavClient.upload(snapshot.settings, snapshot) }
                .onSuccess { remote ->
                    status = "已上传到云端：$remote"
                    toast(context, "已上传到云端")
                    FeatureLogRecorder.log("WebDAV 上传成功：$remote")
                }
                .onFailure { error ->
                    val message = error.message ?: "未知错误"
                    status = "上传到云端失败：$message"
                    toast(context, "上传失败：$message")
                    FeatureLogRecorder.log("WebDAV 上传失败：$message")
                }
            busy = false
        }
    }

    fun downloadWebDav() {
        if (busy) return
        scope.launch {
            busy = true
            status = "正在从 WebDAV 云端下载备份…"
            val current = repository.data.value.settings
            runCatching { WebDavClient.download(current) }
                .onSuccess { restored ->
                    pendingRestore = PendingRestore(restored, "WebDAV 云端最新备份")
                    status = ""
                }
                .onFailure { error ->
                    val message = error.message ?: "未知错误"
                    status = "从云端恢复失败：$message"
                    toast(context, "云端恢复失败：$message")
                    FeatureLogRecorder.log("WebDAV 下载失败：$message")
                }
            busy = false
        }
    }

    SettingsPageScaffold(
        title = "备份与同步",
        backdrop = backdrop,
        onBack = onBack,
        bottomBar = {
            // 底部「立即备份」：仿主导航栏的悬浮玻璃胶囊，位于 Scaffold 的 bottomBar 槽
            // （页面内容采样层之外），采样页面内容层 backdrop
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                TextButton(
                    text = if (busy) "正在处理…" else "立即备份",
                    onClick = {
                        if (!busy) {
                            FeatureLogRecorder.log("点击立即备份")
                            if (BackupManager.needsLegacyStoragePermission(context)) {
                                legacyPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                performBackup()
                            }
                        }
                    },
                    backdrop = backdrop,
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BottomBarDefaults.Height),
                    minHeight = BottomBarDefaults.Height,
                )
            }
        },
    ) { padding, behavior, layoutDirection ->
        Box(modifier = Modifier.fillMaxSize()) {
        SettingsPageLayer(
            backdrop = backdrop,
            recordKey = listOf("settings-backup", data, busy, status, NexioTheme.isDark),
            mustRecord = { listState.isScrollInProgress },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEdge(listState, behavior)
                    .nestedScroll(behavior.nestedScrollConnection),
                // Scaffold 的 contentPadding 已包含底部「立即备份」栏高度，这里只需再留少量留白
                contentPadding = settingsContentPadding(padding, layoutDirection, extraBottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ── 本地备份 ─────────────────────────────────────────
                item(key = "local-header") {
                    SectionHeader(
                        title = "本地备份",
                        summary = "备份包含任务、长期目标、打卡习惯、标签与应用设置 · 最近备份：$lastBackupLabel",
                    )
                }
                item(key = "local-card") {
                    SettingsCard {
                        BasicComponent(
                            title = "备份文件夹",
                            summary = "当前：${BackupManager.folderLabel(settings)}。" +
                                "未选择自定义文件夹时默认保存到手机 Download 文件夹",
                            startAction = { SettingIcon(NexioIcons.Folder, scheme.primary) },
                            endActions = {
                                TagChip(
                                    text = if (settings.backupFolderUri.isBlank()) "选择" else "更改",
                                    color = scheme.primary,
                                )
                            },
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = { if (!busy) folderLauncher.launch(null) },
                            enabled = !busy,
                        )
                        if (settings.backupFolderUri.isNotBlank()) {
                            SettingsDivider()
                            BasicComponent(
                                title = "改回默认备份文件夹",
                                summary = "恢复为手机公共 Download 文件夹（默认）",
                                startAction = { SettingIcon(NexioIcons.Reset, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = {
                                    if (!busy) {
                                        repository.updateSettings(
                                            repository.data.value.settings.copy(backupFolderUri = "")
                                        )
                                        status = "已恢复默认备份文件夹：Download（默认）"
                                        toast(context, "已恢复默认备份文件夹")
                                        FeatureLogRecorder.log("恢复默认备份文件夹：Download")
                                    }
                                },
                                enabled = !busy,
                            )
                        }
                        SettingsDivider()
                        BasicComponent(
                            title = "导出为 JSON 文件",
                            summary = "通过系统文件选择器把当前全部数据另存为 JSON 文件，可自选保存位置",
                            startAction = { SettingIcon(NexioIcons.Download, scheme.primary) },
                            endActions = { TagChip(text = "导出", color = scheme.primary) },
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = {
                                if (!busy) exportLauncher.launch(BackupManager.newBackupFileName())
                            },
                            enabled = !busy,
                        )
                        SettingsDivider()
                        BasicComponent(
                            title = "从文件恢复",
                            summary = "选择之前导出的 JSON 备份文件，确认后覆盖当前全部数据并重新排程提醒",
                            startAction = { SettingIcon(NexioIcons.Import, scheme.primary) },
                            endActions = { TagChip(text = "选择文件", color = scheme.primary) },
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = {
                                if (!busy) importLauncher.launch(arrayOf("*/*"))
                            },
                            enabled = !busy,
                        )
                        SettingsDivider()
                        BasicComponent(
                            title = "恢复最近一次备份",
                            summary = "读取备份文件夹（${BackupManager.folderLabel(settings)}）中最新的一份备份并恢复",
                            startAction = { SettingIcon(NexioIcons.Refresh, scheme.primary) },
                            endActions = { TagChip(text = "恢复", color = scheme.primary) },
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = { restoreLatestBackup() },
                            enabled = !busy,
                        )
                    }
                }

                // ── WebDAV 云同步 ────────────────────────────────────
                item(key = "webdav-header") {
                    SectionHeader(
                        title = "WebDAV 云同步",
                        summary = "上传到你自己的 WebDAV 网盘（坚果云、Nextcloud、Alist 等）；应用不会收集或上传任何数据到第三方服务器",
                    )
                }
                item(key = "webdav-card") {
                    SettingsCard {
                        BasicComponent(
                            title = "服务器与账号",
                            summary = if (webDavConfigured) {
                                "已配置：${settings.webDavUrl}\n远程文件：${WebDavClient.remoteFileLabel(settings)}"
                            } else {
                                "尚未配置：点击填写服务器地址、账号、密码与远程目录"
                            },
                            startAction = { SettingIcon(NexioIcons.CloudFill, scheme.primary) },
                            endActions = {
                                TagChip(
                                    text = if (webDavConfigured) "修改" else "配置",
                                    color = scheme.primary,
                                )
                            },
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = { showWebDavDialog = true },
                        )
                        SettingsDivider()
                        BasicComponent(
                            title = "测试连接",
                            summary = "检查服务器地址、账号密码与远程目录是否可用（目录不存在时会尝试创建）",
                            startAction = {
                                SettingIcon(
                                    icon = NexioIcons.Link,
                                    tint = if (webDavConfigured) scheme.primary else scheme.onSurfaceVariantSummary,
                                )
                            },
                            endActions = { TagChip(text = "测试", color = if (webDavConfigured) scheme.primary else scheme.onSurfaceVariantSummary) },
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = { testWebDav() },
                            enabled = webDavConfigured && !busy,
                        )
                        SettingsDivider()
                        BasicComponent(
                            title = "上传到云端",
                            summary = "把当前全部数据上传到云端并覆盖最新备份文件（使用 HTTPS 时全程加密）",
                            startAction = {
                                SettingIcon(
                                    icon = NexioIcons.Backup,
                                    tint = if (webDavConfigured) scheme.primary else scheme.onSurfaceVariantSummary,
                                )
                            },
                            endActions = { TagChip(text = "上传", color = if (webDavConfigured) scheme.primary else scheme.onSurfaceVariantSummary) },
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = { uploadWebDav() },
                            enabled = webDavConfigured && !busy,
                        )
                        SettingsDivider()
                        BasicComponent(
                            title = "从云端恢复",
                            summary = "下载云端最新备份，确认后覆盖本机数据并重新排程提醒",
                            startAction = {
                                SettingIcon(
                                    icon = NexioIcons.Download,
                                    tint = if (webDavConfigured) scheme.primary else scheme.onSurfaceVariantSummary,
                                )
                            },
                            endActions = { TagChip(text = "下载", color = if (webDavConfigured) scheme.primary else scheme.onSurfaceVariantSummary) },
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = { downloadWebDav() },
                            enabled = webDavConfigured && !busy,
                        )
                        SettingsDivider()
                        SwitchPreference(
                            checked = settings.webDavAutoUpload,
                            onCheckedChange = { checked ->
                                if (checked && !WebDavClient.isConfigured(repository.data.value.settings)) {
                                    toast(context, "请先配置 WebDAV 服务器与账号")
                                } else {
                                    repository.updateSettings(
                                        repository.data.value.settings.copy(webDavAutoUpload = checked)
                                    )
                                    FeatureLogRecorder.log(if (checked) "开启 WebDAV 自动上传" else "关闭 WebDAV 自动上传")
                                }
                            },
                            title = "立即备份后自动上传",
                            summary = "开启后，每次点击底部「立即备份」在本地备份成功后会同时上传一份到 WebDAV 云端",
                            startAction = { SettingIcon(NexioIcons.CloudFill, if (webDavConfigured) scheme.primary else scheme.onSurfaceVariantSummary) },
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            enabled = webDavConfigured,
                        )
                    }
                }

                if (status.isNotBlank()) {
                    item(key = "status") {
                        NexioText(
                            text = status,
                            style = NexioTheme.textStyles.footnote1,
                            color = scheme.onSurfaceVariantSummary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }

                item(key = "footer") {
                    NexioText(
                        text = "备份文件为可读的 JSON 文本，可在其他设备通过「从文件恢复」导入；WebDAV 密码仅保存在本机应用数据中。",
                        style = NexioTheme.textStyles.footnote2,
                        color = scheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 4.dp),
                    )
                }
            }
        }

    ConfirmDialog(
        show = pendingRestore != null,
        title = "从备份恢复？",
        summary = "将用「${pendingRestore?.source.orEmpty()}」覆盖当前全部数据" +
            "（当前 ${data.tasks.size} 项任务 / 长期目标、${data.habits.size} 个打卡习惯），" +
            "并重新排程全部提醒。此操作无法撤销。",
        confirmText = "恢复",
        backdrop = backdrop,
        onDismissRequest = { pendingRestore = null },
        onConfirm = {
            val target = pendingRestore
            pendingRestore = null
            if (target != null) {
                scope.launch {
                    busy = true
                    runCatching { repository.replaceAllData(target.data) }
                        .onSuccess {
                            status = "已从「${target.source}」恢复：${target.data.tasks.size} 项任务 / 长期目标、${target.data.habits.size} 个打卡习惯"
                            toast(context, "已从备份恢复")
                            FeatureLogRecorder.log("从备份恢复：${target.source}")
                        }
                        .onFailure { error ->
                            val message = error.message ?: "未知错误"
                            status = "恢复失败：$message"
                            toast(context, "恢复失败：$message")
                            FeatureLogRecorder.log("恢复失败：$message")
                        }
                    busy = false
                }
            }
        },
    )

    // 始终保留在组合中，由 OverlayDialog 自己处理进入 / 退出动画
    WebDavConfigDialog(
        show = showWebDavDialog,
        initial = settings,
        backdrop = backdrop,
        onDismiss = { showWebDavDialog = false },
        onSave = { url, user, password, dir ->
            repository.updateSettings(
                repository.data.value.settings.copy(
                    webDavUrl = url,
                    webDavUser = user,
                    webDavPassword = password,
                    webDavDir = dir,
                )
            )
            showWebDavDialog = false
            status = "WebDAV 配置已保存，可点击「测试连接」验证"
            toast(context, "WebDAV 配置已保存")
            FeatureLogRecorder.log("保存 WebDAV 配置：$url（目录：$dir）")
        },
    )
        }
    }
}

/** WebDAV 配置弹窗：服务器地址、用户名、密码与远程目录。 */
@Composable
private fun WebDavConfigDialog(
    show: Boolean,
    initial: AppSettings,
    backdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onSave: (url: String, user: String, password: String, dir: String) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    var url by remember(show) { mutableStateOf(initial.webDavUrl) }
    var user by remember(show) { mutableStateOf(initial.webDavUser) }
    var password by remember(show) { mutableStateOf(initial.webDavPassword) }
    var dir by remember(show) { mutableStateOf(initial.webDavDir) }
    var error by remember(show) { mutableStateOf<String?>(null) }

    OverlayDialog(
        show = show,
        title = "WebDAV 云同步",
        summary = "兼容坚果云、Nextcloud、Alist 等 WebDAV 服务；账号与密码仅保存在本机应用数据中",
        liquidGlassBackdrop = backdrop,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextField(
                value = url,
                onValueChange = { url = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                insideMargin = DpSize(14.dp, 12.dp),
                cornerRadius = 16.dp,
                label = "服务器地址（如 https://dav.jianguoyun.com/dav/）",
                useLabelAsPlaceholder = true,
                singleLine = true,
                textStyle = NexioTheme.textStyles.body2,
            )
            TextField(
                value = user,
                onValueChange = { user = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                insideMargin = DpSize(14.dp, 12.dp),
                cornerRadius = 16.dp,
                label = "用户名 / 邮箱",
                useLabelAsPlaceholder = true,
                singleLine = true,
                textStyle = NexioTheme.textStyles.body2,
            )
            TextField(
                value = password,
                onValueChange = { password = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                insideMargin = DpSize(14.dp, 12.dp),
                cornerRadius = 16.dp,
                label = "密码 / 应用密码",
                useLabelAsPlaceholder = true,
                singleLine = true,
                textStyle = NexioTheme.textStyles.body2,
            )
            TextField(
                value = dir,
                onValueChange = { dir = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                insideMargin = DpSize(14.dp, 12.dp),
                cornerRadius = 16.dp,
                label = "远程目录（默认 NexioToDo）",
                useLabelAsPlaceholder = true,
                singleLine = true,
                textStyle = NexioTheme.textStyles.body2,
            )
            if (error != null) {
                NexioText(
                    text = error.orEmpty(),
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            NexioText(
                text = "备份会上传为远程目录下的 ${WebDavClient.REMOTE_LATEST_FILE}（仅保留最新一份，每次上传覆盖）。",
                style = NexioTheme.textStyles.footnote2,
                color = scheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlatTextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(color = scheme.primary, textColor = scheme.primary),
                )
                FlatTextButton(
                    text = "保存",
                    onClick = {
                        val rawUrl = url.trim()
                        val normalizedUrl = when {
                            rawUrl.startsWith("http://", ignoreCase = true) || rawUrl.startsWith("https://", ignoreCase = true) -> rawUrl
                            else -> "https://$rawUrl"
                        }
                        when {
                            rawUrl.isBlank() -> error = "请填写 WebDAV 服务器地址"
                            user.isBlank() -> error = "请填写 WebDAV 用户名"
                            password.isBlank() -> error = "请填写 WebDAV 密码"
                            else -> onSave(
                                normalizedUrl.trimEnd('/'),
                                user.trim(),
                                password,
                                dir.trim().trim('/').ifBlank { "NexioToDo" },
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}
