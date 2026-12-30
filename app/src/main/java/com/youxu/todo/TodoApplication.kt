package com.youxu.todo

import android.app.Application
import com.youxu.todo.diag.CrashDiagnostics
import com.youxu.todo.diag.FeatureLogRecorder

/** 应用入口：先安装崩溃记录器，保证启动阶段的异常也能落盘供下次启动提示。 */
class TodoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashDiagnostics.install(this)
        // 恢复上次被中断的功能日志录制（进程被杀 / 崩溃后日志仍可在关于页分享）
        FeatureLogRecorder.init(this)
    }
}
