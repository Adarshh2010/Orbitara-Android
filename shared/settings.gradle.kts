// The Kotlin Multiplatform core shared with the iPhone app (see README.md).
//
// A standalone build for now, so the Android build and Android Studio sync are untouched:
// run it with `./gradlew -p shared …` from the repo root. When the Android app switches over
// to this module it becomes `include(":shared")` in the root settings instead.

pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "shared"
