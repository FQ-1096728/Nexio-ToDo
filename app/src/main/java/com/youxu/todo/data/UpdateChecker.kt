package com.youxu.todo.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * 软件更新下载源（复刻 Nexio课程表更新设置：国内镜像 / GitHub 两个选项）：
 * - 国内镜像：gh-proxy 加速访问 Nexio待办 的 GitHub Releases（国内网络推荐，失败时自动回退 GitHub 官方源）；
 * - GitHub：直连 GitHub 官方源。
 * 镜像地址规则：镜像前缀 + 原始 GitHub 地址，例如
 * `https://gh-proxy.com/https://api.github.com/repos/...`。
 */
enum class UpdateSource(
    val key: String,
    val label: String,
    /** 更新源选择芯片上的短标签。 */
    val chip: String,
    val summary: String,
    val mirrorPrefix: String?,
) {
    GITEE(
        key = "gitee",
        label = "国内镜像",
        chip = "国内镜像",
        summary = "国内镜像加速（gh-proxy），失败自动回退 GitHub",
        mirrorPrefix = "https://gh-proxy.com/",
    ),
    GITHUB(
        key = "github",
        label = "GitHub",
        chip = "GitHub",
        summary = "直连 GitHub 官方源，适合海外网络",
        mirrorPrefix = null,
    );

    companion object {
        /** 兼容旧数据：旧版本的自动 / 各 gh-proxy 镜像统一映射为国内镜像，github 保持 GitHub。 */
        fun fromKey(key: String?): UpdateSource =
            if (key == GITHUB.key) GITHUB else GITEE
    }
}

/** 从更新源解析出的最新 Release 信息（[downloadUrl] 已按实际命中的更新源拼接好镜像前缀）。 */
data class UpdateInfo(
    val tagName: String,
    val name: String,
    val notes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val assetName: String?,
    val assetSize: Long,
    val downloadUrl: String?,
)

/** 一次检查更新的结果：最新版本信息、实际命中的更新源以及是否有新版本。 */
data class UpdateCheckResult(
    val info: UpdateInfo,
    val sourceKey: String,
    val sourceLabel: String,
    val hasUpdate: Boolean,
)

/** 仓库尚未发布任何 Release。 */
class NoReleaseException : IOException("仓库尚未发布 Release")

/** 更新日志条目（更新页展示）：版本、日期与变更要点。 */
data class ChangelogEntry(
    val version: String,
    val date: String,
    val changes: List<String>,
)

