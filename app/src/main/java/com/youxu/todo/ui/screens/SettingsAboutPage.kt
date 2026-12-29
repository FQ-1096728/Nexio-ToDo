package com.youxu.todo.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.AppRecording
import com.haooz.nexioui.icon.extended.Community
import com.haooz.nexioui.icon.extended.ExpandLess
import com.haooz.nexioui.icon.extended.ExpandMore
import com.haooz.nexioui.icon.extended.Favorites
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
import com.haooz.nexioui.icon.extended.Update
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.R
import com.youxu.todo.data.AppData
import com.youxu.todo.data.AppLanguage
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.theme.AppLightColorScheme
import com.youxu.todo.ui.theme.LocaleController
import com.youxu.todo.ui.theme.appShadow

private data class ThanksEntry(
    val name: String,
    val author: String,
    val url: String,
)

private val THANKS_ENTRIES = listOf(
    ThanksEntry("SoftGlass", "HaoZai000", "https://github.com/HaoZai000/softglass"),
    ThanksEntry("Miuix", "Yukonga", "https://github.com/compose-miuix-ui/miuix"),
    ThanksEntry("NexioUI", "Haooz", "https://github.com/HaoZai000/NexioUI"),
)

/**
 * 关于应用二级页（参考 Nexio Schedule 的关于页）：
 * 头部应用图标 + 名称 + 版本 + 版权；分组卡片列表（通用 / 开源 / 诊断）使用
 * 28dp 彩色圆角图标底座 + 17sp 标题 + 右侧箭头的紧凑行；开源协议与隐私政策进入独立文档页。
 */
