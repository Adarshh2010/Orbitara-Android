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
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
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
            "RecommendedQuestions.kt", "AskQuestionBank.kt", "FeaturedQuestions.kt", "QuestionLibrary.kt", "ZodiacData.kt", "SignReadings.kt",
            "CosmicEventsRepository.kt", "readables/*.kt", "moments/*.kt", "TarotData.kt", "TarotReadingsDatabase.kt",
            "TarotSynthesis.kt", "NumerologyEngine.kt", "CompatibilityEngine.kt", "CompatibilitySynastryEngine.kt", "JournalMutation.kt",
            "CompatibilityPoetry.kt", "Transit2027Engine.kt", "RetrogradeGuide.kt", "PalmReadingAccess.kt", "SkyTension.kt",
        )
    }
    into(layout.buildDirectory.dir("generated/androidReference"))
    filter { line ->
        when {
            line == "package com.orbitara.astrology.data" ->
                "package com.orbitara.astrology.reference\n\nimport com.orbitara.astrology.data.*"
            line == "package com.orbitara.astrology.data.moments" -> "package com.orbitara.astrology.reference.moments"
            line.startsWith("import com.orbitara.astrology.data.moments.") ->
                line.replace("com.orbitara.astrology.data.moments.", "com.orbitara.astrology.reference.moments.")
            line == "package com.orbitara.astrology.data.readables" -> "package com.orbitara.astrology.reference.readables"
            line.startsWith("import com.orbitara.astrology.data.readables.") ->
                line.replace("com.orbitara.astrology.data.readables.", "com.orbitara.astrology.reference.readables.")
            else -> line.replace("com.orbitara.astrology.data.moments.", "com.orbitara.astrology.reference.moments.")
        }
    }
}
kotlin.sourceSets.named("jvmTest") {
    kotlin.srcDir(androidReferenceSources)
}

