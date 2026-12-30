package com.youxu.todo.ui.sheets

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.platform.isRenderEffectSupported
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.ui.theme.AppGlass
import com.youxu.todo.ui.theme.appContentBackdrop
import com.youxu.todo.ui.theme.appGlassSurface
import com.youxu.todo.ui.theme.appTextBlur

/**
 * 新建 / 编辑页自定义底部抽屉容器（原理复刻参考软件，而非照搬其代码）：
 *
 * 1. 键盘同步：不再依赖 NexioUI BlurBottomSheet 内部「先测自然高度、再由高度弹簧追 IME padding」的链路，
 *    而是像参考软件一样在测量阶段直接读取 `WindowInsets.ime` 的实时高度，把抽屉底边直接放在键盘上沿
 *    （`place(y = parentHeight - imeBottom - sheetHeight)`）。键盘每一帧抬起多少，抽屉就同步抬高多少，
 *    不会出现键盘先出现、抽屉过一会儿才被抬高的延迟。
 * 2. 高度：抽屉按内容自适应高度，最大不超过键盘 / 状态栏之间的可用区域；二级长表单在可用区域内滚动。
 * 3. 一级页面收回动画：参考软件用 200ms、`CubicBezier(0.4, 0, 0.2, 1)` 将面板向下收回并同步收紧内容；
 *    这里在关闭时用同一条 200ms 曲线驱动「面板下滑 + 底部锚点轻微缩小 + 轻微淡出」，背景遮罩同步淡出。
 * 4. 玻璃表面仍统一经 AppGlass / appGlassSurface（SoftGlass）绘制，内容采样层录「玻璃 + 表单内容」供顶栏玻璃按钮采样。
 */