@Composable
internal fun AboutSettingsPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    onOpenDocument: (SettingsPage) -> Unit,
    onOpenUpdate: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val settings = data.settings
    val listState = rememberLazyListState()

    var showLanguageDialog by remember { mutableStateOf(false) }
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
                    // ── 头部：应用图标 + 名称 + 版本 + 版权 ───────────────────
                    item(key = "about-hero") {
                        Card(
                            modifier = Modifier.fillMaxWidth().appShadow(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(78.dp)
                                        .continuousBackground(AppLightColorScheme.background, 20.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(R.mipmap.ic_launcher_foreground),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(10.dp),
                                        contentScale = ContentScale.Fit,
                                    )
                                }
                                NexioText(
                                    text = "Nexio待办",
                                    style = NexioTheme.textStyles.title2,
                                    color = scheme.onSurface,
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                                NexioText(
                                    text = "版本 $APP_VERSION",
                                    style = NexioTheme.textStyles.body2,
                                    color = scheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                                NexioText(
                                    text = "© 2026 Nexio待办 · Apache-2.0",
                                    style = NexioTheme.textStyles.footnote2,
                                    color = scheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }

                    // ── 通用 ─────────────────────────────────────────────────
                    item(key = "general-header") {
                        SectionHeader(title = "通用")
                    }
                    item(key = "general-card") {
                        SettingsCard {
                            SettingsEntryRow(
                                title = "检查更新",
                                summary = "当前 $APP_VERSION",
                                icon = NexioIcons.Update,
                                iconTint = scheme.error,
                                onClick = onOpenUpdate,
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "应用语言",
                                summary = currentLanguage.label,
                                icon = NexioIcons.Translate,
                                onClick = { showLanguageDialog = true },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "分享应用",
                                icon = NexioIcons.Share,
                                onClick = { shareApp(context) },
                            )
                        }
                    }

                    // ── 开源 ─────────────────────────────────────────────────
                    item(key = "opensource-header") {
                        SectionHeader(title = "开源")
                    }
                    item(key = "opensource-card") {
                        SettingsCard {
                            SettingsEntryRow(
                                title = "项目仓库",
                                summary = "FQ-1096728/Nexio-ToDo",
                                icon = NexioIcons.Community,
                                onClick = { openExternalUrl(context, PROJECT_REPO_URL) },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "更新日志",
                                icon = NexioIcons.Notes,
                                onClick = { openExternalUrl(context, PROJECT_RELEASES_URL) },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "开源协议",
                                summary = "Apache License 2.0",
                                icon = NexioIcons.Info,
                                onClick = { onOpenDocument(SettingsPage.LICENSE) },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "隐私政策",
                                icon = NexioIcons.Lock,
                                onClick = { onOpenDocument(SettingsPage.PRIVACY) },
                            )
                            SettingsDivider()
                            SettingsEntryRow(
                                title = "特别致谢",
                                summary = if (thanksExpanded) "SoftGlass · Miuix · NexioUI" else null,
                                icon = NexioIcons.Favorites,
                                trailingIcon = if (thanksExpanded) NexioIcons.ExpandLess else NexioIcons.ExpandMore,
                                onClick = {
                                    thanksExpanded = !thanksExpanded
                                    FeatureLogRecorder.log(if (thanksExpanded) "展开特别致谢" else "收起特别致谢")
                                },
                            )
                            CardExpand(visible = thanksExpanded) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    THANKS_ENTRIES.forEach { entry ->
                                        SettingsDivider()
                                        ThanksRow(entry = entry, onClick = {
                                            FeatureLogRecorder.log("打开 GitHub：${entry.name}")
                                            openExternalUrl(context, entry.url)
                                        })
                                    }
                                }
                            }
                        }
                    }

                    // ── 诊断 ─────────────────────────────────────────────────
                    item(key = "diag-header") {
                        SectionHeader(title = "诊断")
                    }
                    item(key = "diag-card") {
                        SettingsCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SettingsEntryTile(
                                    icon = if (recording) NexioIcons.Recording else NexioIcons.AppRecording,
                                    color = if (recording) scheme.error else scheme.primary,
                                )
                                Spacer(Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    NexioText(
                                        text = "功能日志",
                                        style = NexioTheme.textStyles.headline1,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSurface,
                                    )
                                    NexioText(
                                        text = when {
                                            recording -> "录制中…"
                                            hasLog -> "已停止，可分享"
                                            else -> "未录制"
                                        },
                                        style = NexioTheme.textStyles.body2,
                                        color = if (recording) scheme.error else scheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 1.dp),
                                    )
                                }
                            }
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
                                        toast(context, if (started) "开始录制" else "已停止录制")
                                    },
                                    modifier = Modifier.weight(1f),
                                    minHeight = 42.dp,
                                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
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
                                        text = if (recording) "结束录制" else "开始录制",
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
                                                if (hasLog) "没有可接收分享的应用" else "暂无可分享的日志",
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    minHeight = 42.dp,
                                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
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
                            text = "Apache License 2.0 · 基于 NexioUI 与 SoftGlass 构建",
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

            // 语言选择弹窗：在内容采样层之外，采样当前页面 backdrop
            LanguagePickerDialog(
                show = showLanguageDialog,
                current = currentLanguage,
                backdrop = backdrop,
                onDismiss = { showLanguageDialog = false },
                onPick = { language ->
                    showLanguageDialog = false
                    FeatureLogRecorder.log("应用语言切换为：${language.label}")
                    repository.updateSettings(repository.data.value.settings.copy(languageTag = language.tag))
                    LocaleController.apply(context, language.tag)
                },
            )
        }
    }
}

/** 特别致谢中的单个项目行：项目名称标蓝，点击跳转 GitHub。 */
@Composable
private fun ThanksRow(entry: ThanksEntry, onClick: () -> Unit) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .continuousClip(18.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 66.dp, top = 10.dp, bottom = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            NexioText(
                text = entry.name,
                style = NexioTheme.textStyles.headline1,
                fontWeight = FontWeight.Medium,
                color = scheme.primary,
            )
            NexioText(
                text = "作者：${entry.author}",
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        Icon(
            imageVector = NexioIcons.Link,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(17.dp),
        )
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
        title = "应用语言",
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
                    titleColor = com.haooz.nexioui.basiccomponent.BasicComponentDefaults.titleColor(
                        color = if (selected) scheme.primary else scheme.onSurface,
                    ),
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

private fun shareApp(context: Context) {
    val text = "Nexio待办 $APP_VERSION · 本地待办、日历与习惯打卡\n$PROJECT_REPO_URL"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Nexio待办")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "分享应用")) }
        .onFailure { toast(context, "分享失败") }
}
