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
rootProject.name = "HomeHost"
include(":app", ":device-status", ":nerds-only-access", ":nerds-only-jarvis", ":nerds-only-mochi")
project(":device-status").projectDir = file("../workbench/nerds-only/device-status")
project(":nerds-only-access").projectDir = file("../workbench/nerds-only/feature")
project(":nerds-only-jarvis").projectDir = file("../workbench/nerds-only/jarvis-theme")
project(":nerds-only-mochi").projectDir = file("../workbench/nerds-only/cute-theme")
