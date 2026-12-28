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
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.basiccomponent.BasicComponentDefaults
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.AppRecording
import com.haooz.nexioui.icon.extended.Community
import com.haooz.nexioui.icon.extended.ExpandLess
import com.haooz.nexioui.icon.extended.ExpandMore
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.icon.extended.Link
import com.haooz.nexioui.icon.extended.Lock
import com.haooz.nexioui.icon.extended.Notes
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.icon.extended.Pause
import com.haooz.nexioui.icon.extended.Play
import com.haooz.nexioui.icon.extended.Recording
import com.haooz.nexioui.icon.extended.Share
import com.haooz.nexioui.icon.extended.Translate
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.data.AppData
import com.youxu.todo.data.AppLanguage
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.theme.LocaleController

private data class ThanksEntry(
    val name: String,
    val author: String,
    val description: String,
    val url: String,
)

private val THANKS_ENTRIES = listOf(
    ThanksEntry(
        name = "SoftGlass",
        author = "HaoZai000",
        description = "柔光玻璃采样与着色引擎",
        url = "https://github.com/HaoZai000/softglass",
    ),
    ThanksEntry(
        name = "Miuix",
        author = "Yukonga",
        description = "开源 Compose 界面组件库",
        url = "https://github.com/compose-miuix-ui/miuix",
    ),
    ThanksEntry(
        name = "NexioUI",
        author = "Haooz",
        description = "本应用使用的界面组件库",
        url = "https://github.com/HaoZai000/NexioUI",
    ),
)

private const val LICENSES_TEXT = """本项目（Nexio待办 / Nexio-ToDo）以 Apache License 2.0 协议开源，源代码托管于 GitHub 项目仓库：
$PROJECT_REPO_URL

本项目使用的第三方开源组件：
· NexioUI 0.2.2 — Apache License 2.0（作者 Haooz，https://github.com/HaoZai000/NexioUI）
· SoftGlass 0.1.12 — Apache License 2.0（作者 HaoZai000，https://github.com/HaoZai000/softglass）
· Miuix — Apache License 2.0（作者 Yukonga，https://github.com/compose-miuix-ui/miuix）
· Gson 2.11.0 — Apache License 2.0（Google，https://github.com/google/gson）
· AndroidX / Jetpack Compose / Kotlin — Apache License 2.0（Google / JetBrains）

以上组件的版权归各自作者所有。Apache License 2.0 全文可在以下地址查看：
https://www.apache.org/licenses/LICENSE-2.0

继续使用或分发本项目即表示你遵守 Apache License 2.0 的相关条款。"""

private const val PRIVACY_TEXT = """Nexio待办重视你的隐私。本应用不包含广告、统计分析或第三方追踪 SDK，不会收集、上传或出售你的个人信息。

1. 数据存储
任务、长期目标、打卡习惯、标签、应用设置与功能日志默认仅保存在本机应用数据中，卸载应用后会被系统清除。

2. 备份与恢复
使用「立即备份」「导出 JSON」时，备份文件会保存到你选择的文件夹（默认手机 Download 文件夹）。备份内容由你自行保管，请勿将包含敏感信息的备份文件分享给不可信的第三方。

3. WebDAV 云同步
只有在你主动配置并操作时，应用才会连接你填写的 WebDAV 服务器；服务器地址、账号与密码仅保存在本机应用数据中，并直接发送给你指定的服务器。应用不提供也不经过任何自有中转服务器。

4. 权限说明
· 通知权限：用于任务到点提醒与打卡通知（需你授权）
· 精确闹钟 / 开机启动：用于提醒准点触发并在重启后恢复提醒
· 网络：仅用于 WebDAV 云同步、检查软件更新与打开项目/致谢链接
· 存储（Android 8–9）：用于把备份写入公共 Download 文件夹

5. 软件更新
检查更新时，应用仅访问 GitHub 官方源或你选择的国内镜像源获取版本信息与安装包，不会附带任何设备标识；安装包由系统安装器校验并安装。

6. 联系与反馈
如对本政策有疑问或发现隐私相关问题，可通过项目仓库提交 Issue：
$PROJECT_REPO_URL

本政策可能随功能更新而调整，更新后的内容会随新版本一同发布。"""

