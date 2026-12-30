package com.youxu.todo.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import com.haooz.nexioui.anim.folmeSpring
import com.haooz.nexioui.motion.SecondaryPageExitEasing
import com.haooz.nexioui.navstack.NavTransitionConfig

/**
 * 全应用动画参数的唯一入口 —— 默认使用 NexioUI 提供的动画方案。
 *
 * 约定（后续 AI / 开发者必须遵守，详见仓库根目录 AGENTS.md）：
 * 1. 新增或重写动画时优先使用 NexioUI 原生动画与弹簧（folmeSpring、OobeQuartOutSoftStartEasing、
 *    SecondaryPageExitEasing、CardExpand、CardDefaults.SizeAnimation、OverlayDropdownPopup、
 *    NexioNavStack、BlurBottomSheet 等）；不要随手写默认 tween / spring 参数。
 * 2. 需要自定时长的弹簧统一引用本对象，保证全局节奏一致（NexioUI 的「阻尼 + 响应时间」口径）。
 * 3. 过渡动画只改 graphicsLayer（alpha / translation / scale）或交由 NexioUI 组件内部驱动，
 *    避免逐帧重组、逐帧整页离屏录制导致掉帧。
 */
object AppMotion {
    /** 轻快入场（底栏切页、局部控件出现）：临界阻尼，无回弹。 */
    fun <T> enter(): SpringSpec<T> = folmeSpring(damping = 1.0f, response = 0.42f)

    /** 弹性入场（展开 / 折叠 / 形变）：轻微回弹，贴近 NexioUI 卡片弹簧手感。 */
    fun <T> springy(): SpringSpec<T> = folmeSpring(damping = 0.86f, response = 0.48f)

    /** 跟手吸附（日历收起 / 面板吸附）：只允许极小回弹。 */
    fun <T> settle(): SpringSpec<T> = folmeSpring(damping = 0.92f, response = 0.44f)

    /** 退出 / 收起：沿用 NexioUI 二级页面退场缓动曲线。 */
    /**
     * 底栏切页（主界面三页签切换）：比普通入场更慢、带轻微回弹的弹性弹簧。
     * 阻尼比 0.72 会产生约 4% 的柔和过冲（横向位移末端轻微回弹），响应 0.62s 让收尾更舒缓；
     * 与 miuix / NexioUI 的 folmeSpring（阻尼比 + 响应时长）口径一致。
     */
    fun <T> pageSwitch(): SpringSpec<T> = folmeSpring(damping = 0.72f, response = 0.62f)

    fun <T> exit(durationMillis: Int = 320): TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = SecondaryPageExitEasing)

    /** 设置等二级页面推入 / 返回转场：比默认更舒缓，保持 NexioUI 缓动曲线。 */
    fun navTransition(): NavTransitionConfig = NavTransitionConfig(
        enterMillis = 760,
        exitMillis = 460,
        minGestureSettleMillis = 180,
        minGestureRestoreMillis = 300,
    )
}
