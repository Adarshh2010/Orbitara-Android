package com.orbitara.astrology.ui.design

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
 * Pictures of screens that are reached by a tap and so were never in [DesignRenders]: the
 * reading opened to "More for today", the Your person page, the streak page and a sign's page.
 * Written only when run with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h1500dp-xhdpi")
class UnseenScreensRenderTest {
    @get:Rule val compose = createComposeRule()

    /** Some of these pages read the signed-in account, so Firebase must exist (test values only). */
    @org.junit.Before fun firebase() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        org.robolectric.Shadows.shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).applicationInfo!!.apply {
            metaData = (metaData ?: android.os.Bundle()).apply { putBoolean("firebase_sessions_enabled", false) }
        }
        if (com.google.firebase.FirebaseApp.getApps(app).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(app, com.google.firebase.FirebaseOptions.Builder()
                .setApplicationId("1:1:android:1").setApiKey("TEST_FIREBASE_API_KEY").setProjectId("test").build())
        }
    }

    private val profile = UserProfile(name = "Marsh Rivera", birthYear = "1996", birthMonth = 3, birthDay = 8,
        birthTime = "06:40", birthPlace = "London, UK", zodiacSign = zodiacSigns.first { it.name == "Pisces" })

    private val reading = CosmicOracleManager.DailyHoroscopeResult(
        text = "Someone is waiting on an answer you have already decided. Give it before lunch and the rest of the day gets lighter.",
        loveScore = 0.8f, mindScore = 0.7f, careerScore = 0.6f,
        why = "The Moon in Virgo lights up close relationships.",
        todo = "Call one friend you have not spoken to in a while.",
        mood = "Focused", luckyColor = "Blue", luckyNumber = 6,
        focus = "Close relationships",
        headline = "Send the message you wrote first",
        embrace = listOf("Listen to a friend", "Offer help", "Be patient"),
        release = listOf("Impulsive spending", "Overthinking small issues", "Ignoring advice"),
    )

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

    private fun capture(name: String) = compose.onRoot().captureRoboImage(
        File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "$name.png").path)

    @Test fun todayMoreForToday() {
        compose.setContent { Theme(false) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 44.dp)) {
                com.orbitara.astrology.ui.home.today.HoroscopeCard(signName = "Pisces", dateLabel = "15 Oct", reading = reading, onShare = {}, onShareStory = {})
            }
        } }
        compose.onNodeWithText("More for today").performClick()
        capture("today_more_light")
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun yourPerson() {
        compose.setContent { Theme(false) { com.orbitara.astrology.ui.partner.YourPersonScreen(profile, {}) } }
        capture("your_person_light")
    }

    @Test fun streak() {
        compose.setContent { Theme(false) { com.orbitara.astrology.ui.profile.StreakRoadmapScreen(onClose = {}) } }
        capture("streak_light")
    }

    @Test fun signPage() {
        compose.setContent { Theme(false) {
            com.orbitara.astrology.ui.components.ZodiacDetailSheet(sign = zodiacSigns.first { it.name == "Pisces" }, isUserSign = true, onDismiss = {})
        } }
        capture("sign_page_light")
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun buyQuestions() {
        compose.setContent { Theme(false) { com.orbitara.astrology.ui.premium.BuyCreditsScreen(onDismiss = {}) } }
        capture("buy_questions_light")
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun afterBuyingPro() {
        compose.setContent { Theme(false) {
            com.orbitara.astrology.ui.premium.PremiumUnlockSuccess(
                product = com.orbitara.astrology.ui.premium.UnlockedProduct.Pro(), onPrimaryAction = {}, onDismiss = {},
            )
        } }
        capture("after_pro_light")
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun afterBuyingQuestions() {
        compose.setContent { Theme(false) {
            com.orbitara.astrology.ui.premium.PremiumUnlockSuccess(
                product = com.orbitara.astrology.ui.premium.UnlockedProduct.Credits(granted = 12, balance = 12), onPrimaryAction = {}, onDismiss = {},
            )
        } }
        capture("after_questions_light")
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun comingUpInTheSky() {
        val events = CosmicEventsRepository.allEvents.filter { it.isActive || it.isUpcoming }.sortedBy { it.date }.take(8)
        compose.setContent { Theme(false) {
            Column(Modifier.padding(top = 44.dp)) {
                com.orbitara.astrology.ui.explore.ExploreLabel("Coming up in the sky")
                Spacer(Modifier.height(8.dp))
                Box(Modifier.padding(horizontal = 20.dp)) {
                    com.orbitara.astrology.ui.explore.EventsList(events = events, isUnread = { false }, onOpen = {})
                }
            }
        } }
        capture("sky_events_light")
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun noBirthDate() {
        compose.setContent { Theme(false) { com.orbitara.astrology.ui.home.MissingBirthDateRecovery() } }
        capture("no_birth_date_light")
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun moonHistory() {
        val plan = TodayMoonPlan(
            java.time.LocalDate.of(2026, 11, 21),
            java.time.ZoneId.of("Europe/London"),
            SkyHorizon("London", 51.5, -0.12),
        )
        compose.setContent { Theme(false) {
            com.orbitara.astrology.ui.home.today.MoonNightsPage(plan = plan, tonight = plan.sky(), onDismiss = {}, onAskImpact = {})
        } }
        compose.onAllNodes(isRoot()).onLast().captureRoboImage(
            File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "moon_history_light.png").path)
    }

    /** The readings behind a tap on the birth chart: a planet, then a house. */
    @Test fun chartReadings() {
        val chart = requireNotNull(LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12))
        val planets = chart.planets
        val venus = planets.first { it.name.equals("Venus", ignoreCase = true) }
        compose.setContent { Theme(false) {
            Column {
                com.orbitara.astrology.ui.natal.PlanetPlacementSheet(planet = venus, onAskOracle = {}, onDismiss = {})
            }
        } }
        capture("chart_planet_light")
    }

    @Test fun chartHouse() {
        val chart = requireNotNull(LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12))
        val house = chart.planets.first { it.name.equals("Venus", ignoreCase = true) }.house
        compose.setContent { Theme(false) {
            Column {
                com.orbitara.astrology.ui.natal.HousePlacementSheet(
                    house = house, planetsInHouse = chart.planets.filter { it.house == house },
                    onSelectPlanet = {}, onAskOracle = {}, onDismiss = {},
                )
            }
        } }
        capture("chart_house_light")
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun compatibilityStart() {
        compose.setContent { Theme(false) {
            com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Compatibility", onClose = {}) {
                com.orbitara.astrology.ui.components.CompatibilityMatcher(userProfile = profile)
            }
        } }
        capture("compatibility_start_light")
    }

    /** The page that sells the birth chart report. */
    @Test fun chartReportOffer() {
        compose.setContent { Theme(false) { com.orbitara.astrology.ui.premium.NatalChartUnlockScreen(onDismiss = {}) } }
        capture("chart_report_offer_light")
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun journalWriting() {
        compose.setContent { Theme(false) {
            com.orbitara.astrology.ui.journal.JournalComposer(
                original = null, draft = null, initialPrompt = "What stayed with you today?", onClose = {}, onSave = { _, _, _ -> },
            )
        } }
        capture("journal_writing_light")
    }

    /** Design check only: how the review section reads, with sample text that never ships. */
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun readerVoicesDesign() {
        val sample = { q: String, who: String, about: String ->
            com.orbitara.astrology.data.VerifiedReview(q, who, com.orbitara.astrology.data.ReviewSource.DIRECT_WITH_CONSENT, 5, "2026-11-18", about)
        }
        val reviews = listOf(
            sample("Sample review. A real reader's words go here, exactly as they wrote them.", "Reader's name", "age · country"),
            sample("Sample review. Two or three of these sit on each paying page.", "Reader's name", "age · country"),
        )
        compose.setContent { Theme(false) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 44.dp)) {
                androidx.compose.material3.Text("What readers said", style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp)))
                Spacer(Modifier.height(16.dp))
                com.orbitara.astrology.ui.components.ReaderVoices(reviews)
            }
        } }
        capture("reader_voices_design_light")
    }
}
