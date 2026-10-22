import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvm()

    // Apple-silicon simulators and real iPhones. Static, so the app links it with no embed step.
    val xcf = XCFramework("OrbitaraCore")
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "OrbitaraCore"
            isStatic = true
            xcf.add(this)
        }
    }

    compilerOptions {
        optIn.add("kotlin.time.ExperimentalTime")
        optIn.add("kotlin.experimental.ExperimentalObjCName")
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.datetime)
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.9.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Parity check. The Android app still runs its own copy of the engine, so the JVM tests compile
// that copy under another package (com.orbitara.astrology.reference) and compare the two date by
// date. Remove once the Android app uses this module instead of its own copy.
val androidReferenceSources = tasks.register<Sync>("androidReferenceSources") {
    from("../app/src/main/java/com/orbitara/astrology/data") {
        include(
            "PlanetaryTransitEngine.kt", "LocalMoon.kt", "LocalNatalChart.kt", "WesternChartView.kt",
            "RecommendedQuestions.kt", "AskQuestionBank.kt", "ZodiacData.kt", "SignReadings.kt",
            "CosmicEventsRepository.kt", "readables/*.kt", "TarotData.kt", "TarotReadingsDatabase.kt",
            "TarotSynthesis.kt", "NumerologyEngine.kt", "CompatibilityEngine.kt", "CompatibilitySynastryEngine.kt",
            "CompatibilityPoetry.kt",
        )
    }
    into(layout.buildDirectory.dir("generated/androidReference"))
    filter { line ->
        when {
            line == "package com.orbitara.astrology.data" ->
                "package com.orbitara.astrology.reference\n\nimport com.orbitara.astrology.data.*"
            line == "package com.orbitara.astrology.data.readables" -> "package com.orbitara.astrology.reference.readables"
            line.startsWith("import com.orbitara.astrology.data.readables.") ->
                line.replace("com.orbitara.astrology.data.readables.", "com.orbitara.astrology.reference.readables.")
            else -> line
        }
    }
}
kotlin.sourceSets.named("jvmTest") {
    kotlin.srcDir(androidReferenceSources)
}
