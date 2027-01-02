package com.youxu.todo.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.dropdown.DropdownDefaults
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.DropdownMaskMode
import com.haooz.nexioui.dropdown.DropdownPanelDragSelectState
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.dropdown.OverlayDropdownPopup
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.More
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.AppData
import com.youxu.todo.data.ChangelogEntry
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.LOCAL_CHANGELOG
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.data.UpdateCheckResult
import com.youxu.todo.data.UpdateChecker
import com.youxu.todo.data.UpdateInfo
import com.youxu.todo.data.UpdateInstaller
import com.youxu.todo.data.UpdateSource
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.theme.appGlassSurface
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/** 底部悬浮按钮的五个阶段；只有 Check / UpdateAvailable / Install 可点。 */
private enum class UpdateActionStage { Check, Checking, UpdateAvailable, Downloading, Install }

/** 版本卡宽高比（宽 / 高）。 */
private const val HeroCardAspect = 1.0f

/** 版本卡在平板端的宽度上限。 */
private val HeroCardMaxWidth = 440.dp

/**
 * 等页面首帧布局与绘制都提交后再让进场动画起跑：
 * 首次打开更新页时，首帧还要承担 LazyColumn 布局、SoftGlass 采样层录制、离屏层创建与 GPU 资源初始化；
 * 若动画时钟在组合阶段（首帧之前）就启动，这几帧的冷启动成本会直接吃掉动画前几帧，表现为首次触发的掉帧。
 * 等两个帧时钟：第 1 个等首帧 measure / layout 完成，第 2 个等首帧 draw 提交（含 GPU 资源初始化）。
 */
private suspend fun awaitHeroContentDrawn() {
    withFrameNanos { }
    withFrameNanos { }
}

/** 取版本号的主.次两位；无法解析时返回 null，调用方改用完整版本号。 */
private fun majorMinorVersion(version: String): String? {
    val parts = version.trim().removePrefix("v").removePrefix("V").split('.')
    if (parts.size < 2) return null
    val major = parts[0].toIntOrNull() ?: return null
    val minor = parts[1].toIntOrNull() ?: return null
    return "$major.$minor"
}

/** 版本号去掉前缀与构建号：`1.6.7-1103` / `v1.6.7` → `1.6.7`。 */
private fun versionCore(version: String): String? {
    val core = version.trim().removePrefix("v").removePrefix("V")
        .takeWhile { it != '-' && it != '+' }
    return core.takeIf { it.isNotEmpty() && it.all { c -> c.isDigit() || c == '.' } }
}

/** 当前版本对应的更新日志：先按完整版本号匹配，再退回「主.次」，最后取最新一条。 */
private fun changelogFor(version: String): ChangelogEntry? {
    val core = versionCore(version)
    if (core != null) {
        LOCAL_CHANGELOG.firstOrNull { versionCore(it.version) == core }?.let { return it }
    }
    val key = majorMinorVersion(version) ?: return LOCAL_CHANGELOG.firstOrNull()
    return LOCAL_CHANGELOG.firstOrNull { majorMinorVersion(it.version) == key }
        ?: LOCAL_CHANGELOG.firstOrNull()
}

/** 带 `v` 前缀的版本号；非数字版本原样返回。 */
private fun displayVersion(version: String): String {
    val raw = version.trim().substringBefore('T').trim()
    val first = raw.firstOrNull() ?: return raw
    return if (first.isDigit()) "v$raw" else raw
}

/** 版本卡下面那张日志卡的内容：版本号、日期、逐条说明。 */
private data class ChangelogCardContent(
    val version: String,
    val date: String,
    val items: List<String>,
)

/** 日志卡取数：优先解析 Release 正文，body 为空时退回本地更新日志。 */
private fun changelogCardContent(
    entry: ChangelogEntry?,
    release: UpdateInfo?,
): ChangelogCardContent? {
    val notes = release?.let { UpdateChecker.splitChangelog(it.notes) }.orEmpty()
    if (release != null && notes.isNotEmpty()) {
        return ChangelogCardContent(
            version = release.tagName,
            date = release.publishedAt.take(10),
            items = notes,
        )
    }
    return entry?.let {
        ChangelogCardContent(it.version, it.date, it.changes)
    }
}

/**
 * 软件更新二级页（复刻 Nexio课程表 更新页）：
 * - 顶部正方形版本 Hero 卡：应用图标 / 名称 / 版本号、大号 V 主.次版本号、日期与条目数、
 *   状态胶囊（暂无更新 / 检查中… / 发现新版本）与更新日志入口；
 * - 发现新版本后在 Hero 下方展开更新日志卡（CardExpand）；
 * - 底部悬浮胶囊主按钮：检查更新 / 检查中… / 立即更新 / 下载中 x% / 立即安装，进度直接长在按钮填充上；
 * - 顶栏右上角「更多」菜单进入更新设置（更新通道 / 下载源 / 自动检查 / 更新提醒）。
 */
