package com.youxu.todo.ui.sheets

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.Priority
import com.youxu.todo.data.TaskKind
import com.youxu.todo.ui.components.priorityColor
import com.youxu.todo.ui.theme.AppMotion

/** 新建页里当前展开的选项组；[None] 时优先级与任务类型按钮等宽并排。 */
internal enum class TaskOptionPanel { None, Priority, Kind }

private val OptionButtonHeight = 48.dp
private val OptionButtonRadius = 24.dp

/** 旗帜图标（优先级按钮 / 选项使用）：直线旗杆 + 波浪旗面；路径用主题色填充，再由 Icon tint 着色。 */
private fun buildPriorityFlagIcon(color: Color): ImageVector =
    ImageVector.Builder(
        name = "PriorityFlag",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = listOf(
                PathNode.MoveTo(5.5f, 3f),
                PathNode.LineTo(5.5f, 21f),
            ),
            stroke = SolidColor(color),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        )
        addPath(
            pathData = listOf(
                PathNode.MoveTo(6.5f, 4.5f),
                PathNode.QuadTo(8.5f, 3f, 10.5f, 4.5f),
                PathNode.QuadTo(12.5f, 6f, 14.5f, 4.5f),
                PathNode.QuadTo(16.5f, 3f, 19.5f, 4.5f),
                PathNode.LineTo(19.5f, 13.5f),
                PathNode.QuadTo(16.5f, 15f, 14.5f, 13.5f),
                PathNode.QuadTo(12.5f, 12f, 10.5f, 13.5f),
                PathNode.QuadTo(8.5f, 15f, 6.5f, 13.5f),
                PathNode.Close,
            ),
            fill = SolidColor(color),
            pathFillType = PathFillType.NonZero,
        )
    }.build()

/** 任务类型的短标签（与新建页「单次 / 长期 / 打卡」选项一致）。 */
internal fun taskKindShortLabel(kind: TaskKind): String = when (kind) {
    TaskKind.SIMPLE -> "单次"
    TaskKind.LONG_TERM -> "长期"
    TaskKind.HABIT -> "打卡"
}

/** 任务类型语义色：均取自当前主题色板。 */
@Composable
internal fun taskKindColor(kind: TaskKind): Color = when (kind) {
    TaskKind.SIMPLE -> NexioTheme.colorScheme.primary
    TaskKind.LONG_TERM -> NexioTheme.colorScheme.onSurfaceSecondary
    TaskKind.HABIT -> NexioTheme.colorScheme.onSurfaceVariant
}

/**
 * 新建页的优先级 / 任务类型折叠选择行：
 * - 未展开：两个胶囊按钮各占一半宽度（未选择时显示「优先级」「任务类型」）；
 * - 点击其中一个：被点击按钮用 NexioUI 弹簧水平伸长并展开选项，另一个缩短成圆形只显示图标
 *   （任务类型为任务图标，优先级为对应颜色的旗帜图标）；
 * - 优先级展开显示「紧急 / 重要 / 普通 / 低」（文字使用对应优先级颜色），
 *   任务类型展开显示「单次 / 长期 / 打卡」（文字使用对应类型颜色）；
 * - 选择打卡任务时不显示优先级按钮，任务类型按钮占满整行。
 */
