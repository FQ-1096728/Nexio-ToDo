# AGENTS.md —— Nexio待办开发约定（后续 AI / 开发者必读）

本文件记录本仓库的硬性约定。**新增或修改代码前必须先阅读并遵守**；这些约定优先于个人偏好。

## 1. 项目与构建

- 应用：`com.youxu.todo`（Nexio待办），Kotlin + Jetpack Compose + **NexioUI 0.2.2**（内部传递引入 **SoftGlass 0.1.12**）+ Gson。
- 仓库：<https://github.com/FQ-1096728/Nexio-ToDo>（`main` 分支）。
- 构建：`./gradlew assembleDebug :app:lintDebug`（JDK 17+，本地使用 JDK 21；compileSdk 37，minSdk 26，targetSdk 36）。
- 打包：产物复制到 `apk/NexioToDo+v版本号.apk`；**保留旧 APK 作为回退包**（`-prev` / `-rollback-日期` 命名，均被 `.gitignore` 忽略，仅最终 APK 入库）。
- 版本号以用户要求为准，同步修改 `app/build.gradle.kts` 的 `versionName/versionCode`、`ui/screens/SettingsCommon.kt` 的 `APP_VERSION`、`data/UpdateChecker.kt` 的回退版本号与 `README.md`。
- **签名固定，严禁更改**：`app/build.gradle.kts` 的 `signingConfigs["fixed"]` 同时用于 debug / release，固定指向 `signing/youxu-todo.keystore`（alias `androiddebugkey`，store/key 密码 `android`，证书 SHA-256 `8de44e69f0c7c9d4c6fb230c97a3032647b66b86298ee4eb1ef1279d7d0ec77d`）。**禁止重新生成、覆盖或替换该 keystore 或改动签名配置**；`signing/` 已被 `.gitignore` 忽略、不得提交，仓库外备份保留在 `Documents/NexioToDo-signing-backup/youxu-todo.keystore`。打包后需用 `apksigner verify --print-certs` 确认证书指纹保持一致。

## 2. 玻璃材质渲染：统一使用 SoftGlass（唯一入口 `AppGlass`）

> **所有柔光玻璃 / 液态玻璃 / 磨砂玻璃的渲染必须使用 SoftGlass 方案：<https://github.com/HaoZai000/softglass>。**
> 不得在应用层自写着色器、模糊 / 折射算法，也不得引入第二个玻璃渲染库。这是默认规则，后续 AI 直接照此执行。

- SoftGlass 已由 NexioUI 传递引入，NexioUI 的 `NexioMaterial` 把档位映射为 SoftGlass 的 `GlassMaterialLevel`
  （`Soft → SOFT`、`Liquid → LIQUID`、`Frosted → FROSTED`、`None → NONE`）与 `GlassPreset.Default` 样式，
  玻璃组件内部通过 SoftGlass 的 `applySoftGlass` / `drawBackdrop` 绘制。
- 应用层唯一入口：`ui/theme/Glass.kt` 的 **`AppGlass`**：
  - 默认材质 `AppGlass.DEFAULT_LEVEL_KEY = "soft"`（**软件默认优先使用柔光玻璃**；`Models.kt` 的 `AppSettings.materialLevel` 默认 `"soft"`，并有一次性的旧数据 `none → soft` 迁移）。
  - 修改档位只调用 `AppGlass.applyLevel(key)`（启动恢复 `MainActivity`、崩溃回退、设置页选择都走这里），**业务代码不要直接写 `NexioMaterial.level`**。
  - 页面内容采样层统一 `AppGlass.rememberContentBackdrop()`（0.5 半分辨率录制）+ `Modifier.appContentBackdrop(backdrop, recordKey, mustRecord)`；不要在各页面直接调用 SoftGlass 的 `rememberLayerBackdrop` / `layerBackdrop`。
- SoftGlass 硬性规则：**采样某 `LayerBackdrop` 的玻璃组件必须画在挂了 `appContentBackdrop(该 backdrop)` 的子树之外**，否则 RenderNode 自引用会导致 HWUI 栈溢出崩溃。
  - 页面内容层（`backdrop`）只录「背景 + 内容」；顶栏、底栏、悬浮按钮、弹层、页面栈外组件才可采样它。
  - 页面内联玻璃（分段控件、搜索 / 标签 / 批量操作按钮等画在内容里的玻璃）必须采样 `baseBackdrop`（只录纯背景的那一层）。
- 包体说明：SoftGlass 已随 NexioUI 打入 APK，统一入口不会新增依赖，也无法通过合并渲染进一步减小已打包的 SoftGlass 体积；不要为了“瘦身”删除 NexioUI 的玻璃依赖。
- 默认柔光玻璃依赖 `CrashDiagnostics` 的真实异常检测回退（崩溃 / 上次未完成首帧 / 材质试用异常时自动切回关闭）；普通版本升级不再强制关闭玻璃。

## 3. 动画：默认使用 NexioUI 动画方案（统一入口 `AppMotion`）

> **所有新增或重写的动画优先使用 NexioUI（<https://github.com/HaoZai000/NexioUI>）原生动画与弹簧；不要随手写默认 tween / spring 参数。** 后续 AI 默认这样操作。

- 统一参数入口：`ui/theme/AppMotion.kt`（全部基于 `com.haooz.nexioui.anim.folmeSpring` 与 NexioUI 缓动）：
  - `AppMotion.enter()`：轻快入场（临界阻尼，response 0.30s）——底栏切页、控件淡入；
  - `AppMotion.springy()`：弹性展开 / 形变（damping 0.86）——弹出条、宽度 / 高度展开；
  - `AppMotion.settle()`：跟手吸附（damping 0.92）——日历收起 / 展开；
  - `AppMotion.exit()`：退场（`SecondaryPageExitEasing`）。
