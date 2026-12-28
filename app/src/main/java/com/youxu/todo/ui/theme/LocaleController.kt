package com.youxu.todo.ui.theme

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import com.youxu.todo.data.AppLanguage
import java.util.Locale

/**
 * 应用语言：把设置页选择的语言写入独立偏好，并在 Activity 重建时通过
 * attachBaseContext 包装 Configuration，使系统资源语言（日期/数字/字符串资源）随应用语言切换。
 */
object LocaleController {
    private const val PREFS = "youxu_todo_locale"
    private const val KEY_TAG = "language_tag"

    fun savedTag(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return AppLanguage.fromTag(prefs.getString(KEY_TAG, AppLanguage.SYSTEM.tag)).tag
    }

    fun persist(context: Context, tag: String) {
        val normalized = AppLanguage.fromTag(tag).tag
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TAG, normalized)
            .apply()
    }

    /** 在 Activity.attachBaseContext 中调用，返回按当前应用语言包装后的 Context。 */
    @SuppressLint("AppBundleLocaleChanges")
    fun wrap(base: Context): Context {
        val tag = savedTag(base)
        if (tag == AppLanguage.SYSTEM.tag) {
            // 跟随系统：恢复默认 Locale，避免上一次手动选择的语言残留
            try {
                Locale.setDefault(base.resources.configuration.locales[0])
            } catch (_: Throwable) {
                // 读取系统 Locale 失败时保持现状
            }
            return base
        }
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    /** 更新语言偏好；语言变化时重建 Activity 让新 Configuration 立即生效。 */
    fun apply(context: Context, tag: String) {
        val normalized = AppLanguage.fromTag(tag).tag
        val previous = savedTag(context)
        persist(context, normalized)
        if (previous != normalized) {
            context.findActivity()?.recreate()
        }
    }

    private fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
