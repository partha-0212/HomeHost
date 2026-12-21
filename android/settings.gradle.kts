pluginManagement {
    includeBuild("../node_modules/@react-native/gradle-plugin")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("com.facebook.react.settings")
}

extensions.configure<com.facebook.react.ReactSettingsExtension> {
    autolinkLibrariesFromCommand()
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        maven { url = uri("../node_modules/react-native/android") }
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

includeBuild("../node_modules/@react-native/gradle-plugin")