// Run the active Android aspect calculation as an independent parity reference. Drawable IDs
// are placeholders; its separate enum is mapped by name only at the shared prose-catalog call.
val aspectReferenceSources = tasks.register<Sync>("aspectReferenceSources") {
    inputs.file(layout.projectDirectory.file("build.gradle.kts"))
    from("../app/src/main/java/com/orbitara/astrology/data/AspectEngine.kt")
    into(layout.buildDirectory.dir("generated/aspectReference"))
    filter { line ->
        when {
            line == "package com.orbitara.astrology.data" ->
                "package com.orbitara.astrology.reference.aspects\n\nimport com.orbitara.astrology.data.*"
            line == "import com.orbitara.astrology.R" -> ""
            line.contains("-> R.drawable.") -> line.substringBefore("->") + "-> 0"
            line.contains("AspectSnippetCatalog.getInterpretation(") ->
                line.replace(", type)", ", com.orbitara.astrology.data.AspectType.valueOf(type.name))")
            else -> line
        }
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(aspectReferenceSources) }

// The report parity reference retains Android's java.time arithmetic; only platform lookups
// and org.json serialization are left out. Production source files are never changed.
val reportReferenceSources = tasks.register("reportReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data/reports")
    val destination = layout.buildDirectory.dir("generated/reportReference")
    inputs.files(listOf("ReportContracts.kt", "WesternCharts.kt", "CompatFacts.kt", "CompatReportBuilder.kt", "Year2027Facts.kt", "YearReportBuilder.kt", "NatalReport.kt").map { source.resolve(it) })
    outputs.dir(destination)
    doLast {
        val out = destination.get().asFile.apply { mkdirs() }
        listOf("ReportContracts.kt", "WesternCharts.kt", "CompatFacts.kt", "CompatReportBuilder.kt", "Year2027Facts.kt", "YearReportBuilder.kt", "NatalReport.kt").forEach { name ->
            var text = source.resolve(name).readText()
            if (name == "WesternCharts.kt") {
                text = text.substringBefore("    /**\n     * The reader's chart from their profile") + "}\n"
                listOf("GeoLocationProvider", "UserProfile", "parseBirthTimeTo24Hour").forEach {
                    text = text.replace("import com.orbitara.astrology.data.$it\n", "")
                }
            }
            if (name == "CompatReportBuilder.kt") {
                text = text.replace("import com.orbitara.astrology.utils.report.ReportPdfRenderer\n", "")
                    .replace("ReportPdfRenderer.fileName(ReportDocument.Kind.COMPATIBILITY, f.user.name, f.partner.name)", "\"Orbitara-Compatibility.pdf\"")
            }
            if (name == "Year2027Facts.kt") {
                text = text.substringBefore("// ── JSON")
                    .replace("import org.json.JSONArray\n", "").replace("import org.json.JSONObject\n", "")
                    .replace("import com.orbitara.astrology.data.Transit2027Engine", "import com.orbitara.astrology.reference.Transit2027Engine")
            }
            if (name == "YearReportBuilder.kt") {
                text = text.replace("import com.orbitara.astrology.utils.report.ReportPdfRenderer\n", "")
                    .replace("ReportPdfRenderer.fileName(ReportDocument.Kind.YEAR_AHEAD, you)", "\"Orbitara-Your-2027.pdf\"")
            }
            if (name == "NatalReport.kt") {
                listOf("UserProfile", "hasUnknownBirthTime").forEach { text = text.replace("import com.orbitara.astrology.data.$it\n", "") }
                text = text.replace("import org.json.JSONArray\n", "").replace("import org.json.JSONObject\n", "")
                    .replace("import com.orbitara.astrology.utils.report.ReportPdfRenderer\n", "")
                    .replace("ReportPdfRenderer.fileName(ReportDocument.Kind.NATAL, facts.name)", "\"Orbitara-Birth-Chart.pdf\"")
                val jsonStart = text.indexOf("    /** The facts block for /report-writing.")
                val builderStart = text.indexOf("\nobject NatalFactsBuilder", jsonStart)
                text = text.substring(0, jsonStart) + "}\n" + text.substring(builderStart)
                text = text.replace("fun build(profile: UserProfile, chart: NatalChartData): NatalFacts? {\n        val timeKnown = !profile.hasUnknownBirthTime()", "fun build(name: String, timeKnown: Boolean, chart: NatalChartData): NatalFacts? {")
                    .replace("name = profile.name", "name = name")
                val parserStart = text.indexOf("object NatalProseParser")
                val parserEnd = text.indexOf("// ──", parserStart)
                text = text.substring(0, parserStart) + text.substring(parserEnd)
            }
            if (name == "CompatFacts.kt") {
                text = text.substringBefore("// ── JSON")
                text = text.replace("import org.json.JSONArray\n", "").replace("import org.json.JSONObject\n", "")
            }
            text = text.replace("package com.orbitara.astrology.data.reports", "package com.orbitara.astrology.reference.reports")
            out.resolve(name).writeText(text)
        }
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(reportReferenceSources) }

// Compile Android's actual pure config contracts for shared parser/hash parity checks.
val configReferenceSources = tasks.register("configReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data/RemoteAppConfig.kt")
    val destination = layout.buildDirectory.dir("generated/configReference")
    inputs.file(source)
    outputs.dir(destination)
    doLast {
        val text = source.readText()
        val imports = text.lineSequence().filter { it.startsWith("import kotlinx.serialization.json.") }.joinToString("\n")
        val contracts = text.substring(text.indexOf("/**\n * A banner shown"), text.indexOf("/**\n * The public app configuration"))
        destination.get().asFile.apply { mkdirs() }.resolve("AppConfigReference.kt")
            .writeText("package com.orbitara.astrology.reference\n\n$imports\n\n$contracts")
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(configReferenceSources) }

// Compile the actual Android text/excerpt functions, excluding only Canvas and Compose IO.
val shareTextReferenceSources = tasks.register("shareTextReferenceSources") {
    val kit = file("../app/src/main/java/com/orbitara/astrology/utils/ShareCardKit.kt")
    val journal = file("../app/src/main/java/com/orbitara/astrology/ui/journal/JournalShareSheet.kt")
    val destination = layout.buildDirectory.dir("generated/shareTextReference")
    inputs.files(kit, journal); outputs.dir(destination)
    doLast {
        val source = kit.readText()
        val text = source.substring(source.indexOf("    fun plain("), source.indexOf("    private val SIGN_GLYPHS"))
        val entry = journal.readText().substringAfter("internal fun journalShareExcerpt").substringBefore("@Composable")
        destination.get().asFile.apply { mkdirs() }.resolve("ShareTextReference.kt").writeText(
            "package com.orbitara.astrology.reference\nobject AndroidCardText {\n$text\ninternal fun journalShareExcerpt" +
                entry.replace("JOURNAL_SHARE_LIMIT", "280") + "\n}\n")
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(shareTextReferenceSources) }

val dailyPracticeReferenceSources = tasks.register("dailyPracticeReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data/DailyPractice.kt")
    val destination = layout.buildDirectory.dir("generated/dailyPracticeReference")
    inputs.file(source); outputs.dir(destination)
    doLast {
        val text = source.readText()
        val catalog = text.substring(text.indexOf("    val LINES ="), text.indexOf("    private const val PREFS"))
        val walk = text.substring(text.indexOf("        val start = Math.floorMod"), text.indexOf("        prefs.edit().putString(dayKey"))
        val function = "fun select(focus: String, age: Int?, inIndia: Boolean, who: String, date: java.time.LocalDate, recent: Set<String>): String {\n" +
            "val pool = poolFor(focus, age, inIndia)\n$walk\nreturn line\n}\n"
        val gcd = text.substring(text.indexOf("    private tailrec fun gcd"), text.indexOf("    fun isDone"))
        destination.get().asFile.apply { mkdirs() }.resolve("DailyPracticeReference.kt").writeText(
            "package com.orbitara.astrology.reference.practice\nobject AndroidPractice {\n$catalog\n$function\n$gcd\n}\n")
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(dailyPracticeReferenceSources) }

val tarotDrawReferenceSources = tasks.register("tarotDrawReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data/TarotManager.kt")
    val destination = layout.buildDirectory.dir("generated/tarotDrawReference")
    inputs.file(source); outputs.dir(destination)
    doLast {
        val text = source.readText()
        val function = text.substring(text.indexOf("    fun drawRandomCards("), text.lastIndexOf("}"))
            .replace("count: Int)", "count: Int, random: Random)")
            .replace("Random(System.currentTimeMillis())", "random")
        destination.get().asFile.apply { mkdirs() }.resolve("TarotDrawReference.kt").writeText(
            "package com.orbitara.astrology.reference.tarotsession\nimport com.orbitara.astrology.reference.*\nimport kotlin.random.Random\nobject AndroidTarotDraw {\n$function\n}\n")
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(tarotDrawReferenceSources) }

val readingRecordReferenceSources = tasks.register("readingRecordReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data/ReadingRecord.kt")
    val destination = layout.buildDirectory.dir("generated/readingRecordReference")
    inputs.file(source)
    outputs.dir(destination)
    doLast {
        val text = source.readText()
        val merge = text.substring(text.indexOf("    internal fun merge("), text.lastIndexOf("}"))
        destination.get().asFile.apply { mkdirs() }.resolve("ReadingRecordReference.kt")
            .writeText("package com.orbitara.astrology.reference\nobject ReadingRecordReference {\n    data class Day(val dateKey: String, val headline: String, val text: String)\n$merge\n}")
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(readingRecordReferenceSources) }

val invitationReferenceSources = tasks.register("invitationReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology")
    val destination = layout.buildDirectory.dir("generated/invitationReference")
    inputs.files(source.resolve("data/SharePromptPolicy.kt"), source.resolve("ui/home/today/OfferRotation.kt"))
    outputs.dir(destination)
    doLast {
        val out = destination.get().asFile.apply { mkdirs() }
        listOf("data/SharePromptPolicy.kt", "ui/home/today/OfferRotation.kt").forEach { path ->
            val text = source.resolve(path).readText().replaceFirst(Regex("package [^\\n]+"), "package com.orbitara.astrology.reference")
            out.resolve(path.substringAfterLast('/')).writeText(text)
        }
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(invitationReferenceSources) }

// Keep Android's real catalog/selection rules as the reference; remove resource-only bindings.
val avatarReferenceSources = tasks.register("avatarReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data/AvatarCatalog.kt")
    val destination = layout.buildDirectory.dir("generated/avatarReference")
    inputs.file(source)
    outputs.dir(destination)
    doLast {
        val text = source.readText()
            .replace("package com.orbitara.astrology.data", "package com.orbitara.astrology.reference.avatars")
            .replace("import androidx.annotation.DrawableRes\n", "")
            .replace("import com.orbitara.astrology.R\n", "")
            .replace("        @param:DrawableRes val drawableRes: Int,\n", "")
            .replace(Regex("R\\.drawable\\.\\w+, "), "")
            .replace("    @DrawableRes\n", "")
            .replace("    fun getDrawableRes(id: String?): Int = getAvatar(id).drawableRes\n", "")
        destination.get().asFile.apply { mkdirs() }.resolve("AvatarCatalogReference.kt").writeText(text)
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(avatarReferenceSources) }

val chartStoryReferenceSources = tasks.register("chartStoryReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data")
    val sheet = file("../app/src/main/java/com/orbitara/astrology/ui/natal/PlanetPlacementSheet.kt")
    val names = listOf("match/LoveSigns.kt", "match/MatchDynamics.kt", "match/MatchStory.kt", "match/SignLore.kt", "readings/ChartStory.kt")
    val destination = layout.buildDirectory.dir("generated/chartStoryReference")
    inputs.files(names.map { source.resolve(it) } + sheet)
    outputs.dir(destination)
    doLast {
        val out = destination.get().asFile.apply { mkdirs() }
        names.forEach { path ->
            val text = source.resolve(path).readText()
                .replace("com.orbitara.astrology.data.match", "com.orbitara.astrology.reference.chartstory.match")
                .replace("com.orbitara.astrology.data.readings", "com.orbitara.astrology.reference.chartstory.readings")
                .replace("import com.orbitara.astrology.data.SignReadings", "import com.orbitara.astrology.reference.SignReadings")
            out.resolve(path.substringAfterLast('/')).writeText(text)
        }
        val helpers = sheet.readText().substringAfter("/**\n * [PlanetHouseInterpretations.getInsight]")
            .replace("private fun classicalDignity", "fun classicalDignity")
        out.resolve("PlacementRulesReference.kt").writeText("package com.orbitara.astrology.reference.chartstory\nimport com.orbitara.astrology.data.*\n/**\n * [PlanetHouseInterpretations.getInsight]$helpers")
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(chartStoryReferenceSources) }

val birthClockReferenceSources = tasks.register("birthClockReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data/KundliData.kt")
    val destination = layout.buildDirectory.dir("generated/birthClockReference")
    inputs.file(source); outputs.dir(destination)
    doLast {
        val text = source.readText()
        val start = text.indexOf("fun parseBirthTimeTo24Hour(")
        val function = text.substring(start, text.indexOf("\n/**", start))
        val patterns = text.substring(text.indexOf("private val TWENTY_FOUR_HOUR_PATTERN"), text.indexOf("private const val UNKNOWN_BIRTH_TIME_NOON"))
        destination.get().asFile.apply { mkdirs() }.resolve("BirthClockReference.kt")
            .writeText("package com.orbitara.astrology.reference.clock\n$function\n$patterns")
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(birthClockReferenceSources) }

// The active Android Today-card rules, kept unmodified except for their test-only package.
val dailyReadingPresentationReferenceSources = tasks.register<Sync>("dailyReadingPresentationReferenceSources") {
    from("../app/src/main/java/com/orbitara/astrology/data") {
        include("DailyReadingPresentation.kt", "LuckyWhy.kt")
        filter { line: String -> line.replace("package com.orbitara.astrology.data", "package com.orbitara.astrology.reference.today") }
    }
    into(layout.buildDirectory.dir("generated/dailyReadingPresentationReference"))
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(dailyReadingPresentationReferenceSources) }

val dailyReadingSelectionReferenceSources = tasks.register("dailyReadingSelectionReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data/DailyReadingSelection.kt")
    val card = file("../app/src/main/java/com/orbitara/astrology/ui/home/today/HoroscopeCard.kt")
    val destination = layout.buildDirectory.dir("generated/dailyReadingSelectionReference")
    inputs.files(source, card); outputs.dir(destination)
    doLast {
        val text = source.readText()
        val enumeration = text.substring(text.indexOf("enum class DailyReadingBasis"), text.indexOf("/** One saved choice"))
        val available = text.substring(text.indexOf("    fun availableSigns"), text.indexOf("    fun signs("))
        destination.get().asFile.apply { mkdirs() }.resolve("ReadingSelectionReference.kt").writeText(
            "package com.orbitara.astrology.reference.today\nimport com.orbitara.astrology.data.ZodiacSign\nimport com.orbitara.astrology.data.zodiacSigns\n" +
                enumeration + "object AndroidReadingSelection {\n" + available + "}\n")
        val cardText = card.readText()
        val note = cardText.substring(cardText.indexOf("internal fun basisNote("), cardText.indexOf("@Composable\nprivate fun BasisInfoButton"))
            .replace("com.orbitara.astrology.data.DailyReadingBasis", "DailyReadingBasis")
        destination.get().asFile.resolve("ReadingBasisReference.kt").writeText("package com.orbitara.astrology.reference.today\n" + note)
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(dailyReadingSelectionReferenceSources) }

val libraryProgressReferenceSources = tasks.register("libraryProgressReferenceSources") {
    val source = file("../app/src/main/java/com/orbitara/astrology/data/LibraryProgress.kt")
    val destination = layout.buildDirectory.dir("generated/libraryProgressReference")
    inputs.file(source); outputs.dir(destination)
    doLast {
        val text = source.readText()
        val snapshot = text.substring(text.indexOf("    data class Snapshot"), text.indexOf("    private val prefs"))
        destination.get().asFile.apply { mkdirs() }.resolve("LibraryProgressReference.kt").writeText(
            "package com.orbitara.astrology.reference\nobject LibraryProgressReference {\n" + snapshot + "}\n")
    }
}
kotlin.sourceSets.named("jvmTest") { kotlin.srcDir(libraryProgressReferenceSources) }