/**
 * 关于应用二级页：
 * - 应用信息与功能一览；
 * - 应用语言：跟随系统 / 简体中文 / English（持久化并重建 Activity 应用 Locale）；
 * - 项目与合规：项目仓库（跳转 GitHub）、开源协议与隐私政策（NexioUI OverlayDialog 展示）；
 * - 特别致谢：可折叠展开，项目名称标蓝并可点击跳转对应 GitHub 仓库；
 * - 功能日志录制：左侧「开始录制 / 停止录制」按钮、右侧「分享」按钮。
 */
@Composable
internal fun AboutSettingsPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val settings = data.settings
    val listState = rememberLazyListState()

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var thanksExpanded by rememberSaveable { mutableStateOf(false) }
    val recording by FeatureLogRecorder.recording.collectAsStateWithLifecycle()
    val logFile by FeatureLogRecorder.logFile.collectAsStateWithLifecycle()
    var hasLog by remember { mutableStateOf(FeatureLogRecorder.currentText() != null) }
    LaunchedEffect(recording, logFile) {
        hasLog = FeatureLogRecorder.currentText() != null
    }

    val currentLanguage = AppLanguage.fromTag(settings.languageTag)

    SettingsPageScaffold(
        title = "关于应用",
        backdrop = backdrop,
        onBack = onBack,
    ) { padding, behavior, layoutDirection ->
        Box(modifier = Modifier.fillMaxSize()) {
            SettingsPageLayer(
                backdrop = backdrop,
                recordKey = listOf(
                    "settings-about", data, thanksExpanded, recording, logFile, hasLog, NexioTheme.isDark,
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
                    // ── 应用信息 ─────────────────────────────────────────────
                    item(key = "about-header") {
                        SectionHeader(
                            title = "关于应用",
                            summary = "应用信息、应用语言、项目仓库、开源协议、隐私政策、特别致谢与功能日志录制",
                        )
                    }
                    item(key = "about-card") {
                        SettingsCard {
                            BasicComponent(
                                title = "Nexio待办",
                                summary = "版本 $APP_VERSION · 本地待办、任务标签、日历与习惯打卡",
                                startAction = { SettingIcon(NexioIcons.Info, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            )
                            SettingsDivider()
                            BasicComponent(
                                title = "功能一览",
                                summary = "今日 / 全部 / 日历三页签；任务按 P0–P3 分级管理并支持预设与自定义标签筛选；今日页可按优先级、任务类型分组或智能排序；日历可上滑收起与下滑展开；长期目标拆解里程碑并自动累计进度；习惯打卡记录连续天数与本周完成情况；任务与打卡支持到点提醒，并可在保存时联动系统闹钟。",
                                startAction = { SettingIcon(NexioIcons.Notes, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    // ── 应用语言 ─────────────────────────────────────────────
                    item(key = "language-header") {
                        SectionHeader(title = "应用语言", summary = "选择应用使用的语言环境（Locale）；跟随系统时使用系统语言设置")
                    }
                    item(key = "language-card") {
                        SettingsCard {
                            ArrowPreference(
                                title = "应用语言",
                                summary = "当前：${currentLanguage.label}。切换后应用会按所选语言重新加载（影响日期 / 数字等本地化格式）",
                                startAction = { SettingIcon(NexioIcons.Translate, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = { showLanguageDialog = true },
                            )
                        }
                    }

                    // ── 项目与合规：项目仓库 / 开源协议 / 隐私政策 ────────────
                    item(key = "compliance-header") {
                        SectionHeader(title = "项目与合规", summary = "查看项目源代码、开源协议与隐私政策")
                    }
                    item(key = "compliance-card") {
                        SettingsCard {
                            ArrowPreference(
                                title = "项目仓库",
                                summary = "github.com/FQ-1096728/Nexio-ToDo · 查看源代码、提交 Issue 与获取更新",
                                startAction = { SettingIcon(NexioIcons.Community, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = {
                                    FeatureLogRecorder.log("打开项目仓库：$PROJECT_REPO_URL")
                                    openExternalUrl(context, PROJECT_REPO_URL)
                                },
                            )
                            SettingsDivider()
                            ArrowPreference(
                                title = "开源协议",
                                summary = "本项目以 Apache License 2.0 开源，使用 NexioUI、SoftGlass、Miuix 等开源组件",
                                startAction = { SettingIcon(NexioIcons.Notes, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = {
                                    FeatureLogRecorder.log("查看开源协议")
                                    showLicensesDialog = true
                                },
                            )
                            SettingsDivider()
                            ArrowPreference(
                                title = "隐私政策",
                                summary = "数据默认仅保存在本机，不包含广告与追踪 SDK；查看完整隐私政策",
                                startAction = { SettingIcon(NexioIcons.Lock, scheme.primary) },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = {
                                    FeatureLogRecorder.log("查看隐私政策")
                                    showPrivacyDialog = true
                                },
                            )
                        }
                    }

                    // ── 特别致谢（可折叠） ────────────────────────────────────
                    item(key = "thanks-header") {
                        SectionHeader(title = "特别致谢", summary = "感谢以下开源项目与作者；点击项目名称可前往对应 GitHub 仓库")
                    }
                    item(key = "thanks-card") {
                        SettingsCard {
                            BasicComponent(
                                title = "特别致谢",
                                summary = if (thanksExpanded) {
                                    "SoftGlass 作者 HaoZai000 · Miuix 作者 Yukonga · NexioUI 作者 Haooz"
                                } else {
                                    "感谢 SoftGlass、Miuix 与 NexioUI 及其作者，点击展开查看并前往 GitHub"
                                },
                                startAction = { SettingIcon(NexioIcons.Community, scheme.primary) },
                                endActions = {
                                    Icon(
                                        imageVector = if (thanksExpanded) NexioIcons.ExpandLess else NexioIcons.ExpandMore,
                                        contentDescription = if (thanksExpanded) "收起" else "展开",
                                        tint = scheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                onClick = {
                                    thanksExpanded = !thanksExpanded
                                    FeatureLogRecorder.log(if (thanksExpanded) "展开特别致谢" else "收起特别致谢")
                                },
                            )
                            CardExpand(visible = thanksExpanded) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    THANKS_ENTRIES.forEach { entry ->
                                        SettingsDivider()
                                        BasicComponent(
                                            title = entry.name,
                                            titleColor = BasicComponentDefaults.titleColor(color = scheme.primary),
                                            summary = "作者：${entry.author} · ${entry.description}",
                                            endActions = {
                                                Icon(
                                                    imageVector = NexioIcons.Link,
                                                    contentDescription = "前往 ${entry.name} 的 GitHub 仓库",
                                                    tint = scheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            },
                                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                            onClick = {
                                                FeatureLogRecorder.log("打开 GitHub：${entry.name}（${entry.url}）")
                                                openExternalUrl(context, entry.url)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ── 功能日志录制 ─────────────────────────────────────────
                    item(key = "log-header") {
                        SectionHeader(title = "功能日志录制", summary = "手动录制应用关键操作，便于反馈问题时附带日志")
                    }
                    item(key = "log-card") {
                        SettingsCard {
                            BasicComponent(
                                title = "功能日志",
                                summary = when {
                                    recording -> "正在录制：${logFile?.name ?: "新日志文件"}，主题切换、备份恢复、页签切换等关键操作会实时写入日志"
                                    hasLog -> "已停止录制：保留最近一次日志 ${logFile?.name ?: ""}，可点击右侧「分享」发送"
                                    else -> "尚未录制：点击左侧「开始录制」，录制期间应用关键操作会写入本机日志文件，停止后可分享"
                                },
                                startAction = {
                                    SettingIcon(
                                        icon = if (recording) NexioIcons.Recording else NexioIcons.AppRecording,
                                        tint = if (recording) scheme.error else scheme.primary,
                                    )
                                },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            )
                            SettingsDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = {
                                        val started = FeatureLogRecorder.toggle(context)
                                        hasLog = FeatureLogRecorder.currentText() != null
                                        toast(context, if (started) "已开始录制功能日志" else "已停止录制，可点击右侧分享日志")
                                    },
                                    modifier = Modifier.weight(1f),
                                    minHeight = 44.dp,
                                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    colors = if (recording) {
                                        ButtonDefaults.buttonColors(color = scheme.error, contentColor = scheme.onPrimary)
                                    } else {
                                        ButtonDefaults.buttonColorsPrimary()
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (recording) NexioIcons.Pause else NexioIcons.Play,
                                        contentDescription = null,
                                        tint = LocalContentColor.current,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    NexioText(
                                        text = if (recording) "停止录制" else "开始录制",
                                        style = NexioTheme.textStyles.body1,
                                    )
                                }
                                Button(
                                    onClick = {
                                        val shared = FeatureLogRecorder.share(context)
                                        if (!shared) {
                                            hasLog = FeatureLogRecorder.currentText() != null
                                            toast(
                                                context,
                                                if (hasLog) "分享失败：没有可接收分享的应用" else "暂无可分享的日志，请先开始录制",
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    minHeight = 44.dp,
                                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = NexioIcons.Share,
                                        contentDescription = null,
                                        tint = LocalContentColor.current,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    NexioText(
                                        text = "分享",
                                        style = NexioTheme.textStyles.body1,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "footer") {
                        NexioText(
                            text = "Nexio待办 · 基于 Kotlin、Jetpack Compose、NexioUI 与 SoftGlass 构建",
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

            // ── 弹层：都在页面内容采样层之外，使用当前页面的 backdrop ────────────
            LanguagePickerDialog(
                show = showLanguageDialog,
                current = currentLanguage,
                backdrop = backdrop,
                onDismiss = { showLanguageDialog = false },
                onPick = { language ->
                    showLanguageDialog = false
                    FeatureLogRecorder.log("应用语言切换为：${language.label}")
                    repository.updateSettings(repository.data.value.settings.copy(languageTag = language.tag))
                    // 持久化语言偏好并重建 Activity，让新的 Locale 立即生效
                    LocaleController.apply(context, language.tag)
                },
            )
            AboutDocumentDialog(
                show = showLicensesDialog,
                title = "开源协议",
                summary = "本项目以 Apache License 2.0 开源，并使用了以下开源组件",
                body = LICENSES_TEXT,
                backdrop = backdrop,
                onDismiss = { showLicensesDialog = false },
            )
            AboutDocumentDialog(
                show = showPrivacyDialog,
                title = "隐私政策",
                summary = "数据默认仅保存在本机，不包含广告、统计分析与第三方追踪 SDK",
                body = PRIVACY_TEXT,
                backdrop = backdrop,
                onDismiss = { showPrivacyDialog = false },
            )
        }
    }
}

/** 关于应用里的长文本弹窗（开源协议 / 隐私政策）：可滚动正文 + 关闭按钮。 */
@Composable
private fun AboutDocumentDialog(
    show: Boolean,
    title: String,
    summary: String,
    body: String,
    backdrop: GlassBackdrop,
    onDismiss: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val scroll = rememberScrollState()
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        liquidGlassBackdrop = backdrop,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            NexioText(
                text = body,
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .heightIn(max = 320.dp)
                    .continuousBackground(scheme.surfaceContainer, 14.dp)
                    .verticalScroll(scroll)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(12.dp))
            FlatTextButton(
                text = "关闭",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

/** 语言选择弹窗：跟随系统 / 简体中文 / English。 */
@Composable
private fun LanguagePickerDialog(
    show: Boolean,
    current: AppLanguage,
    backdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onPick: (AppLanguage) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    OverlayDialog(
        show = show,
        title = "选择应用语言",
        summary = "「跟随系统」时使用系统语言设置；切换后应用会按所选语言重新加载 Locale（日期 / 数字等本地化格式随之变化）",
        liquidGlassBackdrop = backdrop,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            AppLanguage.entries.forEachIndexed { index, language ->
                if (index > 0) {
                    SettingsDivider()
                }
                val selected = language == current
                BasicComponent(
                    title = language.label,
                    summary = when (language) {
                        AppLanguage.SYSTEM -> "使用系统语言设置"
                        AppLanguage.SIMPLIFIED_CHINESE -> "简体中文 · 应用 Locale 与本地化格式"
                        AppLanguage.ENGLISH -> "English · 应用 Locale 与本地化格式"
                    },
                    startAction = {
                        SettingIcon(
                            icon = NexioIcons.Translate,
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
                    onClick = { onPick(language) },
                )
            }
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { toast(context, "未找到可打开链接的浏览器") }
}
