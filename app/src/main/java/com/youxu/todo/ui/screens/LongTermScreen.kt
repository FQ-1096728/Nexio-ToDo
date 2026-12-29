package com.youxu.todo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Months
import com.haooz.nexioui.progressindicator.LinearProgressIndicator
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.youxu.todo.data.AppData
import com.youxu.todo.data.DateUtils
import com.youxu.todo.data.Task
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.ui.components.EmptyStateCard
import com.youxu.todo.ui.components.LongTermCard
import com.youxu.todo.ui.theme.appShadow

/** 长期目标页：按截止日排序的目标卡片，里程碑勾选直接累计进度。 */
@Composable
fun LongTermScreen(
    data: AppData,
    repository: TodoRepository,
    listState: LazyListState,
    behavior: SharedScrollBehavior,
    contentPadding: PaddingValues,
    backdrop: GlassBackdrop,
    onEditTask: (Task) -> Unit,
    onAddTask: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val today = DateUtils.today()
    var statusIndex by rememberSaveable { mutableIntStateOf(0) }

    val all = data.tasks.filter { it.isLongTerm }
    val active = all
        .filter { !it.completed }
        .sortedWith(compareBy<Task> { it.dueAt ?: Long.MAX_VALUE }.thenBy { it.priority.ordinal })
    val done = all
        .filter { it.completed }
        .sortedByDescending { it.completedAt ?: 0L }
    val visible = when (statusIndex) {
        0 -> active
        1 -> done
        else -> active + done
    }
    val avgProgress = if (active.isEmpty()) 0f else active.map { it.progress }.average().toFloat()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .scrollEdge(listState, behavior)
            .nestedScroll(behavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (all.isNotEmpty()) {
            item(key = "long-summary") {
                LongTermSummaryCard(
                    activeCount = active.size,
                    doneCount = done.size,
                    avgProgress = avgProgress,
                )
            }
            item(key = "long-filter") {
                SegmentedControl(
                    options = listOf("进行中 ${active.size}", "已完成 ${done.size}", "全部 ${all.size}"),
                    selectedIndex = statusIndex,
                    onSelect = { statusIndex = it },
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        when {
            all.isEmpty() -> {
                item(key = "long-empty-all") {
                    EmptyStateCard(
                        icon = NexioIcons.Months,
                        title = "还没有长期目标",
                        summary = "拆成里程碑，逐步推进",
                        action = {
                            Button(
                                onClick = onAddTask,
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Icon(
                                    imageVector = NexioIcons.Add,
                                    contentDescription = null,
                                    tint = LocalContentColor.current,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                NexioText(
                                    text = "新建长期目标",
                                    style = NexioTheme.textStyles.button,
                                    color = LocalContentColor.current,
                                )
                            }
                        },
                    )
                }
            }

            visible.isEmpty() -> {
                item(key = "long-empty-group") {
                    EmptyStateCard(
                        icon = NexioIcons.Months,
                        title = if (statusIndex == 1) "还没有完成的目标" else "这个分组里暂时没有目标",
                        summary = "点击右下角 + 新建",
                    )
                }
            }

            else -> {
                items(items = visible, key = { "long-${it.id}" }) { task ->
                    LongTermCard(
                        task = task,
                        today = today,
                        onToggleMilestone = { milestoneId -> repository.toggleMilestone(task.id, milestoneId) },
                        onEdit = { onEditTask(task) },
                        onToggleCompleted = { repository.toggleLongTermCompleted(task.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LongTermSummaryCard(
    activeCount: Int,
    doneCount: Int,
    avgProgress: Float,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth().appShadow(),
        insideMargin = PaddingValues(18.dp),
        colors = CardDefaults.defaultColors(
            color = scheme.tertiaryContainer,
            contentColor = scheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                NexioText(
                    text = "长期目标概览",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(4.dp))
                NexioText(
                    text = "$activeCount 个进行中 · $doneCount 个已完成",
                    style = NexioTheme.textStyles.title4,
                    color = scheme.onSurface,
                )
            }
            NexioText(
                text = "${(avgProgress * 100f).toInt()}%",
                style = NexioTheme.textStyles.title2,
                color = scheme.primary,
            )
        }
        Spacer(Modifier.height(12.dp))
        NexioText(
            text = "进行中目标的平均进度",
            style = NexioTheme.textStyles.footnote1,
            color = scheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = avgProgress,
            modifier = Modifier.fillMaxWidth(),
            height = 8.dp,
        )
    }
}
