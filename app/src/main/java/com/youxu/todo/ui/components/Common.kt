package com.youxu.todo.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousBorder
import com.haooz.softglass.shape.continuousClip
import com.youxu.todo.data.Priority
import com.youxu.todo.ui.theme.appShadow

/** 优先级对应色：全部取自语义色板，不写死色值。 */
@Composable
fun priorityColor(priority: Priority): Color = when (priority) {
    Priority.P0 -> NexioTheme.colorScheme.error
    Priority.P1 -> NexioTheme.colorScheme.primary
    Priority.P2 -> NexioTheme.colorScheme.onSurfaceSecondary
    Priority.P3 -> NexioTheme.colorScheme.onSurfaceVariant
}

/** 胶囊标签：淡色底 + 语义色文字。 */
@Composable
fun TagChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.14f), ContinuousCapsule)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp),
            )
        }
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1,
            color = color,
            maxLines = 1,
        )
    }
}

/** 卡片上的标签行：以 # 开头的胶囊展示，最多显示 [maxVisible] 个，其余折叠为 +N。 */
@Composable
fun TaskTagRow(
    tags: List<String>,
    modifier: Modifier = Modifier,
    maxVisible: Int = 4,
) {
    if (tags.isEmpty()) return
    val scheme = NexioTheme.colorScheme
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tags.take(maxVisible).forEach { tag ->
            TagChip(text = "#$tag", color = scheme.primary)
        }
        if (tags.size > maxVisible) {
            TagChip(text = "+${tags.size - maxVisible}", color = scheme.onSurfaceVariant)
        }
    }
}

/** 优先级徽标，例如「P0 · 紧急」。 */
@Composable
fun PriorityBadge(priority: Priority, modifier: Modifier = Modifier) {
    TagChip(
        text = "P${priority.ordinal} · ${priority.label}",
        color = priorityColor(priority),
        modifier = modifier,
    )
}

/** 可选胶囊：选中态用 primary 实底，未选中用 secondaryContainer 底；支持长按进入批量选择。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SelectableChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    dotColor: Color? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = modifier
            .background(if (selected) scheme.primary else scheme.secondaryContainer, ContinuousCapsule)
            // 裁剪到 G2 胶囊轮廓，避免按压反馈的方形高亮溢出圆角外
            .continuousClip(50.dp)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(if (selected) scheme.onPrimary else dotColor, ContinuousCapsule),
            )
        }
        NexioText(
            text = text,
            style = if (selected) NexioTheme.textStyles.subtitle else NexioTheme.textStyles.body2,
            color = when {
                !enabled -> scheme.disabledOnSurface
                selected -> scheme.onPrimary
                else -> scheme.onSurface
            },
            maxLines = 1,
        )
    }
}

/**
 * 统一选项按钮：与应用材质效果的选择按钮保持一致
 * （G2 14dp 圆角、浅色底，选中态主色淡底 + 1.5dp 主色描边）。
 */
@Composable
fun OptionChoiceButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = NexioTheme.colorScheme
    val textColor = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.32f)
        selected -> scheme.primary
        else -> scheme.onSurface
    }
    val backgroundColor = when {
        !enabled -> scheme.surfaceContainer.copy(alpha = 0.35f)
        selected -> scheme.primary.copy(alpha = 0.16f)
        else -> scheme.surfaceContainer.copy(alpha = 0.65f)
    }
    Box(
        modifier = modifier
            .continuousClip(14.dp)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .continuousBackground(color = backgroundColor, cornerRadius = 14.dp)
            .then(
                if (selected) {
                    Modifier.continuousBorder(
                        width = 1.5.dp,
                        color = scheme.primary,
                        cornerRadius = 14.dp,
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
        )
    }
}

/** 列表分组标题。 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    tint: Color? = null,
) {
    val scheme = NexioTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
    ) {
        NexioText(
            text = title,
            style = NexioTheme.textStyles.subtitle,
            color = tint ?: scheme.onSurface,
        )
        if (summary != null) {
            NexioText(
                text = summary,
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** 表单字段小标题。 */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    NexioText(
        text = text,
        style = NexioTheme.textStyles.subtitle,
        color = NexioTheme.colorScheme.onSurface,
        modifier = modifier.padding(start = 4.dp),
    )
}

/** 概览数字小方块。 */
@Composable
fun StatTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val scheme = NexioTheme.colorScheme
    Column(
        modifier = modifier
            .continuousBackground(scheme.surfaceContainer.copy(alpha = 0.72f), 14.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        NexioText(
            text = value,
            style = NexioTheme.textStyles.title3,
            color = valueColor,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            color = scheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}

/** 通用空状态卡片，可附带一个操作按钮。 */
@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth().appShadow(),
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 26.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .continuousBackground(scheme.primary.copy(alpha = 0.14f), 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }
            NexioText(
                text = title,
                style = NexioTheme.textStyles.title4,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            NexioText(
                text = summary,
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            if (action != null) {
                Spacer(Modifier.height(4.dp))
                action()
            }
        }
    }
}
