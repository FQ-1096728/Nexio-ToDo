package com.youxu.todo.diag

import android.annotation.SuppressLint
import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.MediaStore
import android.system.Os
import android.system.OsConstants
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/** 启动提示类型：崩溃报告 / 上次启动未完成 / 开启材质后闪退 / 升级后的安全启动。 */
enum class StartupNoticeKind {
    Crash,
    Incomplete,
    TrialRevert,
    SafeSwitch,
}

/**
 * 启动后需要展示给用户的提示。
 * [report] 非空时可复制；[fileHint] 是已保存到“下载”目录的崩溃文件位置。
 */
data class StartupNotice(
    val kind: StartupNoticeKind,
    val title: String,
    val summary: String,
    val report: String?,
    val fileHint: String? = null,
)

/** 本次启动的材质策略：实际生效档位、需要回写的设置与启动提示。 */
data class LaunchPolicy(
    val materialKey: String,
    val persistMaterialKey: String?,
    val notice: StartupNotice?,
)

/**
 * 启动安全与崩溃记录。
 *
 * - 记录“启动开始 / 首帧完成”，用于识别启动期崩溃（包括没有 Java 堆栈的原生崩溃）；
 * - 未捕获异常时把堆栈、机型、Android 版本与当前材质档位写到 SharedPreferences，
 *   并在 Android 10+ 同步写入公共「下载」目录，方便用户直接把日志发出来；
 * - 上次启动异常、未完成或应用升级后第一次启动时，自动把玻璃材质降为「关闭」，
 *   等首帧成功后再正常使用用户设置。
 */
@SuppressLint("ApplySharedPref")
object CrashDiagnostics {
    private const val PREFS = "youxu_todo_diag"
    private const val KEY_CRASH = "pending_crash"
    private const val KEY_CRASH_FILE = "pending_crash_file"
    private const val KEY_LAUNCHING = "launch_in_progress"
    private const val KEY_LAUNCH_AT = "launch_started_at"
    private const val KEY_LAUNCH_MATERIAL = "launch_material"
    private const val KEY_LAST_VERSION = "last_completed_version"
    private const val KEY_LAST_OK_AT = "last_completed_at"
    private const val KEY_TRIAL_ACTIVE = "material_trial_active"
    private const val KEY_TRIAL_MATERIAL = "material_trial_key"
    private const val KEY_TRIAL_TOKEN = "material_trial_token"
    private const val TRIAL_WINDOW_MS = 8_000L

    private val validLevels = setOf("soft", "liquid", "frosted", "none")
    private val handling = AtomicBoolean(false)
    private var preparedInProcess = false

    /** 在 Application.onCreate 中调用，捕获任何线程上的未处理异常。 */
    fun install(app: Application) {
        safeCall {
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            if (previous is CrashHandler) return
            Thread.setDefaultUncaughtExceptionHandler(
                CrashHandler(app.applicationContext, previous),
            )
        }
    }

