pluginManagement {
    val flutterSdkPath =
        run {
            val properties = java.util.Properties()
            file("local.properties").inputStream().use { properties.load(it) }
            val flutterSdkPath = properties.getProperty("flutter.sdk")
            require(flutterSdkPath != null) { "flutter.sdk not set in local.properties" }
            flutterSdkPath
        }

    includeBuild("$flutterSdkPath/packages/flutter_tools/gradle")

    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("dev.flutter.flutter-plugin-loader") version "1.0.0"
    id("com.android.application") version "9.0.1" apply false
        id("com.android.library") version "9.0.1" apply false
    id("org.jetbrains.kotlin.android") version "2.3.20" apply false
        id("org.jetbrains.kotlin.jvm") version "2.3.20" apply false
}

include(":app")
include(":webby-core")
project(":webby-core").projectDir = file("../../../sdk/android/webby-core")
include(":webby-runtime")
project(":webby-runtime").projectDir = file("../../../sdk/android/webby-runtime")
include(":webby-android")
project(":webby-android").projectDir = file("../../../sdk/android/webby-android")
include(":webby-flutter")
project(":webby-flutter").projectDir = file("../../../sdk/flutter/android")