@Composable
internal fun EditorSheetOverlay(
    show: Boolean,
    title: String,
    backdrop: GlassBackdrop,
    onDismissRequest: () -> Unit,
    startAction: @Composable () -> Unit,
    endAction: @Composable () -> Unit,
    contentRecordKey: Any?,
    contentMustRecord: () -> Boolean,
    titleBlurProgress: () -> Float = { 1f },
    onSheetContentBackdropCreated: (GlassBackdrop?) -> Unit,
    content: @Composable () -> Unit,
) {
    val currentTitleBlur by rememberUpdatedState(titleBlurProgress)
    val titleBlurring by remember { derivedStateOf { currentTitleBlur() < 0.999f } }
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val statusBarTop = WindowInsets.statusBars.getTop(density)
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    // 底部抽屉：顶部 36dp G2 连续圆角，底部平直贴合屏幕底边 / 键盘上沿（滑出屏幕时不露出底部圆角）
    val sheetShape = remember {
        ContinuousRoundedRectangle(
            topStart = 36.dp,
            topEnd = 36.dp,
            bottomEnd = 0.dp,
            bottomStart = 0.dp,
        )
    }
    val sheetBgColor = when {
        NexioTheme.isDynamicColor -> scheme.surfaceContainer
        isDark -> scheme.surfaceContainer
        else -> scheme.surface
    }
    // 与 BlurBottomSheet 一致的玻璃表面口径：开启材质时用半透明磨砂底膜透出 SoftGlass，关闭时用实色底
    val glassOn = NexioMaterial.glassEffectsEnabled() && isRenderEffectSupported()
    val sheetSurfaceColor = if (glassOn) {
        sheetBgColor.copy(alpha = if (isDark) 0.80f else 0.78f)
    } else {
        sheetBgColor
    }

    val progress = remember { Animatable(0f) }
    var rendered by remember { mutableStateOf(show) }
    LaunchedEffect(show) {
        if (show) {
            rendered = true
            // 展开沿用 BlurBottomSheet 同款弹簧（damping 0.82 / stiffness 220）
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 220f,
                    visibilityThreshold = 0.001f,
                ),
            )
        } else if (rendered) {
            // 一级页面收回：参考软件同款 200ms 缓动 CubicBezier(0.4, 0, 0.2, 1)
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 200,
                    easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f),
                ),
            )
            rendered = false
        }
    }
    if (!rendered) return

    // 与页面采样层保持同一半分辨率口径，降低新建页首次弹出时的整层录制开销
    val sheetBackdrop = AppGlass.rememberContentBackdrop(recordScale = AppGlass.CONTENT_RECORD_SCALE)
    LaunchedEffect(sheetBackdrop) { onSheetContentBackdropCreated(sheetBackdrop) }
    var sheetHeightPx by remember { mutableIntStateOf(0) }

    Box(modifier = Modifier.fillMaxSize()) {
        // 背景遮罩：透明度跟随展开进度（绘制期读取 Animatable，不逐帧重组）
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.2f))
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onDismissRequest() })
                },
        )

        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { sheetHeightPx = it.height }
                        .graphicsLayer {
                            if (sheetHeightPx <= 0) {
                                // 首帧高度尚未测量完成：先隐藏，避免抽屉在终态位置闪现一帧
                                alpha = 0f
                            } else {
                                val p = progress.value.coerceIn(0f, 1f)
                                // 面板从底边下方滑入；关闭时沿同一路径收回，同时底部锚点轻微缩小并淡出
                                translationY = sheetHeightPx * (1f - p)
                                val scale = 0.90f + 0.10f * p
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0.5f, 1f)
                                alpha = 0.72f + 0.28f * p
                            }
                        }
                        .clip(sheetShape)
                        // 消费抽屉空白处的点击，避免穿透到遮罩触发关闭
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = {})
                        },
                ) {
                    // 采样层：录「玻璃表面 + 表单内容」，供标题栏玻璃按钮采样（按钮必须在层外）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .appContentBackdrop(
                                backdrop = sheetBackdrop,
                                recordKey = contentRecordKey,
                                mustRecord = contentMustRecord,
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .appGlassSurface(
                                    backdrop = backdrop,
                                    shape = sheetShape,
                                    containerColor = sheetSurfaceColor,
                                    // 显式传入抽屉顶部 G2 圆角：SoftGlass 默认取短边一半会把玻璃渲染成椭圆
                                    cornerRadius = 36.dp,
                                ),
                        )
                        content()
                    }

                    // 标题栏：与 NexioUI BlurBottomSheetHeader 相同的 76dp 高度与左右对称按钮位置
                    CompositionLocalProvider(LocalSheetContentBackdrop provides sheetBackdrop) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(76.dp),
                        ) {
                            NexioText(
                                text = title,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .then(if (titleBlurring) Modifier.appTextBlur { currentTitleBlur() } else Modifier),
                                fontSize = NexioTheme.textStyles.title4.fontSize,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                color = scheme.onSurface,
                            )
                            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                                startAction()
                            }
                            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                                endAction()
                            }
                        }
                    }
                    // 顶部拖拽把手（视觉延续 NexioUI BlurBottomSheet）
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .width(45.dp)
                            .height(4.dp)
                            .continuousBackground(scheme.onSurfaceVariantSummary.copy(alpha = 0.2f), 2.dp),
                    )
                }
            },
        ) { measurables, constraints ->
            // 测量阶段直接读 IME 实时高度：键盘与抽屉逐帧同步，无延迟
            val imeBottom = imeInsets.getBottom(density)
            val topInset = statusBarTop + with(density) { 5.dp.roundToPx() }
            val maxSheetHeight = (constraints.maxHeight - imeBottom - topInset).coerceAtLeast(0)
            val placeable = measurables.first().measure(
                Constraints(
                    minWidth = constraints.maxWidth,
                    maxWidth = constraints.maxWidth,
                    minHeight = 0,
                    maxHeight = maxSheetHeight,
                )
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                // 抽屉底边始终贴在键盘上沿（键盘收起时即屏幕底边）
                placeable.place(0, constraints.maxHeight - imeBottom - placeable.height)
            }
        }
    }
}
