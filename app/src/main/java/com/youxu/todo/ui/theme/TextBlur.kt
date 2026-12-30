package com.youxu.todo.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.cardexpand.CardExpandDefaults
import com.haooz.softglass.platform.isRenderEffectSupported

/**
 * 文本 / 内容模糊：复用 NexioUI [CardExpandDefaults] 的 BlurEffect 参数与渲染能力检测。
 * [progress] 为 1f 时清晰、0f 时达到最大模糊（12dp）；只在绘制期读取进度，不触发逐帧重组。
 *
 * 注意：调用方应仅在过渡期间挂上本 Modifier（避免稳定态把整块内容罩进离屏 layer）。
 */
fun Modifier.appTextBlur(progress: () -> Float): Modifier = this.graphicsLayer {
    val p = progress().coerceIn(0f, 1f)
    val blurPx = CardExpandDefaults.BlurDp.dp.toPx() * (1f - p)
    renderEffect = if (blurPx > 0.01f && isRenderEffectSupported()) {
        BlurEffect(blurPx, blurPx, TileMode.Decal)
    } else {
        null
    }
}
