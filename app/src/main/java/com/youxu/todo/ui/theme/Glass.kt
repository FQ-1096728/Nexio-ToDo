package com.youxu.todo.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop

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
    val levelLabels: List<String> = listOf("柔光", "液态", "磨砂", "关闭")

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
        "soft" -> "柔光 · 完整折射与方向光"
        "liquid" -> "液态 · 折射流动、清透调色"
        "frosted" -> "磨砂 · 无折射与边光，更省性能"
        "none" -> "关闭 · 最省电、兼容性最好"
        else -> "关闭 · 最省电、兼容性最好"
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
