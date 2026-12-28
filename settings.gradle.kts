pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // NexioUI 与 SoftGlass（柔光玻璃渲染引擎）
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.HaoZai000")
                includeGroup("com.github.HaoZai000.NexioUI")
                includeGroup("com.github.HaoZai000.SoftGlass")
            }
        }
    }
}

rootProject.name = "YouxuTodo"
include(":app")
