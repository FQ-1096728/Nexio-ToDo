# Nexio待办（Nexio-ToDo）

基于 **Kotlin + Jetpack Compose + NexioUI** 的本地待办应用：任务与长期目标、标签筛选、月历视图、习惯打卡、到点提醒、柔光玻璃材质、本地备份与 WebDAV 云同步、软件更新。

- 项目仓库：<https://github.com/FQ-1096728/Nexio-ToDo>
- 当前版本：`v0.2-alpha2612`（versionCode 26）
- 发布安装包：[`apk/NexioToDo+v0.2-alpha2612.apk`](apk/NexioToDo+v0.2-alpha2612.apk)
- GitHub Releases：<https://github.com/FQ-1096728/Nexio-ToDo/releases>
- 开源协议：[Apache License 2.0](LICENSE)

## 功能特性

- **首次启动引导**：NexioUI 流光背景（`BgEffectBackground`），依次展示欢迎界面与极简功能介绍、个性化设置（主题 / 莫奈取色 / 材质效果 / 主界面风格 / 默认首页 / 触感反馈），再申请通知 / 日历 / 安装未知应用等软件所需权限，完成后进入主界面。
- **今日 / 全部 / 日历**：底部玻璃导航栏点击直接切页并播放整页平移动画（已移除左右滑动切页）；Debug 安装包内置 Baseline Profile（Compose / 应用 / NexioUI / SoftGlass），安装期预编译动画关键路径以改善首次动画卡顿；后台提醒统一采用系统合并唤醒的非精确闹钟以降低耗电；今日页总结卡片浅色背景为 SoftGlass 毛玻璃表面 + 右上角橙色（`#FFBF52`）弥散模糊圆、深色为纯黑底 + 月面图片按比例缩放居中 + 整卡深度毛玻璃模糊蒙版（保留更多黑色月暗面），进度圆圈加宽且中间透明；全部页支持玻璃搜索按钮弹性展开、标签按钮放大为标签卡片；日历页为全屏月历（日期格子带分割线），左右滑动切换月份；顶部居中椭圆玻璃日期按钮点击选择年月日，「今天」胶囊从底部导航栏上方滑出并与导航栏同款材质渲染；点击日期以 NexioUI 形态转场展开缩短的单日卡片，卡片内左右滑动切换相邻日期；全部页面顶栏统一 NexioUI 渐进模糊。
- **任务与长期目标**：单击卡片用 NexioUI `CardExpand` 展开详情，长按进入本页批量编辑（玻璃操作栏：退出 / 全选 / 完成 / 删除）；新建 / 编辑页为「一级主页面 + 高级选项二级页」：标题自动聚焦、优先级与任务类型水平弹性折叠按钮、高级选项可滚动，两级切换时抽屉高度平滑拉长 / 收回并伴随文字模糊散尽；浅色模式背景为 `#F5F5F5`，任务卡片不叠加四周阴影 / 发光；支持 P0–P3 优先级、截止时间、到点提醒、系统时钟联动、系统日历同步、里程碑进度、标签（长按标签批量删除，预设标签也可删除）。
- **习惯打卡**：打卡周期选择（每日 / 每周 / 每月 / 每年，选择按钮位于右侧并可展开，按创建日锚定计划日）、连续周期与本周完成情况、打卡提醒。
- **外观（应用个性化）**：浅色 / 深色预览方框（方框内迷你界面）+ 自动切换深色模式 + 莫奈取色（Android 12+ 系统壁纸动态配色）；外观材质卡：应用材质效果（玻璃质感二级菜单：柔光玻璃 / 液态玻璃；清透磨砂；无材质）、渐进模糊样式（默认样式 / COUI 样式）、小米超级岛光效；应用设置：主界面风格（默认模式 / 沉浸模式）、默认首页（今日 / 全部 / 日历）、预测性返回动画（Android 14+）、应用触感反馈。**默认柔光玻璃**，玻璃渲染统一走 SoftGlass（`AppGlass`），异常自动安全降级。
- **备份与同步**：JSON 导出 / 从文件恢复、备份文件夹（默认公共 `Download`）、恢复最近备份、底部玻璃「立即备份」、WebDAV 配置 / 测试 / 上传 / 云端恢复 / 自动上传。
- **软件更新**：复刻 Nexio课程表 更新页——正方形版本 Hero 卡（应用图标 / 名称 / 版本号、大号主.次版本号、日期与条目数、状态胶囊与更新日志入口）、发现新版本后展开更新日志卡、底部悬浮玻璃主按钮（检查更新 / 检查中… / 立即更新 / 下载中 x% / 立即安装）；顶栏「更多」菜单进入更新设置（更新通道 稳定版 / Beta、下载源 国内镜像 / GitHub、自动检查更新、更新提醒）；更新日志整页可折叠展开，从更新页进入时使用 NexioUI 弧形弯折动画；启动时自动检查并弹窗提醒。
- **关于应用**：复刻 Nexio课程表 关于页——NexioUI 流光背景（`BgEffectBackground`）、超大应用图标与滚动收缩的名称 / 版本号头部、应用语言、项目仓库弹窗（GitHub / Releases）、开源协议、隐私政策（独立文档页）、可折叠特别致谢、功能日志录制（30 分钟倒计时 / 分享）、页脚版权与开源协议。

