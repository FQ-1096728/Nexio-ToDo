package com.youxu.todo.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.ui.theme.appBackgroundBrush

/** 当前发布版本号（与 app/build.gradle.kts 的 versionName 保持一致）。 */
internal const val APP_VERSION = "v0.1.0-beta12283"

/** 项目仓库地址。 */
internal const val PROJECT_REPO_URL = "https://github.com/FQ-1096728/Nexio-ToDo"

/** 偏好项左侧的淡色圆角图标底座（G2 连续圆角）。 */
@Composable
internal fun SettingIcon(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .padding(end = 12.dp)
            .size(34.dp)
            .continuousBackground(tint.copy(alpha = 0.14f), 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
    }
}

/** 设置页卡片：全宽、无内边距，行与行之间用 [SettingsDivider] 分隔。 */
@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(0.dp),
        content = content,
    )
}

/** 设置卡片内的行分隔线。 */
@Composable
internal fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = NexioTheme.colorScheme.dividerLine,
    )
}

/**
 * 设置页每一层页面（一级菜单与三个二级页面、软件更新页）共用的外框：
 * NexioUI [Scaffold] + [CollapsibleTopAppBar]（大标题 + 左侧返回按钮）+ 可选底部栏。
 * 顶栏返回按钮采当前页面的 [backdrop]（页面内容采样层在 Scaffold 内容槽内，与顶栏互为兄弟）。
 * 每个设置页面各自持有一份 [rememberSharedScrollBehavior]，页面切换动画期间互不干扰。
 */
@Composable
internal fun SettingsPageScaffold(
    title: String,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    backContentDescription: String = "返回",
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (padding: PaddingValues, behavior: SharedScrollBehavior, layoutDirection: LayoutDirection) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val behavior = rememberSharedScrollBehavior()
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CollapsibleTopAppBar(
                title = title,
                scrollBehavior = behavior,
                startAction = { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = onBack,
                        backdrop = backdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = backContentDescription,
                        modifier = Modifier.padding(start = 18.dp),
                        iconSize = 22.dp,
                        iconTint = scheme.onSurface,
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
            )
        },
        bottomBar = bottomBar,
    ) { padding ->
        content(padding, behavior, layoutDirection)
    }
}

/** 统一计算列表内容内边距：横向 16dp + 系统栏，顶部随顶栏高度，底部额外留白。 */
internal fun settingsContentPadding(
    padding: PaddingValues,
    layoutDirection: LayoutDirection,
    extraBottom: Dp = 32.dp,
): PaddingValues = PaddingValues(
    start = padding.calculateStartPadding(layoutDirection) + 16.dp,
    end = padding.calculateEndPadding(layoutDirection) + 16.dp,
    top = padding.calculateTopPadding() + 8.dp,
    bottom = padding.calculateBottomPadding() + extraBottom,
)

/**
 * 设置页面内容采样层：只包「纯色背景 + 列表内容」，仅玻璃材质开启时录制。
 * 顶栏按钮、底部「立即备份」按钮与弹窗必须画在本层之外，避免 SoftGlass 采到包含自己的层。
 */
@Composable
internal fun SettingsPageLayer(
    backdrop: LayerBackdrop,
    recordKey: Any?,
    mustRecord: () -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled()
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (glassEffectsOn) {
                    Modifier.layerBackdrop(
                        backdrop = backdrop,
                        recordKey = recordKey,
                        mustRecord = mustRecord,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(appBackgroundBrush()),
        )
        content()
    }
}

/** 简单的系统提示（用于备份 / 恢复 / WebDAV / 更新 / 分享等即时反馈）。 */
internal fun toast(context: Context, message: String) {
    try {
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
    } catch (_: Throwable) {
        // 系统提示不可用时静默忽略
    }
}
