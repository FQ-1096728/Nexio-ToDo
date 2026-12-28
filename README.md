# Nexio待办（Nexio-ToDo）

一款基于 **Kotlin + Jetpack Compose + NexioUI** 的本地待办应用：任务与长期目标、标签筛选、月历视图、习惯打卡、到点提醒、柔光玻璃材质，以及本地备份与 WebDAV 云同步。

- 项目仓库：<https://github.com/FQ-1096728/Nexio-ToDo>
- 当前版本：`v0.1.0-beta12283`（versionCode 5）
- 发布安装包：[`apk/NexioToDo+v0.1.0-beta12283.apk`](apk/NexioToDo+v0.1.0-beta12283.apk)
- 开源协议：[Apache License 2.0](LICENSE)

## 功能特性

- **今日 / 全部 / 日历三页签**：支持左右滑动切换、底部玻璃导航栏与悬浮新建按钮；今日页可按优先级、任务类型分组或智能排序；日历页可上滑收起、下滑展开。
- **任务与长期目标**：P0–P3 优先级、截止时间、到点提醒、系统时钟联动、里程碑进度自动累计、预设与自定义标签。
- **习惯打卡**：按星期排程、连续天数与本周完成情况统计、打卡提醒。
- **外观**：浅色纯白 / 深色纯黑背景；浅色与深色主题预览方框 + 跟随系统开关；柔光 / 液态 / 磨砂 / 关闭四档玻璃材质；启动异常自动安全降级。
- **备份与同步**：JSON 导出与从文件恢复、备份文件夹选择（默认公共 `Download` 文件夹）、恢复最近备份、底部仿导航栏玻璃「立即备份」按钮、WebDAV 服务器配置 / 测试连接 / 上传 / 云端恢复 / 自动上传。
- **软件更新**：更新源可选（自动选择、GitHub 官方源、国内镜像源 gh-proxy 主站 / v6 / 香港 / gh-proxy.org）；检查 GitHub Releases 最新版本、查看更新说明、下载 APK 并调起系统安装器。
- **关于应用**：应用语言（跟随系统 / 简体中文 / English，切换应用 Locale）、项目仓库、开源协议、隐私政策、可折叠特别致谢、功能日志录制与分享。

## 设置页结构

设置页为「一级菜单 + 二级页面」，二级页切换使用 NexioUI 的 `NexioNavStack` + `MainLayerTransition` 页面栈动画（滑入、24% 视差后退、遮罩、预测性返回手势）：

| 一级菜单 | 二级页面内容 |
| --- | --- |
| 应用个性化 | 浅色 / 深色主题预览方框、跟随系统开关、玻璃材质 |
| 备份与同步 | 备份文件夹、JSON 导出 / 恢复、立即备份（底部玻璃胶囊）、WebDAV 云同步 |
| 软件更新 | 当前版本、更新源选择（含国内镜像源）、检查更新、下载并安装 |
| 关于应用 | 应用信息、应用语言、项目仓库、开源协议、隐私政策、特别致谢、功能日志录制 |

## 软件更新源

更新信息来自本仓库的 GitHub Releases 最新一条（`https://api.github.com/repos/FQ-1096728/Nexio-ToDo/releases?per_page=3`，包含 beta 等预发布版本）。发布新版本时，请将 `versionName` 提升并在 GitHub 上创建 Release、上传 APK 资产，应用即可检测到更新。

| 更新源 | 说明 |
| --- | --- |
| 自动选择（推荐） | 优先 GitHub 官方源，连接失败时依次尝试国内镜像源 |
| GitHub 官方源 | 直连 `api.github.com` 与 `github.com` |
| 国内镜像 · gh-proxy 主站 | `https://gh-proxy.com/` |
| 国内镜像 · gh-proxy v6 | `https://v6.gh-proxy.com/`（IPv6 优先线路） |
| 国内镜像 · gh-proxy 香港 | `https://hk.gh-proxy.com/`（香港节点） |
| 国内镜像 · gh-proxy.org | `https://gh-proxy.org/` |

国内镜像为第三方 GitHub 加速服务，仅影响更新信息与安装包的访问线路，不接触任何个人数据。

## 隐私说明

- 应用不包含广告、统计分析与第三方追踪 SDK；任务、习惯、标签、设置与功能日志默认仅保存在本机。
- 只有用户主动配置并操作时才会连接其指定的 WebDAV 服务器；账号密码仅保存在本机应用数据中。
- 权限仅用于：到点提醒通知、精确闹钟、开机恢复提醒、WebDAV / 检查更新 / 打开链接所需的网络、Android 8–9 备份写入公共 Download 文件夹，以及软件更新安装 APK。

## 构建

环境要求：JDK 17+（开发时使用 JDK 21）、Android SDK（compileSdk 37 / buildTools 37.0.0，minSdk 26 / targetSdk 36）。

```bash
# 配置 Android SDK 路径
# local.properties: sdk.dir=/path/to/android-sdk

./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

依赖：NexioUI 0.2.2（JitPack，内部引入 SoftGlass 0.1.12）、Jetpack Compose BOM 2026.12.00、Gson 2.11.0。

## 致谢

- [NexioUI](https://github.com/HaoZai000/NexioUI) — 作者 Haooz
- [SoftGlass](https://github.com/HaoZai000/softglass) — 作者 HaoZai000
- [Miuix](https://github.com/compose-miuix-ui/miuix) — 作者 Yukonga

## 开源协议

本项目以 [Apache License 2.0](LICENSE) 开源。第三方组件协议与隐私政策可在应用内「设置 → 关于应用 → 开源协议 / 隐私政策」查看。
