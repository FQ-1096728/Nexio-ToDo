package com.youxu.todo.ui.screens

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousBorder
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.AppData
import com.youxu.todo.data.ThemeMode
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.data.hapticFeedbackEnabled
import com.youxu.todo.data.predictiveBackEnabled
import com.youxu.todo.diag.CrashDiagnostics
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.theme.AppDarkColorScheme
import com.youxu.todo.ui.theme.AppGlass
import com.youxu.todo.ui.theme.AppLightColorScheme
import com.youxu.todo.ui.theme.isMonetColorAvailable

/**
 * 应用个性化二级页（复刻 Nexio课程表 偏好设置页，剔除数据源 / 隐藏后台 / 显示天气）：
 * 1. 浅色 / 深色预览方框 + 自动切换深色模式 + 莫奈取色；
 * 2. 外观材质卡：应用材质效果（玻璃质感二级菜单：柔光玻璃 / 液态玻璃；清透磨砂；无材质）、
 *    渐进模糊样式（默认样式 / COUI 样式）、小米超级岛光效（CardExpand 展开）；
 * 3. 应用设置：主界面风格（默认模式 / 沉浸模式）、默认首页（今日 / 全部 / 日历）、
 *    预测性返回动画（Android 14+）、应用触感反馈。
 */
