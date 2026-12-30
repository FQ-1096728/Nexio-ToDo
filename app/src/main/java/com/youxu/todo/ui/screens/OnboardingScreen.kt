package com.youxu.todo.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haooz.nexioui.background.BgEffectBackground
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.CloudFill
import com.haooz.nexioui.icon.extended.Download
import com.haooz.nexioui.icon.extended.Months
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Update
import com.haooz.nexioui.icon.extended.Weeks
import com.haooz.nexioui.navigationback.NavigationBackHandlerFor
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.data.AppData
import com.youxu.todo.data.AppSettings
import com.youxu.todo.data.ThemeMode
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.data.UpdateInstaller
import com.youxu.todo.data.hapticFeedbackEnabled
import com.youxu.todo.diag.CrashDiagnostics
import com.youxu.todo.ui.components.OptionChoiceButton
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.reminder.ReminderNotifications
import com.youxu.todo.reminder.ReminderScheduler
import com.youxu.todo.ui.theme.AppGlass
import com.youxu.todo.ui.theme.AppMotion
import com.youxu.todo.ui.theme.appShadow
import com.youxu.todo.ui.theme.isMonetColorAvailable

/**
 * 首次启动引导：
 * - 背景使用 NexioUI 流光背景 [BgEffectBackground]（NexioUI 0.2.2 未提供引导页预设组件）；
 * - 第一步：欢迎界面 + 极简功能介绍；
 * - 第二步：个性化设置（主题、莫奈取色、材质效果、主界面风格、默认首页、触感反馈）；
 * - 第三步：软件所需权限申请（通知 / 日历 / 安装未知应用 / 旧版存储）。
 */
