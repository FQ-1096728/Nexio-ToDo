package com.youxu.todo.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.background.BgEffectBackground
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Community
import com.haooz.nexioui.icon.extended.Update
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.AppData
import com.youxu.todo.data.AppLanguage
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.theme.LocaleController
import kotlinx.coroutines.delay

/** 顶部留白高度（图标 / 名称 / 版本号区域下方，与 Nexio课程表 关于页一致）。 */
private val LogoSpacerHeight = 340.dp

private data class ThanksEntry(
    val name: String,
    val author: String,
    val url: String,
)

/** 特别致谢名单（按 Nexio待办 实际使用的开源项目适配）。 */
private val THANKS_ENTRIES = listOf(
    ThanksEntry("NexioUI", "Haooz", "https://github.com/HaoZai000/NexioUI"),
    ThanksEntry("SoftGlass", "HaoZai000", "https://github.com/HaoZai000/softglass"),
    ThanksEntry("Miuix", "Yukonga", "https://github.com/compose-miuix-ui/miuix"),
    ThanksEntry("Gson", "Google", "https://github.com/google/gson"),
    ThanksEntry("Jetpack Compose", "AndroidX", "https://developer.android.com/jetpack/compose"),
)

/**
 * 关于应用二级页（复刻 Nexio课程表 关于页）：
 * - 固定头部：应用图标、名称、版本号，随列表上滑按进度淡出缩小；
 * - 列表首项 340dp 留白，随后是「应用语言 / 项目仓库 / 开源协议 / 隐私政策」卡片；
 * - 可折叠的「特别致谢」卡片（默认展开，项目名可点击打开 GitHub）；
 * - 「功能日志录制」卡片（开始 / 结束录制、30 分钟倒计时与分享）；
 * - 页脚版权与开源协议行；
 * - 项目仓库弹窗使用 NexioUI OverlayDialog。
 */
