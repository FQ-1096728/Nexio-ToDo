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
 * 录制状态落盘到 SharedPreferences：进程被杀 / 崩溃后再次启动会恢复上一次日志并标记为可分享。
 */
object FeatureLogRecorder {
    private val lock = Any()
    private const val PREFS = "youxu_todo_feature_log"
    private const val KEY_FILE = "last_file"
    private const val KEY_RECORDING = "recording"
    private const val KEY_REASON = "ready_reason"
    private const val KEY_STARTED_AT = "started_at"

    private var appContext: Context? = null

    /** 每次新建格式化器，避免跨线程共享 SimpleDateFormat。 */
    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording.asStateFlow()

    private val _logFile = MutableStateFlow<File?>(null)
    val logFile: StateFlow<File?> = _logFile.asStateFlow()

    private val _startedAtMs = MutableStateFlow(0L)
    val startedAtMs: StateFlow<Long> = _startedAtMs.asStateFlow()

    /** 录制结束原因：manual / crash / process_killed / timeout_30min；null 表示未结束或暂无日志。 */
    private val _readyReason = MutableStateFlow<String?>(null)
    val readyReason: StateFlow<String?> = _readyReason.asStateFlow()

    /** 单次录制上限：30 分钟（与 Nexio课程表 功能日志录制一致）。 */
    const val MAX_RECORD_MS: Long = 30 * 60 * 1000L

    fun recordingElapsedMs(): Long {
        val start = _startedAtMs.value
        return if (_recording.value && start > 0L) (System.currentTimeMillis() - start).coerceAtLeast(0L) else 0L
    }

    /** 到 30 分钟自动结束录制。 */
    fun ensureRecordingNotExpired() {
        if (_recording.value && recordingElapsedMs() >= MAX_RECORD_MS) stop("timeout_30min")
    }

    /** 启动时调用：恢复上次被中断的录制（进程被杀 / 崩溃后日志仍可分享）。 */
    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        if (_recording.value) return
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val path = prefs.getString(KEY_FILE, null) ?: return
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return
        _logFile.value = file
        val wasRecording = prefs.getBoolean(KEY_RECORDING, false)
        if (wasRecording) {
            // 上次录制未正常结束：按进程被杀 / 异常退出处理
            val reason = prefs.getString(KEY_REASON, null)?.takeIf { it.isNotBlank() } ?: "process_killed"
            _readyReason.value = reason
            prefs.edit()
                .putBoolean(KEY_RECORDING, false)
                .putString(KEY_REASON, reason)
                .putLong(KEY_STARTED_AT, 0L)
                .apply()
        } else {
            _readyReason.value = prefs.getString(KEY_REASON, null)
        }
    }

    /** 标记最近一次录制因崩溃结束（崩溃上报时调用）。 */
    fun markCrashEnded(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_RECORDING, false)) {
            prefs.edit()
                .putBoolean(KEY_RECORDING, false)
                .putString(KEY_REASON, "crash")
                .putLong(KEY_STARTED_AT, 0L)
                .apply()
        }
    }

    fun start(context: Context): File {
        val app = context.applicationContext
        appContext = app
        val dir = File(app.filesDir, "feature_logs").apply { mkdirs() }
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
        val now = System.currentTimeMillis()
        _logFile.value = file
        _startedAtMs.value = now
        _readyReason.value = null
        _recording.value = true
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_FILE, file.absolutePath)
            .putBoolean(KEY_RECORDING, true)
            .putString(KEY_REASON, "")
            .putLong(KEY_STARTED_AT, now)
            .apply()
        log("录制开始")
        return file
    }

    fun stop(reason: String = "manual") {
        if (!_recording.value) return
        log("录制结束")
        _recording.value = false
        _startedAtMs.value = 0L
        _readyReason.value = reason
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putBoolean(KEY_RECORDING, false)
            ?.putString(KEY_REASON, reason)
            ?.putLong(KEY_STARTED_AT, 0L)
            ?.apply()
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
