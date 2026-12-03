package com.orbitara.astrology.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.RecommendedQuestions
import com.orbitara.astrology.theme.CelestialObsidianPalette
import com.orbitara.astrology.theme.CosmicShapes
import com.orbitara.astrology.theme.CosmicTypography
import com.orbitara.astrology.theme.LocalOrbitaraColors
import com.orbitara.astrology.theme.SolarParchmentPalette
import com.orbitara.astrology.theme.ThemePreferences
import com.orbitara.astrology.ui.home.today.DailyQuestionCard
import com.orbitara.astrology.ui.home.today.HomeBackdrop
import com.orbitara.astrology.ui.home.today.HoroscopeCard
import com.orbitara.astrology.ui.home.today.MoonCard
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayLargeHeader
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Renders of real screens with sample data, for design review without a device.
 * Writes PNGs to design_renders/ only when run with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class, qualifiers = "w412dp-h2400dp-xhdpi")
class DesignRenders {

    private fun out(name: String): String =
        File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "$name.png").path

    @Composable
    private fun Themed(dark: Boolean, content: @Composable () -> Unit) {
        ThemePreferences.isDarkState.value = dark
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
        ) {
            MaterialTheme(
                colorScheme = if (dark) darkColorScheme() else lightColorScheme(),
                typography = CosmicTypography,
                shapes = CosmicShapes,
                content = content,
            )
        }
    }

    private val reading = CosmicOracleManager.DailyHoroscopeResult(
        text = "A reply can take longer when you want every word to land well. Keep it simple. " +
            "The Moon in Virgo puts close relationships in focus for Pisces. " +
            "This afternoon, try one clear question instead of a long explanation. " +
            "Give the other person room to answer before deciding what they mean.",
        loveScore = 0.8f, mindScore = 0.7f, careerScore = 0.6f,
        why = "The Moon in Virgo lights up close relationships.",
        todo = "Call one friend you have not spoken to in a while.",
        mood = "Focused", luckyColor = "Blue", luckyNumber = 6,
        focus = "Close relationships",
        headline = "Send the message you wrote first",
        embrace = listOf("Listen to a friend", "Offer help", "Be patient"),
        release = listOf("Impulsive spending", "Overthinking small issues", "Ignoring advice"),
        categoryScores = mapOf("relationship" to 0.67f, "career" to 0.87f, "finances" to 0.63f, "health" to 0.45f, "mind" to 0.83f),
    )

    @Composable
    private fun TodayPage() {
        val scroll = rememberScrollState()
        Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas)) {
            HomeBackdrop(signName = "Pisces", scroll = scroll)
            Column(Modifier.fillMaxSize().padding(top = 44.dp)) {
                TodayLargeHeader(
                    dateLine = "Thursday, 15 October",
                    greeting = "Good evening, Marsh",
                    avatarId = "",
                    userName = "Marsh",
                    isDark = ThemePreferences.isDarkState.value,
                    onToggleTheme = {},
                    onProfile = {},
                )
                Spacer(Modifier.height(28.dp))
                Column(Modifier.padding(horizontal = 24.dp)) {
                    com.orbitara.astrology.ui.home.today.ReadingSignChoice(
                        selected = com.orbitara.astrology.data.DailyReadingBasis.SUN,
                        available = com.orbitara.astrology.data.DailyReadingBasis.entries.toSet(),
                        onSelect = {},
                        modifier = Modifier.padding(bottom = 22.dp),
                    )
                    // The Moon's window, by Home's own rule: under the reading when its reason
                    // names the Moon's sign, otherwise on the Moon section. From today's real sky.
                    val stay = com.orbitara.astrology.data.SkyToday.moon(readerSign = "Pisces")
                    val readingCarriesWindow = stay != null && reading.why.contains("Moon in ${stay.sign}", ignoreCase = true)
                    HoroscopeCard(
                        signName = "Pisces", dateLabel = "15 Oct", personal = com.orbitara.astrology.data.YourSkyToday.paragraph(com.orbitara.astrology.data.SkyNotices.of("Venus", 7, 0)!!, "Marsh", java.time.LocalDate.of(2026, 12, 3)), onAskWhy = {}, reading = reading, onShare = {}, onShareStory = {},
                        moonWindow = stay?.takeIf { readingCarriesWindow }?.let {
                            "In ${it.sign} ${com.orbitara.astrology.data.SkyToday.untilPhrase(it.leaves)}, then ${it.nextSign}."
                        },
                    )
                    // The rest of Home, in Home's own order and spacing, so the render is the page
                    // a reader scrolls and not only its three headline sections.
                    Spacer(Modifier.height(24.dp))
                    com.orbitara.astrology.ui.home.today.YourPersonCard(
                        yourSign = "Pisces", yourName = "Marsh", person = null, onAsk = {}, onAdd = {},
                    )
                    Spacer(Modifier.height(8.dp))
                    com.orbitara.astrology.ui.home.today.OnRecordStrip(
                        today = LocalDate.of(2026, 10, 15),
                        modifier = Modifier.padding(top = 32.dp),
                        signName = "Pisces",
                    )
                    Spacer(Modifier.height(40.dp))
                    TodayHairline()
                    Spacer(Modifier.height(32.dp))
                    MoonCard(sky = LocalMoon.at(51.5, -0.12, placeLabel = "London"), stay = stay.takeUnless { readingCarriesWindow })
                    Spacer(Modifier.height(40.dp))
                    TodayHairline()
                    Spacer(Modifier.height(32.dp))
                    DailyQuestionCard(
                        questions = RecommendedQuestions.forToday(dayOfYear = 288, isPremium = false, count = 8),
                        onAsk = {},
                    )
                    Spacer(Modifier.height(32.dp))
                    TodayHairline()
                    com.orbitara.astrology.ui.components.ObservatorySignature()
                    Spacer(Modifier.height(64.dp))
                    com.orbitara.astrology.ui.home.today.TodayColophon(firstName = "Marsh", moonAgeDays = LocalMoon.at(51.5, -0.12).ageDays)
                }
            }
        }
    }

    /** Every turning globe on paper and on the night canvas (Dec 2026). */
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun planetGlobes() {
        for (dark in listOf(true, false, true)) {
            captureRoboImage(out("planet_globes_${if (dark) "dark" else "light"}")) {
                Themed(dark = dark) {
                    Column(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(16.dp)) {
                        listOf("jupiter", "saturn", "uranus", "mars").chunked(2).forEach { pair ->
                            androidx.compose.foundation.layout.Row {
                                pair.forEach { com.orbitara.astrology.ui.components.PlanetGlobe(it, 180.dp) }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Your week: the seven-day strip and a day in full, for a free and a Pro reader (Dec 2026). */
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun weekDays() {
        val plan = com.orbitara.astrology.data.WeeklyMoonPlan(LocalDate.of(2026, 12, 1), java.time.ZoneId.of("Europe/London"))
        val days = plan.days(5)
        for ((pro, dark) in listOf(false to false, true to true, false to true)) {
            captureRoboImage(out("week_days_${if (pro) "pro" else "free"}_${if (dark) "dark" else "light"}")) {
                Themed(dark = dark) {
                    Column(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(24.dp)) {
                        androidx.compose.material3.Text("Your week", style = com.orbitara.astrology.ui.home.today.TodayBody, color = LocalOrbitaraColors.current.textMuted)
                        com.orbitara.astrology.ui.explore.WeekDays(days, emptyList(), profile, plan.zone, isPro = pro, canAsk = true, onAsk = {})
                        com.orbitara.astrology.ui.explore.YearAheadInvite()
                    }
                }
            }
        }
    }

    /** The Pro greeting seal and the Go further plates (Dec 2026). */
    @Test @Config(qualifiers = "w412dp-h640dp-xhdpi")
    fun goFurtherAndProSeal() {
        for (dark in listOf(false, true)) {
            captureRoboImage(out("go_further_${if (dark) "dark" else "light"}")) {
                Themed(dark = dark) {
                    Column(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(top = 44.dp)) {
                        TodayLargeHeader(dateLine = "Tuesday, 1 December", greeting = "Good evening, Marsh", avatarId = "",
                            userName = "Marsh", isDark = dark, onToggleTheme = {}, onProfile = {}, isPro = true)
                        Spacer(Modifier.height(40.dp))
                        Column(Modifier.padding(start = 24.dp)) {
                            com.orbitara.astrology.ui.home.today.TodayContents(isPro = false)
                        }
                    }
                }
            }
        }
    }

    @Test fun todayDark() = captureRoboImage(out("today_dark")) { Themed(dark = true) { TodayPage() } }

    private val profile = com.orbitara.astrology.data.UserProfile(
        name = "Marsh Rivera", birthDay = 8, birthMonth = 3, birthYear = "1996", birthTime = "06:40",
        birthPlace = "London, UK", zodiacSign = com.orbitara.astrology.data.zodiacSigns.first { it.name == "Pisces" },
        latitude = 51.5, longitude = -0.12,
    )

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Composable
    private fun Screen(name: String, dark: Boolean) {
        Themed(dark) {
            Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas)) {
                when (name) {
                    "ask" -> com.orbitara.astrology.ui.ask.AskScreen(userProfile = profile, onNavigateToOrba = {})
                    "explore" -> com.orbitara.astrology.ui.explore.ExploreScreen(userProfile = profile)
                    "journal" -> com.orbitara.astrology.ui.journal.JournalScreen(onNavigateBack = {})
                    "profile" -> com.orbitara.astrology.ui.profile.ProfileScreen(userProfile = profile)
                    "pro" -> com.orbitara.astrology.ui.premium.PremiumScreen(onDismiss = {})
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h1800dp-xhdpi")
    fun mainScreens() {
        for (name in listOf("ask", "explore", "journal", "profile", "pro")) {
            for (dark in listOf(true, false)) {
                runCatching {
                    captureRoboImage(out("${name}_${if (dark) "dark" else "light"}")) { Screen(name, dark) }
                }.onFailure { println("RENDER FAILED $name: ${it.javaClass.simpleName}: ${it.message?.take(300)}") }
            }
        }
    }

    /**
     * What sits under an Ask answer, in the order AskScreen stacks it: the question, a live answer
     * from the 14 Nov check, its actions, the feedback line, the Deep Reading link and the next
     * questions. Assembled from the screen's own pieces; the whole screen never goes idle in a test.
     */
    @Test @Config(qualifiers = "w412dp-h1100dp-xhdpi")
    fun askConversation() {
        val answer = "Yes, your ex comes back, but the return is brief and does not settle into a lasting reconciliation. Rahu at 20° Leo in your 7th house keeps an old bond active, while Mercury–Venus–Ketu runs from February to May 2027, bringing a return or renewed contact around March to May.\n\nSince July 2024, Venus antardasha has kept relationship matters prominent. What I notice is the pull to reopen the conversation; the deeper question is whether the old reasons for the breakup have actually changed."
        for (dark in listOf(false, true)) {
            captureRoboImage(out("ask_conversation_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    // The same gutters and spacing as the screen's list.
                    Column(
                        Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(start = 24.dp, end = 24.dp, top = 44.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
                    ) {
                        com.orbitara.astrology.ui.ask.AskUserLine(text = "Will my ex come back? We broke up three months ago.")
                        // One list item on the screen: the answer with its actions and feedback.
                        Column(Modifier.fillMaxWidth()) {
                        com.orbitara.astrology.ui.ask.AskAnswerBeat(id = "a1", text = answer, typing = false, isFirstBeat = true, onTypingDone = {})
                        Spacer(Modifier.height(14.dp))
                        com.orbitara.astrology.ui.ask.AskAnswerActions(
                            text = answer, onShare = {}, saved = false, saving = false, onSave = {}, listen = {},
                        )
                        com.orbitara.astrology.ui.components.ReadingFeedback(
                            kind = com.orbitara.astrology.data.AnalyticsManager.ReadingKind.Ask,
                            readingKey = "a1",
                            modifier = Modifier.padding(start = 4.dp),
                            onFeedback = {},
                        )
                        }
                        com.orbitara.astrology.ui.ask.AskFollowUpDeck(questions = listOf("What happens between us when contact returns in March to May 2027?", "Will we meet in person after my ex reaches out?", "Should I reply if my ex messages me first?", "Does this brief return lead to a final goodbye?"), onPick = {}, lead = "Read this deeper")
                    }
                }
            }
        }
    }

    /** Pages written on 14 Nov that had not been drawn: Intimacy, its 18+ notice, and Ask's limit notices. */
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun intimacyAndLimits() {
        for (dark in listOf(false, true)) {
            val suffix = if (dark) "dark" else "light"
            captureRoboImage(out("intimacy_$suffix")) {
                Themed(dark) {
                    com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Intimacy", onClose = {}) {
                        com.orbitara.astrology.ui.explore.IntimacyQuestions(onAsk = {})
                    }
                }
            }
            captureRoboImage(out("intimacy_age_gate_$suffix")) {
                Themed(dark) {
                    com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Intimacy", onClose = {}) {
                        com.orbitara.astrology.ui.explore.IntimacyAgeGate()
                    }
                }
            }
            captureRoboImage(out("ask_limits_$suffix")) {
                Themed(dark) {
                    Column(
                        Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(start = 24.dp, end = 24.dp, top = 44.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
                    ) {
                        com.orbitara.astrology.ui.ask.SystemNoticeCard(
                            kind = com.orbitara.astrology.viewmodel.SystemNoticeKind.OUT_OF_CREDITS,
                            text = "Pro gives you ${com.orbitara.astrology.data.SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions every day, and Deep Readings.", balance = 0, onGetPro = {}, onTopUp = {}, onRetry = null,
                        )
                        com.orbitara.astrology.ui.ask.SystemNoticeCard(
                            kind = com.orbitara.astrology.viewmodel.SystemNoticeKind.PRO_DAILY_CAP,
                            text = "You've used today's Pro questions.", balance = 0, onGetPro = {}, onTopUp = {}, onRetry = null,
                        )
                        com.orbitara.astrology.ui.ask.SystemNoticeCard(
                            kind = com.orbitara.astrology.viewmodel.SystemNoticeKind.REQUEST_FAILED,
                            text = "Your astrologer couldn't answer just now. Please ask again.", balance = 0, onGetPro = {}, onTopUp = {}, onRetry = {},
                        )
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun observatoryPhoneScreens() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val profileField = com.orbitara.astrology.data.UserManager::class.java.getDeclaredField("_profileFlow").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val profileState = profileField.get(com.orbitara.astrology.data.UserManager) as kotlinx.coroutines.flow.MutableStateFlow<com.orbitara.astrology.data.UserProfile?>
        val previousProfile = profileState.value
        profileState.value = profile
        val chart = requireNotNull(com.orbitara.astrology.data.LocalNatalChart.cast(
            java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12,
        ))
        chart.birthFingerprint = com.orbitara.astrology.data.birthFingerprintOf(java.time.LocalDate.of(1996, 3, 8), "06:40", profile.birthPlace)
        com.orbitara.astrology.data.ChartCacheManager.saveChart(context, profile, chart)
        try {
        for (name in listOf("explore", "journal", "profile", "pro")) {
            for (dark in listOf(false, true)) {
                captureRoboImage(out("observatory_${name}_${if (dark) "dark" else "light"}")) { Screen(name, dark) }
            }
        }
        } finally { profileState.value = previousProfile }
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun questionsDark() = captureRoboImage(out("questions_dark")) {
        Themed(dark = true) { com.orbitara.astrology.ui.premium.BuyCreditsScreen(onDismiss = {}) }
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun questionsLight() = captureRoboImage(out("questions_light")) {
        Themed(dark = false) { com.orbitara.astrology.ui.premium.BuyCreditsScreen(onDismiss = {}) }
    }

    @Test @Config(qualifiers = "w412dp-h720dp-xhdpi")
    fun shareInvite() {
        for (dark in listOf(true, false)) {
            captureRoboImage(out("share_invite_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(top = 20.dp)) {
                        com.orbitara.astrology.ui.components.InviteChoices(sign = "Libra", reward = 5, onChoose = {}, onDismiss = {})
                    }
                }
            }
            captureRoboImage(out("share_moment_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(24.dp)) {
                        com.orbitara.astrology.ui.components.ShareMomentCard(
                            title = "Did this sound like you?",
                            body = "Let a friend be the judge. Turn today's reading into a story worth replying to.",
                            action = "Make my story card",
                            onClick = {},
                            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.LIBRA,
                        )
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun oneSky() {
        com.orbitara.astrology.ui.components.sky.SkyCharts.loadNow(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        val pages: List<Pair<String, @Composable () -> Unit>> = listOf(
            "welcome" to { com.orbitara.astrology.ui.onboarding.WelcomeScreen(onNext = {}, onLoginClick = {}) },
            "onboarding_birthday" to {
                com.orbitara.astrology.ui.onboarding.OnboardingSkyPreview(signName = "Capricorn") {
                    com.orbitara.astrology.ui.onboarding.BirthDetailsScreen(onNext = {}, initialName = "Asha", initialDay = 14, initialMonth = 1, initialYear = "1999", initialStage = 1)
                }
            },
            "onboarding_birthday_check" to {
                com.orbitara.astrology.ui.onboarding.OnboardingSkyPreview(signName = "Capricorn") {
                    com.orbitara.astrology.ui.onboarding.BirthDetailsScreen(onNext = {}, initialName = "Asha", initialDay = 14, initialMonth = 1, initialYear = "1999", initialStage = 1, initialConfirming = true)
                }
            },
            "today_sky" to {
                com.orbitara.astrology.ui.home.today.HomeBackdrop(signName = "Libra", scroll = androidx.compose.foundation.rememberScrollState())
            },
            "reading_page" to {
                com.orbitara.astrology.ui.components.ReadableContent(stack = listOf("planet_venus"), lead = null, onOpen = {}, onClose = {})
            },
        )
        for (dark in listOf(true, false)) {
            for ((name, page) in pages) {
                captureRoboImage(out("sky_${name}_${if (dark) "dark" else "light"}")) {
                    Themed(dark) {
                        Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas)) {
                            CompositionLocalProvider(com.orbitara.astrology.ui.onboarding.cinematic.LocalCinematicOnboarding provides true) { page() }
                        }
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun onboarding() {
        val pages: List<Pair<String, @Composable () -> Unit>> = listOf(
            "welcome" to { com.orbitara.astrology.ui.onboarding.WelcomeScreen(onNext = {}, onLoginClick = {}) },
            "name" to { com.orbitara.astrology.ui.onboarding.BirthDetailsScreen(onNext = {}, initialName = "Asha") },
            "birthday" to { com.orbitara.astrology.ui.onboarding.BirthDetailsScreen(onNext = {}, initialName = "Asha", initialDay = 14, initialMonth = 1, initialYear = "1999", initialStage = 1) },
            "birthday_check" to { com.orbitara.astrology.ui.onboarding.BirthDetailsScreen(onNext = {}, initialName = "Asha", initialDay = 14, initialMonth = 1, initialYear = "1999", initialStage = 1, initialConfirming = true) },
            "gender" to { com.orbitara.astrology.ui.onboarding.BirthDetailsScreen(onNext = {}, initialName = "Asha", initialDay = 14, initialMonth = 1, initialYear = "1999", initialGender = "Female", initialStage = 2) },
            "notifications" to { com.orbitara.astrology.ui.onboarding.NotificationsAskScreen(onDone = {}) },
            "time" to { com.orbitara.astrology.ui.onboarding.BirthTimeScreen(onNext = {}) },
            "place" to { com.orbitara.astrology.ui.onboarding.BirthPlaceScreen(onNext = {}) },
            "focus" to { com.orbitara.astrology.ui.onboarding.CosmicFocusScreen(onNext = {}, onFocusSelected = {}) },
            "rating" to { com.orbitara.astrology.ui.onboarding.SelfRatingScreen(onNext = {}) },
        )
        for (dark in listOf(true, false)) {
            for ((name, page) in pages) {
                captureRoboImage(out("onboarding_${name}_${if (dark) "dark" else "light"}")) {
                    Themed(dark) {
                        Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas)) {
                            CompositionLocalProvider(com.orbitara.astrology.ui.onboarding.cinematic.LocalCinematicOnboarding provides true) { page() }
                        }
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun bigThree() {
        for (dark in listOf(true, false)) {
            for (point in com.orbitara.astrology.data.SignReadings.Point.entries) {
                captureRoboImage(out("big_three_${point.name.lowercase()}_${if (dark) "dark" else "light"}")) {
                    Themed(dark) {
                        com.orbitara.astrology.ui.natal.BigThreeIntro(
                            sun = "Libra", moon = "Pisces", rising = "Virgo", onDone = {}, startAt = point, onWallpaper = {},
                            birthMoon = com.orbitara.astrology.data.BirthMoon(135f, "Waxing gibbous", 85),
                            birthStar = com.orbitara.astrology.data.BirthStars.named("Revati"),
                        )
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h2600dp-xhdpi")
    fun longReads() {
        val pages = mapOf(
            "sign" to (listOf("sign_scorpio") to null),
            "angle" to (listOf("angle_square") to com.orbitara.astrology.data.readables.ReadableAngles.pairLead("Square", "Venus", "Mars", 0.8)),
            "index" to (listOf(com.orbitara.astrology.ui.components.READABLE_INDEX) to null),
        )
        for (dark in listOf(true, false)) {
            for ((name, page) in pages) {
                captureRoboImage(out("long_read_${name}_${if (dark) "dark" else "light"}")) {
                    Themed(dark) {
                        com.orbitara.astrology.ui.components.ReadableContent(stack = page.first, lead = page.second, onOpen = {}, onClose = {})
                    }
                }
            }
            captureRoboImage(out("explore_long_reads_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(top = 24.dp)) {
                        com.orbitara.astrology.ui.explore.LongReadsSection(sign = "Libra")
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun tarotQuestion() {
        val deck = com.orbitara.astrology.data.FULL_TAROT_DECK
        val cards = listOf("major_16", "cups_2", "cups_10").map { id -> deck.first { it.id == id } }
        val text = com.orbitara.astrology.data.TarotSynthesis.synthesize("Where is this relationship going?", cards, "Scorpio")
        for (dark in listOf(true, false)) {
            captureRoboImage(out("tarot_question_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(16.dp)) {
                        com.orbitara.astrology.ui.tarot.TarotQuestionStep(question = "", onQuestionChange = {}, onDraw = {})
                    }
                }
            }
            captureRoboImage(out("tarot_together_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(16.dp)) {
                        com.orbitara.astrology.ui.tarot.TarotTogether(synthesis = text, onAsk = {})
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h1700dp-xhdpi")
    fun retrogradePage() {
        val event = com.orbitara.astrology.data.CosmicEventsRepository.allEvents.first { it.id == "rx_mercury_2026-10-24" }
        val guide = com.orbitara.astrology.data.RetrogradeGuide.forEvent(event)!!
        val forYou = com.orbitara.astrology.data.RetrogradeGuide.forYou(guide, event, "Libra", "Leo")
        for (dark in listOf(true, false)) {
            captureRoboImage(out("retrograde_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    Column(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(24.dp)) {
                        com.orbitara.astrology.ui.explore.RetrogradeGuideSection(guide, forYou)
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h560dp-xhdpi")
    fun offers() {
        val prices = mapOf(
            com.orbitara.astrology.ui.home.today.OfferRotation.Offer.PRO to "From ₹2,499.00 a year",
            com.orbitara.astrology.ui.home.today.OfferRotation.Offer.PACKS to "From ₹99.00",
            com.orbitara.astrology.ui.home.today.OfferRotation.Offer.BIRTH_CHART to "₹499.00, yours to keep",
            com.orbitara.astrology.ui.home.today.OfferRotation.Offer.COMPATIBILITY to "₹299.00 a report",
            com.orbitara.astrology.ui.home.today.OfferRotation.Offer.NOTIFICATIONS to "Change it any time in Profile",
        )
        for (offer in com.orbitara.astrology.ui.home.today.OfferRotation.Offer.entries) {
            for (dark in listOf(true, false)) {
                captureRoboImage(out("offer_${offer.name.lowercase()}_${if (dark) "dark" else "light"}")) {
                    Themed(dark) {
                        Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(top = 20.dp)) {
                            com.orbitara.astrology.ui.home.today.OfferContent(
                                offer = offer, signName = "Libra", price = prices[offer], onDismiss = {}, onAccept = {},
                            )
                        }
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h300dp-xhdpi")
    fun askThinking() {
        for (dark in listOf(true, false)) {
            captureRoboImage(out("ask_thinking_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(24.dp)) {
                        com.orbitara.astrology.ui.ask.ThinkingRitual(question = "When will I get married?", hasChart = true)
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h640dp-xhdpi")
    fun outOfQuestions() {
        for (dark in listOf(true, false)) {
            captureRoboImage(out("out_of_questions_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(top = 24.dp)) {
                        com.orbitara.astrology.ui.ask.DailyQuestionDepletedContent(
                            countdown = "06:12:44",
                            proPrice = "₹2,499.00",
                            packPrice = "₹99.00",
                            onDismiss = {},
                            onUpgradePro = {},
                        )
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h300dp-xhdpi")
    fun logoMarks() {
        for (dark in listOf(true, false)) {
            captureRoboImage(out("logo_${if (dark) "dark" else "light"}")) {
                Themed(dark) {
                    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
                    Column(
                        Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas).padding(24.dp),
                    ) {
                        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            com.orbitara.astrology.ui.ask.OrbitMark(size = 18.dp, color = c.gold)
                            Spacer(Modifier.padding(4.dp))
                            androidx.compose.material3.Text("Your astrologer", color = c.inkSecondary)
                        }
                        Spacer(Modifier.height(20.dp))
                        com.orbitara.astrology.ui.components.OrbitaraLockup(iconSize = 22.dp, textColor = c.ink, markColor = c.ink)
                        Spacer(Modifier.height(20.dp))
                        com.orbitara.astrology.ui.components.OrbitaraBrandHeader(iconSize = 48.dp, textColor = c.ink, markColor = c.ink)
                    }
                }
            }
        }
    }

    @Test @Config(qualifiers = "w412dp-h120dp-xhdpi")
    fun tabBar() = captureRoboImage(out("tabbar")) {
        Themed(dark = true) {
            Box(Modifier.fillMaxSize().background(LocalOrbitaraColors.current.canvas)) {
                com.orbitara.astrology.ui.main.BottomNavBar(
                    selectedDestination = com.orbitara.astrology.ui.main.MainDestination.Home,
                    onItemSelected = {},
                )
            }
        }
    }

    @Test fun todayLight() = captureRoboImage(out("today_light")) { Themed(dark = false) { TodayPage() } }
}
