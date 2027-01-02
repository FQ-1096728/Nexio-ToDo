package com.youxu.todo.data

import java.util.UUID

/** 新建记录时使用的唯一 ID。 */
fun newId(): String = UUID.randomUUID().toString()

/** 预设常用标签：首次使用与旧数据迁移时自动补齐；用户可像自定义标签一样长按批量删除。 */
val PresetTags: List<String> = listOf("工作", "学习", "生活", "健康", "家庭", "灵感")

/** 单个标签允许的最大字符数。 */
const val MAX_TAG_LENGTH: Int = 12

/** 清理用户输入的标签名：去首尾空白与开头的 # 号，并限制最大长度。 */
fun cleanTagName(raw: String): String =
    raw.trim().trimStart('#', '＃').trim().take(MAX_TAG_LENGTH)

/** 任务优先级：P0 紧急 > P1 重要 > P2 普通 > P3 低。 */
enum class Priority(val label: String, val desc: String) {
    P0("紧急", "重要且紧急 · 立即处理"),
    P1("重要", "重要不紧急 · 计划推进"),
    P2("普通", "紧急不重要 · 尽快完成"),
    P3("低", "不重要不紧急 · 有空再做"),
}

/** 任务类型：单次任务、带里程碑的长期目标，或在新建事项页里直接创建打卡习惯。 */
enum class TaskKind(val label: String) {
    SIMPLE("单次任务"),
    LONG_TERM("长期目标"),
    HABIT("打卡任务"),
}

/** 长期目标下的里程碑。 */
data class Milestone(
    val id: String = "",
    val title: String = "",
    val done: Boolean = false,
)

/** 一条待办 / 长期目标。dueAt 为 null 表示没有截止时间。 */
data class Task(
    val id: String = "",
    val title: String = "",
    val notes: String = "",
    val priority: Priority = Priority.P2,
    val kind: TaskKind = TaskKind.SIMPLE,
    val dueAt: Long? = null,
    val hasTime: Boolean = false,
    val completed: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = 0L,
    val alarmEnabled: Boolean = false,
    val linkSystemAlarm: Boolean = false,
    val linkSystemCalendar: Boolean = false,
    /** 同步到系统日历时写入的日程事件 ID，用于后续更新 / 取消。 */
    val systemCalendarEventId: Long? = null,
    val milestones: List<Milestone> = emptyList(),
    /** 关联标签名，均来自 [AppData.tags]。 */
    val tags: List<String> = emptyList(),
) {
    val isLongTerm: Boolean get() = kind == TaskKind.LONG_TERM

    /** 长期目标按里程碑完成度计算进度；单次任务完成为 1。 */
    val progress: Float
        get() = when {
            isLongTerm && milestones.isNotEmpty() -> milestones.count { it.done }.toFloat() / milestones.size
            completed -> 1f
            else -> 0f
        }

    val progressPercent: Int get() = (progress * 100f).toInt()

    val doneMilestones: Int get() = milestones.count { it.done }
}

/** 打卡周期：每日 / 每周 / 每月 / 每年，具体日期以习惯创建日为锚点。 */
enum class HabitPeriod(
    val label: String,
    val streakUnit: String,
    val summary: String,
) {
    DAILY("每日", "天", "每天打卡"),
    WEEKLY("每周", "周", "每周打卡一次（按创建日所在星期）"),
    MONTHLY("每月", "月", "每月打卡一次（按创建日日期）"),
    YEARLY("每年", "年", "每年打卡一次（按创建日月日）"),
}

