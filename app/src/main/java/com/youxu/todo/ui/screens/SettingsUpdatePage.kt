package com.youxu.todo.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.CloudFill
import com.haooz.nexioui.icon.extended.Download
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.icon.extended.Update
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.data.AppData
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.data.UpdateCheckResult
import com.youxu.todo.data.UpdateChecker
import com.youxu.todo.data.UpdateInstaller
import com.youxu.todo.data.UpdateSource
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.components.TagChip
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * 软件更新二级页：
 * - 当前版本信息；
 * - 更新源可选：自动选择（推荐）/ GitHub 官方源 / 多个国内镜像源（gh-proxy 主站、v6、香港、gh-proxy.org）；
 * - 检查更新：读取项目仓库 GitHub Releases 最新版本并与当前 versionName 比较；
 * - 发现新版本时展示更新说明与 APK 大小，可一键下载（按所选更新源加速）并调起系统安装器；
 * - 未配置 Release 或网络失败时给出明确提示。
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

    var busy by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    var showSourceDialog by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(-1) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }

    fun applySource(source: UpdateSource) {
        val current = repository.data.value.settings
        if (current.updateSourceKey == source.key) return
        repository.updateSettings(current.copy(updateSourceKey = source.key))
        // 更新源变化后旧的检查结果作废
        result = null
        error = null
        status = ""
        FeatureLogRecorder.log("更新源切换为：${source.label}")
        toast(context, "更新源已切换为：${source.label}")
    }

    fun checkUpdate() {
        if (busy) return
        scope.launch {
            busy = true
            checking = true
            error = null
            result = null
            downloadedFile = null
            progress = -1
            status = "正在检查更新…"
            val source = UpdateSource.fromKey(repository.data.value.settings.updateSourceKey)
            runCatching { UpdateChecker.check(context, source) }
                .onSuccess { res ->
                    result = res
                    status = ""
                    FeatureLogRecorder.log("检查更新：最新 ${res.info.tagName}（来源：${res.sourceLabel}）")
                    toast(context, if (res.hasUpdate) "发现新版本 ${res.info.tagName}" else "当前已是最新版本")
                }
                .onFailure { e ->
                    val message = e.message ?: "检查更新失败"
                    error = message
                    status = ""
                    toast(context, message)
                    FeatureLogRecorder.log("检查更新失败：$message")
                }
            checking = false
            busy = false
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
            status = "正在下载 ${info.assetName ?: "安装包"}…"
            val fileName = info.assetName ?: "nexio-todo-${info.tagName}.apk"
            runCatching {
                UpdateInstaller.download(context, url, fileName) { percent ->
                    scope.launch { progress = percent }
                }
            }
                .onSuccess { file ->
                    downloadedFile = file
                    status = "下载完成：${file.name}（${formatBytes(file.length())}）"
                    toast(context, "下载完成，可点击「安装更新」")
                    FeatureLogRecorder.log("更新包下载完成：${file.name}（来源：${updateSource.label}）")
                }
                .onFailure { e ->
                    val message = e.message ?: "下载失败"
                    error = message
                    status = ""
                    toast(context, message)
                    FeatureLogRecorder.log("更新包下载失败：$message")
                }
            downloading = false
        }
    }

    fun install(file: File) {
        if (!UpdateInstaller.canInstallPackages(context)) {
            pendingInstallFile = file
            toast(context, "请在系统设置中允许本应用「安装未知应用」，返回后会自动继续安装")
            UpdateInstaller.openInstallPermissionSettings(context)
        } else {
            UpdateInstaller.installApk(context, file).onFailure {
                toast(context, "无法启动安装：${it.message ?: "未知错误"}")
            }
        }
    }

    // 从「安装未知应用」授权页返回后：已授权则自动调起安装，未授权则提示
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val pending = pendingInstallFile
        if (pending != null) {
            pendingInstallFile = null
            if (UpdateInstaller.canInstallPackages(context)) {
                UpdateInstaller.installApk(context, pending).onFailure {
                    toast(context, "无法启动安装：${it.message ?: "未知错误"}")
                }
            } else {
                toast(context, "尚未授予「安装未知应用」权限，无法安装更新")
            }
        }
    }

    SettingsPageScaffold(
        title = "软件更新",
        backdrop = backdrop,
        onBack = onBack,
    ) { padding, behavior, layoutDirection ->
        Box(modifier = Modifier.fillMaxSize()) {
            SettingsPageLayer(
                backdrop = backdrop,
                recordKey = listOf(
                    "settings-update", data, busy, checking, result, error, status,
                    downloading, progress, downloadedFile, NexioTheme.isDark,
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // ── 当前版本 ─────────────────────────────────────────
                    item(key = "version-header") {
                        SectionHeader(title = "当前版本", summary = "应用版本号与软件更新源")
                    }
                    item(key = "version-card") {
                        SettingsCard {
                            BasicComponent(
                                title = "Nexio待办",
                                summary = "当前版本 $currentVersion · 代码仓库 github.com/${UpdateChecker.OWNER}/${UpdateChecker.REPO}",
                                startAction = { SettingIcon(NexioIcons.Info, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            )
                            SettingsDivider()
                            ArrowPreference(
                                title = "更新源",
                                summary = "${updateSource.label}\n${updateSource.summary}",
                                startAction = { SettingIcon(NexioIcons.CloudFill, scheme.primary) },
                                endActions = {
                                    TagChip(text = "更改", color = scheme.primary)
                                },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = { if (!busy) showSourceDialog = true },
                                enabled = !busy,
                            )
                        }
                    }

                    // ── 检查更新 ─────────────────────────────────────────
                    item(key = "check-header") {
                        SectionHeader(
                            title = "检查更新",
                            summary = "读取项目 GitHub Releases 的最新版本；国内网络建议选择国内镜像源",
                        )
                    }
                    item(key = "check-card") {
                        SettingsCard {
                            BasicComponent(
                                title = "检查更新",
                                summary = when {
                                    checking -> "正在检查更新…"
                                    else -> "从「${updateSource.label}」获取最新版本号、更新说明与安装包信息"
                                },
                                startAction = { SettingIcon(NexioIcons.Refresh, if (busy) scheme.onSurfaceVariantSummary else scheme.primary) },
                                endActions = {
                                    TagChip(
                                        text = if (checking) "检查中" else "检查",
                                        color = if (busy) scheme.onSurfaceVariantSummary else scheme.primary,
                                    )
                                },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = { checkUpdate() },
                                enabled = !busy,
                            )
                        }
                    }

                    if (error != null) {
                        item(key = "error") {
                            NexioText(
                                text = error.orEmpty(),
                                style = NexioTheme.textStyles.footnote1,
                                color = scheme.error,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }

                    val currentResult = result
                    if (currentResult != null) {
                        val info = currentResult.info
                        item(key = "result-card") {
                            SettingsCard {
                                BasicComponent(
                                    title = if (currentResult.hasUpdate) "发现新版本 ${info.tagName}" else "当前已是最新版本",
                                    summary = buildString {
                                        append("当前 $currentVersion · 最新 ${info.tagName}")
                                        if (info.name.isNotBlank() && info.name != info.tagName) append("（${info.name}）")
                                        append("\n来源：${currentResult.sourceLabel}")
                                        if (info.publishedAt.isNotBlank()) {
                                            append(" · 发布于 ${info.publishedAt.take(10)}")
                                        }
                                    },
                                    startAction = {
                                        SettingIcon(
                                            icon = if (currentResult.hasUpdate) NexioIcons.Update else NexioIcons.Ok,
                                            tint = if (currentResult.hasUpdate) scheme.primary else scheme.onSurfaceVariantSummary,
                                        )
                                    },
                                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                )
                                if (info.notes.isNotBlank()) {
                                    SettingsDivider()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                    ) {
                                        NexioText(
                                            text = "更新说明",
                                            style = NexioTheme.textStyles.subtitle,
                                            color = scheme.onSurface,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        NexioText(
                                            text = info.notes.take(1200) + if (info.notes.length > 1200) "\n…（完整说明请打开发布页面查看）" else "",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantSummary,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 180.dp)
                                                .continuousBackground(scheme.surfaceContainer, 12.dp)
                                                .verticalScroll(rememberScrollState())
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                                if (currentResult.hasUpdate) {
                                    SettingsDivider()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (info.assetName == null || info.downloadUrl == null) {
                                            NexioText(
                                                text = "该版本未上传 APK 安装包，请点击下方「打开发布页面」在浏览器中下载。",
                                                style = NexioTheme.textStyles.footnote1,
                                                color = scheme.onSurfaceVariantSummary,
                                            )
                                        } else {
                                            val file = downloadedFile
                                            if (file != null) {
                                                NexioText(
                                                    text = "已下载：${file.name}（${formatBytes(file.length())}）",
                                                    style = NexioTheme.textStyles.footnote1,
                                                    color = scheme.onSurfaceVariantSummary,
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Button(
                                                        onClick = { install(file) },
                                                        modifier = Modifier.weight(1f),
                                                        minHeight = 44.dp,
                                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                                    ) {
                                                        Icon(
                                                            imageVector = NexioIcons.Update,
                                                            contentDescription = null,
                                                            tint = scheme.onPrimary,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                        NexioText(
                                                            text = "安装更新",
                                                            style = NexioTheme.textStyles.body1,
                                                        )
                                                    }
                                                    FlatTextButton(
                                                        text = "重新下载",
                                                        onClick = { startDownload() },
                                                        enabled = !downloading,
                                                        colors = ButtonDefaults.textButtonColors(color = scheme.primary, textColor = scheme.primary),
                                                    )
                                                }
                                            } else {
                                                NexioText(
                                                    text = "安装包：${info.assetName}" +
                                                        if (info.assetSize > 0L) " · ${formatBytes(info.assetSize)}" else "",
                                                    style = NexioTheme.textStyles.footnote1,
                                                    color = scheme.onSurfaceVariantSummary,
                                                )
                                                Button(
                                                    onClick = { startDownload() },
                                                    enabled = !downloading,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    minHeight = 44.dp,
                                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                                ) {
                                                    Icon(
                                                        imageVector = NexioIcons.Download,
                                                        contentDescription = null,
                                                        tint = scheme.onPrimary,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    NexioText(
                                                        text = when {
                                                            downloading && progress >= 0 -> "正在下载 $progress%"
                                                            downloading -> "正在下载…"
                                                            else -> "下载安装包"
                                                        },
                                                        style = NexioTheme.textStyles.body1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                SettingsDivider()
                                BasicComponent(
                                    title = "打开发布页面",
                                    summary = "在浏览器中打开 GitHub Releases 页面，查看全部版本与完整更新说明",
                                    startAction = { SettingIcon(NexioIcons.Info, scheme.primary) },
                                    endActions = { TagChip(text = "打开", color = scheme.primary) },
                                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    onClick = { openBrowser(context, UpdateChecker.RELEASES_PAGE_URL) },
                                )
                            }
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

                    item(key = "update-footer") {
                        NexioText(
                            text = "安装包仅从项目 GitHub Releases 获取：官方源直连 GitHub，国内镜像源通过第三方 gh-proxy 加速服务转发；下载完成后由系统安装器校验并安装。",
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

            // 更新源选择弹窗：始终保留在组合中，由 OverlayDialog 处理进入 / 退出动画
            UpdateSourceDialog(
                show = showSourceDialog,
                current = updateSource,
                backdrop = backdrop,
                onDismiss = { showSourceDialog = false },
                onPick = { source ->
                    showSourceDialog = false
                    applySource(source)
                },
            )
        }
    }
}

/** 更新源选择弹窗：自动选择 / GitHub 官方源 / 国内镜像源。 */
@Composable
private fun UpdateSourceDialog(
    show: Boolean,
    current: UpdateSource,
    backdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onPick: (UpdateSource) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    OverlayDialog(
        show = show,
        title = "选择更新源",
        summary = "GitHub 官方源适合海外网络；国内镜像源通过 gh-proxy 等第三方 GitHub 加速服务访问 API 与安装包",
        liquidGlassBackdrop = backdrop,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp),
        ) {
            UpdateSource.entries.forEachIndexed { index, source ->
                if (index > 0) {
                    SettingsDivider()
                }
                val selected = source == current
                BasicComponent(
                    title = source.label,
                    titleColor = com.haooz.nexioui.basiccomponent.BasicComponentDefaults.titleColor(
                        color = if (selected) scheme.primary else scheme.onSurface,
                    ),
                    summary = source.summary,
                    startAction = {
                        SettingIcon(
                            icon = when (source) {
                                UpdateSource.AUTO -> NexioIcons.Update
                                UpdateSource.GITHUB -> NexioIcons.Info
                                else -> NexioIcons.CloudFill
                            },
                            tint = if (selected) scheme.primary else scheme.onSurfaceVariantSummary,
                        )
                    },
                    endActions = {
                        if (selected) {
                            Icon(
                                imageVector = NexioIcons.Ok,
                                contentDescription = "已选择",
                                tint = scheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    onClick = { onPick(source) },
                )
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "未知大小"
    bytes >= 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f MB", bytes / 1024.0 / 1024.0)
    else -> "${(bytes / 1024L).coerceAtLeast(1L)} KB"
}

private fun openBrowser(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { toast(context, "未找到可打开链接的浏览器") }
}
