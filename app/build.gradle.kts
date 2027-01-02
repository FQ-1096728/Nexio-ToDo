import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.youxu.todo"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.youxu.todo"
        minSdk = 26
        targetSdk = 36
        versionCode = 26
        versionName = "v0.2-alpha2612"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // 固定签名：沿用当前签名证书（SHA-256: 8de44e69...d7d0ec77d），
    // 严禁重新生成或替换 signing/youxu-todo.keystore，否则已安装用户无法覆盖升级。
    // 签名文件被 .gitignore 排除、不随仓库提交；仓库外备份见 Documents/NexioToDo-signing-backup。
    signingConfigs {
        create("fixed") {
            val fixedKeystore = rootProject.file("signing/youxu-todo.keystore")
            if (!fixedKeystore.exists()) {
                throw GradleException(
                    "缺少固定签名文件：${fixedKeystore.absolutePath}。" +
                        "请从备份恢复该文件；严禁重新生成或更换签名。"
                )
            }
            storeFile = fixedKeystore
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("fixed")
        }
        release {
            signingConfig = signingConfigs.getByName("fixed")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

}

/**
 * 把 compileDebugArtProfile 生成的二进制三维 profile 复制到 debug assets/dexopt。
 * 使用 Gradle 输入 / 输出声明，并通过 AGP Variant API 注册为生成资源目录，
 * 让 mergeDebugAssets、lint 等所有消费者自动带任务依赖。
 */
abstract class CopyBaselineProfileTask : DefaultTask() {
    @get:InputFile
    abstract val profile: RegularFileProperty

    @get:InputFile
    abstract val metadata: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copyProfile() {
        val assetsRoot = outputDir.get().asFile
        assetsRoot.deleteRecursively()
        val out = File(assetsRoot, "dexopt")
        out.mkdirs()
        profile.get().asFile.copyTo(File(out, "baseline.prof"), overwrite = true)
        metadata.get().asFile.copyTo(File(out, "baseline.profm"), overwrite = true)
    }
}

// AGP 默认只把 baseline profile 打进 release 包；这里把 compileDebugArtProfile 生成的
// baseline.prof / baseline.profm 注入 debug assets/dexopt，供 Android 12+ 安装期编译与
// ProfileInstaller（Android 8-11）读取，让安装期 dexopt 预编译动画关键路径。
val copyDebugBaselineProfile = tasks.register<CopyBaselineProfileTask>("copyDebugBaselineProfile") {
    dependsOn("compileDebugArtProfile")
    profile.set(layout.buildDirectory.file("intermediates/binary_art_profile/debug/compileDebugArtProfile/baseline.prof"))
    metadata.set(layout.buildDirectory.file("intermediates/binary_art_profile_metadata/debug/compileDebugArtProfile/baseline.profm"))
    outputDir.set(layout.buildDirectory.dir("generated/baselineProfileAssets/debug"))
}

androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyDebugBaselineProfile) { it.outputDir }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    // 安装 / 首次启动后把 APK 内置 baseline profile 写入 ART，加速首次动画与冷启动
    implementation("androidx.profileinstaller:profileinstaller:1.4.0")

    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    // NexioUI 组件库（内部传递引入 SoftGlass 柔光玻璃引擎）
    implementation("com.github.HaoZai000.NexioUI:nexioui:0.2.2")

    implementation("com.google.code.gson:gson:2.11.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
