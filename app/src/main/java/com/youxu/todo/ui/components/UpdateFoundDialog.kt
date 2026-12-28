package com.youxu.todo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.data.UpdateCheckResult
import com.youxu.todo.data.UpdateChecker

/**
 * 启动时自动检查更新发现新版本后的提醒弹窗（参考 Nexio Schedule 的更新提醒弹窗）：
 * 标题 + 版本信息 + 更新要点 + 「忽略本次」/「前往更新」两个操作。
 */
@Composable
fun UpdateFoundDialog(
    result: UpdateCheckResult?,
    currentVersion: String,
    backdrop: GlassBackdrop?,
    onSkipVersion: (String) -> Unit,
    onGoUpdate: () -> Unit,
) {
    val current = result ?: return
    if (!current.hasUpdate) return
    val scheme = NexioTheme.colorScheme
    val info = current.info
    val items = UpdateChecker.splitChangelog(info.notes)

    OverlayDialog(
        show = true,
        title = "发现新版本 ${info.tagName}",
        summary = "当前 $currentVersion → 最新 ${info.tagName}",
        liquidGlassBackdrop = backdrop,
        onDismissRequest = { onSkipVersion(info.tagName) },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (items.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .heightIn(max = 200.dp)
                        .continuousBackground(scheme.surfaceContainer, 14.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items.forEach { item ->
                        NexioText(
                            text = "· $item",
                            style = NexioTheme.textStyles.footnote1,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlatTextButton(
                    text = "忽略本次",
                    onClick = { onSkipVersion(info.tagName) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(color = scheme.primary, textColor = scheme.primary),
                )
                FlatTextButton(
                    text = "前往更新",
                    onClick = onGoUpdate,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}
