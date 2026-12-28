package com.youxu.todo.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.haooz.nexioui.navstack.MainLayerTransition
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NavTransitionConfig
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.youxu.todo.data.AppData
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.diag.FeatureLogRecorder

/** 设置页内的页面：一级菜单 + 四个二级页面（应用个性化 / 备份与同步 / 软件更新 / 关于应用）。 */
enum class SettingsPage(val title: String) {
    MAIN("设置"),
    PERSONALIZATION("应用个性化"),
    BACKUP("备份与同步"),
    UPDATE("软件更新"),
    ABOUT("关于应用"),
}

/**
 * 设置页：一级菜单（应用个性化 / 备份与同步 / 软件更新 / 关于应用 / 提醒与系统联动 / 数据管理），
 * 点击一级菜单进入对应二级页面。
 *
 * 二级页面切换动画直接复用 NexioUI 的 [NexioNavStack] + [MainLayerTransition]：
 * - 进入二级页：新页面从右侧滑入，一级菜单按 [NavTransitionConfig.Default] 的 24% 视差后退并叠遮罩；
 * - 返回：支持系统返回键 / 预测性返回手势，二级页跟随手势滑出后一级菜单回位；
 * - 一级菜单自身的返回由外层 [NexioNavStack]（App.kt 中的主页面 → 设置页）负责关闭设置页。
 *
 * 采样层：一级菜单沿用外层传入的 [backdrop]，四个二级页面各持有独立的 [rememberLayerBackdrop]，
 * 转场期间多层页面同时组合时互不共用采样目标；每层页面的顶栏返回按钮、底部按钮与弹层都在本层内容采样层之外。
 */
@Composable
fun SettingsScreen(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    baseBackdrop: GlassBackdrop,
    onBack: () -> Unit,
) {
    var subPageName by rememberSaveable { mutableStateOf<String?>(null) }
    var direction by remember { mutableStateOf(NavStackDirection.Push) }
    var lastPopped by remember { mutableStateOf<String?>(null) }
    val subPage = subPageName?.let { name ->
        SettingsPage.entries.firstOrNull { it.name == name && it != SettingsPage.MAIN }
    }
    val routes = if (subPage != null) listOf(subPage.name) else emptyList()
    val transition = rememberNavTransitionState(initialValue = if (subPage != null) 1f else 0f)

    // 每层页面各自的内容采样层：转场动画期间一级菜单与二级页面同时组合，不能共用同一个 LayerBackdrop
    val personalizationBackdrop = rememberLayerBackdrop()
    val backupBackdrop = rememberLayerBackdrop()
    val updateBackdrop = rememberLayerBackdrop()
    val aboutBackdrop = rememberLayerBackdrop()

    fun openPage(target: SettingsPage) {
        if (target == SettingsPage.MAIN || subPage == target) return
        direction = NavStackDirection.Push
        lastPopped = null
        subPageName = target.name
        FeatureLogRecorder.log("设置页：${target.title}")
    }

    fun closePage() {
        val current = subPage ?: return
        direction = NavStackDirection.Pop
        lastPopped = current.name
        subPageName = null
        FeatureLogRecorder.log("设置页：返回设置")
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 一级菜单：随二级页推入向左视差后退，弹出时回到原位（与 NexioUI 导航栈同一节奏）
        MainLayerTransition(state = transition) {
            SettingsMainPage(
                data = data,
                repository = repository,
                backdrop = backdrop,
                onOpenPage = { target -> openPage(target) },
                onBack = onBack,
            )
        }

        // 二级页面：NexioUI 页面栈推入 / 弹出动画（滑入 + 24% 视差 + 遮罩 + 预测性返回手势）
        NexioNavStack(
            routes = routes,
            current = subPage?.name,
            direction = direction,
            lastPopped = lastPopped,
            routeKey = { it },
            mainTransition = transition,
            config = NavTransitionConfig.Default,
            onBack = { closePage() },
        ) { _, routeKey ->
            when (routeKey) {
                SettingsPage.PERSONALIZATION.name -> PersonalizationSettingsPage(
                    data = data,
                    repository = repository,
                    backdrop = personalizationBackdrop,
                    baseBackdrop = baseBackdrop,
                    onBack = { closePage() },
                )

                SettingsPage.BACKUP.name -> BackupSettingsPage(
                    data = data,
                    repository = repository,
                    backdrop = backupBackdrop,
                    onBack = { closePage() },
                )

                SettingsPage.UPDATE.name -> UpdateSettingsPage(
                    data = data,
                    repository = repository,
                    backdrop = updateBackdrop,
                    onBack = { closePage() },
                )

                SettingsPage.ABOUT.name -> AboutSettingsPage(
                    data = data,
                    repository = repository,
                    backdrop = aboutBackdrop,
                    onBack = { closePage() },
                )
            }
        }
    }
}
