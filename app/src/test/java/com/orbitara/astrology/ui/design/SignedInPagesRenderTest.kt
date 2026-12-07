package com.orbitara.astrology.ui.design

import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.sp
import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The pages that need a Firebase app to draw: streak, Profile, compatibility, question packs, the
 * question library and a planet's page. A throwaway app with made-up keys is enough; nothing
 * here reaches the network. Written only when run with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h1500dp-xhdpi")
class SignedInPagesRenderTest {
    @get:Rule val compose = createComposeRule()

    private val profile = UserProfile(name = "Marsh Rivera", birthYear = "1996", birthMonth = 3, birthDay = 8,
        birthTime = "06:40", birthPlace = "London, UK", zodiacSign = zodiacSigns.first { it.name == "Pisces" })

    /** The chart pages are drawn as Pro; nothing after them may inherit it. */
    @org.junit.After fun notPro() { com.orbitara.astrology.data.SubscriptionManager.isPremiumUser.value = false }

    @org.junit.Before fun firebase() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        // Session tracking talks to a service that does not exist here and crashes in the background.
        org.robolectric.Shadows.shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).applicationInfo!!.apply {
            metaData = (metaData ?: android.os.Bundle()).apply { putBoolean("firebase_sessions_enabled", false) }
        }
        if (com.google.firebase.FirebaseApp.getApps(app).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(app, com.google.firebase.FirebaseOptions.Builder()
                .setApplicationId("1:1:android:1").setApiKey("TEST_FIREBASE_API_KEY").setProjectId("test").build())
        }
    }

    @Composable private fun Theme(dark: Boolean, content: @Composable () -> Unit) {
        ThemePreferences.isDarkState.value = dark
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
            }
        }
    }

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent { Theme(dark, content) }
        compose.waitForIdle()
        // Maps and frames are decoded off the main thread; give them a moment before the picture.
        repeat(if (name in setOf("chart_d9", "chart_d10", "chart_moon", "chart_western", "chart_vedic", "palm_start", "week_full", "numerology_full", "chapters", "sky_ahead", "moon_ritual", "streak")) 40 else 6) { Thread.sleep(150); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); compose.waitForIdle() }
        compose.onAllNodes(isRoot()).onLast().captureRoboImage(
            File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "${name}_${if (dark) "dark" else "light"}.png").path)
    }

    private fun streak(dark: Boolean) = shot("streak", dark) { com.orbitara.astrology.ui.profile.StreakRoadmapScreen(onClose = {}) }
    @Test fun streakDay() = streak(false)
    @Test fun streakNight() = streak(true)
    private fun profilePage(dark: Boolean) = shot("profile_full", dark) { com.orbitara.astrology.ui.profile.ProfileScreen(profile) }
    @Test @Config(qualifiers = "w412dp-h3200dp-xhdpi") fun profileDay() = profilePage(false)
    @Test @Config(qualifiers = "w412dp-h3200dp-xhdpi") fun profileNight() = profilePage(true)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun packs() = shot("packs", true) { com.orbitara.astrology.ui.premium.BuyCreditsScreen(onDismiss = {}) }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun compatibility() = shot("compatibility_start", false) {
        com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Compatibility", onClose = {}) {
            com.orbitara.astrology.ui.components.CompatibilityMatcher(userProfile = profile)
        }
    }
    @Test fun library() = shot("ask_library", false) {
        com.orbitara.astrology.ui.ask.AskQuestionLibrary(null, false, com.orbitara.astrology.data.AskQuestionBank.Topic.WORK, {}, { _, _ -> }, {})
    }
    private fun pair(dark: Boolean) = shot("match_pair", dark) {
        Column(Modifier.padding(24.dp)) {
            com.orbitara.astrology.ui.compatibility.MatchPair("Pisces", null)
            com.orbitara.astrology.ui.compatibility.MatchPair("Pisces", "Leo", Modifier.padding(top = 32.dp))
        }
    }
    @Test @Config(qualifiers = "w412dp-h500dp-xhdpi") fun pairDay() = pair(false)
    @Test @Config(qualifiers = "w412dp-h500dp-xhdpi") fun pairNight() = pair(true)
    private fun story(dark: Boolean) = shot("planet_story", dark) {
        com.orbitara.astrology.ui.components.ReadableContent(listOf("planet_venus"), null, {}, {})
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun storyDay() = story(false)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun storyNight() = story(true)
    private fun retrograde(dark: Boolean) = shot("sky_body_pages", dark) {
        Column {
            com.orbitara.astrology.ui.components.SkyBody("mercury")
            com.orbitara.astrology.ui.components.SkyBody("sun")
            com.orbitara.astrology.ui.components.SkyBody("neptune")
        }
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun bodiesDay() = retrograde(false)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun bodiesNight() = retrograde(true)
    private fun waiting(dark: Boolean) = shot("ask_bodies", dark) {
        Column(Modifier.padding(24.dp)) {
            listOf("Reading your Venus", "Reading your Saturn", "Reading Jupiter's transit", "Reading your Mercury", "Opening your chart", "Reading your Mars").forEach {
                androidx.compose.foundation.layout.Row(Modifier.padding(vertical = 14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    com.orbitara.astrology.ui.ask.TypingBody(com.orbitara.astrology.ui.ask.bodyForStep(it))
                    androidx.compose.material3.Text("  $it…", style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp), color = OrbitaraTheme.colors.textSecondary)
                }
            }
        }
    }
    @Test @Config(qualifiers = "w412dp-h560dp-xxhdpi") fun waitingDay() = waiting(false)
    @Test @Config(qualifiers = "w412dp-h560dp-xxhdpi") fun waitingNight() = waiting(true)
    private fun skyNow(dark: Boolean) = shot("sky_now", dark) {
        val sky = listOf("Sun" to 223.0, "Moon" to 150.0, "Mercury" to 215.0, "Venus" to 184.0, "Mars" to 152.0, "Jupiter" to 122.0, "Saturn" to 344.0, "Rahu" to 300.0, "Ketu" to 120.0)
            .map { (n, l) -> com.orbitara.astrology.data.PlanetPosition(name = n, longitude = l, rasiName = "Leo", isRetrograde = n == "Saturn") }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
            com.orbitara.astrology.ui.explore.SkyNowCard(sky, null, {}, {})
        }
    }
    @Test @Config(qualifiers = "w412dp-h640dp-xxhdpi") fun skyNowDay() = skyNow(false)
    @Test @Config(qualifiers = "w412dp-h640dp-xxhdpi") fun skyNowNight() = skyNow(true)
    private fun chapters(dark: Boolean) = shot("chapters", dark) {
        Column(Modifier.padding(24.dp)) { com.orbitara.astrology.ui.home.today.YourChapters(profile.copy(latitude = 51.5, longitude = -0.12), {}) }
    }
    @Test @Config(qualifiers = "w412dp-h640dp-xxhdpi") fun chaptersDay() = chapters(false)
    @Test @Config(qualifiers = "w412dp-h640dp-xxhdpi") fun chaptersNight() = chapters(true)
    private fun ahead(dark: Boolean) = shot("sky_ahead", dark) {
        com.orbitara.astrology.ui.explore.SkyAheadScreen(profile.copy(latitude = 51.5, longitude = -0.12), {}, {})
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xxhdpi") fun aheadDay() = ahead(false)
    @Test @Config(qualifiers = "w412dp-h915dp-xxhdpi") fun aheadNight() = ahead(true)
    private fun placement(dark: Boolean) = shot("placement", dark) {
        val chart = requireNotNull(com.orbitara.astrology.data.LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12))
        com.orbitara.astrology.ui.natal.PlanetPlacementSheet(planet = chart.planets.first { it.name.equals("Saturn", true) }, onAskOracle = {}, onDismiss = {})
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xxhdpi") fun placementDay() = placement(false)
    @Test @Config(qualifiers = "w412dp-h915dp-xxhdpi") fun placementNight() = placement(true)
    /** The sunrise, frame by frame, on a clock moved by hand. */
    @Test @Config(qualifiers = "w300dp-h300dp-xhdpi") fun sunrise() {
        compose.mainClock.autoAdvance = false
        ThemePreferences.isDarkState.value = true
        compose.setContent {
            CompositionLocalProvider(
                LocalOrbitaraColors provides CelestialObsidianPalette,
                LocalMotionPreferences provides MotionPreferences(reduceMotion = false, lowPowerDevice = false),
            ) { Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { com.orbitara.astrology.ui.components.SkyBody("mars") } }
        }
        repeat(8) { Thread.sleep(150); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); compose.mainClock.advanceTimeByFrame() }
        listOf(300L, 500L, 700L, 900L, 1400L).forEachIndexed { n, ms ->
            compose.mainClock.advanceTimeBy(ms)
            compose.onRoot().captureRoboImage(File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "sunrise_$n.png").path)
        }
    }
    /** The golden badge being made after buying Pro, frame by frame. */
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun sealMoment() {
        compose.mainClock.autoAdvance = false
        ThemePreferences.isDarkState.value = false
        compose.setContent {
            CompositionLocalProvider(
                LocalOrbitaraColors provides SolarParchmentPalette,
                LocalMotionPreferences provides MotionPreferences(reduceMotion = false, lowPowerDevice = false),
            ) {
                com.orbitara.astrology.ui.premium.PremiumUnlockSuccess(
                    product = com.orbitara.astrology.ui.premium.UnlockedProduct.Pro(), onPrimaryAction = {}, onDismiss = {})
            }
        }
        listOf(900L, 700L, 500L, 500L, 900L).forEachIndexed { n, ms ->
            compose.mainClock.advanceTimeBy(ms)
            compose.onRoot().captureRoboImage(File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "seal_$n.png").path)
        }
    }
    private fun ritual(dark: Boolean) = shot("moon_ritual", dark) {
        com.orbitara.astrology.ui.explore.MoonRitualScreen(profile.copy(latitude = 51.5, longitude = -0.12), {}, {}, {})
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun ritualDay() = ritual(false)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun ritualNight() = ritual(true)
    private fun cards(dark: Boolean) = shot("tarot_cards", dark) {
        val deck = com.orbitara.astrology.data.FULL_TAROT_DECK
        androidx.compose.foundation.layout.Row(Modifier.padding(16.dp)) {
            listOf("The Hierophant" to 0f, "The Star" to 60f, "The High Priestess" to 180f).forEach { (name, turned) ->
                com.orbitara.astrology.ui.tarot.PremiumTarotCard(deck.first { it.name == name }, turned, "PAST", {}, Modifier.weight(1f).padding(6.dp))
            }
        }
    }
    @Test @Config(qualifiers = "w412dp-h320dp-xxhdpi") fun cardsDay() = cards(false)
    @Test @Config(qualifiers = "w412dp-h320dp-xxhdpi") fun cardsNight() = cards(true)
    /** The match, frame by frame. */
    @Test @Config(qualifiers = "w412dp-h400dp-xhdpi") fun match() {
        compose.mainClock.autoAdvance = false
        ThemePreferences.isDarkState.value = false
        compose.setContent {
            CompositionLocalProvider(
                LocalOrbitaraColors provides SolarParchmentPalette,
                LocalMotionPreferences provides MotionPreferences(reduceMotion = false, lowPowerDevice = false),
            ) { Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { com.orbitara.astrology.ui.compatibility.MatchRitual("Pisces", "Leo", {}) } }
        }
        listOf(900L, 1300L, 1400L, 1000L, 900L).forEachIndexed { n, ms ->
            compose.mainClock.advanceTimeBy(ms)
            compose.onRoot().captureRoboImage(File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "match_$n.png").path)
        }
    }
    private fun orbit(dark: Boolean) = shot("sky_ring", dark) {
        val sky = listOf("Sun" to 223.0, "Moon" to 150.0, "Mercury" to 215.0, "Venus" to 184.0, "Mars" to 152.0, "Jupiter" to 122.0, "Saturn" to 344.0)
            .map { (n, l) -> com.orbitara.astrology.data.PlanetPosition(name = n, longitude = l, rasiName = "Leo") }
        Column(Modifier.padding(20.dp)) {
            com.orbitara.astrology.ui.explore.OrbitRing(sky, Modifier.padding(8.dp).size(148.dp), ascendant = 40.0, upNow = setOf("saturn", "sun", "mercury", "venus"))
        }
    }
    @Test @Config(qualifiers = "w220dp-h220dp-xxhdpi") fun orbitDay() = orbit(false)
    @Test @Config(qualifiers = "w220dp-h220dp-xxhdpi") fun orbitNight() = orbit(true)
    /** The Life Path being worked out, frame by frame. */
    private fun forming(dark: Boolean) {
        compose.mainClock.autoAdvance = false
        ThemePreferences.isDarkState.value = dark
        compose.setContent {
            CompositionLocalProvider(
                LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
                LocalMotionPreferences provides MotionPreferences(reduceMotion = false, lowPowerDevice = false),
            ) { Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).padding(20.dp)) {
                com.orbitara.astrology.ui.explore.NumberForming(com.orbitara.astrology.data.NumberSteps.destiny("Alexandria Montgomery Rivera")!!, "The one who finishes")
            } }
        }
        listOf(600L, 1400L, 1500L, 1800L).forEachIndexed { n, ms ->
            compose.mainClock.advanceTimeBy(ms)
            compose.onRoot().captureRoboImage(File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "forming_${if (dark) "d" else "l"}$n.png").path)
        }
    }
    @Test @Config(qualifiers = "w360dp-h170dp-xhdpi") fun formingDay() = forming(false)
    @Test @Config(qualifiers = "w360dp-h170dp-xhdpi") fun formingNight() = forming(true)
    private fun proof(dark: Boolean) {
        val e = { t: String, d: String -> com.orbitara.astrology.viewmodel.ReadingEvidence(t, d) }
        compose.setContent { Theme(dark) { Box(Modifier.padding(16.dp)) {
            com.orbitara.astrology.ui.ask.ReadingBasisNote(com.orbitara.astrology.viewmodel.ReadingBasis("Vedic birth chart", true, listOf(
                e("Venus in Capricorn", "In your 12th house, love grows slowly and in private."),
                e("Saturn over your 2nd house", "Money asks for patience until June 2027."),
                e("Current period: Mercury and Venus", "It runs until May 2027."),
                e("7th house of partners", "Ruled by the Sun, so you notice confidence first."))), "proof")
        } } }
        compose.onNodeWithText("The astrology behind this").performClick()
        repeat(8) { Thread.sleep(150); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); compose.waitForIdle() }
        compose.onRoot().captureRoboImage(File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "proof_${if (dark) "dark" else "light"}.png").path)
    }
    @Test @Config(qualifiers = "w412dp-h520dp-xhdpi") fun proofDay() = proof(false)
    @Test @Config(qualifiers = "w412dp-h520dp-xhdpi") fun proofNight() = proof(true)
    /** The birth Moon story card, as the bitmap people post. */
    @Test fun birthMoonCard() {
        if (System.getProperty("roborazzi.test.record") != "true") return
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        for (dark in listOf(true, false)) {
            com.orbitara.astrology.utils.ShareCardKit.dark = dark
            val card = com.orbitara.astrology.utils.ShareCards.birthMoon(context, com.orbitara.astrology.data.BirthMoon(135f, "Waxing gibbous", 85))
            File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "birth_moon_${if (dark) "dark" else "light"}.png").outputStream().use {
                card.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
    private val moonA = com.orbitara.astrology.data.BirthMoon(135f, "Waxing gibbous", 85)
    private val moonB = com.orbitara.astrology.data.BirthMoon(300f, "Waning crescent", 25)
    private fun two(dark: Boolean) = shot("two_moons", dark) {
        Box(Modifier.padding(24.dp)) { com.orbitara.astrology.ui.compatibility.TwoMoons("Marsh", "Alexandria", moonA, moonB) }
    }
    @Test @Config(qualifiers = "w412dp-h420dp-xhdpi") fun twoDay() = two(false)
    @Test @Config(qualifiers = "w412dp-h420dp-xhdpi") fun twoNight() = two(true)
    @Test fun twoMoonsCard() {
        if (System.getProperty("roborazzi.test.record") != "true") return
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        for (dark in listOf(true, false)) {
            com.orbitara.astrology.utils.ShareCardKit.dark = dark
            val card = com.orbitara.astrology.utils.ShareCards.twoMoons(context, "Marsh", moonA, "Alexandria", moonB)
            File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "two_moons_card_${if (dark) "dark" else "light"}.png").outputStream().use {
                card.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
    private fun dialog(dark: Boolean) = shot("dialog", dark) {
        com.orbitara.astrology.ui.components.OrbitaraDialog(
            onDismissRequest = {}, title = "Remove saved question?",
            message = "This removes the saved request from this phone.",
            actions = listOf(
                com.orbitara.astrology.ui.components.OrbitaraDialogAction("Keep question", role = com.orbitara.astrology.ui.components.ActionRole.Cancel) {},
                com.orbitara.astrology.ui.components.OrbitaraDialogAction("Remove", role = com.orbitara.astrology.ui.components.ActionRole.Destructive) {},
            ),
        )
    }
    @Test @Config(qualifiers = "w412dp-h500dp-xhdpi") fun dialogDay() = dialog(false)
    @Test @Config(qualifiers = "w412dp-h500dp-xhdpi") fun dialogNight() = dialog(true)
    private fun locked(dark: Boolean) = shot("locked_planet", dark) {
        val chart = requireNotNull(com.orbitara.astrology.data.LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12))
        com.orbitara.astrology.ui.natal.LockedPlacementSheet(
            com.orbitara.astrology.ui.natal.LockedSubject.Planet(chart.planets.first { it.name.equals("Jupiter", true) }), {}, {}, {})
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun lockedDay() = locked(false)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun lockedNight() = locked(true)
    private fun result(dark: Boolean) = shot("match_result", dark) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
            com.orbitara.astrology.ui.compatibility.CompatibilityResultPane("Marsh Rivera", "Alexandria", "Pisces", "Leo",
                com.orbitara.astrology.data.CompatibilityEngine.read("Pisces", "Leo", 8, 3, 2, 8), {}, {}, {}, moonA to moonB)
        }
    }
    @Test @Config(qualifiers = "w412dp-h2400dp-xhdpi") fun resultDay() = result(false)
    @Test @Config(qualifiers = "w412dp-h2400dp-xhdpi") fun resultNight() = result(true)
    private fun numbers(dark: Boolean) = shot("numerology_full", dark) {
        com.orbitara.astrology.ui.explore.SoulMetricsScreen(userProfile = profile, onBack = {}, onAskQuestion = {})
    }
    @Test @Config(qualifiers = "w412dp-h2200dp-xhdpi") fun numbersDay() = numbers(false)
    @Test @Config(qualifiers = "w412dp-h2200dp-xhdpi") fun numbersNight() = numbers(true)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun lockedHouse() = shot("locked_house", false) {
        com.orbitara.astrology.ui.natal.LockedPlacementSheet(com.orbitara.astrology.ui.natal.LockedSubject.House(8), {}, {}, {})
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun lockedSaturn() = shot("locked_saturn", true) {
        val chart = requireNotNull(com.orbitara.astrology.data.LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12))
        com.orbitara.astrology.ui.natal.LockedPlacementSheet(
            com.orbitara.astrology.ui.natal.LockedSubject.Planet(chart.planets.first { it.name.equals("Saturn", true) }), {}, {}, {})
    }
    /** The living heart, frame by frame. */
    private fun heart(dark: Boolean) {
        compose.mainClock.autoAdvance = false
        ThemePreferences.isDarkState.value = dark
        compose.setContent {
            CompositionLocalProvider(
                LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
                LocalMotionPreferences provides MotionPreferences(reduceMotion = false, lowPowerDevice = false),
            ) { Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).padding(16.dp)) {
                com.orbitara.astrology.ui.compatibility.LivingHeart(66, if (dark) androidx.compose.ui.graphics.Color(0xFFB2545A) else androidx.compose.ui.graphics.Color(0xFFA8514F))
            } }
        }
        listOf(1000L, 1100L, 900L, 1200L, 2000L).forEachIndexed { n, ms ->
            compose.mainClock.advanceTimeBy(ms)
            compose.onRoot().captureRoboImage(File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "heart_${if (dark) "d" else "l"}$n.png").path)
        }
    }
    @Test @Config(qualifiers = "w284dp-h264dp-xhdpi") fun heartDay() = heart(false)
    @Test @Config(qualifiers = "w284dp-h264dp-xhdpi") fun heartNight() = heart(true)
    private fun glance(dark: Boolean) = shot("glance", dark) {
        androidx.compose.foundation.layout.Row(Modifier.padding(24.dp)) {
            listOf("Love" to 0.67f, "Work" to 0.87f, "Money" to 0.63f, "Health" to 0.45f, "Mind" to 0.83f).forEachIndexed { n, (label, v) ->
                Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    com.orbitara.astrology.ui.components.WaterCircle(v, com.orbitara.astrology.ui.home.today.TodayPalette.area(label, dark), 54.dp, n)
                    androidx.compose.material3.Text(label, style = com.orbitara.astrology.ui.home.today.TodayCaption, color = OrbitaraTheme.colors.textSecondary)
                }
            }
        }
    }
    @Test @Config(qualifiers = "w412dp-h140dp-xxhdpi") fun glanceDay() = glance(false)
    @Test @Config(qualifiers = "w412dp-h140dp-xxhdpi") fun glanceNight() = glance(true)
    private fun intimacy(dark: Boolean) = shot("intimacy_page", dark) {
        com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Intimacy", onClose = {}) { com.orbitara.astrology.ui.explore.IntimacyQuestions {} }
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun intimacyDay() = intimacy(false)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun intimacyNight() = intimacy(true)
    @Test @Config(qualifiers = "w412dp-h330dp-xhdpi") fun earthset() = shot("earthset", false) {
        Column(Modifier.padding(24.dp)) { com.orbitara.astrology.ui.components.SkyPhoto("earthset") }
    }
    private fun week(dark: Boolean) = shot("week_full", dark) {
        com.orbitara.astrology.ui.explore.YourWeekScreen(profile.copy(latitude = 51.5, longitude = -0.12), {}, {}, {}, {})
    }
    @Test @Config(qualifiers = "w412dp-h1700dp-xhdpi") fun weekDay() = week(false)
    @Test @Config(qualifiers = "w412dp-h1700dp-xhdpi") fun weekNight() = week(true)
    private fun palm(dark: Boolean) = shot("palm_start", dark) {
        com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Palm reading", onClose = {}) {
            com.orbitara.astrology.ui.components.PalmistryScanner(userProfile = profile)
        }
    }
    @Test @Config(qualifiers = "w412dp-h1100dp-xhdpi") fun palmDay() = palm(false)
    @Test @Config(qualifiers = "w412dp-h1100dp-xhdpi") fun palmNight() = palm(true)
    private fun palmRead(dark: Boolean) = shot("palm_reading", dark) {
        val r = com.orbitara.astrology.data.PalmReadingResult(isValidPalm = true,
            heartLine = "Your heart line runs long and gently curved. You love with loyalty and you remember small kindnesses for years.",
            headLine = "Your head line is clear and nearly straight. You think things through before you speak.",
            lifeLine = "Your life line sweeps wide around the thumb.", mounts = "Your Jupiter mount is full.",
            metrics = mapOf("heart" to com.orbitara.astrology.data.PalmMetric(90, 82, "long"), "head" to com.orbitara.astrology.data.PalmMetric(88, 76, "long"), "life" to com.orbitara.astrology.data.PalmMetric(91, 87, "long")))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) { com.orbitara.astrology.ui.components.PalmLineReport(r.copy(traces = listOf(com.orbitara.astrology.data.PalmLineTrace("heart", listOf(listOf(0.3f,0.45f),listOf(0.5f,0.42f),listOf(0.7f,0.36f))), com.orbitara.astrology.data.PalmLineTrace("life", listOf(listOf(0.65f,0.45f),listOf(0.5f,0.6f),listOf(0.48f,0.8f))))), null, isPro = false, onUnlock = {}) }
    }
    @Test @Config(qualifiers = "w412dp-h1500dp-xhdpi") fun palmReadDay() = palmRead(false)
    @Test @Config(qualifiers = "w412dp-h1500dp-xhdpi") fun palmReadNight() = palmRead(true)
    private fun yearInsideShot(dark: Boolean) = shot("year_inside", dark) {
        Box(Modifier.padding(24.dp).size(330.dp, 430.dp)) { com.orbitara.astrology.ui.premium.YearInside(null, 36) }
    }
    @Test fun yearInsideDay() = yearInsideShot(false)
    @Test fun yearInsideNight() = yearInsideShot(true)
    private fun birthStar(dark: Boolean) = shot("birth_star", dark) {
        com.orbitara.astrology.ui.natal.PlanetPlacementSheet(
            planet = com.orbitara.astrology.data.PlanetPosition(name = "Moon", longitude = 47.0, rasiName = "Taurus", nakshatraName = "Rohini", nakshatraLord = "Moon", house = 4),
            onAskOracle = {}, onDismiss = {}, vedic = true,
        )
    }
    @Test fun birthStarDay() = birthStar(false)
    @Test fun birthStarNight() = birthStar(true)
    private fun chartPage(name: String, dark: Boolean, vedic: Boolean, kind: com.orbitara.astrology.data.VargaCharts.Kind) = shot(name, dark) {
        val chart = requireNotNull(com.orbitara.astrology.data.LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12))
        com.orbitara.astrology.data.SubscriptionManager.isPremiumUser.value = true
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
            com.orbitara.astrology.ui.natal.NatalChartExplorer(chart = chart, birthDate = java.time.LocalDate.of(1996, 3, 8), onAskOracle = {},
                vedic = vedic, onVedicSelected = {}, startVarga = kind, modifier = Modifier.padding(horizontal = 20.dp))
        }
    }
    @Test @Config(qualifiers = "w412dp-h2400dp-xhdpi") fun chartD9Day() = chartPage("chart_d9", false, true, com.orbitara.astrology.data.VargaCharts.Kind.NAVAMSA)
    @Test @Config(qualifiers = "w412dp-h2400dp-xhdpi") fun chartD9Night() = chartPage("chart_d9", true, true, com.orbitara.astrology.data.VargaCharts.Kind.NAVAMSA)
    @Test @Config(qualifiers = "w412dp-h2400dp-xhdpi") fun chartD10Day() = chartPage("chart_d10", false, true, com.orbitara.astrology.data.VargaCharts.Kind.DASHAMSA)
    @Test @Config(qualifiers = "w412dp-h2400dp-xhdpi") fun chartMoonNight() = chartPage("chart_moon", true, true, com.orbitara.astrology.data.VargaCharts.Kind.MOON)
    @Test @Config(qualifiers = "w412dp-h2400dp-xhdpi") fun chartWesternDay() = chartPage("chart_western", false, false, com.orbitara.astrology.data.VargaCharts.Kind.BIRTH)
    @Test @Config(qualifiers = "w412dp-h2400dp-xhdpi") fun chartWesternNight() = chartPage("chart_western", true, false, com.orbitara.astrology.data.VargaCharts.Kind.BIRTH)
    @Test @Config(qualifiers = "w412dp-h2400dp-xhdpi") fun chartVedicDay() = chartPage("chart_vedic", false, true, com.orbitara.astrology.data.VargaCharts.Kind.BIRTH)
    @Test fun chartShareCards() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val chart = requireNotNull(com.orbitara.astrology.data.LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12))
        val dir = File(System.getProperty("roborazzi.output.dir") ?: "design_renders").apply { mkdirs() }
        listOf("vedic", "western").forEach { style ->
            val card = com.orbitara.astrology.utils.ShareCards.natal(context, "Asha", drawChart = { canvas, cx, cy, r ->
                if (style == "vedic") com.orbitara.astrology.utils.ShareUtils.drawVedicSquare(canvas, chart, cx, cy, r * 0.92f, discs = com.orbitara.astrology.utils.PlanetDiscs.load(context))
                else com.orbitara.astrology.utils.NatalWheelRenderer.draw(canvas, com.orbitara.astrology.utils.NatalWheelRenderer.layout(chart, cx, cy, r / 1.08f), com.orbitara.astrology.utils.NatalWheelRenderer.Colors.dark(), discs = com.orbitara.astrology.utils.PlanetDiscs.load(context))
            }, sun = chart.sunSign, moon = chart.moonSign, rising = chart.ascendant)
            File(dir, "share_chart_$style.png").outputStream().use { card.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    private fun vargaSheets(dark: Boolean) = shot("varga_sheets", dark) {
        val chart = requireNotNull(com.orbitara.astrology.data.LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12))
        val d9 = requireNotNull(com.orbitara.astrology.data.VargaCharts.of(chart, com.orbitara.astrology.data.VargaCharts.Kind.NAVAMSA))
        Row {
            Box(Modifier.weight(1f)) { com.orbitara.astrology.ui.natal.VargaPlanetSheet(com.orbitara.astrology.data.VargaCharts.Kind.NAVAMSA, d9.getPlanet("Venus")!!, chart.getPlanet("Venus"), {}, {}) }
            Box(Modifier.weight(1f)) { com.orbitara.astrology.ui.natal.VargaHouseSheet(com.orbitara.astrology.data.VargaCharts.Kind.NAVAMSA, 7, d9.planets.filter { it.house == 7 }, {}, {}, {}) }
        }
    }
    @Test @Config(qualifiers = "w820dp-h900dp-xhdpi") fun vargaSheetsDay() = vargaSheets(false)
    @Test @Config(qualifiers = "w820dp-h900dp-xhdpi") fun vargaSheetsNight() = vargaSheets(true)
}