@Composable
internal fun UpdateSettingsPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenChangelog: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val settings = data.settings
    val currentVersion = remember { UpdateChecker.currentVersion(context) }
    val channel = settings.updateChannel
    val effectiveSource = if (channel == "beta") UpdateSource.GITEE else UpdateSource.fromKey(settings.updateSourceKey)

    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }

    val actionMix = remember { Animatable(0f) }
    val actionCover = remember { Animatable(1f) }
    var downloadFadeDone by remember { mutableStateOf(false) }

    // 进入页面 / 切换通道或下载源后自动检查（受「自动检查更新」开关控制；失败保留旧结果，留待下次重试）
    LaunchedEffect(channel, settings.updateSourceKey, settings.updateAutoCheck) {
        result = null
        downloadedFile = null
        progress = 0
        val s = repository.data.value.settings
        if (!s.updateAutoCheck) return@LaunchedEffect
        checking = true
        val source = if (s.updateChannel == "beta") UpdateSource.GITEE else UpdateSource.fromKey(s.updateSourceKey)
        val res = runCatching { UpdateChecker.check(context, source, s.updateChannel) }.getOrNull()
        if (res != null) {
            result = res
            repository.updateSettings(
                repository.data.value.settings.copy(updateLastCheckDate = DateUtils.today().toString())
            )
        }
        checking = false
    }

    fun checkUpdateNow() {
        if (checking || downloading) return
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        scope.launch {
            checking = true
            downloadedFile = null
            progress = 0
            val s = repository.data.value.settings
            val source = if (s.updateChannel == "beta") UpdateSource.GITEE else UpdateSource.fromKey(s.updateSourceKey)
            runCatching { UpdateChecker.check(context, source, s.updateChannel) }
                .onSuccess { res ->
                    result = res
                    repository.updateSettings(
                        repository.data.value.settings.copy(updateLastCheckDate = DateUtils.today().toString())
                    )
                    FeatureLogRecorder.log("检查更新：最新 ${res.info.tagName}（${res.sourceLabel}）")
                    if (!res.hasUpdate) toast(context, "当前已是最新版本")
                }
                .onFailure { e ->
                    toast(context, e.message ?: "检查更新失败，请检查网络连接")
                    FeatureLogRecorder.log("检查更新失败：${e.message}")
                }
            checking = false
        }
    }

    fun startDownloadFromButton() {
        if (downloading) return
        val info = result?.info ?: return
        val tag = info.tagName
        if (tag.isBlank()) {
            toast(context, "未找到版本信息")
            return
        }
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        val fileName = info.assetName ?: "nexio-todo-$tag.apk"
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
        val cached = File(UpdateInstaller.updatesDir(context), safeName)
        val cachedValid = cached.exists() && cached.length() > 0L && runCatching {
            cached.inputStream().use { input ->
                val head = ByteArray(2)
                input.read(head) == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
            }
        }.getOrDefault(false)
        if (cachedValid) {
            downloadedFile = cached
            downloadFadeDone = false
            scope.launch { actionCover.animateTo(1f, tween(240, easing = LinearEasing)) }
            return
        }
        val url = info.downloadUrl
        if (url.isNullOrBlank()) {
            toast(context, "未找到下载地址，请稍后重试", longDuration = true)
            return
        }
        downloadFadeDone = false
        downloading = true
        progress = 0
        scope.launch {
            val res = runCatching {
                UpdateInstaller.download(context, url, fileName) { percent ->
                    scope.launch {
                        progress = percent
                        actionCover.animateTo((percent / 100f).coerceIn(0f, 1f), tween(200, easing = LinearEasing))
                    }
                }
            }
            res.onSuccess { file ->
                downloadedFile = file
                progress = 100
                scope.launch { actionCover.animateTo(1f, tween(320, easing = LinearEasing)) }
                toast(context, "下载完成，点击「立即安装」")
                FeatureLogRecorder.log("更新包下载完成：${file.name}（${info.tagName}）")
            }.onFailure { e ->
                toast(context, "下载失败：${e.message ?: "未知错误"}", longDuration = true)
                FeatureLogRecorder.log("更新包下载失败：${e.message}")
            }
            downloading = false
        }
    }

    fun install(file: File) {
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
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

    val hasUpdate = result?.hasUpdate == true && result?.info != null
    val stage = when {
        checking -> UpdateActionStage.Checking
        downloading -> UpdateActionStage.Downloading
        hasUpdate && downloadedFile != null -> UpdateActionStage.Install
        hasUpdate -> UpdateActionStage.UpdateAvailable
        else -> UpdateActionStage.Check
    }

    // 变蓝只动浓度（整块渐变）；褪色与下载进度动露出比例（右→左收、左→右长满）。
    LaunchedEffect(stage) {
        when (stage) {
            UpdateActionStage.Check,
            UpdateActionStage.Checking,
            -> actionMix.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
            UpdateActionStage.UpdateAvailable -> {
                actionMix.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
                actionCover.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                downloadFadeDone = false
            }
            UpdateActionStage.Install -> {
                actionMix.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                actionCover.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            }
            UpdateActionStage.Downloading -> {
                launch { actionMix.animateTo(1f, tween(180, easing = LinearEasing)) }
                actionCover.animateTo(0f, tween(460, easing = FastOutSlowInEasing))
                downloadFadeDone = true
            }
        }
    }

    val heroEntry = remember(currentVersion) { changelogFor(currentVersion) }
    val latestRelease = result?.info
    val heroHasUpdate = hasUpdate && latestRelease != null && !checking
    val changelogCard = remember(heroEntry, latestRelease) {
        changelogCardContent(heroEntry, latestRelease)
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = "软件更新",
        backdrop = backdrop,
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha ->
            UpdateMoreButton(
                backdrop = backdrop,
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
                onClickPreferences = onOpenPreferences,
            )
        },
    ) { padding, behavior, layoutDirection ->
        Box(modifier = Modifier.fillMaxSize()) {
            SettingsPageLayer(
                backdrop = backdrop,
                recordKey = listOf(
                    "settings-update", data, checking, result, downloading, progress,
                    downloadedFile, NexioTheme.isDark, NexioTheme.isDynamicColor,
                ),
                mustRecord = { listState.isScrollInProgress },
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEdge(listState, behavior)
                        .nestedScroll(behavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                        end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = padding.calculateBottomPadding() + 130.dp + navBarBottom,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "hero") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                HeroCardPlaceholder(
                                    version = currentVersion,
                                    entry = heroEntry,
                                    hasUpdate = heroHasUpdate,
                                    checking = checking,
                                    onOpenChangelog = {
                                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                        onOpenChangelog()
                                    },
                                )
                            }
                            // 检查到新版本后，更新日志紧跟在版本卡下面展开（CardExpand：高度弹簧 + 模糊散尽）
                            CardExpand(visible = heroHasUpdate && changelogCard != null) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    changelogCard?.let { content -> ChangelogCard(content = content) }
                                }
                            }
                        }
                    }
                }
            }

            // 底部悬浮按钮：在页面内容采样层之外，采样当前页面内容层（不自采样）
            UpdateActionButton(
                stage = stage,
                mix = { actionMix.value },
                cover = { actionCover.value },
                backdrop = backdrop,
                fading = stage == UpdateActionStage.Downloading && !downloadFadeDone,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 32.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
                onClick = {
                    when (stage) {
                        UpdateActionStage.Check -> checkUpdateNow()
                        UpdateActionStage.UpdateAvailable -> startDownloadFromButton()
                        UpdateActionStage.Install -> downloadedFile?.let { install(it) }
                        UpdateActionStage.Checking,
                        UpdateActionStage.Downloading,
                        -> Unit
                    }
                },
            )
        }
    }
}

