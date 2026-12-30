package com.youxu.todo.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.R
import com.youxu.todo.ui.components.BlurredTopBar
import com.youxu.todo.ui.theme.AppGlass
import com.youxu.todo.ui.theme.AppLightColorScheme
import com.youxu.todo.ui.theme.appBackgroundBrush
import com.youxu.todo.ui.theme.appShadow
import com.youxu.todo.ui.theme.appContentBackdrop

/** 当前发布版本号（与 app/build.gradle.kts 的 versionName 保持一致）。 */
internal const val APP_VERSION = "v0.1.1-beta12309"

/** 应用图标（Nexio待办 启动图标前景，白底 G2 连续圆角底座）。 */
@Composable
internal fun AppIconBadge(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    corner: Dp = 11.dp,
    iconPadding: Dp = 4.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .continuousBackground(AppLightColorScheme.background, corner),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher_foreground),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(iconPadding),
        )
    }
}

/** 项目仓库地址。 */
internal const val PROJECT_REPO_URL = "https://github.com/FQ-1096728/Nexio-ToDo"
internal const val PROJECT_RELEASES_URL = "$PROJECT_REPO_URL/releases"
internal const val PROJECT_LICENSE_URL = "$PROJECT_REPO_URL/blob/main/LICENSE"

/**
 * 设置菜单图标底座（参考 Nexio Schedule 的设置页菜单图标并放大）：
 * 34dp G2 连续圆角方块 + 纯色强调底色 + 白色图标；大号用于关于页头部。
 */
@Composable
internal fun SettingsEntryTile(
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    iconSize: Dp = 20.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .continuousBackground(color, if (size >= 44.dp) 15.dp else 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NexioTheme.colorScheme.onPrimary,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * 设置菜单行（参考 Nexio Schedule 的 SettingsEntryRow）：
 * 左侧 28dp 彩色图标底座 → 16dp 间距 → 17sp Medium 标题与 14sp 摘要 → 右侧 17dp 箭头。
 */
@Composable
internal fun SettingsEntryRow(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    summary: String? = null,
    iconTint: Color = NexioTheme.colorScheme.primary,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailingIcon: ImageVector? = if (onClick != null) NexioIcons.ChevronForward else null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .continuousClip(18.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsEntryTile(
            icon = icon,
            color = if (enabled) iconTint else scheme.disabledOnSurface.copy(alpha = 0.35f),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.headline1,
                fontWeight = FontWeight.Medium,
                color = if (enabled) scheme.onSurface else scheme.disabledOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!summary.isNullOrBlank()) {
                NexioText(
                    text = summary,
                    style = NexioTheme.textStyles.body2,
                    color = if (enabled) scheme.onSurfaceVariantSummary else scheme.disabledOnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else if (trailingIcon != null) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = if (enabled) scheme.onSurfaceVariantActions else scheme.disabledOnSurface,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * 选项芯片（参考 Nexio Schedule 更新页的更新通道 / 下载源选择芯片）：
 * 选中为主色填充 + onPrimary 文字，未选中为 secondaryContainer + onSurface 文字；G2 胶囊圆角。
 */
@Composable
internal fun SettingsOptionChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    Box(
        modifier = modifier
            .continuousBackground(if (selected) scheme.primary else scheme.secondaryContainer, 20.dp)
            .continuousClip(20.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.body2,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
            maxLines = 1,
        )
    }
}

/** 偏好项 / 弹窗选项左侧的淡色圆角图标底座（G2 连续圆角）。 */
@Composable
internal fun SettingIcon(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .padding(end = 12.dp)
            .size(38.dp)
            .continuousBackground(tint.copy(alpha = 0.14f), 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 设置页卡片：全宽、无内边距，行与行之间用 [SettingsDivider] 分隔。 */
@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().appShadow(),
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
 * 设置页每一层页面（一级菜单与各二级页面）共用的外框：
 * NexioUI [Scaffold] + [CollapsibleTopAppBar]（大标题 + 左侧返回按钮）+ 可选底部栏。
 * 顶栏返回按钮采当前页面的 [backdrop]（页面内容采样层在 Scaffold 内容槽内，与顶栏互为兄弟）。
 */
@Composable
internal fun SettingsPageScaffold(
    title: String,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    backContentDescription: String = "返回",
    endAction: (@Composable (backdropAlpha: Float, shadowAlpha: Float) -> Unit)? = null,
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
            // 所有设置页顶栏统一经由 BlurredTopBar 开启 NexioUI 渐进模糊（底层 SoftGlass 采样）
            BlurredTopBar(backdrop = backdrop) {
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
                    endAction = endAction,
                )
            }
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
 * 顶栏按钮、底部按钮与弹窗必须画在本层之外，避免 SoftGlass 采到包含自己的层。
 */
@Composable
internal fun SettingsPageLayer(
    backdrop: LayerBackdrop,
    recordKey: Any?,
    mustRecord: () -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .appContentBackdrop(backdrop = backdrop, recordKey = recordKey, mustRecord = mustRecord),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(appBackgroundBrush()),
        )
        content()
    }
}

/** 简单的系统提示。 */
internal fun toast(context: Context, message: String, longDuration: Boolean = false) {
    try {
        Toast.makeText(
            context.applicationContext,
            message,
            if (longDuration) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
        ).show()
    } catch (_: Throwable) {
        // 系统提示不可用时静默忽略
    }
}

/** 在系统浏览器中打开外部链接。 */
internal fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { toast(context, "未找到可用的浏览器") }
}