@Composable
internal fun AboutSettingsPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    onOpenDocument: (SettingsPage) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scheme = NexioTheme.colorScheme
    val settings = data.settings
    val layoutDirection = LocalLayoutDirection.current
    val listState = rememberLazyListState()

    var showRepoDialog by remember { mutableStateOf(false) }
    var thanksExpanded by remember { mutableStateOf(true) }

    val recording by FeatureLogRecorder.recording.collectAsStateWithLifecycle()
    val logFile by FeatureLogRecorder.logFile.collectAsStateWithLifecycle()
    val readyReason by FeatureLogRecorder.readyReason.collectAsStateWithLifecycle()
    fun logReadyToShare(): Boolean =
        !FeatureLogRecorder.recording.value && FeatureLogRecorder.currentText() != null
    var canShare by remember { mutableStateOf(logReadyToShare()) }
    var recordingElapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(recording, logFile) {
        canShare = logReadyToShare()
        recordingElapsedSec = (FeatureLogRecorder.recordingElapsedMs() / 1000L).toInt()
    }
    // 录制倒计时；到 30 分钟自动结束并点亮分享。仅页面处于前台 STARTED 时每秒刷新，
    // 应用退到后台立即停止倒计时协程，避免后台每秒唤醒耗电。
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(recording, lifecycleOwner) {
        if (!recording) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (FeatureLogRecorder.recording.value) {
                FeatureLogRecorder.ensureRecordingNotExpired()
                recordingElapsedSec = (FeatureLogRecorder.recordingElapsedMs() / 1000L).toInt()
                canShare = logReadyToShare()
                if (!FeatureLogRecorder.recording.value) break
                delay(1000)
            }
        }
        canShare = logReadyToShare()
    }

    val currentLanguage = AppLanguage.fromTag(settings.languageTag)
    // 流光背景只在页面可见且不在转场冻结期时播放，避免被上层文档页盖住后空转
    val dynamicBackground = LocalPageVisible.current && !LocalContentFrozen.current

    SettingsPageScaffold(
        title = "关于应用",
        backdrop = backdrop,
        onBack = onBack,
    ) { padding, behavior, _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            SettingsPageLayer(
                backdrop = backdrop,
                recordKey = listOf(
                    "settings-about", data, thanksExpanded, recording, logFile, readyReason,
                    canShare, NexioTheme.isDark, NexioTheme.isDynamicColor,
                ),
                mustRecord = { listState.isScrollInProgress || dynamicBackground },
            ) {
                val logoSpacerHeightPx = with(LocalDensity.current) { LogoSpacerHeight.toPx() }
                val scrollProgress by remember(listState, logoSpacerHeightPx) {
                    derivedStateOf {
                        if (listState.firstVisibleItemIndex > 0) {
                            1f
                        } else {
                            (listState.firstVisibleItemScrollOffset / logoSpacerHeightPx).coerceIn(0f, 1f)
                        }
                    }
                }

                // 关于页背景：NexioUI BgEffectBackground 流光背景（内容之下由组件自绘）
                BgEffectBackground(
                    dynamicBackground = dynamicBackground,
                    isDark = NexioTheme.isDark,
                    isFullSize = true,
                    modifier = Modifier.fillMaxSize(),
                    alpha = { 1f - scrollProgress },
                ) {
                // ── 固定头部：应用图标 + 名称 + 版本号（随列表滚动淡出） ─────────
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = padding.calculateTopPadding() + 72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(136.dp)
                            .graphicsLayer {
                                val p = ((scrollProgress - 0.35f) / 0.15f).coerceIn(0f, 1f)
                                alpha = 1f - p
                                scaleX = 1f - p * 0.05f
                                scaleY = 1f - p * 0.05f
                            },
                    ) {
                        AppIconBadge(size = 128.dp, corner = 32.dp, iconPadding = 14.dp)
                    }
                    NexioText(
                        text = "Nexio待办",
                        style = NexioTheme.textStyles.title1,
                        fontSize = 35.sp,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onBackground,
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 5.dp)
                            .graphicsLayer {
                                val p = ((scrollProgress - 0.20f) / 0.15f).coerceIn(0f, 1f)
                                alpha = 1f - p
                                scaleX = 1f - p * 0.05f
                                scaleY = 1f - p * 0.05f
                            },
                    )
                    NexioText(
                        text = "v${APP_VERSION.removePrefix("v")}",
                        style = NexioTheme.textStyles.footnote1,
                        fontSize = 14.sp,
                        color = scheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val p = ((scrollProgress - 0.05f) / 0.15f).coerceIn(0f, 1f)
                                alpha = 1f - p
                                scaleX = 1f - p * 0.05f
                                scaleY = 1f - p * 0.05f
                            },
                    )
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEdge(listState, behavior)
                        .nestedScroll(behavior.nestedScrollConnection),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        top = padding.calculateTopPadding(),
                        start = padding.calculateStartPadding(layoutDirection),
                        end = padding.calculateEndPadding(layoutDirection),
                        bottom = 0.dp,
                    ),
                ) {
                    item(key = "logoSpacer") {
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(LogoSpacerHeight),
                        )
                    }

                    // ── 应用语言 / 项目仓库 / 开源协议 / 隐私政策 ───────────────
                    item(key = "about") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                            insideMargin = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                val languageEntry = DropdownEntry(
                                    items = AppLanguage.entries.map { language ->
                                        DropdownItem(
                                            text = language.label,
                                            selected = language == currentLanguage,
                                            onClick = {
                                                if (language != currentLanguage) {
                                                    FeatureLogRecorder.log("应用语言切换为：${language.label}")
                                                    repository.updateSettings(
                                                        repository.data.value.settings.copy(languageTag = language.tag)
                                                    )
                                                    LocaleController.apply(context, language.tag)
                                                }
                                            },
                                        )
                                    }
                                )
                                OptionDropdownMenu(
                                    title = "应用语言",
                                    entry = languageEntry,
                                    collapseOnSelection = true,
                                    liquidGlassBackdrop = backdrop,
                                )
                                ArrowPreference(
                                    title = "项目仓库",
                                    onClick = { showRepoDialog = true },
                                )
                                ArrowPreference(
                                    title = "开源协议",
                                    endActions = {
                                        NexioText(
                                            text = "Apache-2.0",
                                            style = NexioTheme.textStyles.body2,
                                            fontSize = 14.5.sp,
                                            color = scheme.onSurfaceVariantActions,
                                            textAlign = TextAlign.End,
                                        )
                                    },
                                    onClick = { onOpenDocument(SettingsPage.LICENSE) },
                                )
                                ArrowPreference(
                                    title = "隐私政策",
                                    endActions = {
                                        NexioText(
                                            text = "本机存储 · 无追踪",
                                            style = NexioTheme.textStyles.footnote1,
                                            fontSize = 13.sp,
                                            color = scheme.onSurfaceVariantActions,
                                            textAlign = TextAlign.End,
                                        )
                                    },
                                    onClick = { onOpenDocument(SettingsPage.PRIVACY) },
                                )
                            }
                        }
                    }

                    // ── 特别致谢 + 功能日志录制 + 页脚（撑满剩余高度） ──────────
                    item(key = "thanks") {
                        Column(
                            modifier = Modifier
                                .padding(
                                    bottom = WindowInsets.navigationBars.asPaddingValues()
                                        .calculateBottomPadding()
                                )
                                .fillParentMaxHeight(),
                        ) {
                            val rotation by animateFloatAsState(
                                targetValue = if (thanksExpanded) 90f else -90f,
                                animationSpec = tween(durationMillis = 200),
                                label = "thanksRotation",
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            // 特别致谢卡片（整卡可点击展开 / 收起）
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .continuousClip(20.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { thanksExpanded = !thanksExpanded },
                                insideMargin = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 17.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        NexioText(
                                            text = "特别致谢",
                                            style = NexioTheme.textStyles.title3,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurface,
                                        )
                                        Icon(
                                            imageVector = NexioIcons.ChevronForward,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .graphicsLayer { rotationZ = rotation },
                                            tint = scheme.onSurfaceVariantActions,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    CardExpand(visible = thanksExpanded) {
                                        Column {
                                            Spacer(modifier = Modifier.height(16.dp))
                                            THANKS_ENTRIES.forEachIndexed { index, entry ->
                                                if (index > 0) Spacer(modifier = Modifier.height(12.dp))
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 2.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    NexioText(
                                                        text = entry.name,
                                                        style = NexioTheme.textStyles.body1,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = scheme.primary,
                                                        modifier = Modifier
                                                            .continuousClip(10.dp)
                                                            .clickable(
                                                                interactionSource = remember { MutableInteractionSource() },
                                                                indication = null,
                                                            ) {
                                                                FeatureLogRecorder.log("打开链接：${entry.name}")
                                                                openExternalUrl(context, entry.url)
                                                            },
                                                    )
                                                    NexioText(
                                                        text = entry.author,
                                                        style = NexioTheme.textStyles.body1,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = scheme.onSurfaceVariantActions,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // 功能日志录制卡片
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                insideMargin = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                ) {
                                    NexioText(
                                        text = "功能日志录制",
                                        style = NexioTheme.textStyles.title3,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSurface,
                                    )
                                    val remainSec = ((FeatureLogRecorder.MAX_RECORD_MS / 1000L) - recordingElapsedSec)
                                        .coerceAtLeast(0L)
                                    val mm = remainSec / 60
                                    val ss = remainSec % 60
                                    val statusText = when {
                                        recording ->
                                            "录制中… 剩余 $mm:${ss.toString().padStart(2, '0')} \n正在记入日志，崩溃/被杀自动结束"
                                        canShare -> when (readyReason) {
                                            "crash" -> "检测到崩溃，日志已自动保存，可直接分享"
                                            "process_killed" -> "上次进程被杀，已自动结束录制，可分享"
                                            "timeout_30min" -> "录制已达 30 分钟上限，可分享"
                                            else -> "录制已结束，可分享给开发者"
                                        }
                                        else -> "点击开始录制后请复现问题，结束后点分享。\n日志仅存本机，需你主动分享才会离开设备"
                                    }
                                    NexioText(
                                        text = statusText,
                                        style = NexioTheme.textStyles.footnote1,
                                        fontSize = 13.sp,
                                        color = scheme.onSurfaceVariantActions,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        FlatTextButton(
                                            text = if (recording) "结束录制" else "开始录制",
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                val started = FeatureLogRecorder.toggle(context)
                                                canShare = logReadyToShare()
                                                recordingElapsedSec =
                                                    (FeatureLogRecorder.recordingElapsedMs() / 1000L).toInt()
                                                toast(
                                                    context,
                                                    if (started) "已开始录制，最长 30 分钟" else "录制已结束，可分享",
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = if (recording) {
                                                ButtonDefaults.textButtonColorsPrimary()
                                            } else {
                                                ButtonDefaults.textButtonColors()
                                            },
                                        )
                                        FlatTextButton(
                                            text = "分享",
                                            onClick = {
                                                if (!canShare) return@FlatTextButton
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                val ok = FeatureLogRecorder.share(context)
                                                canShare = logReadyToShare()
                                                if (!ok) toast(context, "分享失败，请重试")
                                            },
                                            modifier = Modifier.weight(1f),
                                            enabled = canShare,
                                            colors = if (canShare) {
                                                ButtonDefaults.textButtonColorsPrimary()
                                            } else {
                                                ButtonDefaults.textButtonColors()
                                            },
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // 页脚：版权 + 开源协议
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                NexioText(
                                    text = "© 2026 Nexio待办",
                                    style = NexioTheme.textStyles.footnote1,
                                    fontSize = 13.sp,
                                    color = scheme.onSurfaceVariantActions,
                                )
                                NexioText(
                                    text = "Apache License 2.0",
                                    style = NexioTheme.textStyles.footnote1,
                                    fontSize = 13.sp,
                                    color = scheme.onSurfaceVariantActions,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                    }
                }
                }
            }

            // 项目仓库弹窗：必须在内容采样层之外，采样当前页面 backdrop
            OverlayDialog(
                title = "项目仓库",
                show = showRepoDialog,
                liquidGlassBackdrop = backdrop,
                onDismissRequest = { showRepoDialog = false },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RepoDialogOption(
                            label = "GitHub",
                            icon = NexioIcons.Community,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                openExternalUrl(context, PROJECT_REPO_URL)
                            },
                        )
                        RepoDialogOption(
                            label = "Releases",
                            icon = NexioIcons.Update,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                openExternalUrl(context, PROJECT_RELEASES_URL)
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    FlatTextButton(
                        text = "完成",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            showRepoDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** 项目仓库弹窗中的单个入口：图标底座 + 名称，点击打开链接。 */
@Composable
private fun RepoDialogOption(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .continuousClip(18.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .continuousBackground(scheme.primary.copy(alpha = 0.14f), 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = scheme.primary,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body2,
            fontSize = 14.sp,
            color = scheme.onSurface,
        )
    }
}
