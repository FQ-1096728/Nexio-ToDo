package com.youxu.todo.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Background
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.icon.extended.Tune
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousBorder
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.AppData
import com.youxu.todo.data.ThemeMode
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.diag.CrashDiagnostics
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.components.SectionHeader
import com.youxu.todo.ui.theme.AppDarkColorScheme
import com.youxu.todo.ui.theme.AppLightColorScheme
import com.youxu.todo.ui.theme.materialLevelKeys
import com.youxu.todo.ui.theme.materialLevelLabels
import com.youxu.todo.ui.theme.materialLevelOf
import com.youxu.todo.ui.theme.materialLevelSummary

/**
 * 应用个性化二级页：
 * - 主题模式：上方两个方框分别预览浅色 / 深色外观，点击方框直接选择对应模式；下方是「跟随系统」开关；
 * - 玻璃材质：沿用 NexioUI SegmentedControl 选择柔光 / 液态 / 磨砂 / 关闭。
 */
@Composable
internal fun PersonalizationSettingsPage(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    baseBackdrop: GlassBackdrop,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val settings = data.settings
    val listState = rememberLazyListState()
    val systemDark = isSystemInDarkTheme()
    val followSystem = settings.themeMode == ThemeMode.SYSTEM
    val activeManual = when {
        !followSystem -> settings.themeMode
        systemDark -> ThemeMode.DARK
        else -> ThemeMode.LIGHT
    }
    // 两个预览方框的选中态：跟随系统时高亮当前系统实际生效的外观
    val lightSelected = if (followSystem) !systemDark else activeManual == ThemeMode.LIGHT
    val darkSelected = if (followSystem) systemDark else activeManual == ThemeMode.DARK

    fun applyTheme(mode: ThemeMode) {
        val current = repository.data.value.settings
        if (mode == current.themeMode) return
        FeatureLogRecorder.log("主题模式切换为：${mode.label}")
        repository.updateSettings(current.copy(themeMode = mode))
    }

    SettingsPageScaffold(
        title = "应用个性化",
        backdrop = backdrop,
        onBack = onBack,
    ) { padding, behavior, layoutDirection ->
        SettingsPageLayer(
            backdrop = backdrop,
            recordKey = listOf("settings-personalization", data, NexioTheme.isDark, systemDark),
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
            item(key = "theme-header") {
                SectionHeader(
                    title = "主题模式",
                    summary = "浅色模式使用纯白背景，深色模式使用纯黑背景；点击下方方框选择外观，设置立即生效并自动保存",
                )
            }
            item(key = "theme-card") {
                SettingsCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ThemePreviewCard(
                                modifier = Modifier.weight(1f),
                                dark = false,
                                selected = lightSelected,
                                label = "浅色",
                                onClick = { applyTheme(ThemeMode.LIGHT) },
                            )
                            ThemePreviewCard(
                                modifier = Modifier.weight(1f),
                                dark = true,
                                selected = darkSelected,
                                label = "深色",
                                onClick = { applyTheme(ThemeMode.DARK) },
                            )
                        }
                        NexioText(
                            text = "点击方框即可切换为对应的手动外观；当前：${settings.themeMode.label}" +
                                if (followSystem) "（系统当前为${if (systemDark) "深色" else "浅色"}）" else "",
                            style = NexioTheme.textStyles.footnote1,
                            color = scheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 10.dp, start = 2.dp),
                        )
                    }
                    SettingsDivider()
                    SwitchPreference(
                        checked = followSystem,
                        onCheckedChange = { follow ->
                            if (follow) applyTheme(ThemeMode.SYSTEM) else applyTheme(activeManual)
                        },
                        title = "跟随系统",
                        summary = if (followSystem) {
                            "已开启：应用外观随系统浅色 / 深色模式自动切换"
                        } else {
                            "已关闭：应用固定为${activeManual.label}外观，开启后随系统自动切换"
                        },
                        startAction = { SettingIcon(NexioIcons.Background, scheme.primary) },
                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }

            item(key = "glass-header") {
                SectionHeader(
                    title = "玻璃材质",
                    summary = "控制顶栏按钮、底栏、分段控件与弹层的玻璃采样效果；玻璃材质导致闪退时下次启动会自动切回「关闭」",
                )
            }
            item(key = "glass-card") {
                SettingsCard {
                    BasicComponent(
                        title = "玻璃材质",
                        summary = materialLevelSummary(settings.materialLevel),
                        startAction = { SettingIcon(NexioIcons.Tune, scheme.primary) },
                        insideMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
                        bottomAction = {
                            SegmentedControl(
                                options = materialLevelLabels,
                                selectedIndex = materialLevelKeys.indexOf(settings.materialLevel).coerceAtLeast(0),
                                onSelect = { index ->
                                    val key = materialLevelKeys.getOrElse(index) { "none" }
                                    NexioMaterial.level = materialLevelOf(key)
                                    CrashDiagnostics.noteMaterialSelected(context, key)
                                    FeatureLogRecorder.log("玻璃材质切换为：${materialLevelLabels.getOrElse(index) { key }}")
                                    repository.updateSettings(repository.data.value.settings.copy(materialLevel = key))
                                    toast(context, "玻璃材质已切换为「${materialLevelLabels.getOrElse(index) { key }}」")
                                },
                                backdrop = baseBackdrop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                            )
                        },
                    )
                }
            }

            item(key = "footer") {
                NexioText(
                    text = "主题与玻璃材质仅保存在本机，不会上传到任何服务器",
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
    }
}

/**
 * 主题模式预览方框：在局部 [NexioTheme] 中用真实语义色画一张迷你界面卡片。
 * 浅色预览使用纯白背景，深色预览使用纯黑背景；点击整个方框选择该模式。
 */
@Composable
private fun ThemePreviewCard(
    dark: Boolean,
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outerScheme = NexioTheme.colorScheme
    val previewScheme = if (dark) AppDarkColorScheme else AppLightColorScheme
    val borderColor = if (selected) outerScheme.primary else outerScheme.dividerLine
    val borderWidth: Dp = if (selected) 2.dp else 1.dp
    Box(
        modifier = modifier
            .height(160.dp)
            .continuousBackground(previewScheme.background, 18.dp)
            .continuousClip(18.dp)
            .continuousBorder(width = borderWidth, color = borderColor, cornerRadius = 18.dp)
            .clickable(role = Role.Button, onClickLabel = "选择${label}模式", onClick = onClick),
    ) {
        NexioTheme(isDark = dark, colorScheme = previewScheme) {
            val previewColors = NexioTheme.colorScheme
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NexioText(
                        text = label,
                        style = NexioTheme.textStyles.title3,
                        color = previewColors.onBackground,
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .continuousBackground(previewColors.primary.copy(alpha = 0.16f), 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .continuousBackground(previewColors.primary, 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                PreviewListRow(accent = true)
                Spacer(Modifier.height(6.dp))
                PreviewListRow(accent = false)
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NexioText(
                        text = if (dark) "纯黑背景" else "纯白背景",
                        style = NexioTheme.textStyles.footnote2,
                        color = previewColors.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.weight(1f))
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .continuousBackground(previewColors.primary, 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = NexioIcons.Ok,
                                contentDescription = "已选择",
                                tint = previewColors.onPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 预览方框中的迷你列表卡片（非文本占位条使用当前预览主题的语义色）。 */
@Composable
private fun PreviewListRow(accent: Boolean) {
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