/** 顶栏右上角「更多」按钮：NexioUI 玻璃下拉菜单，内含「更新设置」入口。 */
@Composable
private fun UpdateMoreButton(
    backdrop: LayerBackdrop,
    backdropAlpha: Float,
    shadowAlpha: Float,
    onClickPreferences: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var popupFullyDismissed by remember { mutableStateOf(true) }
    var triggerSize by remember { mutableStateOf(IntSize.Zero) }
    val dragSelectState = remember { DropdownPanelDragSelectState(maskMode = DropdownMaskMode.Sliding) }
    LaunchedEffect(expanded) {
        if (expanded) {
            repeat(2) { withFrameNanos { } }
            popupFullyDismissed = false
        }
    }
    val triggerAlpha = if (popupFullyDismissed) 1f else 0f
    val scheme = NexioTheme.colorScheme
    val entry = DropdownEntry(
        items = listOf(
            DropdownItem(
                text = "更新设置",
                selected = false,
                onClick = {
                    expanded = false
                    onClickPreferences()
                },
            ),
        )
    )
    Box(
        modifier = Modifier
            .padding(end = 10.dp)
            .onSizeChanged { triggerSize = it },
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.graphicsLayer { alpha = triggerAlpha }) {
            IconButton(
                onClick = { expanded = !expanded },
                backdrop = backdrop,
                icon = NexioIcons.More,
                contentDescription = "更多",
                iconSize = 22.dp,
                iconTint = scheme.onSurface,
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        }
        OverlayDropdownPopup(
            entries = listOf(entry),
            show = expanded,
            onDismiss = { expanded = false },
            onDismissFinished = { popupFullyDismissed = true },
            maxHeight = null,
            dropdownColors = DropdownDefaults.dropdownColors(),
            renderInRootScaffold = true,
            collapseOnSelection = true,
            liquidGlassBackdrop = backdrop,
            collapseSize = triggerSize,
            collapseExtra = DpSize(10.dp, 8.dp),
            collapseContent = {
                Box(modifier = Modifier.padding(8.dp)) {
                    Icon(
                        imageVector = NexioIcons.More,
                        contentDescription = "更多",
                        tint = scheme.onSurfaceVariantActions,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
            dragSelectState = dragSelectState,
        )
    }
}

/** 列表中的版本卡：只画正面并接收「更新日志」点击。 */
@Composable
private fun HeroCardPlaceholder(
    version: String,
    entry: ChangelogEntry?,
    hasUpdate: Boolean,
    checking: Boolean,
    onOpenChangelog: () -> Unit,
) {
    val enter = rememberCardEnter()
    Box(
        modifier = Modifier
            .widthIn(max = HeroCardMaxWidth)
            .fillMaxWidth()
            .aspectRatio(HeroCardAspect),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .cardEnterLayer { enter.value },
        ) {
            HeroCardFace(sheenOnEnter = true, highlighted = hasUpdate) {
                HeroCardFront(
                    version = version,
                    entry = entry,
                    hasUpdate = hasUpdate,
                    checking = checking,
                    onOpenChangelog = onOpenChangelog,
                )
            }
        }
    }
}

/** 版本卡进场：520ms 淡入，同时上抬 6dp、0.99→1 回正。 */
@Composable
private fun rememberCardEnter(animateIn: Boolean = true): Animatable<Float, AnimationVector1D> {
    val enter = remember { Animatable(if (animateIn) 0f else 1f) }
    LaunchedEffect(animateIn) {
        if (animateIn) {
            awaitHeroContentDrawn()
            enter.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
    }
    return enter
}

/**
 * 进场层：动画值以 lambda 传入，在 graphicsLayer 的绘制 / 图层更新阶段才读取快照状态，
 * 组合阶段不再读取 enter.value，避免进场期间逐帧重组整个版本卡子树。
 */
private fun Modifier.cardEnterLayer(progress: () -> Float): Modifier = graphicsLayer {
    val p = progress().coerceIn(0f, 1f)
    alpha = p
    translationY = (1f - p) * 6.dp.toPx()
    val scale = 0.99f + 0.01f * p
    scaleX = scale
    scaleY = scale
}

/** 卡片表面：主题卡片底色（掺入主色）、顶部微光、右上角格线与掠过的高光。 */
@Composable
private fun HeroCardFace(
    sheenOnEnter: Boolean = false,
    highlighted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = remember { ContinuousRoundedRectangle(20.dp) }
    val isDark = NexioTheme.isDark
    val scheme = NexioTheme.colorScheme
    val baseCardColor = CardDefaults.defaultColors().color
    val primary = scheme.primary
    val cardColor = remember(baseCardColor, primary, isDark) {
        lerp(baseCardColor, primary, if (isDark) 0.12f else 0.08f)
    }
    val onCard = scheme.onSurface
    // 首次进场掠过一道高光，之后约每 9 秒重复一次；仅页面处于前台 RESUMED 时循环，
    // 退到后台立即停止延时协程，避免后台周期性唤醒。
    val sheen = remember { Animatable(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(sheenOnEnter, lifecycleOwner) {
        if (sheenOnEnter) {
            awaitHeroContentDrawn()
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                sheen.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
                while (true) {
                    kotlinx.coroutines.delay(8000)
                    sheen.snapTo(0f)
                    sheen.animateTo(1f, tween(1200, easing = LinearEasing))
                }
            }
        } else {
            sheen.snapTo(1f)
        }
    }
    // 格线随首次高光逐条显影。
    val gridReveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        awaitHeroContentDrawn()
        gridReveal.animateTo(1f, tween(1000, delayMillis = 100, easing = LinearEasing))
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(cardColor)
                    .drawBehind {
                        // 顶部叠加极淡受光层
                        drawRect(
                            Brush.verticalGradient(
                                0f to onCard.copy(alpha = if (isDark) 0.045f else 0.03f),
                                0.55f to Color.Transparent,
                            )
                        )
                        // 格线从右上角向卡片内部渐隐
                        val gridBrush = Brush.linearGradient(
                            colors = listOf(
                                onCard.copy(alpha = if (isDark) 0.05f else 0.035f),
                                Color.Transparent,
                            ),
                            start = Offset(size.width, 0f),
                            end = Offset(size.width * 0.34f, size.height * 0.92f),
                        )
                        val gridLeft = size.width * 0.46f
                        val gridBottom = size.height * 0.78f
                        val step = 20.dp.toPx()
                        fun lineReveal(t: Float): Float =
                            ((gridReveal.value - t * 0.45f) / 0.55f).coerceIn(0f, 1f)
                        var gridX = gridLeft
                        while (gridX < size.width) {
                            val t = ((gridX - gridLeft) / (size.width - gridLeft)).coerceIn(0f, 1f)
                            drawLine(
                                brush = gridBrush,
                                start = Offset(gridX, 0f),
                                end = Offset(gridX, gridBottom),
                                strokeWidth = 0.6.dp.toPx(),
                                alpha = lineReveal(t),
                            )
                            gridX += step
                        }
                        var gridY = 0f
                        while (gridY < gridBottom) {
                            drawLine(
                                brush = gridBrush,
                                start = Offset(gridLeft, gridY),
                                end = Offset(size.width, gridY),
                                strokeWidth = 0.6.dp.toPx(),
                                alpha = lineReveal((gridY / gridBottom).coerceIn(0f, 1f)),
                            )
                            gridY += step
                        }
                        if (sheenOnEnter && sheen.value < 1f) {
                            val band = size.width * 0.55f
                            val startX = -band + (size.width + band * 2f) * sheen.value
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        onCard.copy(alpha = if (isDark) 0.06f else 0.07f),
                                        Color.Transparent,
                                    ),
                                    startX = startX,
                                    endX = startX + band,
                                )
                            )
                        }
                        // 顶边高光，比四周描边更亮
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    onCard.copy(alpha = if (isDark) 0.16f else 0.22f),
                                    Color.Transparent,
                                )
                            ),
                            start = Offset(size.width * 0.06f, 0.5.dp.toPx()),
                            end = Offset(size.width * 0.94f, 0.5.dp.toPx()),
                            strokeWidth = 0.8.dp.toPx(),
                        )
                    }
                    .border(
                        width = 0.8.dp,
                        color = onCard.copy(alpha = if (isDark) 0.10f else 0.06f),
                        shape = shape,
                    ),
            )
            content()
        }
        // 有新版本时外圈主色描边缓慢呼吸
        if (highlighted) {
            val pulse = rememberInfiniteTransition(label = "updateBorderPulse")
            val borderPulse = pulse.animateFloat(
                initialValue = 0.12f,
                targetValue = 0.32f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1800, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "updateBorderAlpha",
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = borderPulse.value / 0.32f }
                    .border(
                        width = 1.dp,
                        color = primary.copy(alpha = 0.32f),
                        shape = shape,
                    )
            )
        }
    }
}

