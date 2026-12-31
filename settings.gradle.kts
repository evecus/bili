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
        // DanmakuFlameMaster 0.9.25 只发布在 JCenter（Maven Central 最高 0.3.8）
        maven {
            url = uri("https://jcenter.bintray.com/")
            content { includeGroup("com.github.ctiao") }
        }
    }
}

rootProject.name = "Bili"

include(":app")
include(
    ":core:common",
    ":core:model",
    ":core:network",
    ":core:data",
    ":core:player",
    ":core:danmaku",
    ":core:designsystem",
)
include(
    ":feature:login",
    ":feature:dynamics",
    ":feature:home",
    ":feature:search",
    ":feature:player",
    ":feature:member",
    ":feature:live",
    ":feature:my",
    ":feature:settings",
)
