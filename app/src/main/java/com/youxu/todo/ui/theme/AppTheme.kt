package com.youxu.todo.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.haooz.nexioui.theme.NexioColorScheme
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.youxu.todo.data.ThemeMode

/**
 * 应用配色：在 NexioUI 默认配色基础上只覆写背景色。
 * 浅色改为柔和灰白（#F5F5F5），深色改为纯黑（#000000）；其余语义色仍沿用 NexioUI。
 * 开启「莫奈取色」且系统为 Android 12+ 时，改为按系统壁纸生成的动态色板（与 Nexio课程表一致）。
 */
val AppLightColorScheme = NexioLightColorScheme.copy(background = Color(0xFFF5F5F5))
val AppDarkColorScheme = NexioDarkColorScheme.copy(background = Color.Black)

@Composable
fun isAppDark(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** 系统壁纸取色（Monet）仅 Android 12 及以上提供。 */
fun isMonetColorAvailable(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** 一处主题作用域解析出的配色（isDynamicColor 会下发给 NexioTheme）。 */
@Immutable
data class AppThemeColors(
    val isDark: Boolean,
    val isDynamicColor: Boolean,
    val colorScheme: NexioColorScheme,
)

/**
 * 解析全应用主题配色：
 * - 未开启莫奈取色：浅色 [AppLightColorScheme]（纯白背景）/ 深色 [AppDarkColorScheme]（纯黑背景）；
 * - 开启莫奈取色且 Android 12+：读取系统动态色板并映射为 [NexioColorScheme]。
 */
@Composable
fun rememberAppThemeColors(
    isDark: Boolean,
    monetEnabled: Boolean,
): AppThemeColors {
    val useMonet = monetEnabled && isMonetColorAvailable()
    val scheme = if (useMonet) {
        platformMonetMaterialColors(isDark).toNexioColorScheme(isDark)
    } else if (isDark) {
        AppDarkColorScheme
    } else {
        AppLightColorScheme
    }
    return remember(isDark, useMonet, scheme) {
        AppThemeColors(isDark = isDark, isDynamicColor = useMonet, colorScheme = scheme)
    }
}

@Composable
private fun platformMonetMaterialColors(dark: Boolean): ColorScheme {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        // 调用点已用 isMonetColorAvailable() 挡住，这里仅作编译兜底
        return if (dark) androidx.compose.material3.darkColorScheme() else androidx.compose.material3.lightColorScheme()
    }
    // 壁纸配色变化会更新系统 Configuration，因此需重新取色而非复用旧缓存
    val configuration = LocalConfiguration.current
    return remember(context, configuration, dark) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
}

/** 前景色叠在背景色上并返回不透明结果。 */
private fun opaqueOver(fg: Color, bg: Color): Color {
    val fa = fg.alpha
    val ba = bg.alpha
    val outA = fa + ba * (1f - fa)
    if (outA == 0f) return Color(0f, 0f, 0f, 0f)
    val r = (fg.red * fa + bg.red * ba * (1f - fa)) / outA
    val g = (fg.green * fa + bg.green * ba * (1f - fa)) / outA
    val b = (fg.blue * fa + bg.blue * ba * (1f - fa)) / outA
    return Color(r, g, b, outA)
}

private fun ensureOpaqueOver(fg: Color, bg: Color): Color =
    if (fg.alpha >= 1f) fg else opaqueOver(fg, bg).copy(alpha = 1f)

/** Material3 动态色板 → NexioColorScheme（与 Nexio课程表 的映射规则一致）。 */
private fun ColorScheme.toNexioColorScheme(isDark: Boolean): NexioColorScheme {
    val baseSurface = surface
    val onSurfaceSecondary = ensureOpaqueOver(onSurface.copy(alpha = 0.8f), baseSurface)
    val onSurfaceContainerHigh = ensureOpaqueOver(onSurface.copy(alpha = 0.8f), surfaceContainerHigh)
    val disabledSecondaryVariant = ensureOpaqueOver(surfaceContainerHigh.copy(alpha = 0.6f), baseSurface)
    return NexioColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        onSurfaceVariantSummary = onSurfaceVariant,
        onSurfaceVariantActions = onSurfaceVariant,
        outline = outline,
        // 分割线不跟随动态取色：统一 6% 黑 / 10% 白，与 NexioUI DividerDefaults 一致
        dividerLine = if (isDark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.06f),
        secondary = outlineVariant,
        onSecondary = outline,
        onSecondaryVariant = onSurface,
        disabledSecondaryVariant = disabledSecondaryVariant,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        secondaryVariant = surfaceContainerHigh,
        onSurfaceSecondary = onSurfaceSecondary,
        surfaceContainer = surfaceContainer,
        onSurfaceContainer = onSurface,
        onSurfaceContainerHigh = onSurfaceContainerHigh,
        onSurfaceContainerHighest = onSurface,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        error = error,
        disabledPrimarySlider = ensureOpaqueOver(primary.copy(alpha = 0.38f), baseSurface),
        disabledPrimaryButton = ensureOpaqueOver(primary.copy(alpha = 0.38f), baseSurface),
        disabledOnPrimaryButton = ensureOpaqueOver(
            onPrimary.copy(alpha = 0.6f),
            ensureOpaqueOver(primary.copy(alpha = 0.38f), baseSurface),
        ),
        disabledSecondary = ensureOpaqueOver(outlineVariant.copy(alpha = 0.5f), baseSurface),
        disabledOnPrimary = ensureOpaqueOver(
            onPrimary.copy(alpha = 0.38f),
            ensureOpaqueOver(primary.copy(alpha = 0.38f), baseSurface),
        ),
        disabledOnSurface = ensureOpaqueOver(onSurface.copy(alpha = 0.38f), baseSurface),
        disabledOnSecondaryVariant = ensureOpaqueOver(onSurface.copy(alpha = 0.38f), disabledSecondaryVariant),
        sliderBackground = ensureOpaqueOver(primary.copy(alpha = 0.2f), baseSurface),
        sliderKeyPoint = primary,
        sliderKeyPointForeground = surfaceContainerHigh,
    )
}

