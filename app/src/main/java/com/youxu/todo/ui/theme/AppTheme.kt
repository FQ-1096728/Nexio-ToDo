package com.youxu.todo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.youxu.todo.data.ThemeMode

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

/**
 * 今日页总结卡片渐变：浅色「上白下蓝」、深色「上黑下蓝」。
 * 两端颜色均由当前主题语义色派生（背景色 + 主色），不写死色值。
 */
@Composable
fun todayHeroBrush(): Brush {
    val scheme = NexioTheme.colorScheme
    val top = scheme.background
    val bottom = lerp(
        scheme.background,
        scheme.primary,
        if (NexioTheme.isDark) 0.42f else 0.24f,
    )
    return Brush.verticalGradient(listOf(top, bottom))
}