/** 随安装包内置的更新日志（远端暂无 Release 或未获取到更新说明时展示）。 */
val LOCAL_CHANGELOG: List<ChangelogEntry> = listOf(
    ChangelogEntry(
        version = "v0.2-beta26122",
        date = "2027-01-02",
        changes = listOf(
            "⚠️ 重要：本版本更换了应用签名，与以前版本不兼容，无法覆盖安装 —— 请先删除 / 卸载旧版本（含 v0.2-alpha2612 及更早版本）再安装本版本",
            "卸载旧版本会清除应用内数据，建议先在「设置 → 备份与同步」导出备份，安装新版本后再恢复",
            "更新页版本卡进场动画：动画状态改为绘制阶段读取，计时器推迟到首帧布局 / 绘制提交后启动，消除首次进入时的掉帧",
            "版本号逐字上浮合并为单条时间线，减少动画协程与状态刷新",
            "全局顶栏模糊带向下加长 40px",
            "日历单日展开卡片固定为 1087 × 1793 px，改为点击卡片外区域或关闭按钮关闭，不再响应左右返回手势",
        ),
    ),
    ChangelogEntry(
        version = "v0.2-alpha2612",
        date = "2027-01-02",
        changes = listOf(
            "标签管理支持长按批量删除，预设标签也可删除",
            "日历页：顶部改为居中椭圆日期按钮（点击选择年月日），日期格子增加分割线，单日卡片缩短并以 NexioUI 形态转场展开",
            "日历页「今天」按钮移至底部导航栏上方并以导航栏同款玻璃材质渲染",
            "进入设置页使用 NexioUI 弧形弯折动画",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta121",
        date = "2027-01-02",
        changes = listOf(
            "日历页全新改版：全屏月历，左右滑动切换月份；点击日期展开全屏日期卡片，卡片内左右滑动切换相邻日期",
            "任务 / 长期目标 / 打卡习惯编辑器支持删除自定义标签（预设标签不可删除），删除后自动从所有事项移除",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12311",
        date = "2026-12-30",
        changes = listOf(
            "修复了一些bug",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12310",
        date = "2026-12-30",
        changes = listOf(
            "打卡周期选择改为每日 / 每周 / 每月 / 每年，选择按钮位于右侧并可展开选择；打卡计划、连续统计与提醒按所选周期计算",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12309",
        date = "2026-12-30",
        changes = listOf(
            "打卡任务编辑页：高级选项「每周打卡日」改为「打卡周期选择」，星期与周期快捷按钮统一为与应用材质效果一致的选择按钮样式",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12308",
        date = "2026-12-30",
        changes = listOf(
            "今日页总结模块：深色模式背景改为纯黑底 + 月面图片按比例缩放居中，并叠加整卡深度毛玻璃模糊蒙版（保留更多黑色月暗面）",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12307",
        date = "2026-12-30",
        changes = listOf(
            "今日页总结模块：深色模式背景改为月球暗面主题的 SoftGlass 毛玻璃表面（月海暗斑 + 环形山纹理）",
            "首次启动引导新增个性化设置步骤：可选择深浅主题、莫奈取色、材质效果、主界面风格、默认首页与触感反馈",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12306",
        date = "2026-12-30",
        changes = listOf(
            "今日页总结模块：浅色模式背景与深色模式圆装饰改用 SoftGlass 毛玻璃玻璃表面渲染",
            "新增首次启动引导界面：NexioUI 流光背景（BgEffectBackground），先展示欢迎界面与极简功能介绍，再申请软件所需权限",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12305",
        date = "2026-12-30",
        changes = listOf(
            "软件内图标统一改用 NexioUI 图标库（优先级图标替换为 NexioIcons.Pin）",
            "关于应用页面的软件图标放大显示",
            "今日页总结模块：浅色模式改为纯白背景 + 右上角橙色（#FFBF52）弥散模糊圆；深色模式改为墨黑（#333333）背景 + 右下角灰色（#DEDEDE）弥散模糊圆",
            "今日页总结模块进度圆圈加宽，并改为中间透明样式",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12304",
        date = "2026-12-30",
        changes = listOf(
            "删除任务事项卡片四周的阴影 / 发光效果，避免相邻卡片之间的阴影和发光互相重叠",
            "浅色模式应用背景改为 #F5F5F5",
            "新建页一级页面与高级选项二级页面切换时，抽屉高度平滑拉长 / 收回，过渡期间文字采用 NexioUI 模糊散尽效果",
            "关于应用页背景接入 NexioUI 流光背景（BgEffectBackground）",
            "软件更新页进入更新日志的转场改用 NexioUI 弧形弯折动画（Modifier.arcBend）",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12303",
        date = "2026-12-30",
        changes = listOf(
            "修复所有动画首次运行时卡顿的问题：为 Debug 包内置 Baseline Profile（Compose / 应用 / NexioUI / SoftGlass），安装时预编译动画关键代码路径",
            "新建页内容采样层改为半分辨率录制，降低首次弹出动画的整层录制开销",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta12302",
        date = "2026-12-30",
        changes = listOf(
            "修复新建页玻璃材质被渲染成椭圆的问题：为玻璃表面显式指定抽屉的 G2 圆角半径，使玻璃形状贴合新建页抽屉轮廓",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.1-beta1230",
        date = "2026-12-30",
        changes = listOf(
            "优化（删掉）了页面左右滑动切换；优化了新建页的弹出方式",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.0-beta12297",
        date = "2026-12-29",
        changes = listOf(
            "修复打开新建页抽屉时键盘先出现、抽屉要等一会儿才被键盘抬高的问题：键盘到位后再弹出抽屉，首帧即带完整键盘避让高度",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.0-beta12296",
        date = "2026-12-29",
        changes = listOf(
            "主界面底栏切页改为复刻 Nexio课程表 的整条页面横带平移动画（无回弹弹簧，stiffness 320）",
            "左右滑动切页改为独立手势动画：跟手拖动 + 越界阻尼，松手后按初速度弹簧落页（stiffness 300）",
            "底栏点击切页与左右滑动切页使用两套独立动画参数，互不共用",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.0-beta12295",
        date = "2026-12-29",
        changes = listOf(
            "任务事项卡片新增浅色模式四周柔和阴影、深色模式四周主色淡发光",
            "底栏切页动画放慢并增加弹性回弹，滑入时同步轻微缩放与淡入",
            "新建页弹出判定改由 NexioUI BlurBottomSheet 直接处理显示、动画与键盘避让",
            "新建页截止时间「无截止」快捷按钮文字改为「无」",
            "全部页状态分段移除「全部」选项，仅保留「待完成 / 已完成」",
            "今日页总结卡片新增背景装饰：浅色模式大号金色太阳，深色模式新月与星辉，带光晕与悬浮软投影",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.0-beta12294",
        date = "2026-12-29",
        changes = listOf(
            "更新页按 Nexio课程表更新页重做：版本 Hero 卡片、底部玻璃主按钮、更新日志卡与全屏更新日志页",
            "新增更新设置页：更新通道（稳定版 / Beta）、下载源（国内镜像 / GitHub）、自动检查更新与更新提醒",
            "关于应用页重做：滚动收缩的应用头部、应用语言、项目仓库弹窗、开源协议 / 隐私政策、可折叠特别致谢、功能日志录制与页脚版权",
            "应用个性化页重做：浅色 / 深色预览选择、自动切换深色模式、莫奈取色、应用材质效果、渐进模糊样式、小米超级岛光效",
            "新增应用设置：主界面风格（默认 / 沉浸模式）、默认首页、预测性返回动画、应用触感反馈",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.0-beta12293",
        date = "2026-12-29",
        changes = listOf(
            "浅色模式卡片与控件增加柔和阴影，全局切换与页面转场动画整体放慢",
            "今日页总结卡片改为浅色上白下蓝、深色上黑下蓝渐变，右侧文件图标改为玻璃进度圆圈",
            "今日页排序与设置页玻璃材质下拉展开后隐藏原触发按钮，避免与弹层叠字",
            "全部页搜索按钮反馈裁剪在按钮内，搜索栏改用柔光玻璃；「全部」分类不再展示已完成任务",
            "新建页优先级 / 任务类型再次点击已选项收起；主页面与高级选项切换改为底部锚点缩放",
            "新建页弹出前先等待键盘升至最高位再跟随，避免动画分两段跳动",
            "截止时间移除重复说明文字，新增「同步到系统日历」开关并支持写入、更新与移除系统日程",
            "日历页默认折叠仅显示当周，左右切换月份按钮改为玻璃材质，收起 / 展开手势更灵敏",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.0-beta12292",
        date = "2026-12-29",
        changes = listOf(
            "新建 / 编辑页顶栏「完成」改为对称玻璃对勾按钮，与左侧关闭 / 返回按钮同高",
            "新建页垂直间距统一为 30 像素，一级页高度按底部组件距操作导航栏 30 像素自适应",
            "优先级 / 任务类型改为水平弹性双按钮：点击后展开选项，另一按钮缩为圆形图标",
            "新建页弹出自动聚焦标题并唤起键盘；备注、截止日期、分组、里程碑、打卡提醒、每周打卡日迁入「高级选项」二级页",
            "一级页不可滚动、二级页可上下滚动，二级页内容最高点位于顶部返回按钮下方 30 像素",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.0-beta1229",
        date = "2026-12-29",
        changes = listOf(
            "玻璃材质默认柔光，统一由 SoftGlass 渲染（AppGlass 集中调用）",
            "全部页面顶栏新增 NexioUI 渐进模糊",
            "设置页图标放大，玻璃材质改为折叠菜单栏（NexioUI 玻璃下拉）",
            "任务卡片单击弹性展开详情，长按批量编辑本页任务（玻璃按钮）",
            "全部页搜索改为玻璃按钮，点击弹性展开为搜索栏；标签按钮放大为卡片",
            "按标签查看弹层高度自适应内容",
            "全应用动画改用 NexioUI 弹簧与缓动，切换更流畅",
        ),
    ),
    ChangelogEntry(
        version = "v0.1.0-beta12283",
        date = "2026-12-28",
        changes = listOf(
            "深色模式背景改为纯黑",
            "三页签大标题上移并与设置按钮对齐",
            "设置页新增应用个性化、备份与同步、关于应用",
        ),
    ),
)

/**
 * 软件更新检查：读取 GitHub Releases 的最新版本（owner/repo 固定为本项目仓库），
 * 通过所选更新源（GitHub 官方或国内镜像）访问，并比较版本号判断是否需要更新。
 */
object UpdateChecker {
    const val OWNER = "FQ-1096728"
    const val REPO = "Nexio-ToDo"
    const val PROJECT_REPO_URL = "https://github.com/$OWNER/$REPO"
    const val RELEASES_PAGE_URL = "$PROJECT_REPO_URL/releases"
    // 读取 Releases 列表（按创建时间倒序，包含 beta 等预发布版本）；仓库没有任何 Release 时返回空数组
    private const val API_URL = "https://api.github.com/repos/$OWNER/$REPO/releases?per_page=10"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 15_000

    /** 当前安装包的 versionName（读取 PackageManager，避免硬编码与构建版本不一致）。 */
    fun currentVersion(context: Context): String = runCatching {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "v0.2-beta26122"

    /** 把 Release 说明按行拆成条目（去掉 Markdown 列表符号与空行）。 */
    fun splitChangelog(notes: String): List<String> = notes.lineSequence()
        .map { it.trim().trimStart('-', '*', '•', '#').trim() }
        .filter { it.isNotEmpty() && !it.startsWith("![") }
        .take(12)
        .toList()

    /**
     * 按更新源与更新通道检查最新版本。
     * - 国内镜像优先走 gh-proxy，失败自动回退 GitHub 官方源；
     * - 稳定版通道跳过 GitHub 标记为 pre-release 或版本号带 beta / alpha / rc 的版本（若仓库尚未发布正式版则回退到最新一条，避免永远检测不到更新）；
     * - Beta 通道接受全部 Release（含预发布版本）。
     */
    suspend fun check(
        context: Context,
        source: UpdateSource,
        channel: String = "stable",
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val order = if (source == UpdateSource.GITEE) listOf(UpdateSource.GITEE, UpdateSource.GITHUB) else listOf(source)
        val errors = ArrayList<String>()
        var noRelease = false
        for (candidate in order) {
            try {
                val releases = fetchReleases(candidate)
                val picked = pickRelease(releases, channel) ?: throw NoReleaseException()
                val info = picked.toInfo(candidate)
                return@withContext UpdateCheckResult(
                    info = info,
                    sourceKey = candidate.key,
                    sourceLabel = candidate.label,
                    hasUpdate = isNewerVersion(info.tagName, currentVersion(context)),
                )
            } catch (e: NoReleaseException) {
                noRelease = true
                errors.add("${candidate.label}：${e.message}")
                // 官方源明确返回 404（仓库暂无 Release）时无需再尝试镜像
                if (candidate == UpdateSource.GITHUB) break
            } catch (t: Throwable) {
                errors.add("${candidate.label}：${t.message ?: "网络错误"}")
            }
        }
        if (noRelease && errors.size == 1) throw NoReleaseException()
        throw IOException("检查更新失败：${errors.joinToString("；")}")
    }

    /** 根据更新通道挑选要展示的 Release。 */
    private fun pickRelease(releases: List<RawRelease>, channel: String): RawRelease? {
        if (releases.isEmpty()) return null
        if (channel == "beta") return releases.first()
        fun isBeta(raw: RawRelease): Boolean {
            if (raw.prerelease) return true
            val tag = raw.tagName.lowercase()
            return tag.contains("beta") || tag.contains("alpha") || tag.contains("rc")
        }
        // 稳定版通道：优先正式版；若仓库全是预发布版本，则回退到最新一条（当前 Nexio待办发布均为 beta 版本）
        return releases.firstOrNull { !isBeta(it) } ?: releases.first()
    }

    // ───────────────────────── 网络读取 ─────────────────────────

    private data class RawRelease(
        val tagName: String,
        val name: String,
        val notes: String,
        val htmlUrl: String,
        val publishedAt: String,
        val assetName: String?,
        val assetSize: Long,
        val assetUrl: String?,
        val prerelease: Boolean = false,
    )

    private fun RawRelease.toInfo(source: UpdateSource): UpdateInfo {
        val prefix = source.mirrorPrefix
        val download = when {
            assetUrl == null -> null
            prefix == null -> assetUrl
            else -> prefix.trimEnd('/') + "/" + assetUrl
        }
        return UpdateInfo(
            tagName = tagName,
            name = name,
            notes = notes,
            htmlUrl = htmlUrl,
            publishedAt = publishedAt,
            assetName = assetName,
            assetSize = assetSize,
            downloadUrl = download,
        )
    }

    private fun fetchReleases(source: UpdateSource): List<RawRelease> {
        val url = if (source.mirrorPrefix == null) {
            API_URL
        } else {
            source.mirrorPrefix.trimEnd('/') + "/" + API_URL
        }
        val conn = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", "NexioTodo-Android")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
        } catch (t: Throwable) {
            throw IOException("更新源地址无法访问")
        }
        try {
            val code = conn.responseCode
            val body = try {
                (if (code in 200..299) conn.inputStream else conn.errorStream)?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8)
                }.orEmpty()
            } catch (_: Throwable) {
                ""
            }
            if (code == 404) throw NoReleaseException()
            if (code == 403 || code == 429) {
                throw IOException("请求被拒绝或触发 GitHub API 频率限制（HTTP $code），请稍后重试或切换更新源")
            }
            if (code !in 200..299) throw IOException("更新源返回 HTTP $code")
            val root = try {
                JsonParser.parseString(body)
            } catch (_: Throwable) {
                null
            } ?: throw IOException("更新源返回了无法解析的数据")
            val objects: List<JsonObject> = when {
                root.isJsonArray -> root.asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
                    .filter { runCatching { it.get("draft")?.asBoolean }.getOrNull() != true }
                root.isJsonObject -> {
                    val obj = root.asJsonObject
                    if (obj.has("message") && !obj.has("tag_name")) {
                        val message = runCatching { obj.get("message").asString }.getOrDefault("").take(80)
                        throw IOException(message.ifBlank { "更新源返回错误" })
                    }
                    listOf(obj)
                }
                else -> throw IOException("更新源返回了无法解析的数据")
            }
            if (objects.isEmpty()) throw NoReleaseException()
            return objects.mapNotNull { obj -> runCatching { parseRelease(obj) }.getOrNull() }
                .ifEmpty { throw IOException("更新信息缺少版本号") }
        } catch (t: Throwable) {
            throw friendlyNetworkError(t)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseRelease(obj: JsonObject): RawRelease {
        fun str(key: String): String = runCatching {
            obj.get(key)?.takeIf { !it.isJsonNull }?.asString
        }.getOrNull().orEmpty()

        val tag = str("tag_name").trim()
        if (tag.isEmpty()) throw IOException("更新信息缺少版本号")
        val assets = runCatching { obj.getAsJsonArray("assets") }.getOrNull()
        var assetName: String? = null
        var assetSize = 0L
        var assetUrl: String? = null
        if (assets != null) {
            for (el in assets) {
                val a = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val name = runCatching { a.get("name").asString }.getOrNull().orEmpty()
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                assetName = name
                assetSize = runCatching { a.get("size").asLong }.getOrNull() ?: 0L
                assetUrl = runCatching { a.get("browser_download_url").asString }.getOrNull()
                break
            }
        }
        return RawRelease(
            tagName = tag,
            name = str("name").trim().ifBlank { tag },
            notes = str("body").trim(),
            htmlUrl = str("html_url").trim().ifBlank { RELEASES_PAGE_URL },
            publishedAt = str("published_at").trim(),
            assetName = assetName,
            assetSize = assetSize,
            assetUrl = assetUrl,
            prerelease = runCatching { obj.get("prerelease")?.asBoolean }.getOrNull() ?: false,
        )
    }

    private fun friendlyNetworkError(t: Throwable): IOException = when (t) {
        is NoReleaseException -> t
        is SSLException -> IOException("HTTPS 安全连接失败：${t.message ?: "证书或协议不受信任"}")
        is UnknownHostException -> IOException("无法解析更新源地址，请检查网络或切换更新源")
        is SocketTimeoutException -> IOException("连接更新源超时，请检查网络或切换更新源")
        is ConnectException -> IOException("无法连接更新源，请检查网络或切换更新源")
        is IOException -> t
        else -> IOException(t.message ?: "网络请求失败")
    }

    // ───────────────────────── 版本号比较 ─────────────────────────

    /** 远端版本是否比当前版本更新（忽略前缀 v，支持 beta 等预发布后缀的自然数比较）。 */
    fun isNewerVersion(remote: String, current: String): Boolean = compareVersions(remote, current) > 0

    internal fun compareVersions(a: String, b: String): Int {
        val pa = parseVersion(a)
        val pb = parseVersion(b)
        for (i in 0 until 3) {
            if (pa.numbers[i] != pb.numbers[i]) return pa.numbers[i].compareTo(pb.numbers[i])
        }
        // 主版本号相同：正式版高于预发布版
        if (pa.pre.isBlank() && pb.pre.isNotBlank()) return 1
        if (pa.pre.isNotBlank() && pb.pre.isBlank()) return -1
        if (pa.pre == pb.pre) return 0
        return compareNatural(pa.pre, pb.pre)
    }

    private data class ParsedVersion(val numbers: List<Int>, val pre: String)

    private fun parseVersion(raw: String): ParsedVersion {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        val main = cleaned.substringBefore('-').substringBefore('+')
        val pre = cleaned.substringAfter('-', "").substringBefore('+')
        val parsed = main.split('.').map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        val numbers = (parsed + listOf(0, 0, 0)).take(3)
        return ParsedVersion(numbers, pre)
    }

    private fun compareNatural(a: String, b: String): Int {
        val regex = Regex("\\d+|\\D+")
        val ra = regex.findAll(a).map { it.value }.toList()
        val rb = regex.findAll(b).map { it.value }.toList()
        for (i in 0 until minOf(ra.size, rb.size)) {
            val x = ra[i]
            val y = rb[i]
            val xNum = x.toLongOrNull()
            val yNum = y.toLongOrNull()
            val cmp = if (xNum != null && yNum != null) xNum.compareTo(yNum) else x.compareTo(y, ignoreCase = true)
            if (cmp != 0) return cmp
        }
        return ra.size.compareTo(rb.size)
    }
}

/**
 * 更新包下载与安装：
 * - 安装包下载到应用缓存目录 `cache/updates/`（经 FileProvider 暴露给系统安装器，无需存储权限）；
 * - 安装前检查「安装未知应用」权限，未授权时跳转系统设置页；
 * - 下载完成后校验文件以 ZIP 魔数 "PK" 开头，避免把错误页面当成 APK 安装。
 */
object UpdateInstaller {
    private const val APK_MIME = "application/vnd.android.package-archive"

    fun updatesDir(context: Context): File = File(context.cacheDir, "updates").apply { mkdirs() }

    suspend fun download(
        context: Context,
        url: String,
        fileName: String,
        onProgress: (Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "nexio-todo-update.apk" }
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
        val dir = updatesDir(context)
        val target = File(dir, safeName)
        val tmp = File(dir, "$safeName.part")
        val conn = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", "NexioTodo-Android")
                setRequestProperty("Accept", "*/*")
            }
        } catch (t: Throwable) {
            throw IOException("下载地址无法访问")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("下载失败（HTTP $code）")
            val total = runCatching { conn.contentLengthLong }.getOrDefault(-1L)
            var downloaded = 0L
            var lastPercent = -1
            conn.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            val percent = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                    out.flush()
                }
            }
            if (downloaded <= 0L) throw IOException("下载到的安装包为空")
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            // 简单校验：APK 是 ZIP 文件，应以 "PK" 开头
            val head = ByteArray(2)
            val read = target.inputStream().use { it.read(head) }
            if (read < 2 || head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte()) {
                target.delete()
                throw IOException("下载的文件不是有效的 APK 安装包，请切换更新源后重试")
            }
            target
        } catch (t: Throwable) {
            tmp.delete()
            throw when (t) {
                is IOException -> t
                is SSLException -> IOException("HTTPS 安全连接失败：${t.message ?: "证书或协议不受信任"}")
                is UnknownHostException -> IOException("无法解析下载地址，请检查网络或切换更新源")
                is SocketTimeoutException -> IOException("下载超时，请检查网络或切换更新源")
                is ConnectException -> IOException("无法连接下载服务器，请检查网络或切换更新源")
                else -> IOException(t.message ?: "下载失败")
            }
        } finally {
            conn.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** 跳转到系统「安装未知应用」授权页。 */
    fun openInstallPermissionSettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            // 个别系统没有该设置页时忽略，后续安装调用会给出提示
        }
    }

    /** 通过 FileProvider 把下载好的 APK 交给系统安装器。 */
    fun installApk(context: Context, file: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
