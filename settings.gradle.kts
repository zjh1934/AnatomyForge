// 层见 · 模块清单
// domain 契约 / data 数据 / render 渲染 / logging 日志 / feature 功能 / app 装配
pluginManagement {
    repositories {
        google()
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

rootProject.name = "AnatomyForge"

include(":app")
include(":domain")
include(":data")
include(":render")
include(":logging")

include(":feature:home")
include(":feature:atlas")
include(":feature:layer")
include(":feature:section")
include(":feature:search")
include(":feature:detail")
include(":feature:quiz")
include(":feature:animation")
include(":feature:meridian")
include(":feature:imaging")
include(":feature:rehab")
include(":feature:specialty")
include(":feature:notes")
include(":feature:ai")
include(":feature:media")
include(":feature:settings")
