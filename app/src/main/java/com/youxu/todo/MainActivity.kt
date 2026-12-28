package com.youxu.todo

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.haooz.nexioui.material.NexioMaterial
import com.youxu.todo.data.TodoRepository
import com.youxu.todo.diag.CrashDiagnostics
import com.youxu.todo.ui.YouxuApp
import com.youxu.todo.ui.theme.LocaleController
import com.youxu.todo.ui.theme.materialLevelOf

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        // 应用语言：按「关于应用」中选择的语言包装 Configuration，使系统本地化格式随应用语言切换
        super.attachBaseContext(LocaleController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = TodoRepository.get(applicationContext)
        val savedLevel = repository.data.value.settings.materialLevel
        // 启动安全策略：升级后首次启动、上次崩溃或上次未完成首帧时，本次强制关闭玻璃材质
        val policy = CrashDiagnostics.prepareLaunch(
            context = this,
            versionCode = CrashDiagnostics.versionCode(this),
            savedMaterialKey = savedLevel,
        )
        if (policy.persistMaterialKey != null && policy.persistMaterialKey != savedLevel) {
            repository.updateSettings(repository.data.value.settings.copy(materialLevel = policy.persistMaterialKey))
        }
        // 首帧之前先按安全策略应用玻璃材质档位（Soft / Liquid / Frosted / None），避免启动后闪烁
        NexioMaterial.level = materialLevelOf(policy.materialKey)
        setContent {
            YouxuApp(
                repository = repository,
                startupNotice = policy.notice,
            )
        }
    }

    override fun onStop() {
        super.onStop()
        // 切到后台时立即落盘 350ms 合并窗口内的待写变更，避免进程随后被回收导致丢失
        TodoRepository.get(applicationContext).flushNow()
    }
}
