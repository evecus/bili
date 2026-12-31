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
