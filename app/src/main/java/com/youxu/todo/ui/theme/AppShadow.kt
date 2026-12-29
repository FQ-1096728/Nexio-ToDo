package com.youxu.todo.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle

/**
 * 浅色模式下的统一柔和阴影；深色模式保持无阴影，避免黑底上出现脏边。
 * 形状统一使用 G2 连续圆角，与卡片自身裁切轮廓保持一致。
 */
@Composable
fun Modifier.appShadow(
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 6.dp,
): Modifier {
    if (NexioTheme.isDark) return this
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    return this.shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.10f),
        spotColor = Color.Black.copy(alpha = 0.16f),
    )
}
