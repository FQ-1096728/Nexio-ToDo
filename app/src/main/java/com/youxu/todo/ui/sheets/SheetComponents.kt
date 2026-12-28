package com.youxu.todo.ui.sheets

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip

/**
 * 底部弹窗标题栏左侧的玻璃关闭按钮。
 *
 * @param alwaysGlass true 时常驻玻璃底与阴影（新建 / 编辑页自定义顶部渐进模糊时，
 *   关闭按钮始终压在模糊带上，不再随 BlurBottomSheet 内置顶栏材质淡入淡出）。
 */
@Composable
fun SheetCloseAction(
    onClose: () -> Unit,
    backdrop: GlassBackdrop,
    alwaysGlass: Boolean = false,
) {
    val material = LocalSheetTopBarMaterial.current
    IconButton(
        onClick = onClose,
        backdrop = LocalSheetContentBackdrop.current ?: backdrop,
        icon = NexioIcons.Close,
        contentDescription = "关闭",
        modifier = Modifier.padding(start = 18.dp),
        iconSize = 22.dp,
        iconTint = NexioTheme.colorScheme.onSurface,
        backdropAlpha = if (alwaysGlass) 1f else material.backdropAlpha,
        shadowAlpha = if (alwaysGlass) 1f else material.shadowAlpha,
    )
}

/** 记录标题栏右上角「创建 / 保存」按钮底边（窗口根坐标 px），供顶部模糊带计算范围。 */
class SheetActionBounds {
    var bottomPx by mutableFloatStateOf(0f)
}

@Composable
fun rememberSheetActionBounds(): SheetActionBounds = remember { SheetActionBounds() }

/** 挂在「创建 / 保存」按钮上的修饰符：持续上报按钮底边位置。 */
fun Modifier.trackSheetActionBounds(bounds: SheetActionBounds): Modifier =
    onGloballyPositioned { coordinates ->
        bounds.bottomPx = coordinates.boundsInRoot().bottom
    }

/** 新建 / 编辑页顶部模糊带在按钮底边之下额外延伸的物理像素（按 px 计，再换算成 dp）。 */
private const val TopBlurExtraPx = 30f

/**
 * 新建 / 编辑弹窗的可滚动表单容器：
 * - 底部为 BlurBottomSheet 卡片下移（状态栏高度 + 5dp）导致被窗口裁掉的部分补足安全间距，
 *   保证最后一项（如删除按钮）可以完整滚到可见区域；
 * - 顶部按 NexioUI [ProgressiveBlurTopBar] 做渐进模糊：滚动内容录进私有层 [editorBackdrop]，
 *   模糊层画在该录制层之外采样它（避免 SoftGlass 自引用），范围从弹窗内容顶边到
 *   「创建 / 保存」按钮底边下方 30px（px 经 density 换算为 dp 传给 height）；
 * - 无玻璃材质档时改走渐变遮罩（useGradientMask），不采样任何采样层。
 */
@Composable
fun SheetFormContent(
    actionBounds: SheetActionBounds,
    scroll: ScrollState,
    recordKey: Any?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled()
    val density = LocalDensity.current
    val editorBackdrop = rememberLayerBackdrop()
    var contentTopPx by remember { mutableFloatStateOf(0f) }
    val actionBottomPx = actionBounds.bottomPx
    // 按钮底边到弹窗内容顶边的距离 + 30px；px → dp
    val bandHeightPx = actionBottomPx - contentTopPx + TopBlurExtraPx
    val bandHeight = if (contentTopPx > 0f && actionBottomPx > contentTopPx) {
        with(density) { bandHeightPx.toDp() }
    } else {
        0.dp
    }
    // BlurBottomSheet 把卡片整体下移「状态栏高度 + 5dp」，底部对应被窗口裁掉，这里补回
    val bottomClip = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 5.dp
    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { contentTopPx = it.positionInRoot().y },
    ) {
        // 私有采样层：只录滚动表单内容，不含顶部模糊层与标题栏玻璃按钮
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (glassEffectsOn) {
                        Modifier.layerBackdrop(
                            backdrop = editorBackdrop,
                            recordKey = recordKey,
                            mustRecord = { scroll.isScrollInProgress },
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .verticalScroll(scroll)
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
                    .padding(top = 88.dp, bottom = 24.dp + bottomClip),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
        if (bandHeight > 0.dp) {
            ProgressiveBlurTopBar(
                backdrop = editorBackdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bandHeight)
                    .align(Alignment.TopCenter),
                height = bandHeight,
                tintColor = NexioTheme.colorScheme.surfaceContainer,
                useFakeProgressiveBlur = false,
                useGradientMask = !glassEffectsOn,
            ) {
                // 只绘制模糊带本身，表单与标题栏由外层负责
            }
        }
    }
}

/** 底部弹窗内统一的内容卡片：G2 圆角白/深色卡片 + 14dp 内边距 + 12dp 纵向间距。 */
@Composable
fun EditorCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** 编辑器里的开关行：左侧标题 + 说明，右侧 NexioUI Switch。 */
@Composable
fun EditorSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.body1,
                color = if (enabled) scheme.onSurface else scheme.disabledOnSurface,
            )
            if (summary.isNotBlank()) {
                NexioText(
                    text = summary,
                    style = NexioTheme.textStyles.footnote1,
                    color = if (enabled) scheme.onSurfaceVariantSummary else scheme.disabledOnSurface,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

/** 可点击的选择行（日期 / 时间）：左标签、右当前值与箭头。 */
@Composable
fun SheetPickerRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .continuousBackground(
                color = if (enabled) scheme.secondaryContainer else scheme.secondaryContainer.copy(alpha = 0.45f),
                cornerRadius = 14.dp,
            )
            .continuousClip(14.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body2,
            color = if (enabled) scheme.onSurface else scheme.disabledOnSurface,
            modifier = Modifier.weight(1f),
        )
        NexioText(
            text = value,
            style = NexioTheme.textStyles.subtitle,
            color = when {
                !enabled -> scheme.disabledOnSurface
                accent -> scheme.primary
                else -> scheme.onSurfaceVariantSummary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = NexioIcons.ChevronForward,
            contentDescription = null,
            tint = if (enabled) scheme.onSurfaceVariantSummary else scheme.disabledOnSurface,
            modifier = Modifier.size(16.dp),
        )
    }
}
