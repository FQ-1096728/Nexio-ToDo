# Nexio待办（Nexio-ToDo）

基于 **Kotlin + Jetpack Compose + NexioUI** 的本地待办应用：任务与长期目标、标签筛选、月历视图、习惯打卡、到点提醒、柔光玻璃材质、本地备份与 WebDAV 云同步、软件更新。

- 项目仓库：<https://github.com/FQ-1096728/Nexio-ToDo>
- 当前版本：`v0.1.0-beta12293`（versionCode 9）
- 发布安装包：[`apk/NexioToDo+v0.1.0-beta12293.apk`](apk/NexioToDo+v0.1.0-beta12293.apk)
- GitHub Releases：<https://github.com/FQ-1096728/Nexio-ToDo/releases>
- 开源协议：[Apache License 2.0](LICENSE)

## 功能特性

- **今日 / 全部 / 日历**：左右滑动切换；底部玻璃导航栏点击直接切页并播放 NexioUI 弹簧入场动画；今日页总结卡片带渐变背景与玻璃进度圆圈；全部页支持玻璃搜索按钮弹性展开、标签按钮放大为标签卡片；日历页默认折叠显示当周，上划收起 / 下滑展开；全部页面顶栏统一 NexioUI 渐进模糊。
- **任务与长期目标**：单击卡片用 NexioUI `CardExpand` 展开详情，长按进入本页批量编辑（玻璃操作栏：退出 / 全选 / 完成 / 删除）；新建 / 编辑页为「一级主页面 + 高级选项二级页」：标题自动聚焦、优先级与任务类型水平弹性折叠按钮、高级选项可滚动；支持 P0–P3 优先级、截止时间、到点提醒、系统时钟联动、系统日历同步、里程碑进度、标签。
- **习惯打卡**：按星期排程、连续天数与本周完成情况、打卡提醒。
- **外观**：浅色纯白 / 深色纯黑背景；浅色 / 深色主题预览方框 + 跟随系统开关；**默认柔光玻璃**，柔光 / 液态 / 磨砂 / 关闭在「应用个性化」中以折叠下拉选择（NexioUI 玻璃菜单）；玻璃渲染统一走 SoftGlass（`AppGlass`），异常自动安全降级。
- **备份与同步**：JSON 导出 / 从文件恢复、备份文件夹（默认公共 `Download`）、恢复最近备份、底部玻璃「立即备份」、WebDAV 配置 / 测试 / 上传 / 云端恢复 / 自动上传。
- **软件更新**：Hero 版本卡片 + 更新日志 + 更新源芯片 + 自动检查 / 更新提醒开关；支持 GitHub 官方源与多个国内镜像源；发现新版本可下载并调起系统安装器，启动时自动检查并弹窗提醒。
- **关于应用**：应用图标 / 版本头部；检查更新、应用语言、分享应用、项目仓库、更新日志、开源协议、隐私政策（独立文档页）、可折叠特别致谢、功能日志录制与分享。

## 设置页结构

设置页为「一级菜单 + 二级页面」，切换动画复用 NexioUI `NexioNavStack` + `MainLayerTransition`（滑入、24% 视差后退、遮罩、预测性返回手势）；关于应用中的开源协议 / 隐私政策再作为文档页推入：

| 一级菜单 | 二级页面内容 |
| --- | --- |
| 应用个性化 | 浅色 / 深色预览方框、跟随系统开关、玻璃材质 |
| 备份与同步 | 备份文件夹、JSON 导出 / 恢复、立即备份、WebDAV |
| 软件更新 | 版本 Hero、更新日志、更新源芯片、自动检查 / 提醒开关、下载安装 |
| 关于应用 | 应用信息、检查更新、语言、项目仓库、更新日志、开源协议、隐私政策、特别致谢、功能日志 |

## 软件更新源

更新信息来自本仓库 GitHub Releases 的最新一条（包含 beta 预发布版本）。发布新版本时提升 `versionName` 并创建 Release、上传 APK 资产即可。

| 更新源 | 芯片标签 | 说明 |
| --- | --- | --- |
| 自动选择 | 自动 | 优先官方源，失败自动切换国内镜像 |
| GitHub 官方源 | GitHub | 直连 `api.github.com` 与 `github.com` |
| 国内镜像 · gh-proxy | gh-proxy | `https://gh-proxy.com/` |
| 国内镜像 · gh-proxy v6 | gh-proxy v6 | `https://v6.gh-proxy.com/` |
| 国内镜像 · gh-proxy 香港 | gh-proxy 香港 | `https://hk.gh-proxy.com/` |
| 国内镜像 · gh-proxy.org | gh-proxy.org | `https://gh-proxy.org/` |

国内镜像为第三方 GitHub 加速服务，仅影响更新信息与安装包的访问线路，不接触任何个人数据。

## 隐私与权限

- 无广告、无统计、无追踪 SDK；数据默认仅保存在本机。
- 仅在用户主动操作时连接其指定的 WebDAV 服务器；账号密码仅保存在本机。
- 权限：通知、精确闹钟、开机恢复提醒、系统日历读写（仅在开启「同步到系统日历」并保存任务时使用）、网络（WebDAV / 检查更新 / 打开链接）、Android 8–9 写入公共 Download 文件夹、安装未知应用（安装更新 APK）。

## 构建

环境要求：JDK 17+（开发时使用 JDK 21）、Android SDK（compileSdk 37 / buildTools 37.0.0，minSdk 26 / targetSdk 36）。

```bash
# local.properties: sdk.dir=/path/to/android-sdk
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

依赖：NexioUI 0.2.2（JitPack，内部引入 SoftGlass 0.1.12）、Jetpack Compose BOM 2026.12.00、Gson 2.11.0。

## 致谢

- [NexioUI](https://github.com/HaoZai000/NexioUI) — 作者 Haooz
- [SoftGlass](https://github.com/HaoZai000/softglass) — 作者 HaoZai000
- [Miuix](https://github.com/compose-miuix-ui/miuix) — 作者 Yukonga

## 开发约定

玻璃材质统一使用 [SoftGlass](https://github.com/HaoZai000/softglass)（入口 `ui/theme/Glass.kt` 的 `AppGlass`），动画统一优先使用 [NexioUI](https://github.com/HaoZai000/NexioUI)（入口 `ui/theme/AppMotion.kt`），顶栏模糊统一使用 `ui/components/TopBarBlur.kt` 的 `BlurredTopBar`。完整规则见 [AGENTS.md](AGENTS.md)。

## 开源协议

本项目以 [Apache License 2.0](LICENSE) 开源。第三方组件协议与隐私政策可在应用内「设置 → 关于应用 → 开源协议 / 隐私政策」查看。
