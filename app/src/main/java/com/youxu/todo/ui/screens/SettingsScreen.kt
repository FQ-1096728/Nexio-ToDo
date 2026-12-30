package com.youxu.todo.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.haooz.nexioui.motion.ArcBendAxis
import com.haooz.nexioui.motion.ArcBendShape
import com.haooz.nexioui.motion.arcBend
import com.haooz.nexioui.navstack.MainLayerTransition
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NavTransitionConfig
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.youxu.todo.data.AppData
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.diag.FeatureLogRecorder
import com.youxu.todo.ui.theme.AppGlass
import kotlin.math.PI
import kotlin.math.sin

/** 设置页内的页面：一级菜单 + 二级页面（含关于应用里的开源协议 / 隐私政策文档页）。 */
enum class SettingsPage(val title: String) {
    MAIN("设置"),
    PERSONALIZATION("应用个性化"),
    BACKUP("备份与同步"),
    UPDATE("软件更新"),
    UPDATE_PREFS("更新设置"),
    CHANGELOG("更新日志"),
    ABOUT("关于应用"),
    LICENSE("开源协议"),
    PRIVACY("隐私政策"),
}

/**
 * 设置页：一级菜单（应用个性化 / 备份与同步 / 软件更新 / 关于应用 / 提醒与系统联动 / 数据管理），
 * 点击一级菜单进入对应二级页面；关于应用中的开源协议、隐私政策再作为文档页推入。
 *
 * 页面切换动画复用 NexioUI 的 [NexioNavStack] + [MainLayerTransition]：
 * - 进入：新页面从右侧滑入，下层页面按 [NavTransitionConfig.Default] 的 24% 视差后退并叠遮罩；
 * - 返回：支持系统返回键 / 预测性返回手势，逐层弹回；
 * - 采样层：每层页面各自持有独立的 [rememberLayerBackdrop]（半分辨率录制，降低玻璃采样开销），
 *   转场期间多层页面同时组合时互不共用采样目标。
 */
@Composable
fun SettingsScreen(
    data: AppData,
    repository: TodoRepository,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    pendingPage: SettingsPage? = null,
    onPendingPageHandled: () -> Unit = {},
) {
    // 以逗号分隔的路由栈字符串保存，便于 rememberSaveable 直接持久化（例如语言切换重建 Activity 后仍停留在当前页）
    var stackKey by rememberSaveable { mutableStateOf("") }
    var direction by remember { mutableStateOf(NavStackDirection.Push) }
    var lastPopped by remember { mutableStateOf<String?>(null) }
    val stack = remember(stackKey) { stackKey.split(',').filter { it.isNotBlank() } }
    val transition = rememberNavTransitionState(initialValue = if (stack.isNotEmpty()) 1f else 0f)
    // 栈顶转场进度（0..1）：供更新页 → 更新日志的弧形弯折动画与页面栈滑动同步
    val stackTransition = rememberNavTransitionState(initialValue = 1f)

    // 每层页面各自的内容采样层（统一由 AppGlass 创建：SoftGlass 半分辨率录制）
    val personalizationBackdrop = AppGlass.rememberContentBackdrop()
    val backupBackdrop = AppGlass.rememberContentBackdrop()
    val updateBackdrop = AppGlass.rememberContentBackdrop()
    val updatePrefsBackdrop = AppGlass.rememberContentBackdrop()
    val changelogBackdrop = AppGlass.rememberContentBackdrop()
    val aboutBackdrop = AppGlass.rememberContentBackdrop()
    val licenseBackdrop = AppGlass.rememberContentBackdrop()
    val privacyBackdrop = AppGlass.rememberContentBackdrop()

    fun push(target: SettingsPage) {
        if (target == SettingsPage.MAIN || stack.contains(target.name)) return
        direction = NavStackDirection.Push
        lastPopped = null
        stackKey = (stack + target.name).joinToString(",")
        FeatureLogRecorder.log("设置页：${target.title}")
    }

    fun pop() {
        if (stack.isEmpty()) return
        direction = NavStackDirection.Pop
        lastPopped = stack.last()
        stackKey = stack.dropLast(1).joinToString(",")
        FeatureLogRecorder.log("设置页：返回")
    }

    LaunchedEffect(pendingPage) {
        if (pendingPage != null && pendingPage != SettingsPage.MAIN) {
            push(pendingPage)
            onPendingPageHandled()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 一级菜单：随二级页推入向左视差后退，全部弹出时回到原位
        MainLayerTransition(state = transition) {
            SettingsMainPage(
                data = data,
                repository = repository,
                backdrop = backdrop,
                onOpenPage = { target -> push(target) },
                onBack = onBack,
            )
        }

        // 页面栈：NexioUI 推入 / 弹出动画（滑入 + 视差 + 遮罩 + 预测性返回手势）
        NexioNavStack(
            routes = stack,
            current = stack.lastOrNull(),
            direction = direction,
            lastPopped = lastPopped,
            routeKey = { it },
            mainTransition = transition,
            transitionState = stackTransition,
            config = NavTransitionConfig.Default,
            onBack = { pop() },
        ) { _, routeKey ->
            when (routeKey) {
                SettingsPage.PERSONALIZATION.name -> PersonalizationSettingsPage(
                    data = data,
                    repository = repository,
                    backdrop = personalizationBackdrop,
                    onBack = { pop() },
                )

                SettingsPage.BACKUP.name -> BackupSettingsPage(
                    data = data,
                    repository = repository,
                    backdrop = backupBackdrop,
                    onBack = { pop() },
                )

                SettingsPage.UPDATE.name -> UpdateSettingsPage(
                    data = data,
                    repository = repository,
                    backdrop = updateBackdrop,
                    onBack = { pop() },
                    onOpenPreferences = { push(SettingsPage.UPDATE_PREFS) },
                    onOpenChangelog = { push(SettingsPage.CHANGELOG) },
                )

                SettingsPage.UPDATE_PREFS.name -> UpdatePreferencesPage(
                    data = data,
                    repository = repository,
                    backdrop = updatePrefsBackdrop,
                    onBack = { pop() },
                )

                SettingsPage.CHANGELOG.name -> {
                    // 更新页进入更新日志：在页面栈滑入的同时做 NexioUI 弧形弯折（Modifier.arcBend），
                    // 幅度随栈转场进度按 sin(πp) 起落，落定后自动归零；不支持 AGSL 的设备自动退化为普通滑入。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .arcBend(
                                shape = ArcBendShape.InwardOutward,
                                amplitude = {
                                    val p = stackTransition.value.coerceIn(0f, 1f)
                                    0.35f * sin(PI.toFloat() * p)
                                },
                                axis = ArcBendAxis.Vertical,
                            ),
                    ) {
                        ChangelogPage(
                            backdrop = changelogBackdrop,
                            onBack = { pop() },
                        )
                    }
                }

                SettingsPage.ABOUT.name -> AboutSettingsPage(
                    data = data,
                    repository = repository,
                    backdrop = aboutBackdrop,
                    onBack = { pop() },
                    onOpenDocument = { target -> push(target) },
                )

                SettingsPage.LICENSE.name -> SettingsDocumentPage(
                    title = "开源协议",
                    subtitle = "Apache License 2.0",
                    body = LICENSES_TEXT,
                    backdrop = licenseBackdrop,
                    onBack = { pop() },
                )

                SettingsPage.PRIVACY.name -> SettingsDocumentPage(
                    title = "隐私政策",
                    subtitle = "本机存储 · 无追踪",
                    body = PRIVACY_TEXT,
                    backdrop = privacyBackdrop,
                    onBack = { pop() },
                )
            }
        }
    }
}
