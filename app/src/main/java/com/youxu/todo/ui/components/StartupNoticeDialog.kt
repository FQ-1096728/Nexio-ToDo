package com.youxu.todo.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.youxu.todo.diag.StartupNotice

/**
 * 启动异常 / 安全启动提示。
 *
 * 在页面的 NexioUI Scaffold 内容槽内声明，自动注册到 Scaffold 的弹层宿主；
 * 崩溃报告可滚动查看，并支持一键复制完整文本。
 */
@Composable
fun StartupNoticeDialog(
    notice: StartupNotice?,
    backdrop: GlassBackdrop?,
    onDismiss: () -> Unit,
) {
    val current = notice ?: return
    val scheme = NexioTheme.colorScheme
    val context = LocalContext.current
    var copied by remember(current) { mutableStateOf(false) }

    val displayReport = remember(current) {
        current.report?.let { report ->
            val lines = report.lines()
            val preview = lines.take(16).joinToString("\n")
            val clipped = if (preview.length > 1400) preview.take(1400) else preview
            if (lines.size > 16 || preview.length > 1400) {
                "$clipped\n…（完整内容请点「复制错误信息」）"
            } else {
                clipped
            }
        }
    }

    OverlayDialog(
        show = true,
        title = current.title,
        summary = buildString {
            append(current.summary)
            if (!current.fileHint.isNullOrBlank()) {
                append("\n完整日志已保存到：")
                append(current.fileHint)
            }
        },
        liquidGlassBackdrop = backdrop,
        onDismissRequest = onDismiss,
    ) {
        Spacer(Modifier.height(12.dp))
        if (displayReport != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .continuousBackground(scheme.surfaceContainer, 14.dp)
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                NexioText(
                    text = displayReport,
                    style = NexioTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (displayReport != null) {
                FlatTextButton(
                    text = if (copied) "已复制" else "复制错误信息",
                    onClick = {
                        copyToClipboard(context, current.report)
                        copied = true
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(
                        color = scheme.primary,
                        textColor = scheme.primary,
                    ),
                )
            }
            FlatTextButton(
                text = "知道了",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

private fun copyToClipboard(context: Context, text: String?) {
    if (text.isNullOrBlank()) return
    try {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("Nexio待办启动错误信息", text))
    } catch (_: Throwable) {
        // 剪贴板服务不可用时忽略，不影响关闭弹窗
    }
}