@Composable
private fun HeroCardFront(
    version: String,
    entry: ChangelogEntry?,
    hasUpdate: Boolean,
    checking: Boolean = false,
    animateIn: Boolean = true,
    onOpenChangelog: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val onCard = scheme.onSurface
    val summary = scheme.onSurfaceVariantSummary
    val heroNumber = majorMinorVersion(version)
    val lift = remember(animateIn) { Animatable(if (animateIn) 0f else 1f) }
    LaunchedEffect(animateIn) {
        if (animateIn) {
            awaitHeroContentDrawn()
            lift.animateTo(1f, tween(520, delayMillis = 80, easing = FastOutSlowInEasing))
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconBadge(size = 38.dp, corner = 11.dp, iconPadding = 4.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                NexioText(
                    text = "Nexio待办",
                    style = NexioTheme.textStyles.body1,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.1).sp,
                    color = onCard.copy(alpha = 0.90f),
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                NexioText(
                    text = displayVersion(version),
                    style = NexioTheme.textStyles.footnote1,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.3.sp,
                    color = summary,
                    maxLines = 1,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Column(
            modifier = Modifier.graphicsLayer {
                alpha = lift.value
                translationY = (1f - lift.value) * 8.dp.toPx()
            }
        ) {
            if (heroNumber != null) {
                AnimatedHeroVersion(heroNumber = heroNumber, color = onCard, animateIn = animateIn)
            } else {
                NexioText(
                    text = displayVersion(version),
                    style = NexioTheme.textStyles.title1,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    lineHeight = 34.sp,
                    color = onCard,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (entry != null) {
                Spacer(modifier = Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NexioText(
                        text = entry.date,
                        style = NexioTheme.textStyles.footnote2,
                        fontSize = 12.sp,
                        letterSpacing = 0.4.sp,
                        color = onCard.copy(alpha = 0.42f),
                        maxLines = 1,
                    )
                    if (entry.changes.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(3.dp)
                                .continuousBackground(onCard.copy(alpha = 0.22f), 2.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        NexioText(
                            text = "共 ${entry.changes.size} 项",
                            style = NexioTheme.textStyles.footnote2,
                            fontSize = 12.sp,
                            color = onCard.copy(alpha = 0.42f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))

        // 底部：左侧状态胶囊（纯状态，不可点），右侧更新日志入口（跳转整页）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UpdateStatusAction(hasUpdate = hasUpdate, checking = checking)
            Spacer(modifier = Modifier.weight(1f))
            ChangelogLink(onClick = onOpenChangelog)
        }
    }
}

/** 版本号逐字上浮，按 30ms 错峰；仅用于主.次版本号。 */
@Composable
private fun AnimatedHeroVersion(heroNumber: String, color: Color, animateIn: Boolean = true) {
    val chars = remember(heroNumber) { heroNumber.toList() }
    // 全部字符共用一条时间线：一个 Animatable + 一个 LaunchedEffect，避免每个字符各起一条动画协程
    val rise = remember(heroNumber, animateIn) { Animatable(if (animateIn) 0f else 1f) }
    val totalMillis = 120f + 440f + 30f * (chars.size - 1).coerceAtLeast(0)
    LaunchedEffect(heroNumber, animateIn) {
        if (animateIn) {
            awaitHeroContentDrawn()
            rise.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = totalMillis.roundToInt(),
                    easing = LinearEasing,
                ),
            )
        }
    }
    Row(verticalAlignment = Alignment.Bottom) {
        NexioText(
            text = "V ",
            style = NexioTheme.textStyles.title2,
            fontSize = 23.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = color.copy(alpha = 0.34f),
            modifier = Modifier.alignByBaseline(),
        )
        chars.forEachIndexed { index, ch ->
            NexioText(
                text = ch.toString(),
                style = NexioTheme.textStyles.title1,
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.5).sp,
                color = color,
                modifier = Modifier
                    .alignByBaseline()
                    .clipToBounds()
                    .graphicsLayer {
                        // 读取只在图层阶段发生：按统一时间线换算每个字符的 30ms 错峰与 440ms 上浮
                        val elapsed = rise.value * totalMillis - 120f - index * 30f
                        val local = (elapsed / 440f).coerceIn(0f, 1f)
                        val p = FastOutSlowInEasing.transform(local)
                        translationY = (1f - p) * 72.dp.toPx()
                        alpha = p
                    },
            )
        }
    }
}

/** 正面状态胶囊：发现新版本 / 检查中 / 暂无更新，三态同尺寸。 */
@Composable
private fun UpdateStatusAction(
    hasUpdate: Boolean,
    checking: Boolean,
) {
    val colorScheme = NexioTheme.colorScheme
    val actionable = hasUpdate && !checking
    val tint = if (actionable) colorScheme.onPrimary else colorScheme.onSurface.copy(alpha = 0.85f)
    val label = when {
        checking -> "检查中…"
        hasUpdate -> "发现新版本"
        else -> "暂无更新"
    }
    val containerColor = if (actionable) {
        colorScheme.primary
    } else {
        colorScheme.surfaceContainer
    }
    Row(
        modifier = Modifier
            .continuousBackground(containerColor, 100.dp)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(
            pulsing = checking,
            tint = when {
                actionable -> colorScheme.onPrimary
                checking -> colorScheme.primary
                else -> colorScheme.onSurface.copy(alpha = 0.30f)
            },
        )
        Spacer(modifier = Modifier.width(7.dp))
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            fontSize = 14.sp,
            fontWeight = if (actionable) FontWeight.Medium else FontWeight.Normal,
            color = tint,
            maxLines = 1,
        )
    }
}

/** 状态点：检查中扩散涟漪；三种状态宽度一致。 */
@Composable
private fun StatusDot(
    pulsing: Boolean,
    tint: Color,
) {
    Box(
        modifier = Modifier.size(5.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (pulsing) {
            val transition = rememberInfiniteTransition(label = "heroStatusPulse")
            val pulse by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "heroStatusPulseRing",
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .graphicsLayer {
                        val scale = 1f + pulse * 1.8f
                        scaleX = scale
                        scaleY = scale
                        alpha = (1f - pulse) * 0.42f
                    }
                    .continuousBackground(tint, 3.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(5.dp)
                .continuousBackground(tint, 3.dp),
        )
    }
}

/** 底部「更新日志」入口，整块圆角区域可点击。 */
@Composable
private fun ChangelogLink(onClick: () -> Unit) {
    val summary = NexioTheme.colorScheme.onSurfaceVariantSummary
    Row(
        modifier = Modifier
            .continuousClip(12.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexioText(
            text = "更新日志",
            style = NexioTheme.textStyles.footnote1,
            fontSize = 13.5.sp,
            color = summary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = NexioIcons.ChevronForward,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = summary,
        )
    }
}

/** 版本卡下面那张更新日志卡。 */
@Composable
private fun ChangelogCard(content: ChangelogCardContent) {
    val onCard = NexioTheme.colorScheme.onSurface
    val summary = NexioTheme.colorScheme.onSurfaceVariantSummary
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = displayVersion(content.version),
                    style = NexioTheme.textStyles.body1,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.1).sp,
                    color = onCard,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.weight(1f))
                NexioText(
                    text = content.date,
                    style = NexioTheme.textStyles.footnote2,
                    fontSize = 12.sp,
                    letterSpacing = 0.3.sp,
                    color = summary,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(13.dp))
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                content.items.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(3.dp)
                                .continuousBackground(summary.copy(alpha = 0.5f), 2.dp),
                        )
                        Spacer(modifier = Modifier.width(9.dp))
                        NexioText(
                            text = item,
                            style = NexioTheme.textStyles.footnote1,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = onCard.copy(alpha = 0.88f),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 更新页底部悬浮主按钮：胶囊 50dp，单层柔光玻璃（Backdrop 表面经 AppGlass.appGlassSurface 渲染）。
 * [mix] 蓝色浓度：0 白玻璃 → 1 蓝色填充；[cover] 蓝色从左铺开的比例：下载前褪色、下载时按进度从左长满。
 * 文案画两遍（常规色 + 裁剪到蓝色区域的主色文字），保证蓝白交界处文字始终清晰。
 */
@Composable
private fun UpdateActionButton(
    stage: UpdateActionStage,
    mix: () -> Float,
    cover: () -> Float,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    fading: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = remember { ContinuousCapsule() }
    val isDark = NexioTheme.isDark
    val scheme = NexioTheme.colorScheme
    val blue = scheme.primary
    val percent = remember {
        derivedStateOf { (cover().coerceIn(0f, 1f) * 100f).roundToInt() }
    }
    val label = when (stage) {
        UpdateActionStage.Check -> "检查更新"
        UpdateActionStage.Checking -> "检查中…"
        UpdateActionStage.UpdateAvailable -> "立即更新"
        UpdateActionStage.Downloading -> if (fading) "立即更新" else "下载中 ${percent.value}%"
        UpdateActionStage.Install -> "立即安装"
    }
    val enabled = stage == UpdateActionStage.Check ||
        stage == UpdateActionStage.UpdateAvailable ||
        stage == UpdateActionStage.Install
    val interactionSource = remember { MutableInteractionSource() }
    // 未填充那一段灰白 / 深色的轨道色与待机玻璃面底色（全部取当前主题语义色）
    val idleFill = if (isDark) scheme.surfaceContainerHigh else scheme.surface
    val trackColor = if (isDark) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh
    val overlayColor = blue.copy(alpha = 0.92f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .continuousClip(50.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 玻璃表面 + 蓝色填充 / 轨道（drawBehind 只读动画值，不触发逐帧重组）
        Box(
            modifier = Modifier
                .matchParentSize()
                .appGlassSurface(
                    backdrop = backdrop,
                    shape = shape,
                    containerColor = idleFill,
                )
                .drawBehind {
                    val m = mix().coerceIn(0f, 1f)
                    val c = cover().coerceIn(0f, 1f)
                    if (m > 0f) drawRect(overlayColor.copy(alpha = overlayColor.alpha * m))
                    if (c < 0.999f) {
                        clipRect(left = size.width * c) {
                            drawRect(trackColor.copy(alpha = 0.94f))
                        }
                    }
                },
        )
        NexioText(
            text = label,
            style = NexioTheme.textStyles.title3,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            maxLines = 1,
        )
        // 蓝色区域上的白字：按 cover 从左侧裁剪，透明度跟随 mix
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = mix().coerceIn(0f, 1f) }
                .drawWithContent {
                    val contentScope = this
                    val c = cover().coerceIn(0f, 1f)
                    clipRect(right = size.width * c) {
                        contentScope.drawContent()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = label,
                style = NexioTheme.textStyles.title3,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onPrimary,
                maxLines = 1,
            )
        }
    }
}

/**
 * 更新设置页（复刻 Nexio课程表 更新设置页，从更新页右上角菜单进入）：
 * - 更新通道下拉（稳定版 / Beta）与下载源下拉（国内镜像 / GitHub，Beta 通道锁定国内镜像）；
 * - 自动检查更新、更新提醒开关。
 */
@Composable
internal fun UpdatePreferencesPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val listState = rememberLazyListState()
    val settings = data.settings
    val channel = settings.updateChannel
    val effectiveSource = if (channel == "beta") UpdateSource.GITEE else UpdateSource.fromKey(settings.updateSourceKey)

    fun setChannel(next: String) {
        val current = repository.data.value.settings
        if (current.updateChannel == next) return
        repository.updateSettings(
            current.copy(updateChannel = next, updateLastCheckDate = "")
        )
        FeatureLogRecorder.log("更新通道切换为：${if (next == "beta") "Beta" else "稳定版"}")
    }

    fun setSource(next: UpdateSource) {
        val current = repository.data.value.settings
        if (current.updateSourceKey == next.key) return
        repository.updateSettings(
            current.copy(updateSourceKey = next.key, updateLastCheckDate = "")
        )
        FeatureLogRecorder.log("更新下载源切换为：${next.label}")
    }

    SettingsPageScaffold(
        title = "更新设置",
        backdrop = backdrop,
        onBack = onBack,
    ) { padding, behavior, layoutDirection ->
        SettingsPageLayer(
            backdrop = backdrop,
            recordKey = listOf("settings-update-prefs", data, NexioTheme.isDark),
            mustRecord = { listState.isScrollInProgress },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEdge(listState, behavior)
                    .nestedScroll(behavior.nestedScrollConnection),
                contentPadding = settingsContentPadding(padding, layoutDirection, extraBottom = 60.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "channel-card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            val channelEntry = DropdownEntry(
                                items = listOf(
                                    DropdownItem(
                                        text = "稳定版",
                                        selected = channel == "stable",
                                        onClick = { setChannel("stable") },
                                    ),
                                    DropdownItem(
                                        text = "Beta",
                                        selected = channel == "beta",
                                        onClick = { setChannel("beta") },
                                    ),
                                )
                            )
                            OptionDropdownMenu(
                                title = "更新通道",
                                entry = channelEntry,
                                collapseOnSelection = true,
                                liquidGlassBackdrop = backdrop,
                            )
                            val sourceEntry = DropdownEntry(
                                items = listOf(
                                    DropdownItem(
                                        text = "国内镜像",
                                        selected = effectiveSource == UpdateSource.GITEE,
                                        onClick = { setSource(UpdateSource.GITEE) },
                                    ),
                                    DropdownItem(
                                        text = "GitHub",
                                        selected = effectiveSource == UpdateSource.GITHUB,
                                        onClick = { setSource(UpdateSource.GITHUB) },
                                    ),
                                )
                            )
                            OptionDropdownMenu(
                                title = "下载源",
                                summary = if (channel == "beta") {
                                    "Beta 通道已锁定国内镜像"
                                } else {
                                    "选择应用更新的下载仓库"
                                },
                                entry = sourceEntry,
                                enabled = channel != "beta",
                                collapseOnSelection = true,
                                liquidGlassBackdrop = backdrop,
                            )
                        }
                    }
                }

                item(key = "switch-card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SwitchPreference(
                                title = "自动检查更新",
                                summary = "启动时自动检查是否有新版本",
                                checked = settings.updateAutoCheck,
                                onCheckedChange = { checked ->
                                    repository.updateSettings(
                                        repository.data.value.settings.copy(updateAutoCheck = checked)
                                    )
                                    FeatureLogRecorder.log(if (checked) "开启自动检查更新" else "关闭自动检查更新")
                                },
                            )
                            SwitchPreference(
                                title = "更新提醒",
                                summary = "发现新版本时弹出提醒",
                                checked = settings.updateReminder,
                                onCheckedChange = { checked ->
                                    repository.updateSettings(
                                        repository.data.value.settings.copy(updateReminder = checked)
                                    )
                                    FeatureLogRecorder.log(if (checked) "开启更新提醒" else "关闭更新提醒")
                                },
                                enabled = settings.updateAutoCheck,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 更新日志整页（复刻 Nexio课程表 更新日志页）：
 * 全部更新日志叠成一张圆角卡片，首 3 条默认展开，点击条目用 CardExpand 展开 / 收起。
 */
@Composable
internal fun ChangelogPage(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val scrollState = rememberScrollState()
    val expandedStates = remember {
        mutableStateListOf<Boolean>().apply {
            repeat(LOCAL_CHANGELOG.size) { index -> add(index < 3) }
        }
    }
    SettingsPageScaffold(
        title = "更新日志",
        backdrop = backdrop,
        onBack = onBack,
    ) { padding, behavior, _ ->
        SettingsPageLayer(
            backdrop = backdrop,
            recordKey = listOf("changelog-page", expandedStates.toList(), NexioTheme.isDark, NexioTheme.isDynamicColor),
            mustRecord = { scrollState.isScrollInProgress },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(behavior.nestedScrollConnection)
                    .verticalScroll(scrollState)
                    .padding(
                        start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                        end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = padding.calculateBottomPadding() + 60.dp,
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .continuousBackground(CardDefaults.defaultColors().color, CardDefaults.CornerRadius),
                ) {
                    LOCAL_CHANGELOG.forEachIndexed { index, entry ->
                        val rotation by animateFloatAsState(
                            targetValue = if (expandedStates[index]) 90f else -90f,
                            animationSpec = tween(durationMillis = 200),
                            label = "changelogRotation$index",
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .continuousClip(16.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { expandedStates[index] = !expandedStates[index] },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = 20.dp,
                                        end = 18.dp,
                                        top = if (index == 0) 20.dp else 17.dp,
                                        bottom = if (index == LOCAL_CHANGELOG.lastIndex) 20.dp else 17.dp,
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NexioText(
                                    text = entry.version,
                                    style = NexioTheme.textStyles.subtitle,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                NexioText(
                                    text = entry.date,
                                    style = NexioTheme.textStyles.footnote1,
                                    fontSize = 14.sp,
                                    color = scheme.onSurfaceVariantActions,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = NexioIcons.ChevronForward,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .graphicsLayer { rotationZ = rotation },
                                    tint = scheme.onSurfaceVariantActions,
                                )
                            }
                            CardExpand(visible = expandedStates[index]) {
                                Column(
                                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
                                ) {
                                    entry.changes.forEach { change ->
                                        Row(modifier = Modifier.padding(bottom = 2.dp)) {
                                            NexioText(
                                                text = "• ",
                                                style = NexioTheme.textStyles.footnote1,
                                                fontSize = 14.sp,
                                                lineHeight = 22.sp,
                                                color = scheme.onSurfaceVariantActions,
                                            )
                                            NexioText(
                                                text = change,
                                                style = NexioTheme.textStyles.footnote1,
                                                fontSize = 14.sp,
                                                lineHeight = 22.sp,
                                                color = scheme.onSurfaceVariantActions,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (index < LOCAL_CHANGELOG.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp))
                        }
                    }
                }
            }
        }
    }
}
