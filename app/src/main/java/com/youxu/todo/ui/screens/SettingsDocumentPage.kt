package com.youxu.todo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.youxu.todo.ui.components.SectionHeader

internal const val LICENSES_TEXT = """本项目（Nexio待办 / Nexio-ToDo）以 Apache License 2.0 协议开源，源代码托管于 GitHub 项目仓库：
$PROJECT_REPO_URL

本项目使用的第三方开源组件：
· NexioUI 0.2.2 — Apache License 2.0（作者 Haooz）
  https://github.com/HaoZai000/NexioUI
· SoftGlass 0.1.12 — Apache License 2.0（作者 HaoZai000）
  https://github.com/HaoZai000/softglass
· Miuix — Apache License 2.0（作者 Yukonga）
  https://github.com/compose-miuix-ui/miuix
· Gson 2.11.0 — Apache License 2.0（Google）
  https://github.com/google/gson
· AndroidX / Jetpack Compose / Kotlin — Apache License 2.0（Google / JetBrains）

以上组件的版权归各自作者所有。Apache License 2.0 全文：
https://www.apache.org/licenses/LICENSE-2.0

继续使用或分发本项目即表示你遵守 Apache License 2.0 的相关条款。"""

internal const val PRIVACY_TEXT = """Nexio待办不包含广告、统计分析或第三方追踪 SDK，不会收集、上传或出售你的个人信息。

1. 数据存储
任务、长期目标、打卡习惯、标签、应用设置与功能日志默认仅保存在本机应用数据中，卸载应用后会被系统清除。

2. 备份与恢复
「立即备份」「导出 JSON」会把备份文件保存到你选择的文件夹（默认手机 Download 文件夹）。备份内容由你自行保管，请勿分享给不可信的第三方。

3. WebDAV 云同步
只有在你主动配置并操作时，应用才会连接你填写的 WebDAV 服务器；地址、账号与密码仅保存在本机，并直接发送给你指定的服务器，不经过任何自有中转服务器。

4. 权限与后台省电
· 通知权限：任务到点提醒与打卡通知（需你授权）
· 开机启动：重启后恢复提醒排程
· 后台省电策略：提醒统一使用系统合并唤醒的非精确闹钟，不申请精确闹钟权限；每天最多自动检查一次更新，系统省电模式下跳过自动检查，以大幅减少后台耗电
· 网络：WebDAV 云同步、检查软件更新、打开发布与致谢链接
· 存储（Android 8–9）：把备份写入公共 Download 文件夹
· 安装未知应用：安装从 GitHub Releases 下载的新版本 APK

5. 软件更新
检查更新时，应用仅访问 GitHub 官方源或你选择的国内镜像源获取版本信息与安装包，不附带任何设备标识；安装包由系统安装器校验并安装。

6. 联系与反馈
如对本政策有疑问，可通过项目仓库提交 Issue：
$PROJECT_REPO_URL

本政策可能随功能更新而调整，更新后的内容会随新版本一同发布。"""

/** 文档页（开源协议 / 隐私政策）：极简标题 + 可滚动正文卡片。 */
@Composable
internal fun SettingsDocumentPage(
    title: String,
    subtitle: String,
    body: String,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val listState = rememberLazyListState()

    SettingsPageScaffold(
        title = title,
        backdrop = backdrop,
        onBack = onBack,
    ) { padding, behavior, layoutDirection ->
        SettingsPageLayer(
            backdrop = backdrop,
            recordKey = listOf("settings-doc", title, NexioTheme.isDark),
            mustRecord = { listState.isScrollInProgress },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEdge(listState, behavior)
                    .nestedScroll(behavior.nestedScrollConnection),
                contentPadding = settingsContentPadding(padding, layoutDirection),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "doc-header") {
                    SectionHeader(title = title, summary = subtitle)
                }
                item(key = "doc-body") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SettingsCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                            ) {
                                NexioText(
                                    text = body,
                                    style = NexioTheme.textStyles.body2,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