- 组件级优先直接使用 NexioUI：`NexioNavStack` + `MainLayerTransition`（页面栈转场 / 预测性返回）、`CardExpand`（卡片详情展开：高度弹簧 + 模糊淡入）、`CardDefaults.SizeAnimation` / `Modifier.cardContentSize()`、`OverlayDropdownPopup`（玻璃下拉）、`BlurBottomSheet` / `OverlayDialog`、`NexioOverscrollFactory` 回弹、`LinearProgressIndicator` 等。
- 性能要求：
  - 过渡动画只改 `graphicsLayer`（alpha / translation / scale）或交给 NexioUI 组件内部驱动，避免逐帧重组、逐帧整页离屏录制；
  - 底栏切页使用 `pagerState.scrollToPage` 直接跳页 + 外层 `graphicsLayer` 入场动画，**不要恢复 `animateScrollToPage` 逐帧滚动整页录制**；
  - 内容采样层的 `mustRecord` 只在列表滑动时为 true，页签切换不逐帧重录。

## 4. 顶栏模糊：统一入口 `BlurredTopBar`

- 所有页面顶栏（主界面三页签、设置一级菜单、全部二级页、开源协议 / 隐私政策文档页）统一用 `ui/components/TopBarBlur.kt` 的 **`BlurredTopBar(backdrop = 页面内容层)`** 包裹顶栏内容；内部调用 NexioUI `ProgressiveBlurTopBar`（SoftGlass 采样 + AGSL 渐进模糊，API < 33 自动降级；关闭玻璃材质时跳过采样并退化为无背景）。
- 新增页面需要顶栏模糊时，直接包 `BlurredTopBar`，不要另写 blur / RenderEffect 实现。

## 5. UI 红线（必须遵守）

- 根元素使用 `NexioTheme`；文本只用 `NexioText` + `NexioTheme.textStyles.*`；颜色只取 `NexioTheme.colorScheme.*`（主题定义处除外）。
- 圆角只用 G2 连续圆角（`ContinuousRoundedRectangle` / `continuousBackground` / `continuousClip` / `continuousBorder` / `continuousShapeMask` 等）；禁用 `RoundedCornerShape` / `CircleShape`。
- 图标只用 `NexioIcons.*` 或 material3 `Icon`。
- 弹层只用 NexioUI（`OverlayDialog`、`BlurBottomSheet`、`OverlayDropdownPopup` 等）；禁用 material3 弹窗 / 底部弹窗 / 下拉菜单。
- 返回统一用 `NavigationBackHandlerFor` / `rememberNavigationBack()`；禁用 `if (isAndroid)`。
- 原生 `Modifier.clickable` 前必须加 `continuousClip(...)` 裁剪按压高亮。
- 界面文字保持简洁：说明性摘要尽量控制在 1 行以内，不写大段解释；协议 / 隐私正文放在独立文档页。

## 6. 关键页面与组件索引

| 位置 | 说明 |
| --- | --- |
| `data/Models.kt` `data/TodoRepository.kt` | 数据模型与仓库（SharedPreferences + Gson；含备份恢复、批量完成 / 删除） |
| `data/UpdateChecker.kt` `data/BackupManager.kt` `data/WebDavClient.kt` | 软件更新（GitHub + 国内镜像）、本地 JSON 备份、WebDAV 同步 |
| `ui/App.kt` | 根组合：主题 / 配色、采样层、主 Scaffold（顶栏模糊 + 底栏 + HorizontalPager）、设置页页面栈、启动自动检查更新弹窗 |
| `ui/theme/Glass.kt` `AppTheme.kt` `AppMotion.kt` `LocaleController.kt` | 玻璃材质入口 / 配色 / 动画参数 / 应用语言 |
| `ui/components/TopBarBlur.kt` `TaskCards.kt` `TaskBatch.kt` `UpdateFoundDialog.kt` | 顶栏模糊、任务卡片（单击展开 / 长按批量）、批量操作玻璃栏、更新提醒弹窗 |
| `ui/screens/TodayScreen.kt` `TasksScreen.kt` `CalendarScreen.kt` | 今日 / 全部 / 日历三页（全部页含玻璃搜索按钮弹性展开、标签卡片、状态分段） |
| `ui/screens/SettingsScreen.kt` `SettingsMainPage.kt` `SettingsCommon.kt` | 设置一级菜单与页面栈（`NexioNavStack`）、菜单行 `SettingsEntryRow`（34dp 图标底座） |
| `ui/screens/SettingsPersonalizationPage.kt` | 主题预览方框 + 跟随系统 + 玻璃材质折叠下拉（`OverlayDropdownPopup`） |
| `ui/screens/SettingsBackupPage.kt` `SettingsUpdatePage.kt` `SettingsAboutPage.kt` `SettingsDocumentPage.kt` | 备份与同步 / 软件更新 / 关于应用 / 开源协议与隐私政策文档页 |

## 7. 打包与发布

- 发布前跑 `assembleDebug :app:lintDebug` 并确认 `0 errors`；执行红线 grep。
- 提交并推送到 GitHub `main`；新版本创建对应 tag 与 Release，上传 `NexioToDo+v版本号.apk`；可顺带用 `gh-proxy.com` 镜像验证 Release API 与资产下载链路。
- 不在仓库提交 `local.properties`、构建目录与回退 APK。
