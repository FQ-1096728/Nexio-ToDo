package com.youxu.todo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.youxu.todo.data.ThemeMode

/** 设置页与 NexioMaterial 之间的材质档位映射（顺序固定，与 SegmentedControl 下标对应）。 */
val materialLevelKeys: List<String> = listOf("soft", "liquid", "frosted", "none")
val materialLevelLabels: List<String> = listOf("柔光", "液态", "磨砂", "关闭")

fun materialLevelOf(key: String): NexioMaterialLevel = when (key) {
    "liquid" -> NexioMaterialLevel.Liquid
    "frosted" -> NexioMaterialLevel.Frosted
    "soft" -> NexioMaterialLevel.Soft
    else -> NexioMaterialLevel.None
}

fun materialLevelSummary(key: String): String = when (key) {
    "soft" -> "柔光 · 完整折射与方向光"
    "liquid" -> "液态 · 折射流动、清透调色"
    "frosted" -> "磨砂 · 无折射与边光，更省性能"
    "none" -> "关闭 · 最省电、兼容性最好"
    else -> "关闭 · 最省电、兼容性最好"
}

/**
 * 应用配色：在 NexioUI 默认配色基础上只覆写背景色。
 * 浅色保持纯白（#FFFFFF），深色改为纯黑（#000000）；其余语义色仍沿用 NexioUI。
 */
val AppLightColorScheme = NexioLightColorScheme
val AppDarkColorScheme = NexioDarkColorScheme.copy(background = Color.Black)

@Composable
fun isAppDark(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/**
 * 全应用页面底色：只使用 NexioColorScheme 语义色，随主题自动切换的纯色背景。
 * 浅色为纯白（#FFFFFF），深色为纯黑（#000000），不使用渐变。
 */
@Composable
fun appBackgroundBrush(): Brush {
    return SolidColor(NexioTheme.colorScheme.background)
}