@Composable
internal fun OnboardingScreen(
    data: AppData,
    repository: TodoRepository,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings = data.settings
    val systemDark = isSystemInDarkTheme()
    val monetAvailable = isMonetColorAvailable()
    var step by rememberSaveable { mutableIntStateOf(0) }

    fun update(transform: (AppSettings) -> AppSettings) {
        val latest = repository.data.value.settings
        repository.updateSettings(transform(latest))
    }

    fun selectThemeMode(mode: ThemeMode) {
        if (settings.themeMode == mode) return
        FeatureLogRecorder.log("引导页主题模式切换为：${mode.label}")
        update { it.copy(themeMode = mode) }
    }

    fun selectMaterial(key: String) {
        // 统一经 AppGlass（SoftGlass 渲染方案）切换材质档位
        AppGlass.applyLevel(key)
        CrashDiagnostics.noteMaterialSelected(context, key)
        FeatureLogRecorder.log("引导页玻璃材质切换为：${AppGlass.labelOf(key)}")
        update { it.copy(materialLevel = key) }
    }

    val legacyStorage = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
    var notificationGranted by remember {
        mutableStateOf(ReminderNotifications.hasNotificationPermission(context))
    }
    var calendarGranted by remember {
        mutableStateOf(ReminderScheduler.hasCalendarPermission(context))
    }
    var installGranted by remember {
        mutableStateOf(UpdateInstaller.canInstallPackages(context))
    }
    var storageGranted by remember {
        mutableStateOf(!legacyStorage || hasLegacyStoragePermission(context))
    }

    fun refreshPermissions() {
        notificationGranted = ReminderNotifications.hasNotificationPermission(context)
        calendarGranted = ReminderScheduler.hasCalendarPermission(context)
        installGranted = UpdateInstaller.canInstallPackages(context)
        storageGranted = !legacyStorage || hasLegacyStoragePermission(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshPermissions()
    }

    var askedNotificationOnce by rememberSaveable { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationGranted = granted || ReminderNotifications.hasNotificationPermission(context)
    }

    var askedCalendarOnce by rememberSaveable { mutableStateOf(false) }
    val calendarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        calendarGranted = ReminderScheduler.hasCalendarPermission(context) ||
            (result[Manifest.permission.READ_CALENDAR] == true &&
                result[Manifest.permission.WRITE_CALENDAR] == true)
    }

    var askedStorageOnce by rememberSaveable { mutableStateOf(false) }
    val storageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        storageGranted = granted || hasLegacyStoragePermission(context)
    }

    fun requestNotification() {
        if (ReminderNotifications.hasNotificationPermission(context)) {
            notificationGranted = true
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedNotificationOnce) {
            askedNotificationOnce = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openOnboardingNotificationSettings(context)
        }
    }

    fun requestCalendar() {
        if (ReminderScheduler.hasCalendarPermission(context)) {
            calendarGranted = true
        } else if (!askedCalendarOnce) {
            askedCalendarOnce = true
            calendarLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR,
                )
            )
        } else {
            openOnboardingAppSettings(context)
        }
    }

    fun requestInstall() {
        if (UpdateInstaller.canInstallPackages(context)) {
            installGranted = true
        } else {
            UpdateInstaller.openInstallPermissionSettings(context)
        }
    }

    fun requestStorage() {
        if (!legacyStorage || hasLegacyStoragePermission(context)) {
            storageGranted = true
        } else if (!askedStorageOnce) {
            askedStorageOnce = true
            storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            openOnboardingAppSettings(context)
        }
    }

    NavigationBackHandlerFor(
        enabled = step > 0,
        onBackCompleted = { step = (step - 1).coerceAtLeast(0) },
        onBackCancelled = {},
    )

    BgEffectBackground(
        dynamicBackground = true,
        isDark = NexioTheme.isDark,
        isFullSize = true,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                OnboardingStepIndicator(
                    step = step,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Spacer(Modifier.height(18.dp))
                Crossfade(
                    targetState = step,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    animationSpec = AppMotion.enter<Float>(),
                    label = "onboardingStep",
                ) { current ->
                    when (current) {
                        0 -> WelcomePage(onNext = { step = 1 })
                        1 -> PersonalizationPage(
                            settings = settings,
                            systemDark = systemDark,
                            monetAvailable = monetAvailable,
                            onSelectThemeMode = ::selectThemeMode,
                            onToggleAutoTheme = { on ->
                                selectThemeMode(if (on) ThemeMode.SYSTEM else ThemeMode.LIGHT)
                            },
                            onToggleMonet = { on ->
                                FeatureLogRecorder.log(if (on) "引导页开启莫奈取色" else "引导页关闭莫奈取色")
                                update { it.copy(monetColor = on) }
                            },
                            onSelectMaterial = ::selectMaterial,
                            onSelectMainUiStyle = { style ->
                                if (settings.mainUiStyle != style) {
                                    FeatureLogRecorder.log(
                                        "引导页主界面风格切换为：${if (style == "immersive") "沉浸模式" else "默认模式"}"
                                    )
                                    update { it.copy(mainUiStyle = style) }
                                }
                            },
                            onSelectHomepage = { page ->
                                if (settings.defaultHomepage != page) {
                                    val label = when (page) {
                                        "all" -> "全部"
                                        "calendar" -> "日历"
                                        else -> "今日"
                                    }
                                    FeatureLogRecorder.log("引导页默认首页切换为：$label")
                                    update { it.copy(defaultHomepage = page) }
                                }
                            },
                            onToggleHaptic = { on ->
                                FeatureLogRecorder.log(if (on) "引导页开启应用触感反馈" else "引导页关闭应用触感反馈")
                                update { it.copy(hapticFeedback = on) }
                            },
                            onBack = { step = 0 },
                            onNext = { step = 2 },
                        )
                        else -> PermissionPage(
                            notificationGranted = notificationGranted,
                            calendarGranted = calendarGranted,
                            installGranted = installGranted,
                            showLegacyStorage = legacyStorage,
                            storageGranted = storageGranted,
                            onRequestNotification = ::requestNotification,
                            onRequestCalendar = ::requestCalendar,
                            onRequestInstall = ::requestInstall,
                            onRequestStorage = ::requestStorage,
                            onBack = { step = 1 },
                            onFinish = onFinish,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingStepIndicator(
    step: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val active = index == step
            Box(
                modifier = Modifier
                    .size(width = if (active) 22.dp else 8.dp, height = 8.dp)
                    .continuousBackground(
                        color = if (active) scheme.primary else scheme.onSurface.copy(alpha = 0.18f),
                        cornerRadius = 4.dp,
                    ),
            )
        }
    }
}

@Composable
private fun WelcomePage(
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(20.dp))
            AppIconBadge(size = 92.dp, corner = 24.dp, iconPadding = 10.dp)
            Spacer(Modifier.height(18.dp))
            NexioText(
                text = "Nexio待办",
                style = NexioTheme.textStyles.title1,
                fontWeight = FontWeight.Bold,
                color = scheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            NexioText(
                text = "把今天，安排得刚刚好",
                style = NexioTheme.textStyles.body1,
                color = scheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(24.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .appShadow(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OnboardingFeatureRow(
                        icon = NexioIcons.Tasks,
                        title = "任务与目标",
                        summary = "待办、长期目标与优先级",
                    )
                    OnboardingFeatureRow(
                        icon = NexioIcons.Alarm,
                        title = "到点提醒",
                        summary = "任务截止与习惯打卡提醒",
                    )
                    OnboardingFeatureRow(
                        icon = NexioIcons.Weeks,
                        title = "日历与打卡",
                        summary = "日历视图与习惯连续记录",
                    )
                    OnboardingFeatureRow(
                        icon = NexioIcons.CloudFill,
                        title = "备份同步",
                        summary = "本地备份与 WebDAV 云同步",
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OnboardingBottomButtons(
            primaryText = "下一步",
            onPrimary = onNext,
        )
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    summary: String,
) {
    val scheme = NexioTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .continuousBackground(scheme.primary.copy(alpha = 0.14f), 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.headline2,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
            )
            NexioText(
                text = summary,
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PersonalizationPage(
    settings: AppSettings,
    systemDark: Boolean,
    monetAvailable: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleAutoTheme: (Boolean) -> Unit,
    onToggleMonet: (Boolean) -> Unit,
    onSelectMaterial: (String) -> Unit,
    onSelectMainUiStyle: (String) -> Unit,
    onSelectHomepage: (String) -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val themeMode = settings.themeMode
    val effectiveDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        else -> systemDark
    }
    val sdk = Build.VERSION.SDK_INT
    val softTierAvailable = sdk >= Build.VERSION_CODES.TIRAMISU
    val frostedAvailable = sdk >= Build.VERSION_CODES.S
    val effectiveMaterialLevel = when {
        !frostedAvailable -> "none"
        settings.materialLevel in listOf("soft", "liquid") && !softTierAvailable -> "frosted"
        settings.materialLevel in AppGlass.levelKeys -> settings.materialLevel
        else -> "soft"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            NexioText(
                text = "个性化设置",
                style = NexioTheme.textStyles.title2,
                fontWeight = FontWeight.Bold,
                color = scheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            NexioText(
                text = "选择喜欢的主题、材质与使用偏好，之后可在设置中更改",
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(8.dp))

            // 主题模式：浅色 / 深色预览方框 + 自动切换深色模式 / 莫奈取色
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ThemeSelectionBox(
                    label = "浅色模式",
                    dark = false,
                    selected = !effectiveDark,
                    onClick = onClick@{
                        // 自动模式下点了与当前系统一致的框，保持自动
                        if (themeMode == ThemeMode.SYSTEM && !systemDark) return@onClick
                        onSelectThemeMode(ThemeMode.LIGHT)
                    },
                    modifier = Modifier.weight(1f),
                )
                ThemeSelectionBox(
                    label = "深色模式",
                    dark = true,
                    selected = effectiveDark,
                    onClick = onClick@{
                        // 自动模式下点了与当前系统一致的框，保持自动
                        if (themeMode == ThemeMode.SYSTEM && systemDark) return@onClick
                        onSelectThemeMode(ThemeMode.DARK)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(0.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        title = "自动切换深色模式",
                        checked = themeMode == ThemeMode.SYSTEM,
                        onCheckedChange = onToggleAutoTheme,
                    )
                    SwitchPreference(
                        title = "莫奈取色",
                        summary = if (monetAvailable) {
                            "跟随系统壁纸对应用进行配色"
                        } else {
                            "需要 Android 12 及以上版本"
                        },
                        checked = settings.monetColor && monetAvailable,
                        enabled = monetAvailable,
                        onCheckedChange = onToggleMonet,
                    )
                }
            }

            // 外观材质：玻璃质感档位（柔光 / 液态 / 清透磨砂 / 无材质）
            SmallTitle(text = "外观材质")
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(14.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionChoiceButton(
                            text = AppGlass.labelOf("soft"),
                            selected = effectiveMaterialLevel == "soft",
                            enabled = softTierAvailable,
                            onClick = { onSelectMaterial("soft") },
                            modifier = Modifier.weight(1f),
                        )
                        OptionChoiceButton(
                            text = AppGlass.labelOf("liquid"),
                            selected = effectiveMaterialLevel == "liquid",
                            enabled = softTierAvailable,
                            onClick = { onSelectMaterial("liquid") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionChoiceButton(
                            text = AppGlass.labelOf("frosted"),
                            selected = effectiveMaterialLevel == "frosted",
                            enabled = frostedAvailable,
                            onClick = { onSelectMaterial("frosted") },
                            modifier = Modifier.weight(1f),
                        )
                        OptionChoiceButton(
                            text = AppGlass.labelOf("none"),
                            selected = effectiveMaterialLevel == "none",
                            onClick = { onSelectMaterial("none") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    NexioText(
                        text = AppGlass.summary(effectiveMaterialLevel),
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }

            // 使用偏好：主界面风格 / 默认首页 / 应用触感反馈
            SmallTitle(text = "使用偏好")
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(0.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OnboardingChoiceRow(
                            label = "主界面风格",
                            options = listOf(
                                "default" to "默认模式",
                                "immersive" to "沉浸模式",
                            ),
                            selected = settings.mainUiStyle,
                            onSelect = onSelectMainUiStyle,
                        )
                        OnboardingChoiceRow(
                            label = "默认首页",
                            options = listOf(
                                "today" to "今日",
                                "all" to "全部",
                                "calendar" to "日历",
                            ),
                            selected = settings.defaultHomepage,
                            onSelect = onSelectHomepage,
                        )
                    }
                    SwitchPreference(
                        title = "应用触感反馈",
                        summary = "点击、滑动、底栏切换等操作的震动反馈",
                        checked = settings.hapticFeedbackEnabled,
                        onCheckedChange = onToggleHaptic,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OnboardingBottomButtons(
            primaryText = "下一步",
            onPrimary = onNext,
            onBack = onBack,
        )
    }
}

@Composable
private fun OnboardingChoiceRow(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            color = scheme.onSurfaceVariantSummary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, text) ->
                OptionChoiceButton(
                    text = text,
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PermissionPage(
    notificationGranted: Boolean,
    calendarGranted: Boolean,
    installGranted: Boolean,
    showLegacyStorage: Boolean,
    storageGranted: Boolean,
    onRequestNotification: () -> Unit,
    onRequestCalendar: () -> Unit,
    onRequestInstall: () -> Unit,
    onRequestStorage: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            NexioText(
                text = "权限申请",
                style = NexioTheme.textStyles.title2,
                fontWeight = FontWeight.Bold,
                color = scheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            NexioText(
                text = "用于提醒、日历同步与应用内更新",
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OnboardingPermissionRow(
                    icon = NexioIcons.Alarm,
                    title = "通知权限",
                    summary = "用于任务与打卡的到点提醒",
                    granted = notificationGranted,
                    onRequest = onRequestNotification,
                )
                OnboardingPermissionRow(
                    icon = NexioIcons.Months,
                    title = "日历权限",
                    summary = "用于将任务同步到系统日历",
                    granted = calendarGranted,
                    onRequest = onRequestCalendar,
                )
                OnboardingPermissionRow(
                    icon = NexioIcons.Update,
                    title = "安装未知应用",
                    summary = "用于在应用内下载并安装更新",
                    granted = installGranted,
                    onRequest = onRequestInstall,
                )
                if (showLegacyStorage) {
                    OnboardingPermissionRow(
                        icon = NexioIcons.Download,
                        title = "存储权限",
                        summary = "用于导出本地备份文件",
                        granted = storageGranted,
                        onRequest = onRequestStorage,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OnboardingBottomButtons(
            primaryText = "进入应用",
            onPrimary = onFinish,
            onBack = onBack,
        )
        Spacer(Modifier.height(8.dp))
        NexioText(
            text = "权限仅用于对应功能，可随时在系统设置中更改",
            style = NexioTheme.textStyles.footnote2,
            color = scheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun OnboardingPermissionRow(
    icon: ImageVector,
    title: String,
    summary: String,
    granted: Boolean,
    onRequest: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .continuousBackground(scheme.primary.copy(alpha = 0.14f), 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.headline2,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
                NexioText(
                    text = summary,
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (granted) {
                NexioText(
                    text = "已开启",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.primary,
                    maxLines = 1,
                )
            } else {
                Button(
                    onClick = onRequest,
                    minWidth = 56.dp,
                    minHeight = 34.dp,
                    cornerRadius = 17.dp,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    NexioText(
                        text = "开启",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingBottomButtons(
    primaryText: String,
    onPrimary: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Button(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                minHeight = 50.dp,
                cornerRadius = 16.dp,
                colors = ButtonDefaults.buttonColors(),
            ) {
                NexioText(
                    text = "上一步",
                    style = NexioTheme.textStyles.button,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSecondaryVariant,
                )
            }
        }
        OnboardingPrimaryButton(
            text = primaryText,
            onClick = onPrimary,
            modifier = if (onBack != null) Modifier.weight(1.6f) else Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun OnboardingPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier,
        minHeight = 50.dp,
        cornerRadius = 16.dp,
        colors = ButtonDefaults.buttonColorsPrimary(),
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.button,
            fontWeight = FontWeight.Medium,
            color = scheme.onPrimary,
        )
    }
}

private fun hasLegacyStoragePermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
        PackageManager.PERMISSION_GRANTED

private fun openOnboardingNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        openOnboardingAppSettings(context)
    }
}

private fun openOnboardingAppSettings(context: Context) {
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