@Composable
internal fun TaskOptionButtons(
    kind: TaskKind,
    kinds: List<TaskKind>,
    priority: Priority,
    expanded: TaskOptionPanel,
    showPriority: Boolean,
    priorityChosen: Boolean,
    kindChosen: Boolean,
    onExpand: (TaskOptionPanel) -> Unit,
    onCollapse: () -> Unit,
    onPrioritySelect: (Priority) -> Unit,
    onKindSelect: (TaskKind) -> Unit,
    gap: Dp,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    val flagIcon = remember(scheme.onSurface) { buildPriorityFlagIcon(scheme.onSurface) }
    // 打卡任务没有优先级：即使旧状态仍停留在 Priority 也按未展开处理
    val panel = if (!showPriority && expanded == TaskOptionPanel.Priority) TaskOptionPanel.None else expanded

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val totalWidth = maxWidth
        val equalWidth = if (showPriority) (totalWidth - gap) / 2 else totalWidth
        val expandedWidth = if (showPriority) totalWidth - gap - OptionButtonHeight else totalWidth

        val priorityWidth by animateDpAsState(
            targetValue = when {
                !showPriority -> 0.dp
                panel == TaskOptionPanel.Priority -> expandedWidth
                panel == TaskOptionPanel.Kind -> OptionButtonHeight
                else -> equalWidth
            },
            animationSpec = AppMotion.springy(),
            label = "priorityButtonWidth",
        )
        val kindWidth by animateDpAsState(
            targetValue = when (panel) {
                TaskOptionPanel.Kind -> expandedWidth
                TaskOptionPanel.Priority -> OptionButtonHeight
                else -> equalWidth
            },
            animationSpec = AppMotion.springy(),
            label = "kindButtonWidth",
        )

        // 仅当优先级按钮存在时占间距；从打卡切回时按圆形宽度渐入，避免总宽瞬时溢出
        val gapRatio = if (showPriority) {
            (priorityWidth / OptionButtonHeight).coerceIn(0f, 1f)
        } else {
            0f
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showPriority) {
                OptionCapsule(
                    width = priorityWidth,
                    background = scheme.secondaryContainer,
                    onClick = {
                        if (panel == TaskOptionPanel.Priority) {
                            onCollapse()
                        } else {
                            onExpand(TaskOptionPanel.Priority)
                        }
                    },
                ) {
                    when {
                        panel == TaskOptionPanel.Priority -> PriorityOptions(
                            priority = priority,
                            onSelect = onPrioritySelect,
                            onCollapse = onCollapse,
                        )

                        panel == TaskOptionPanel.Kind -> Icon(
                            imageVector = flagIcon,
                            contentDescription = "优先级",
                            tint = priorityColor(priority),
                            modifier = Modifier.size(20.dp),
                        )

                        priorityChosen -> ChosenLabel(
                            icon = flagIcon,
                            label = priority.label,
                            color = priorityColor(priority),
                            contentDescription = "优先级",
                        )

                        else -> NexioText(
                            text = "优先级",
                            style = NexioTheme.textStyles.body2,
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Spacer(Modifier.width(gap * gapRatio))
            }

            OptionCapsule(
                width = kindWidth,
                background = scheme.secondaryContainer,
                onClick = {
                    if (panel == TaskOptionPanel.Kind) {
                        onCollapse()
                    } else {
                        onExpand(TaskOptionPanel.Kind)
                    }
                },
            ) {
                when {
                    panel == TaskOptionPanel.Kind -> KindOptions(
                        kind = kind,
                        kinds = kinds,
                        onSelect = onKindSelect,
                        onCollapse = onCollapse,
                    )

                    panel == TaskOptionPanel.Priority -> Icon(
                        imageVector = NexioIcons.Tasks,
                        contentDescription = "任务类型",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )

                    kindChosen -> ChosenLabel(
                        icon = NexioIcons.Tasks,
                        label = taskKindShortLabel(kind),
                        color = taskKindColor(kind),
                        contentDescription = "任务类型",
                    )

                    else -> NexioText(
                        text = "任务类型",
                        style = NexioTheme.textStyles.body2,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChosenLabel(
    icon: ImageVector,
    label: String,
    color: Color,
    contentDescription: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = color,
            modifier = Modifier.size(17.dp),
        )
        NexioText(
            text = label,
            style = NexioTheme.textStyles.subtitle,
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun OptionCapsule(
    width: Dp,
    background: Color,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(OptionButtonHeight)
            .continuousBackground(background, cornerRadius = OptionButtonRadius)
            .continuousClip(OptionButtonRadius)
            // 展开态点击胶囊空白处也会收起回按钮；选项芯片的点击会先被自身消费
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun PriorityOptions(
    priority: Priority,
    onSelect: (Priority) -> Unit,
    onCollapse: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Priority.entries.forEach { item ->
            val selected = priority == item
            OptionChip(
                text = item.label,
                color = priorityColor(item),
                selected = selected,
                onClick = { if (selected) onCollapse() else onSelect(item) },
                selectedBackground = scheme.tertiaryContainer,
            )
        }
    }
}

@Composable
private fun KindOptions(
    kind: TaskKind,
    kinds: List<TaskKind>,
    onSelect: (TaskKind) -> Unit,
    onCollapse: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        kinds.forEach { item ->
            val selected = kind == item
            OptionChip(
                text = taskKindShortLabel(item),
                color = taskKindColor(item),
                selected = selected,
                onClick = { if (selected) onCollapse() else onSelect(item) },
                selectedBackground = scheme.tertiaryContainer,
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.OptionChip(
    text: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    selectedBackground: Color,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(38.dp)
            .then(
                if (selected) {
                    Modifier.continuousBackground(selectedBackground, cornerRadius = 19.dp)
                } else {
                    Modifier
                },
            )
            .continuousClip(19.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = if (selected) NexioTheme.textStyles.subtitle else NexioTheme.textStyles.body2,
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}