/** 打卡习惯：period 为打卡周期，旧版 weekdays 仅用于数据迁移。 */
data class Habit(
    val id: String = "",
    val name: String = "",
    val note: String = "",
    val period: HabitPeriod = HabitPeriod.DAILY,
    /** 旧版「每周打卡日」（ISO 星期序号），仅用于读取历史数据迁移为 period。 */
    val weekdays: List<Int>? = null,
    val reminderHour: Int? = null,
    val reminderMinute: Int = 0,
    val linkSystemAlarm: Boolean = false,
    val createdAt: Long = 0L,
    /** 已打卡日期，格式 yyyy-MM-dd。 */
    val checkIns: List<String> = emptyList(),
    /** 关联标签名，均来自 [AppData.tags]。 */
    val tags: List<String> = emptyList(),
) {
    val hasReminder: Boolean get() = reminderHour != null
    val isDaily: Boolean get() = period == HabitPeriod.DAILY
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

/** 应用语言选项：tag 为 BCP 47 语言标签，system 表示跟随系统。 */
enum class AppLanguage(val tag: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    SIMPLIFIED_CHINESE("zh-CN", "简体中文"),
    ENGLISH("en", "English");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}

/**
 * 应用设置：materialLevel 取 soft / liquid / frosted / none。
 * 默认使用柔光玻璃（soft，SoftGlass 渲染方案）；若渲染异常由 CrashDiagnostics 自动回退到关闭。
 */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** 莫奈取色（Android 12+ 跟随系统壁纸配色）。 */
    val monetColor: Boolean = false,
    val materialLevel: String = "soft",
    /** 顶栏「渐进模糊样式」：default = 默认样式，coui = COUI 样式（两遍可变半径高斯）。 */
    val progressiveBlurStyle: String = "default",
    /** 小米超级岛光效开关（应用个性化 · 外观材质卡内）。 */
    val superIslandGlow: Boolean = false,
    /** 是否已完成「默认柔光玻璃」的一次性迁移：旧版本默认值为关闭，升级后自动切为柔光。 */
    val glassSoftDefaultApplied: Boolean = false,
    val languageTag: String = AppLanguage.SYSTEM.tag,
    /** 主界面风格：default = 默认模式，immersive = 沉浸模式（隐藏底部导航）。 */
    val mainUiStyle: String = "default",
    /** 首次启动默认显示的首页：today / all / calendar。 */
    val defaultHomepage: String = "today",
    /** 预测性返回动画；null 表示尚未写入（按默认开启处理）。 */
    val predictiveBack: Boolean? = null,
    /** 应用触感反馈；null 表示尚未写入（按默认开启处理）。 */
    val hapticFeedback: Boolean? = null,
    /** 是否已完成首次启动引导；false 时在启动后显示引导界面。 */
    val onboardingCompleted: Boolean = false,
    /** 用户通过系统文件夹选择器选定的备份目录（SAF tree URI）；为空表示默认公共 Download 目录。 */
    val backupFolderUri: String = "",
    val webDavUrl: String = "",
    val webDavUser: String = "",
    val webDavPassword: String = "",
    val webDavDir: String = "NexioToDo",
    val webDavAutoUpload: Boolean = false,
    val lastBackupAt: Long = 0L,
    /** 软件更新源 key，对应 [UpdateSource.key]；默认国内镜像（gh-proxy，失败回退 GitHub 官方源）。 */
    val updateSourceKey: String = UpdateSource.GITEE.key,
    /** 更新通道：stable（稳定版）/ beta（Beta）。 */
    val updateChannel: String = "stable",
    /** 更新页自动检查的最近日期（yyyy-MM-dd，同一天只自动检查一次）。 */
    val updateLastCheckDate: String = "",
    /** 启动时自动检查更新。 */
    val updateAutoCheck: Boolean = true,
    /** 发现新版本时弹窗提醒。 */
    val updateReminder: Boolean = true,
    /** 用户选择「忽略本次」的版本 tag；自动检查时不再提醒该版本。 */
    val updateSkippedTag: String = "",
)

/** 预测性返回动画是否开启（未写入时默认开启）。 */
val AppSettings.predictiveBackEnabled: Boolean get() = predictiveBack != false

/** 应用触感反馈是否开启（未写入时默认开启）。 */
val AppSettings.hapticFeedbackEnabled: Boolean get() = hapticFeedback != false

data class AppData(
    val tasks: List<Task> = emptyList(),
    val habits: List<Habit> = emptyList(),
    /** 可用标签：默认初始为 [PresetTags]，用户可自行删除预设或添加自定义标签。 */
    val tags: List<String> = PresetTags,
    val settings: AppSettings = AppSettings(),
)
