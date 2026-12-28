package com.youxu.todo.diag

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 功能日志录制：用户手动开始后把应用关键操作按时间写入本机日志文件，
 * 停止后保留最近一次日志，可在「关于应用」中通过系统分享发送。
 */
object FeatureLogRecorder {
    private val lock = Any()

    /** 每次新建格式化器，避免跨线程共享 SimpleDateFormat。 */
    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording.asStateFlow()

    private val _logFile = MutableStateFlow<File?>(null)
    val logFile: StateFlow<File?> = _logFile.asStateFlow()

    fun start(context: Context): File {
        val dir = File(context.applicationContext.filesDir, "feature_logs").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "nexio-feature-$stamp.log")
        file.writeText(
            buildString {
                append("Nexio待办功能日志\n")
                append("开始时间: ").append(timestamp()).append('\n')
                append("----------------------------------------\n")
            },
            Charsets.UTF_8,
        )
        _logFile.value = file
        _recording.value = true
        log("录制开始")
        return file
    }

    fun stop() {
        if (!_recording.value) return
        log("录制结束")
        _recording.value = false
    }

    fun toggle(context: Context): Boolean {
        return if (_recording.value) {
            stop()
            false
        } else {
            start(context)
            true
        }
    }

    fun log(event: String) {
        if (!_recording.value) return
        val file = _logFile.value ?: return
        val line = "${timestamp()}  $event\n"
        synchronized(lock) {
            try {
                file.appendText(line, Charsets.UTF_8)
            } catch (_: Throwable) {
                // 日志写入失败不影响正常功能
            }
        }
    }

    fun currentText(): String? {
        val file = _logFile.value ?: return null
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    /** 通过系统分享面板发送当前日志文本；没有可分享日志时返回 false。 */
    fun share(context: Context): Boolean {
        val text = currentText()?.takeIf { it.isNotBlank() } ?: return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Nexio待办功能日志")
            putExtra(Intent.EXTRA_TEXT, text.take(200_000))
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, "分享功能日志"))
        }.isSuccess
    }
}