/**
 * 今日页总结卡片配色：
 * 浅色为纯白毛玻璃底 + 右上角橙色弥散圆；深色为纯黑底 + 月面图片 + 整卡深度毛玻璃蒙版。
 */
@Immutable
data class TodayDecorPalette(
    val cardBackground: Color,
    /** 装饰圆颜色（浅色橙色弥散圆）。 */
    val diffuseCircle: Color,
    /** 弥散圆圆心（相对卡片宽高的 0..1 比例）。 */
    val circleCenterX: Float,
    val circleCenterY: Float,
    /** 深色月球暗面：最深处阴影与压暗色。 */
    val lunarMaria: Color,
    /** 深色月球暗面：毛玻璃高光与亮边颜色。 */
    val lunarHighland: Color,
    /** 深色月球暗面：整卡磨砂着色基底。 */
    val lunarTint: Color,
)

/** 装饰色板集中定义在主题层，页面只读取该色板。 */
@Composable
fun todayDecorPalette(): TodayDecorPalette {
    val dark = NexioTheme.isDark
    return remember(dark) {
        if (dark) {
            TodayDecorPalette(
                cardBackground = Color(0xFF03050A),
                diffuseCircle = Color(0xFFC7D0DE),
                circleCenterX = 0.88f,
                circleCenterY = 0.86f,
                lunarMaria = Color(0xFF030408),
                lunarHighland = Color(0xFFFFFFFF),
                lunarTint = Color(0xFF090D17),
            )
        } else {
            TodayDecorPalette(
                cardBackground = Color.White,
                diffuseCircle = Color(0xFFFFBF52),
                circleCenterX = 0.86f,
                circleCenterY = 0.14f,
                lunarMaria = Color(0xFF000000),
                lunarHighland = Color(0xFFFFFFFF),
                lunarTint = Color(0xFFFFFFFF),
            )
        }
    }
}

/**
 * 全应用页面底色：只使用 NexioColorScheme 语义色，随主题自动切换的纯色背景。
 * 浅色为柔和灰白（#F5F5F5），深色为纯黑（#000000），不使用渐变。
 */
@Composable
fun appBackgroundBrush(): Brush {
    return SolidColor(NexioTheme.colorScheme.background)
}