    /** 应用版本号（versionCode）。 */
    fun versionCode(context: Context): Int = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            info.versionCode
        }
    }.getOrDefault(0)

    private fun versionName(context: Context): String = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.versionName ?: "?"
    }.getOrDefault("?")

    /**
     * 解析本次启动策略，并在读取旧标记后写入新的“启动中”标记。
     * 必须在 setContent 之前调用。
     */
    fun prepareLaunch(context: Context, versionCode: Int, savedMaterialKey: String): LaunchPolicy {
        val app = context.applicationContext
        val safeSavedKey = savedMaterialKey.takeIf { it in validLevels } ?: "none"
        // Activity 因配置变化等同进程重建时，不重复判定启动状态，也不打断进行中的材质试用
        if (preparedInProcess) {
            return LaunchPolicy(materialKey = safeSavedKey, persistMaterialKey = null, notice = null)
        }
        preparedInProcess = true
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val pendingCrash = prefs.getString(KEY_CRASH, null)
        val crashFile = prefs.getString(KEY_CRASH_FILE, null)
        val wasLaunching = prefs.getBoolean(KEY_LAUNCHING, false)
        val lastVersion = prefs.getInt(KEY_LAST_VERSION, 0)
        val versionChanged = lastVersion != versionCode
        val lastLaunchMaterial = prefs.getString(KEY_LAUNCH_MATERIAL, "unknown") ?: "unknown"
        val trialMaterial = prefs.getString(KEY_TRIAL_MATERIAL, null)
            ?.takeIf { prefs.getBoolean(KEY_TRIAL_ACTIVE, false) && it in validLevels && it != "none" }
        val savedKey = safeSavedKey
        val hasCrash = !pendingCrash.isNullOrBlank()

        val forceSafe = hasCrash || wasLaunching || trialMaterial != null || versionChanged
        val effectiveKey = if (forceSafe) "none" else savedKey
        val persistKey = if (forceSafe && savedKey != "none") "none" else null

        val notice = when {
            hasCrash -> StartupNotice(
                kind = StartupNoticeKind.Crash,
                title = "上次启动出现异常",
                summary = "为避免再次闪退，本次已自动关闭玻璃材质并以安全模式启动。你可以复制下方错误信息发给开发者；完整日志也已保存到「下载」目录。",
                report = pendingCrash,
                fileHint = crashFile,
            )

            wasLaunching -> StartupNotice(
                kind = StartupNoticeKind.Incomplete,
                title = "上次启动未完成",
                summary = "上次启动没有完成首帧绘制，本次已自动关闭玻璃材质。可能是系统终止了进程或发生了原生崩溃。",
                report = buildIncompleteReport(app, lastLaunchMaterial),
            )

            trialMaterial != null -> StartupNotice(
                kind = StartupNoticeKind.TrialRevert,
                title = "玻璃材质已自动关闭",
                summary = "上次开启「${materialLabel(trialMaterial)}」后应用异常退出，且没有捕获到 Java 异常（可能是原生崩溃）。为避免继续闪退，本次已自动切回「关闭」，你可以在设置中重新尝试。",
                report = buildTrialReport(app, trialMaterial),
            )

            versionChanged && savedKey != "none" -> StartupNotice(
                kind = StartupNoticeKind.SafeSwitch,
                title = "已启用兼容启动",
                summary = "为避免升级后启动闪退，本次更新首次启动暂时把玻璃材质切回「关闭」。应用可以正常使用；如需玻璃效果，请到「设置 → 玻璃材质」手动开启。若开启后闪退，下次启动会自动恢复为「关闭」并显示错误信息。",
                report = null,
            )

            else -> null
        }

        // 用 commit 保证异常发生前“启动中”状态已落盘；已处理的试用标记同时清掉。
        safeCall {
            prefs.edit()
                .putBoolean(KEY_LAUNCHING, true)
                .putLong(KEY_LAUNCH_AT, System.currentTimeMillis())
                .putString(KEY_LAUNCH_MATERIAL, effectiveKey)
                .remove(KEY_TRIAL_ACTIVE)
                .remove(KEY_TRIAL_MATERIAL)
                .remove(KEY_TRIAL_TOKEN)
                .commit()
        }
        return LaunchPolicy(
            materialKey = effectiveKey,
            persistMaterialKey = persistKey,
            notice = notice,
        )
    }

    /**
     * 用户在设置里切换玻璃材质时调用：
     * - 同步记录当前材质，方便之后崩溃报告给出准确档位；
     * - 非「关闭」档位开启 8 秒试用期：期间如果发生原生闪退（Java 崩溃由全局处理器记录），
     *   试用标记来不及清除，下次启动会自动切回「关闭」并提示；
     * - 进程存活超过试用期后清除标记，之后正常启动沿用它。
     */
    fun noteMaterialSelected(context: Context, key: String) {
        safeCall {
            val app = context.applicationContext
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val validKey = key.takeIf { it in validLevels } ?: "none"
            val token = System.nanoTime()
            val editor = prefs.edit().putString(KEY_LAUNCH_MATERIAL, validKey)
            if (validKey == "none") {
                editor.remove(KEY_TRIAL_ACTIVE)
                    .remove(KEY_TRIAL_MATERIAL)
                    .remove(KEY_TRIAL_TOKEN)
            } else {
                editor.putBoolean(KEY_TRIAL_ACTIVE, true)
                    .putString(KEY_TRIAL_MATERIAL, validKey)
                    .putLong(KEY_TRIAL_TOKEN, token)
            }
            editor.apply()
            if (validKey != "none") {
                Handler(Looper.getMainLooper()).postDelayed({
                    safeCall {
                        val current = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        if (current.getBoolean(KEY_TRIAL_ACTIVE, false) &&
                            current.getLong(KEY_TRIAL_TOKEN, -1L) == token
                        ) {
                            current.edit()
                                .remove(KEY_TRIAL_ACTIVE)
                                .remove(KEY_TRIAL_MATERIAL)
                                .remove(KEY_TRIAL_TOKEN)
                                .apply()
                        }
                    }
                }, TRIAL_WINDOW_MS)
            }
        }
    }

    private fun materialLabel(key: String): String = when (key) {
        "soft" -> "柔光玻璃"
        "liquid" -> "液态玻璃"
        "frosted" -> "清透磨砂"
        else -> "关闭"
    }

    /** 首帧完整绘制成功后调用：清除“启动中”，并记录本次版本已成功启动过。 */
    fun markFirstFrame(context: Context) {
        safeCall {
            val app = context.applicationContext
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean(KEY_LAUNCHING, false)
                .putInt(KEY_LAST_VERSION, versionCode(app))
                .putLong(KEY_LAST_OK_AT, System.currentTimeMillis())
                .commit()
        }
    }

    /** 用户关闭启动异常提示后调用，清掉待展示的崩溃信息。 */
    fun dismissNotice(context: Context) {
        safeCall {
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.edit()
                .remove(KEY_CRASH)
                .remove(KEY_CRASH_FILE)
                .commit()
        }
    }

    private class CrashHandler(
        private val appContext: Context,
        private val previous: Thread.UncaughtExceptionHandler?,
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            if (handling.compareAndSet(false, true)) {
                safeCall { record(appContext, thread, throwable) }
            }
            // 交还给系统默认处理器，保持原本的崩溃退出流程。
            if (previous != null && previous !== this) {
                previous.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }

    private fun record(app: Context, thread: Thread, throwable: Throwable) {
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val material = prefs.getString(KEY_LAUNCH_MATERIAL, "unknown") ?: "unknown"
        val launchAt = prefs.getLong(KEY_LAUNCH_AT, 0L)
        val launching = prefs.getBoolean(KEY_LAUNCHING, false)
        val report = buildCrashReport(
            app = app,
            now = now,
            material = material,
            launchAt = launchAt,
            launching = launching,
            thread = thread,
            throwable = throwable,
        )
        prefs.edit()
            .putString(KEY_CRASH, report)
            .commit()
        val savedTo = writeCrashFile(app, report, now)
        if (savedTo != null) {
            prefs.edit().putString(KEY_CRASH_FILE, savedTo).commit()
        }
    }

    private fun buildCrashReport(
        app: Context,
        now: Long,
        material: String,
        launchAt: Long,
        launching: Boolean,
        thread: Thread,
        throwable: Throwable,
    ): String = buildString {
        append("Nexio待办崩溃诊断\n")
        append("时间: ").append(formatTime(now)).append('\n')
        append("版本: ").append(versionName(app)).append(" (").append(versionCode(app)).append(")\n")
        appendDeviceInfo(this, app)
        append("材质档位: ").append(material).append('\n')
        append("启动阶段: ").append(if (launching) "首帧绘制前" else "首帧已完成").append('\n')
        if (launchAt > 0L) {
            append("本次启动开始: ").append(formatTime(launchAt)).append('\n')
        }
        append("线程: ").append(thread.name).append("\n")
        append("异常:\n")
        append(Log.getStackTraceString(throwable))
        append('\n')
    }

    private fun buildIncompleteReport(app: Context, materialKey: String): String = buildString {
        append("Nexio待办启动诊断\n")
        append("时间: ").append(formatTime(System.currentTimeMillis())).append('\n')
        append("版本: ").append(versionName(app)).append(" (").append(versionCode(app)).append(")\n")
        appendDeviceInfo(this, app)
        append("材质档位: ").append(materialKey).append('\n')
        append("说明: 上次启动在首帧绘制完成前中断，没有捕获到 Java 异常（可能是原生崩溃、系统回收或强制停止）。\n")
    }

    private fun buildTrialReport(app: Context, materialKey: String): String = buildString {
        append("Nexio待办材质试用诊断\n")
        append("时间: ").append(formatTime(System.currentTimeMillis())).append('\n')
        append("版本: ").append(versionName(app)).append(" (").append(versionCode(app)).append(")\n")
        appendDeviceInfo(this, app)
        append("材质档位: ").append(materialKey).append('\n')
        append("说明: 在设置中开启「").append(materialLabel(materialKey))
            .append("」后 8 秒内应用异常退出，未捕获到 Java 异常（可能是原生渲染崩溃）。下次启动已自动切回「关闭」。\n")
    }

    private fun appendDeviceInfo(sb: StringBuilder, app: Context) {
        sb.append("机型: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
        sb.append("Android: ").append(Build.VERSION.RELEASE)
            .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
        sb.append("ABI: ").append(Build.SUPPORTED_ABIS.joinToString(", ")).append('\n')
        val page = runCatching { Os.sysconf(OsConstants._SC_PAGESIZE) }.getOrNull()
        if (page != null && page > 0L) {
            sb.append("内存页: ").append(page / 1024L).append(" KB\n")
        }
        sb.append("包名: ").append(app.packageName).append('\n')
    }

    private fun formatTime(time: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(time))

    private inline fun safeCall(block: () -> Unit) {
        try {
            block()
        } catch (_: Throwable) {
            // 诊断逻辑绝不能影响应用正常流程或崩溃退出
        }
    }

    /**
     * 把崩溃文本保存成用户可见的文件：Android 10+ 写入公共「下载」目录；
     * 更低版本退回应用专属外部目录（不申请存储权限）。
     */
    private fun writeCrashFile(app: Context, text: String, time: Long): String? = runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(time))
        val name = "youxu_todo_crash_$stamp.txt"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = app.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching null
            val stream = resolver.openOutputStream(uri) ?: return@runCatching null
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            val done = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, done, null, null)
            "下载/$name"
        } else {
            val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir
            val file = File(dir, name)
            file.writeText(text, Charsets.UTF_8)
            file.absolutePath
        }
    }.getOrNull()
}
