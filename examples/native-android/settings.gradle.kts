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

rootProject.name = "WebbyPhase0"
include(":app")
include(":webby-core")
project(":webby-core").projectDir = file("../../sdk/android/webby-core")
include(":webby-runtime")
project(":webby-runtime").projectDir = file("../../sdk/android/webby-runtime")
include(":webby-android")
project(":webby-android").projectDir = file("../../sdk/android/webby-android")
