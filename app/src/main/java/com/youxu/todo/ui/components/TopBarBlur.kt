package com.youxu.todo.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.LocalUseFakeProgressiveBlur
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.softglass.backdrop.GlassBackdrop

/** 顶栏模糊带在「状态栏 + 顶栏高度」之外额外向下延伸的像素数。 */
private const val TopBarBlurExtraPx = 40

/**
 * 全应用顶栏模糊的唯一入口：所有页面（主界面三页签、设置页及全部二级 / 文档页）的顶栏都通过本组件
 * 调用 NexioUI 的 [ProgressiveBlurTopBar]（底层采样 SoftGlass 层，AGSL 渐进模糊 + 降噪；
 * API < 33 自动回退到 RenderEffect / 渐变遮罩；关闭玻璃材质时不采样，直接退化为无背景）。
 *
 * 约定（详见 AGENTS.md）：新增页面需要顶栏模糊时只需把顶栏内容包进 [BlurredTopBar]，不要另写模糊实现。
 * 采样层 [backdrop] 必须是当前页面内容层（顶栏本身位于采样层之外）。
 *
 * @param blurHeight 模糊背景高度（不含状态栏），默认与折叠顶栏同高 52dp；内容高于该值时外框仍按内容撑开，
 *                   大标题折叠后模糊区域正好覆盖顶栏行。
 */
@Composable
fun BlurredTopBar(
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    blurHeight: Dp = CollapsibleTopAppBarDefaults.CollapsedHeight,
    tintIntensity: Float = 0f,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!NexioMaterial.glassEffectsEnabled()) {
        // 关闭玻璃材质时无需采样，顶栏保持透明（不产生任何离屏录制 / 模糊开销）
        Box(modifier = modifier.fillMaxWidth()) {
            content()
        }
        return
    }
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // 只加长模糊带的绘制高度，不改顶栏内容与 Scaffold 的布局高度；40px 按当前屏幕密度换算成 dp
    val extraBlurHeight = with(LocalDensity.current) { TopBarBlurExtraPx.toDp() }
    TopBarBlurBand(
        backdrop = backdrop,
        modifier = modifier.fillMaxWidth(),
        height = statusBarHeight + blurHeight + extraBlurHeight,
        tintIntensity = tintIntensity,
        content = content,
    )
}

/**
 * 底层的渐进模糊带实现：全应用只有这里直接调用 NexioUI [ProgressiveBlurTopBar]。
 * 供 [BlurredTopBar] 与底部弹窗表单的顶部模糊带共用；调用方必须保证 [backdrop] 的录制子树不包含本组件。
 */
@Composable
fun TopBarBlurBand(
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    height: Dp = Dp.Unspecified,
    tintIntensity: Float = 0f,
    tintColor: Color = NexioTheme.colorScheme.surface,
    blurAlpha: Float = 1f,
    useGradientMask: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {},
) {
    // 渐进模糊样式：默认样式（AGSL 逐像素渐变）/ COUI 样式（两遍可变半径高斯），由应用个性化页设置
    val fakeProgressiveBlur = LocalUseFakeProgressiveBlur.current
    ProgressiveBlurTopBar(
        backdrop = backdrop,
        modifier = modifier,
        height = height,
        tintIntensity = tintIntensity,
        tintColor = tintColor,
        blurAlpha = blurAlpha,
        useFakeProgressiveBlur = fakeProgressiveBlur,
        useGradientMask = useGradientMask,
        content = content,
    )
}