## 设置页结构

设置页为「一级菜单 + 二级页面」，进入设置页叠加 NexioUI `arcBend` 弧形弯折，切换动画复用 NexioUI `NexioNavStack` + `MainLayerTransition`（滑入、24% 视差后退、遮罩、预测性返回手势）；关于应用中的开源协议 / 隐私政策再作为文档页推入：

| 一级菜单 | 二级页面内容 |
| --- | --- |
| 应用个性化 | 浅色 / 深色预览方框、自动切换深色模式、莫奈取色、应用材质效果、渐进模糊样式、小米超级岛光效、主界面风格、默认首页、预测性返回动画、应用触感反馈 |
| 备份与同步 | 备份文件夹、JSON 导出 / 恢复、立即备份、WebDAV |
| 软件更新 | 版本 Hero、更新日志卡、底部悬浮玻璃主按钮、更新日志整页、更新设置（更新通道 / 下载源 / 自动检查 / 更新提醒） |
| 关于应用 | 应用头部、应用语言、项目仓库、开源协议、隐私政策、特别致谢、功能日志录制、页脚版权 |

## 软件更新源

更新信息来自本仓库 GitHub Releases。发布新版本时提升 `versionName` 并创建 Release、上传 APK 资产即可。更新设置支持：

| 设置项 | 选项 | 说明 |
| --- | --- | --- |
| 更新通道 | 稳定版 / Beta | 稳定版跳过 GitHub 预发布版本（仓库暂无正式版时回退到最新一条）；Beta 通道包含预发布版本 |
| 下载源 | 国内镜像 / GitHub | 国内镜像走 `https://gh-proxy.com/` 加速（失败自动回退 GitHub 官方源）；GitHub 直连官方源。Beta 通道锁定国内镜像 |

国内镜像为第三方 GitHub 加速服务，仅影响更新信息与安装包的访问线路，不接触任何个人数据。

## 隐私与权限

- 无广告、无统计、无追踪 SDK；数据默认仅保存在本机。
- 仅在用户主动操作时连接其指定的 WebDAV 服务器；账号密码仅保存在本机。
- 权限：通知、开机恢复提醒、系统日历读写（仅在开启「同步到系统日历」并保存任务时使用）、网络（WebDAV / 检查更新 / 打开链接）、Android 8–9 写入公共 Download 文件夹、安装未知应用（安装更新 APK）。后台省电：提醒统一使用非精确闹钟由系统合并唤醒，不申请精确闹钟权限；更新每天最多自动检查一次，省电模式下跳过。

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
