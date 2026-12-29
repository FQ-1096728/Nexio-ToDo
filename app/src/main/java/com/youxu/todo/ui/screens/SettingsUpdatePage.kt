package com.youxu.todo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Download
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.icon.extended.Update
import com.haooz.nexioui.progressindicator.LinearProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.data.AppData
import com.youxu.todo.data.ChangelogEntry
import com.youxu.todo.data.LOCAL_CHANGELOG
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.data.UpdateChecker
import com.youxu.todo.data.UpdateInstaller
import com.youxu.todo.data.UpdateSource
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.theme.appShadow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * 软件更新二级页（参考 Nexio Schedule 的更新页）：
 * - 顶部主色 Hero 卡片：当前版本大号版本号 + 状态文案 + 唯一主操作按钮（检查更新 / 立即更新 / 下载中 X% / 立即安装）；
 * - 更新日志卡片：版本 + 日期 + 要点列表（优先展示远端 Release 说明，否则展示内置更新日志）；
 * - 更新设置卡片：更新源芯片（自动 / GitHub / 国内镜像）、自动检查更新与更新提醒开关、打开发布页面。
 */
@Composable
internal fun UpdateSettingsPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val settings = data.settings
    val updateSource = UpdateSource.fromKey(settings.updateSourceKey)
    val currentVersion = remember { UpdateChecker.currentVersion(context) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<com.youxu.todo.data.UpdateCheckResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(-1) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }

    fun applySource(source: UpdateSource) {
        val current = repository.data.value.settings
        if (current.updateSourceKey == source.key) return
        repository.updateSettings(current.copy(updateSourceKey = source.key))
        result = null
        error = null
        downloadedFile = null
        progress = -1
        FeatureLogRecorder.log("更新源切换为：${source.label}")
    }

    fun checkUpdate() {
        if (checking || downloading) return
        scope.launch {
            checking = true
            error = null
            result = null
            downloadedFile = null
            progress = -1
            val source = UpdateSource.fromKey(repository.data.value.settings.updateSourceKey)
            runCatching { UpdateChecker.check(context, source) }
                .onSuccess { res ->
                    result = res
                    FeatureLogRecorder.log("检查更新：最新 ${res.info.tagName}（${res.sourceLabel}）")
                }
                .onFailure { e ->
                    error = e.message ?: "检查更新失败"
                    FeatureLogRecorder.log("检查更新失败：${error}")
                }
            checking = false
        }
    }

    fun startDownload() {
        val info = result?.info ?: return
        val url = info.downloadUrl ?: return
        if (downloading) return
        scope.launch {
            downloading = true
            progress = -1
            error = null
            val fileName = info.assetName ?: "nexio-todo-${info.tagName}.apk"
            runCatching {
                UpdateInstaller.download(context, url, fileName) { percent ->
                    scope.launch { progress = percent }
                }
            }
                .onSuccess { file ->
                    downloadedFile = file
                    toast(context, "下载完成，点击「立即安装」")
                    FeatureLogRecorder.log("更新包下载完成：${file.name}（${updateSource.label}）")
                }
                .onFailure { e ->
                    error = e.message ?: "下载失败"
                    toast(context, error.orEmpty())
                    FeatureLogRecorder.log("更新包下载失败：$error")
                }
            downloading = false
        }
    }

    fun install(file: File) {
        if (!UpdateInstaller.canInstallPackages(context)) {
            pendingInstallFile = file
            toast(context, "请允许「安装未知应用」，返回后自动继续")
            UpdateInstaller.openInstallPermissionSettings(context)
        } else {
            UpdateInstaller.installApk(context, file).onFailure {
                toast(context, "无法启动安装：${it.message ?: "未知错误"}")
            }
        }
    }

    // 从「安装未知应用」授权页返回后：已授权则自动调起安装
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val pending = pendingInstallFile
        if (pending != null) {
            pendingInstallFile = null
            if (UpdateInstaller.canInstallPackages(context)) {
                UpdateInstaller.installApk(context, pending).onFailure {
                    toast(context, "无法启动安装：${it.message ?: "未知错误"}")
                }
            } else {
                toast(context, "尚未授予安装权限")
            }
        }
    }

    val busy = checking || downloading
    val hasUpdate = result?.hasUpdate == true
    val info = result?.info

    // Hero 主操作按钮：同一时间只展示一个最合理的动作
    val heroAction: () -> Unit
    val heroLabel: String
    val heroIcon: ImageVector
    when {
        downloading -> {
            heroLabel = if (progress >= 0) "下载中 $progress%" else "下载中…"
            heroIcon = NexioIcons.Download
            heroAction = {}
        }

        hasUpdate && info != null -> {
            val file = downloadedFile
            when {
                file != null -> {
                    heroLabel = "立即安装"
                    heroIcon = NexioIcons.Update
                    heroAction = { install(file) }
                }

                info.downloadUrl != null -> {
                    heroLabel = "立即更新"
                    heroIcon = NexioIcons.Download
                    heroAction = { startDownload() }
                }

                else -> {
                    heroLabel = "打开发布页面"
                    heroIcon = NexioIcons.Info
                    heroAction = { openExternalUrl(context, UpdateChecker.RELEASES_PAGE_URL) }
                }
            }
        }

        else -> {
            heroLabel = if (checking) "检查中…" else "检查更新"
            heroIcon = NexioIcons.Refresh
            heroAction = { checkUpdate() }
        }
    }

    val heroStatus = when {
        checking -> "正在检查更新…"
        downloading -> "正在下载安装包…"
        error != null -> "检查失败"
        hasUpdate && info != null -> "发现新版本 ${info.tagName}"
        result != null -> "当前已是最新版本"
        else -> "更新源：${updateSource.label}"
    }

    // 更新日志：优先展示远端 Release 说明，否则展示内置的当前版本日志
    val changelog: ChangelogEntry = remember(result) {
        val remote = result?.info
        val remoteItems = remote?.let { UpdateChecker.splitChangelog(it.notes) }.orEmpty()
        if (remote != null && remoteItems.isNotEmpty()) {
            ChangelogEntry(
                version = remote.tagName,
                date = remote.publishedAt.take(10),
                changes = remoteItems,
            )
        } else {
            LOCAL_CHANGELOG.first()
        }
    }

    SettingsPageScaffold(
        title = "软件更新",
        backdrop = backdrop,
        onBack = onBack,
    ) { padding, behavior, layoutDirection ->
        SettingsPageLayer(
            backdrop = backdrop,
            recordKey = listOf(
                "settings-update", data, checking, result, error, downloading, progress,
                downloadedFile, NexioTheme.isDark,
            ),
            mustRecord = { listState.isScrollInProgress },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEdge(listState, behavior)
                    .nestedScroll(behavior.nestedScrollConnection),
                contentPadding = settingsContentPadding(padding, layoutDirection),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // ── Hero：当前版本 + 主操作 ─────────────────────────────
                item(key = "update-hero") {
                    Card(
                        modifier = Modifier.fillMaxWidth().appShadow(),
                        insideMargin = PaddingValues(0.dp),
                        colors = CardDefaults.defaultColors(color = scheme.primary, contentColor = scheme.onPrimary),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            NexioText(
                                text = "当前版本",
                                style = NexioTheme.textStyles.footnote1,
                                color = scheme.onPrimary.copy(alpha = 0.8f),
                            )
                            NexioText(
                                text = currentVersion,
                                style = NexioTheme.textStyles.title1,
                                color = scheme.onPrimary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            NexioText(
                                text = heroStatus,
                                style = NexioTheme.textStyles.body2,
                                color = scheme.onPrimary.copy(alpha = 0.86f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = heroAction,
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                                minHeight = 46.dp,
                                insideMargin = PaddingValues(vertical = 11.dp),
                                colors = ButtonDefaults.buttonColors(
                                    color = scheme.onPrimary,
                                    contentColor = scheme.primary,
                                    disabledColor = scheme.onPrimary.copy(alpha = 0.45f),
                                    disabledContentColor = scheme.primary.copy(alpha = 0.7f),
                                ),
                            ) {
                                Icon(
                                    imageVector = heroIcon,
                                    contentDescription = null,
                                    tint = LocalContentColor.current,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                NexioText(
                                    text = heroLabel,
                                    style = NexioTheme.textStyles.body1,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (downloading) {
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = if (progress >= 0) progress / 100f else null,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                        foregroundColor = scheme.onPrimary,
                                        backgroundColor = scheme.onPrimary.copy(alpha = 0.25f),
                                    ),
                                )
                            }
                            if (downloadedFile != null && hasUpdate) {
                                FlatTextButton(
                                    text = "重新下载",
                                    onClick = { startDownload() },
                                    enabled = !downloading,
                                    colors = ButtonDefaults.textButtonColors(
                                        color = scheme.onPrimary,
                                        textColor = scheme.onPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }

                if (error != null) {
                    item(key = "update-error") {
                        NexioText(
                            text = error.orEmpty(),
                            style = NexioTheme.textStyles.footnote1,
                            color = scheme.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                        )
                    }
                }

                // ── 更新日志 ─────────────────────────────────────────────
                item(key = "changelog-card") {
                    SettingsCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NexioText(
                                    text = "更新日志",
                                    style = NexioTheme.textStyles.headline1,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                NexioText(
                                    text = changelog.version,
                                    style = NexioTheme.textStyles.subtitle,
                                    color = scheme.primary,
                                )
                            }
                            if (changelog.date.isNotBlank()) {
                                NexioText(
                                    text = changelog.date,
                                    style = NexioTheme.textStyles.footnote2,
                                    color = scheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            changelog.changes.forEach { change ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 7.dp)
                                            .size(4.dp)
                                            .continuousBackground(scheme.primary, 2.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    NexioText(
                                        text = change,
                                        style = NexioTheme.textStyles.body2,
                                        color = scheme.onSurfaceVariantSummary,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            if (result != null && info != null) {
                                NexioText(
                                    text = buildString {
                                        append("来源：${result?.sourceLabel.orEmpty()}")
                                        if (info.assetName != null) {
                                            append(" · ")
                                            append(info.assetName)
                                            if (info.assetSize > 0L) append("（${formatUpdateBytes(info.assetSize)}）")
                                        }
                                    },
                                    style = NexioTheme.textStyles.footnote2,
                                    color = scheme.onSurfaceVariantSummary,
                                    maxLines = 2,
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                            }
                        }
                    }
                }

                // ── 更新设置：更新源芯片 + 开关 + 发布页面 ────────────────
                item(key = "update-settings-header") {
                    SectionHeader(title = "更新设置")
                }
                item(key = "update-settings-card") {
                    SettingsCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            NexioText(
                                text = "更新源",
                                style = NexioTheme.textStyles.headline1,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                            )
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                UpdateSource.entries.forEach { source ->
                                    SettingsOptionChip(
                                        text = source.chip,
                                        selected = source == updateSource,
                                        onClick = { if (!busy) applySource(source) },
                                    )
                                }
                            }
                            NexioText(
                                text = updateSource.summary,
                                style = NexioTheme.textStyles.footnote1,
                                color = scheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        SettingsDivider()
                        SwitchPreference(
                            checked = settings.updateAutoCheck,
                            onCheckedChange = { checked ->
                                repository.updateSettings(
                                    repository.data.value.settings.copy(updateAutoCheck = checked)
                                )
                                FeatureLogRecorder.log(if (checked) "开启自动检查更新" else "关闭自动检查更新")
                            },
                            title = "自动检查更新",
                            summary = "启动时检查新版本",
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        )
                        SettingsDivider()
                        SwitchPreference(
                            checked = settings.updateReminder,
                            onCheckedChange = { checked ->
                                repository.updateSettings(
                                    repository.data.value.settings.copy(updateReminder = checked)
                                )
                                FeatureLogRecorder.log(if (checked) "开启更新提醒" else "关闭更新提醒")
                            },
                            title = "更新提醒",
                            summary = "发现新版本时弹窗提醒",
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            enabled = settings.updateAutoCheck,
                        )
                        SettingsDivider()
                        SettingsEntryRow(
                            title = "打开发布页面",
                            summary = "GitHub Releases",
                            icon = NexioIcons.Info,
                            onClick = { openExternalUrl(context, UpdateChecker.RELEASES_PAGE_URL) },
                        )
                    }
                }

                item(key = "update-footer") {
                    NexioText(
                        text = "安装包仅从项目 GitHub Releases 获取 · Apache License 2.0",
                        style = NexioTheme.textStyles.footnote2,
                        color = scheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 4.dp),
                    )
                }
            }
        }
    }
}

private fun formatUpdateBytes(bytes: Long): String = when {
    bytes <= 0L -> "未知大小"
    bytes >= 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f MB", bytes / 1024.0 / 1024.0)
    else -> "${(bytes / 1024L).coerceAtLeast(1L)} KB"
}