@Composable
internal fun PersonalizationSettingsPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val settings = data.settings
    val systemDark = isSystemInDarkTheme()
    val themeMode = settings.themeMode
    val effectiveDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        else -> systemDark
    }
    val monetAvailable = isMonetColorAvailable()
    val sdk = Build.VERSION.SDK_INT
    val softTierAvailable = sdk >= Build.VERSION_CODES.TIRAMISU
    val frostedAvailable = sdk >= Build.VERSION_CODES.S
    val materialLocked = !frostedAvailable
    val effectiveMaterialLevel = when {
        materialLocked -> "none"
        settings.materialLevel in listOf("soft", "liquid") && !softTierAvailable -> "frosted"
        settings.materialLevel in AppGlass.levelKeys -> settings.materialLevel
        else -> "soft"
    }

    fun update(transform: (com.youxu.todo.data.AppSettings) -> com.youxu.todo.data.AppSettings) {
        val current = repository.data.value.settings
        repository.updateSettings(transform(current))
    }

    fun selectThemeMode(mode: ThemeMode) {
        if (themeMode == mode) return
        FeatureLogRecorder.log("主题模式切换为：${mode.label}")
        update { it.copy(themeMode = mode) }
    }

    fun selectMaterial(key: String) {
        // 统一经 AppGlass（SoftGlass 渲染方案）切换材质档位
        AppGlass.applyLevel(key)
        CrashDiagnostics.noteMaterialSelected(context, key)
        FeatureLogRecorder.log("玻璃材质切换为：${AppGlass.labelOf(key)}")
        update { it.copy(materialLevel = key) }
    }

    fun selectProgressiveBlur(style: String) {
        if (settings.progressiveBlurStyle == style) return
        FeatureLogRecorder.log("渐进模糊样式切换为：${if (style == "default") "默认样式" else "COUI 样式"}")
        update { it.copy(progressiveBlurStyle = style) }
    }

    SettingsPageScaffold(
        title = "应用个性化",
        backdrop = backdrop,
        onBack = onBack,
    ) { padding, behavior, layoutDirection ->
        SettingsPageLayer(
            backdrop = backdrop,
            recordKey = listOf(
                "settings-personalization", data, systemDark,
                NexioTheme.isDark, NexioTheme.isDynamicColor,
            ),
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
                // ── 1. 主题选择：浅色 / 深色预览方框 + 自动切换深色模式 / 莫奈取色 ──
                item(key = "theme") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ThemeSelectionBox(
                                label = "浅色模式",
                                dark = false,
                                selected = !effectiveDark,
                                onClick = onClick@{
                                    // 自动模式下点了与当前系统一致的框，保持自动
                                    if (themeMode == ThemeMode.SYSTEM && !systemDark) return@onClick
                                    selectThemeMode(ThemeMode.LIGHT)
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
                                    selectThemeMode(ThemeMode.DARK)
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
                                    onCheckedChange = { on ->
                                        if (on) {
                                            selectThemeMode(ThemeMode.SYSTEM)
                                        } else {
                                            selectThemeMode(ThemeMode.LIGHT)
                                        }
                                    },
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
                                    onCheckedChange = { on ->
                                        FeatureLogRecorder.log(if (on) "开启莫奈取色" else "关闭莫奈取色")
                                        update { it.copy(monetColor = on) }
                                    },
                                )
                            }
                        }
                    }
                }

                // ── 2. 外观材质卡：材质效果 / 渐进模糊样式 / 小米超级岛光效 ──
                item(key = "material") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            val materialEntry = DropdownEntry(
                                items = if (materialLocked) {
                                    // 锁定态只留无材质一项，其余档位点不到
                                    listOf(
                                        DropdownItem(
                                            text = AppGlass.labelOf("none"),
                                            selected = true,
                                            onClick = { selectMaterial("none") },
                                        )
                                    )
                                } else {
                                    listOfNotNull(
                                        if (softTierAvailable) {
                                            DropdownItem(
                                                text = "玻璃质感",
                                                summary = when (effectiveMaterialLevel) {
                                                    "soft" -> AppGlass.labelOf("soft")
                                                    "liquid" -> AppGlass.labelOf("liquid")
                                                    else -> null
                                                },
                                                children = listOf("soft", "liquid").map { key ->
                                                    DropdownItem(
                                                        text = AppGlass.labelOf(key),
                                                        selected = effectiveMaterialLevel == key,
                                                        onClick = { selectMaterial(key) },
                                                    )
                                                },
                                            )
                                        } else {
                                            null
                                        },
                                        DropdownItem(
                                            text = AppGlass.labelOf("frosted"),
                                            selected = effectiveMaterialLevel == "frosted",
                                            onClick = { selectMaterial("frosted") },
                                        ),
                                        DropdownItem(
                                            text = AppGlass.labelOf("none"),
                                            selected = effectiveMaterialLevel == "none",
                                            onClick = { selectMaterial("none") },
                                        ),
                                    )
                                }
                            )
                            OptionDropdownMenu(
                                title = "应用材质效果",
                                summary = when {
                                    materialLocked -> "当前系统版本不支持其他效果"
                                    !softTierAvailable -> "当前系统版本仅支持清透磨砂"
                                    else -> null
                                },
                                entry = materialEntry,
                                collapseOnSelection = true,
                                liquidGlassBackdrop = backdrop,
                            )
                            val progressiveBlurEntry = DropdownEntry(
                                items = listOf(
                                    DropdownItem(
                                        text = "默认样式",
                                        selected = settings.progressiveBlurStyle == "default",
                                        onClick = { selectProgressiveBlur("default") },
                                    ),
                                    DropdownItem(
                                        text = "COUI 样式",
                                        selected = settings.progressiveBlurStyle == "coui",
                                        onClick = { selectProgressiveBlur("coui") },
                                    ),
                                )
                            )
                            OptionDropdownMenu(
                                title = "渐进模糊样式",
                                summary = if (effectiveMaterialLevel == "none") {
                                    "无材质档下不可用"
                                } else {
                                    null
                                },
                                enabled = effectiveMaterialLevel != "none",
                                entry = progressiveBlurEntry,
                                collapseOnSelection = true,
                                liquidGlassBackdrop = backdrop,
                            )
                            CardExpand(visible = true) {
                                SwitchPreference(
                                    title = "小米超级岛光效",
                                    summary = "在小米超级岛展开态显示流动光效",
                                    checked = settings.superIslandGlow,
                                    onCheckedChange = { on ->
                                        FeatureLogRecorder.log(if (on) "开启小米超级岛光效" else "关闭小米超级岛光效")
                                        update { it.copy(superIslandGlow = on) }
                                    },
                                )
                            }
                        }
                    }
                }

                // ── 3. 应用设置：主界面风格 / 默认首页 / 预测性返回 / 触感反馈 ──
                item(key = "app-settings") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SmallTitle(text = "应用设置")
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                val mainUiStyleEntry = DropdownEntry(
                                    items = listOf(
                                        DropdownItem(
                                            text = "默认模式",
                                            selected = settings.mainUiStyle == "default",
                                            onClick = {
                                                if (settings.mainUiStyle != "default") {
                                                    FeatureLogRecorder.log("主界面风格切换为：默认模式")
                                                    update { it.copy(mainUiStyle = "default") }
                                                }
                                            },
                                        ),
                                        DropdownItem(
                                            text = "沉浸模式",
                                            selected = settings.mainUiStyle == "immersive",
                                            onClick = {
                                                if (settings.mainUiStyle != "immersive") {
                                                    FeatureLogRecorder.log("主界面风格切换为：沉浸模式")
                                                    update { it.copy(mainUiStyle = "immersive") }
                                                }
                                            },
                                        ),
                                    )
                                )
                                OptionDropdownMenu(
                                    title = "主界面风格",
                                    summary = "沉浸模式隐藏底部导航",
                                    entry = mainUiStyleEntry,
                                    collapseOnSelection = true,
                                    liquidGlassBackdrop = backdrop,
                                )
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                val homepageEntry = DropdownEntry(
                                    items = listOf(
                                        DropdownItem(
                                            text = "今日",
                                            selected = settings.defaultHomepage == "today",
                                            onClick = {
                                                if (settings.defaultHomepage != "today") {
                                                    FeatureLogRecorder.log("默认首页切换为：今日")
                                                    update { it.copy(defaultHomepage = "today") }
                                                }
                                            },
                                        ),
                                        DropdownItem(
                                            text = "全部",
                                            selected = settings.defaultHomepage == "all",
                                            onClick = {
                                                if (settings.defaultHomepage != "all") {
                                                    FeatureLogRecorder.log("默认首页切换为：全部")
                                                    update { it.copy(defaultHomepage = "all") }
                                                }
                                            },
                                        ),
                                        DropdownItem(
                                            text = "日历",
                                            selected = settings.defaultHomepage == "calendar",
                                            onClick = {
                                                if (settings.defaultHomepage != "calendar") {
                                                    FeatureLogRecorder.log("默认首页切换为：日历")
                                                    update { it.copy(defaultHomepage = "calendar") }
                                                }
                                            },
                                        ),
                                    )
                                )
                                OptionDropdownMenu(
                                    title = "默认首页",
                                    summary = "首次启动时默认显示的页面",
                                    entry = homepageEntry,
                                    collapseOnSelection = true,
                                    liquidGlassBackdrop = backdrop,
                                )
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                    SwitchPreference(
                                        title = "预测性返回动画",
                                        summary = "返回进度实时跟随手指的动画",
                                        checked = settings.predictiveBackEnabled,
                                        onCheckedChange = { on ->
                                            FeatureLogRecorder.log(if (on) "开启预测性返回动画" else "关闭预测性返回动画")
                                            update { it.copy(predictiveBack = on) }
                                        },
                                    )
                                }
                                SwitchPreference(
                                    title = "应用触感反馈",
                                    summary = "点击、滑动、底栏切换等操作的震动反馈",
                                    checked = settings.hapticFeedbackEnabled,
                                    onCheckedChange = { on ->
                                        FeatureLogRecorder.log(if (on) "开启应用触感反馈" else "关闭应用触感反馈")
                                        update { it.copy(hapticFeedback = on) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 深浅色选择框：方框内预览对应主题的迷你界面，选中态外圈绘制主色 G2 连续圆角描边。 */
@Composable
internal fun ThemeSelectionBox(
    label: String,
    dark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outerScheme = NexioTheme.colorScheme
    val previewScheme = if (dark) AppDarkColorScheme else AppLightColorScheme
    Column(
        modifier = modifier
            .continuousClip(26.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 选中态：沿图片外圈空出 6dp，绘制一圈主色描边（G2 超椭圆圆角）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .continuousBorder(
                    width = 3.dp,
                    color = if (selected) outerScheme.primary else outerScheme.primary.copy(alpha = 0f),
                    cornerRadius = 26.dp,
                )
                .padding(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .continuousClip(20.dp)
                    .continuousBackground(previewScheme.background, 20.dp),
            ) {
                NexioTheme(isDark = dark, colorScheme = previewScheme) {
                    val colors = NexioTheme.colorScheme
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NexioText(
                                text = label.removeSuffix("模式"),
                                style = NexioTheme.textStyles.title3,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onBackground,
                            )
                            Spacer(Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .continuousBackground(colors.primary.copy(alpha = 0.16f), 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(7.dp)
                                        .continuousBackground(colors.primary, 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        ThemePreviewRow(accent = true)
                        Spacer(Modifier.height(6.dp))
                        ThemePreviewRow(accent = false)
                        Spacer(Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NexioText(
                                text = if (dark) "纯黑" else "纯白",
                                style = NexioTheme.textStyles.footnote2,
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.weight(1f))
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .continuousBackground(colors.primary, 9.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body1,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected) outerScheme.primary else outerScheme.onSurfaceSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** 主题预览方框中的迷你列表卡片。 */
@Composable
private fun ThemePreviewRow(accent: Boolean) {
    val colors = NexioTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .continuousBackground(colors.surfaceContainer, 10.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .continuousBackground(
                    if (accent) colors.primary else colors.onSurfaceVariantSummary.copy(alpha = 0.5f),
                    4.dp,
                ),
        )
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .height(5.dp)
                    .continuousBackground(colors.onSurface.copy(alpha = 0.72f), 2.5.dp),
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(4.dp)
                    .continuousBackground(colors.onSurfaceVariantSummary.copy(alpha = 0.5f), 2.dp),
            )
        }
    }
}
