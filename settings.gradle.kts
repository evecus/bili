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
        // DanmakuFlameMaster 0.9.25 不在 Google / Maven Central / JCenter 上，走阿里云公共镜像
        maven {
            url = uri("https://maven.aliyun.com/repository/public")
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
