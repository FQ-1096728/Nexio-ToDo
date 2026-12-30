package com.youxu.todo.ui.theme

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.NexioGlassStyle
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.platform.isRenderEffectSupported

/**
 * 全应用玻璃材质的唯一入口 —— 统一使用 SoftGlass 渲染方案。
 *
 * 约定（后续 AI / 开发者必须遵守，详见仓库根目录 AGENTS.md）：
 * 1. 柔光玻璃（Soft）与液态玻璃（Liquid）渲染统一走 SoftGlass（https://github.com/HaoZai000/softglass）：
 *    NexioUI 的 [NexioMaterial] 把本应用的档位映射到 SoftGlass 的 GlassMaterialLevel
 *    （SOFT / LIQUID / FROSTED / NONE）与 GlassPreset.Default 样式，NexioUI 玻璃组件内部通过
 *    SoftGlass 的 applySoftGlass / drawBackdrop 完成采样、模糊与折射。不要在应用层另写着色器、
 *    模糊或折射算法，也不要引入第二个玻璃渲染库。
 * 2. 修改材质档位只允许调用本对象的 [applyLevel]（启动恢复、崩溃回退、设置页选择都走这里），
 *    业务代码不要直接写 NexioMaterial.level。
 * 3. 页面内容采样层统一用 [rememberContentBackdrop] 创建、用 [appContentBackdrop] 挂载
 *    （默认半分辨率录制，玻璃本身模糊，观感几乎无差别但采样开销明显更低）。
 * 4. 软件默认材质为 [DEFAULT_LEVEL_KEY] = "soft"（柔光玻璃）。
 *
 * 包体说明：SoftGlass 已经是 NexioUI 的传递依赖并随 APK 一起打包，因此“统一调用”不会新增依赖，
 * 也无法靠合并渲染进一步减小已打包的 SoftGlass 体积；本对象的职责是把应用层的材质配置与采样入口收敛到一处。
 */
object AppGlass {
    const val DEFAULT_LEVEL_KEY = "soft"
    val levelKeys: List<String> = listOf("soft", "liquid", "frosted", "none")
    /** 档位展示名（与 Nexio课程表 的材质档位文案一致）。 */
    val levelLabels: List<String> = listOf("柔光玻璃", "液态玻璃", "清透磨砂", "无材质")

    /** 页面内容采样层的录制分辨率（0.5 = 半分辨率）。 */
    const val CONTENT_RECORD_SCALE = 0.5f

    fun levelOf(key: String): NexioMaterialLevel = when (key) {
        "liquid" -> NexioMaterialLevel.Liquid
        "frosted" -> NexioMaterialLevel.Frosted
        "soft" -> NexioMaterialLevel.Soft
        else -> NexioMaterialLevel.None
    }

    fun keyOf(level: NexioMaterialLevel): String = when (level) {
        NexioMaterialLevel.Soft -> "soft"
        NexioMaterialLevel.Liquid -> "liquid"
        NexioMaterialLevel.Frosted -> "frosted"
        NexioMaterialLevel.None -> "none"
    }

    fun labelOf(key: String): String {
        val index = levelKeys.indexOf(key)
        return levelLabels.getOrElse(if (index >= 0) index else levelKeys.lastIndex) { levelLabels.last() }
    }

    fun summary(key: String): String = when (key) {
        "soft" -> "柔光玻璃 · 完整折射与方向光"
        "liquid" -> "液态玻璃 · 折射流动、清透调色"
        "frosted" -> "清透磨砂 · 无折射与边光，更省性能"
        "none" -> "无材质 · 最省电、兼容性最好"
        else -> "无材质 · 最省电、兼容性最好"
    }

    /** 唯一的材质档位写入入口（SoftGlass 档位经由 NexioMaterial 生效）。 */
    fun applyLevel(key: String) {
        NexioMaterial.level = levelOf(key)
    }

    /** 创建页面内容采样层（默认半分辨率录制）。 */
    @Composable
    fun rememberContentBackdrop(recordScale: Float = CONTENT_RECORD_SCALE): LayerBackdrop =
        rememberLayerBackdrop(recordScale = recordScale)
}

/**
 * 应用内联玻璃表面：统一经 SoftGlass 的 [drawBackdrop] 渲染（模糊 + SoftGlass 实时风格 + 主题表面着色），
 * 供页面里的自定义玻璃形状（如进度圆圈、搜索栏）使用，避免在业务代码里重复拼装着色器参数。
 * 材质关闭、未挂采样层或设备不支持 RenderEffect 时退化为同形状的纯色表面。
 *
 * @param backdrop 采样层；页面内容里的内联玻璃必须传只录纯背景的那一层（baseBackdrop）
 * @param cornerRadius 玻璃着色器使用的 G2 圆角半径；不传时 SoftGlass 默认取短边一半（胶囊形），
 *        非胶囊形状（如大尺寸抽屉面板）必须显式传入，否则玻璃体 / 边缘折射会被渲染成椭圆或胶囊形。
 */
@Composable
fun Modifier.appGlassSurface(
    backdrop: GlassBackdrop?,
    shape: Shape,
    containerColor: Color,
    cornerRadius: Dp? = null,
): Modifier {
    val glassEffectsOn = backdrop != null &&
        NexioMaterial.glassEffectsEnabled() &&
        isRenderEffectSupported()
    if (!glassEffectsOn) return background(containerColor, shape)
    val isDark = NexioTheme.isDark
    val blurDp = NexioMaterial.glassBlurDp()
    val baseStyle = NexioMaterial.chromeGlassStyle(
        base = NexioGlassStyle,
        isDark = isDark,
    )
    val glassStyle = if (cornerRadius != null) baseStyle.copy(cornerRadius = cornerRadius) else baseStyle
    val radiusPx: Float? = cornerRadius?.let { with(LocalDensity.current) { it.toPx() } }
    val shapeBlock: () -> Shape = remember(shape) { { shape } }
    val effects: GlassEffectScope.() -> Unit = remember(blurDp, glassStyle, radiusPx) {
        {
            blur(blurDp.dp.toPx())
            runtimeShaderEffect(
                key = "NexioTodoGlassSurface",
                shaderString = SOFT_GLASS_LIVE_SHADER,
                uniformShaderName = "content",
            ) {
                applySoftGlass(
                    style = glassStyle,
                    width = size.width,
                    height = size.height,
                    radiusPx = radiusPx,
                )
            }
        }
    }
    val drawSurface: DrawScope.() -> Unit = remember(containerColor) {
        { drawRect(containerColor) }
    }
    return drawBackdrop(
        backdrop = backdrop!!,
        shape = shapeBlock,
        effects = effects,
        shadow = null,
        onDrawSurface = drawSurface,
    )
}

/**
 * 把页面内容挂到内容采样层上（[AppGlass.rememberContentBackdrop] 创建）：仅玻璃材质开启时录制，
 * 关闭材质时不产生离屏录制开销。玻璃组件必须绘制在本 Modifier 所在子树之外（由顶栏 / 底栏 / 弹层采样），
 * 避免 RenderNode 自引用导致 HWUI 栈溢出。
 */
fun Modifier.appContentBackdrop(
    backdrop: LayerBackdrop,
    recordKey: Any?,
    mustRecord: (() -> Boolean)? = null,
): Modifier = if (NexioMaterial.glassEffectsEnabled()) {
    this.layerBackdrop(backdrop = backdrop, recordKey = recordKey, mustRecord = mustRecord)
} else {
    this
}
