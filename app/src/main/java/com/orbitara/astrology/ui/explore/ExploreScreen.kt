package com.orbitara.astrology.ui.explore

import com.orbitara.astrology.ui.components.sheetMaxHeight

import com.orbitara.astrology.data.ExploreNews.Item as News
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.Brush
import com.orbitara.astrology.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.foundation.relocation.bringIntoViewRequester
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*

import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.rememberEntranceProgress
import com.orbitara.astrology.utils.entrance
import com.orbitara.astrology.utils.revealOnView
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun ExploreScreen(
    userProfile: UserProfile,
    onNavigateToAsk: () -> Unit = {},
    onNavigateToTarot: () -> Unit = {},
    onNavigateToNatalWheel: () -> Unit = {},
    onNavigateToOrba: () -> Unit = {},
    onNavigateToJournal: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val sign = userProfile.zodiacSign
    val entrance = rememberEntranceProgress()
    var selectedZodiacIndex by remember { mutableIntStateOf(-1) }
    val selectedZodiac = if (selectedZodiacIndex >= 0) zodiacSigns[selectedZodiacIndex] else null
    var activeStoryIndex by remember { mutableStateOf<Int?>(null) }
    val isPremium = SubscriptionManager.isPremiumUser.value
    val haptic = rememberHapticFeedback()
    val context = LocalContext.current

    var partnerRefreshTrigger by remember { mutableIntStateOf(0) }
    val liveSkyUnavailable = stringResource(R.string.live_sky_unavailable)

    // Control Center feature flags. A flag the server does not send stays on.
    val appConfig by com.orbitara.astrology.data.RemoteAppConfig.state.collectAsState()
    val palmistryOn = appConfig.isEnabled("palmistry")
    // Someone who already bought Your 2027 keeps their way in whatever the flag says.
    val forecast2027On = appConfig.isEnabled("forecast2027") || SubscriptionManager.hasForecast2027Access
    val soundOn = appConfig.isEnabled("sound")
    val orbaOn = appConfig.isEnabled("orba")
    val journalOn = appConfig.isEnabled("journal")
    val tarotOn = appConfig.isEnabled("tarot")
    val compatibilityOn = appConfig.isEnabled("compatibility")

    var showSoulMetrics by remember { mutableStateOf(false) }
    // "week", "skyAhead" or "moonRitual" (SkyAheadScreens.kt), or null.
    var skyPage by remember { mutableStateOf<String?>(null) }
    var showLibrary by remember { mutableStateOf(false) }
    var showSoundSanctuary by remember { mutableStateOf(false) }
    var showPalmistry by remember { mutableStateOf(false) }
    var showCompatibility by remember { mutableStateOf(false) }
    var showIntimacy by remember { mutableStateOf(false) }
    var showIntimacyAgeGate by remember { mutableStateOf(false) }
    // Intimacy is offered to adults only.
    val isAdult = remember(userProfile.birthYear, userProfile.birthMonth, userProfile.birthDay) {
        val now = java.time.LocalDate.now()
        com.orbitara.astrology.data.AskQuestionBank.isAdult(com.orbitara.astrology.data.moments.MomentEngine.ageOn(
            now.year, now.monthValue, now.dayOfMonth, userProfile.birthYear.toIntOrNull(), userProfile.birthMonth, userProfile.birthDay))
    }
    // A tool switched off while open closes, so its back handler does not linger.
    LaunchedEffect(palmistryOn, soundOn, compatibilityOn) {
        if (!palmistryOn) showPalmistry = false
        if (!soundOn) showSoundSanctuary = false
        if (!compatibilityOn) showCompatibility = false
    }
    var showSkySheet by remember { mutableStateOf(false) }
    var showEventsSheet by remember { mutableStateOf(false) }

    // ── Celestial Events state ──
    var selectedCelestialEvent by remember {
        mutableStateOf<CosmicEventsRepository.CelestialEvent?>(null)
    }

    var activeFeatureDetail by remember { mutableStateOf<ExploreFeatureDetail?>(null) }
    var bigThreeAt by remember { mutableStateOf<com.orbitara.astrology.data.SignReadings.Point?>(null) }

    var linkedRead by remember { mutableStateOf<String?>(null) }

    fun closeExploreOverlays() {
        linkedRead = null
        showSkySheet = false
        showEventsSheet = false
        selectedCelestialEvent = null
        activeFeatureDetail = null
        bigThreeAt = null
        showSoulMetrics = false
        skyPage = null
        showLibrary = false
        showSoundSanctuary = false
        showPalmistry = false
        showCompatibility = false
        showIntimacy = false
        showIntimacyAgeGate = false
    }

    // A long read asked for by a notification.
    val pendingRead by com.orbitara.astrology.data.DeepLinkRouter.pendingReadable
    LaunchedEffect(pendingRead) {
        if (pendingRead != null) {
            closeExploreOverlays()
            linkedRead = pendingRead
            com.orbitara.astrology.data.DeepLinkRouter.pendingReadable.value = null
        }
    }

    // Tools opened from Ask, notifications and shared links.
    val pendingTool by com.orbitara.astrology.data.DeepLinkRouter.pendingExploreTool
    // "Wellness" from Today's Go further lands on the Wellness group, not on one tool.
    val wellnessTarget = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val wellnessScope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(pendingTool) {
        if (pendingTool != null) closeExploreOverlays()
        when (pendingTool) {
            "palm" -> if (palmistryOn) showPalmistry = true
            "numerology" -> showSoulMetrics = true
            "week", "skyAhead", "moonRitual" -> skyPage = pendingTool
            "orba" -> if (orbaOn) onNavigateToOrba()
            "sound" -> if (soundOn) showSoundSanctuary = true
            "wellness" -> wellnessScope.launch {
                kotlinx.coroutines.delay(400)
                wellnessTarget.bringIntoView()
            }
        }
        if (pendingTool != null) com.orbitara.astrology.data.DeepLinkRouter.pendingExploreTool.value = null
    }
    // "Open Compatibility" from the report paywall when no partner was entered yet.
    val openCompatRequested by com.orbitara.astrology.data.CompatibilityReportSubject.openToolRequested
    LaunchedEffect(openCompatRequested) {
        if (openCompatRequested) {
            if (compatibilityOn) {
                closeExploreOverlays()
                showCompatibility = true
            }
            com.orbitara.astrology.data.CompatibilityReportSubject.openToolRequested.value = false
        }
    }
    // A notification about the sky lands on the sky: one event when it names one, else the list.
    val openSky by com.orbitara.astrology.data.DeepLinkRouter.openSky
    LaunchedEffect(openSky) {
        if (!openSky) return@LaunchedEffect
        closeExploreOverlays()
        val eventId = com.orbitara.astrology.data.DeepLinkRouter.pendingSkyEventId.value
        val event = eventId?.let { CosmicEventsRepository.findById(it) }
        if (com.orbitara.astrology.data.DeepLinkRouter.openLiveSky.value) showSkySheet = true
        else if (event != null) selectedCelestialEvent = event
        else showEventsSheet = true
        com.orbitara.astrology.data.DeepLinkRouter.openLiveSky.value = false
        com.orbitara.astrology.data.DeepLinkRouter.openSky.value = false
        com.orbitara.astrology.data.DeepLinkRouter.pendingSkyEventId.value = null
    }

    val scope = rememberCoroutineScope()

    // Rolls over at midnight so the date label does not stay pinned
    // to the day the screen was first composed.
    val todayKey = com.orbitara.astrology.utils.rememberTodayKey()

    val todayDateString = remember(todayKey) {
        longDate(java.time.LocalDate.now())
    }

    var live by remember { mutableStateOf<LiveSky?>(null) }
    val eventZone = live?.clock?.zone ?: java.time.ZoneId.systemDefault()
    val celestialEvents = remember(todayKey, eventZone) { CosmicEventsRepository.displayEvents() }
    val rawPlanets = live?.planets.orEmpty()
    val liveTransitStories = remember(rawPlanets) { WesternSky.stories(rawPlanets) }
    val transitError = if (live != null && rawPlanets.isEmpty()) liveSkyUnavailable else null
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshGeneration by remember { mutableStateOf(0) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle

    fun openAskDraft(question: String) {
        SubscriptionManager.autoSubmitQuestion.value = ""
        SubscriptionManager.autoCategory.value = ""
        SubscriptionManager.prefillQuestion.value = ""
        AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid?.let { owner ->
            AskDraftHandoff.offer(owner, question)
        }
        onNavigateToAsk()
    }

    linkedRead?.let { id ->
        com.orbitara.astrology.ui.components.ReadableDialog(startId = id, onDismiss = { linkedRead = null }, onAsk = ::openAskDraft)
    }
    if (showLibrary) LibraryDialog(onDismiss = { showLibrary = false }, userProfile = userProfile, onAsk = {
        showLibrary = false
        openAskDraft(it)
    })

    LaunchedEffect(lifecycle, context.assets, refreshGeneration) {
        val horizons = withContext(Dispatchers.IO) { SkyHorizon.catalog(context.assets) }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val clock = ZonedDateTime.now()
                live = withContext(Dispatchers.Default) {
                    sampleLiveSky(clock, horizons[clock.zone.id])
                }
                isRefreshing = false
                kotlinx.coroutines.delay(60_000L - System.currentTimeMillis() % 60_000L + 100L)
            }
        }
    }


    val scrollState = rememberScrollState()
    com.orbitara.astrology.ui.main.OnTabReselected(com.orbitara.astrology.ui.main.MainDestination.Explore) { scrollState.animateScrollTo(0) }

    val isDarkExplore = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
    Box(modifier = modifier.fillMaxSize().background(if (!isDarkExplore) OrbitaraTheme.colors.canvas else Color.Transparent)) {
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("explore_top"),
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.HeaderStart,
            // Half strength: the page's own engravings are the subject here.
            intensity = 0.5f,
            scrollPx = { scrollState.value },
        )
        com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { if (!isRefreshing) { isRefreshing = true; refreshGeneration++ } },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(scrollState),
            ) {
            Spacer(Modifier.height(20.dp))
            ExploreHeader(dateLine = todayDateString, modifier = Modifier.entrance(0, entrance))
            Spacer(Modifier.height(24.dp))

            // ── Tonight: the orbit ring and the next sky event ──
            val bigThree by produceState<BigThree?>(initialValue = null, userProfile) {
                value = runCatching { computeBigThree(userProfile) }.getOrNull()
            }
            val mercury by produceState<MercuryStatus?>(initialValue = null, todayKey) {
                value = runCatching { mercuryStatus() }.getOrNull()
            }
            TonightCard(
                planets = live?.planets,
                unavailableReason = transitError,
                nextEvent = celestialEvents.firstOrNull(),
                eventCount = celestialEvents.size,
                onOpenSky = { showSkySheet = true },
                onOpenEvents = { showEventsSheet = true },
                onRetry = { if (!isRefreshing) { isRefreshing = true; refreshGeneration++ } },
                mercury = mercury,
                live = live,
                userSign = sign?.name,
                // The Mercury line opens Mercury's own retrograde page: now, or the next one.
                onOpenMercury = CosmicEventsRepository.allEvents
                    .firstOrNull { it.type == CosmicEventsRepository.EventType.RETROGRADE && it.title.startsWith("Mercury") && it.isUpcoming }
                    ?.let { rx -> { selectedCelestialEvent = rx } },
            )
            // Your week, Your sky ahead and the Moon ritual are reached from Today, not repeated here.
            Spacer(Modifier.height(12.dp))
            bigThree?.let { b ->
                BigThreeRow(bigThree = b, onOpenPoint = { bigThreeAt = it })
                bigThreeAt?.let { point ->
                    com.orbitara.astrology.ui.natal.BigThreeDialog(
                        sun = b.sun, moon = b.moon, rising = b.rising,
                        birthStar = remember(userProfile) { com.orbitara.astrology.data.YourSkyToday.birthStar(com.orbitara.astrology.data.NatalChartCache.get(userProfile)) },
                        birthMoon = remember(userProfile) { com.orbitara.astrology.data.BirthMoon.of(com.orbitara.astrology.data.NatalChartCache.get(userProfile)) },
                        startAt = point,
                        onDismiss = { bigThreeAt = null },
                        doneLabel = "See your whole chart",
                        onDone = { bigThreeAt = null; onNavigateToNatalWheel() },
                    )
                }
            }

            // ── The tools, in four plain groups ──
            // Four questions a reader arrives with: what does my chart say, what about us,
            // give me a reading, and help me slow down. Each group says in one line what it
            // is for, and every feature sits under its own engraved figure.
            // The quiet "new" dots: today's card, and features not yet opened. Opening one clears it.
            val newsVersion = com.orbitara.astrology.data.ExploreNews.version.intValue
            val newsDay = com.orbitara.astrology.utils.rememberTodayKey()
            fun isNew(item: News): Boolean = newsVersion >= 0 && newsDay.isNotEmpty() &&
                com.orbitara.astrology.data.ExploreNews.isNew(context, item)
            fun seen(item: News) = com.orbitara.astrology.data.ExploreNews.markSeen(context, item)
            val intimacyTool = ExploreFeature(
                "Intimacy", "Love and desire", FeaturePlates.intimacy.first, FeaturePlates.intimacy.second, isPro = true,
                onClick = {
                    haptic.play(HapticFeedbackType.Medium)
                    // Everyone 18 and over can read the questions; asking one is part of Pro.
                    // Under 18 the page stays closed behind an 18+ notice.
                    if (isAdult) showIntimacy = true else showIntimacyAgeGate = true
                },
            )
            val groups = listOf(
                ExploreGroup(
                    title = "Your chart",
                    features = listOfNotNull(
                        ExploreFeature("Birth chart", "Your planets and houses", FeaturePlates.birthChart.first, FeaturePlates.birthChart.second, onClick = onNavigateToNatalWheel),
                        if (forecast2027On) ExploreFeature(
                            "Year ahead", "Your 2027, by month", FeaturePlates.yearAhead.first, FeaturePlates.yearAhead.second,
                            onClick = { SubscriptionManager.showForecast2027Paywall.value = true },
                        ) else null,
                        // Your number belongs with your chart: both are about you.
                        ExploreFeature(
                            "Numerology", "Your life path number", FeaturePlates.numerology.first, FeaturePlates.numerology.second,
                            onClick = { showSoulMetrics = true },
                        ),
                    ),
                ),
                ExploreGroup(
                    title = "Love and connection",
                    features = listOfNotNull(
                        if (sign != null && compatibilityOn) ExploreFeature("Compatibility", "Your chart and theirs", FeaturePlates.compatibility.first, FeaturePlates.compatibility.second, isNew = isNew(News.COMPATIBILITY), onClick = { seen(News.COMPATIBILITY); showCompatibility = true }) else null,
                        intimacyTool,
                        // The one person they keep asking about: added once, read with them every day.
                        ExploreFeature(
                            "My person", "The two of you, day by day", FeaturePlates.yourPerson.first, FeaturePlates.yourPerson.second,
                            onClick = { com.orbitara.astrology.data.partner.YourPerson.openEditor("explore") },
                        ),
                    ),
                ),
                ExploreGroup(
                    title = "Readings",
                    features = listOfNotNull(
                        if (tarotOn) ExploreFeature("Tarot", "One card or three", FeaturePlates.tarot.first, FeaturePlates.tarot.second, isNew = isNew(News.TAROT), onClick = { seen(News.TAROT); onNavigateToTarot() }) else null,
                        if (palmistryOn) ExploreFeature("Palm reading", "From a photo of your hand", FeaturePlates.palm.first, FeaturePlates.palm.second, isNew = isNew(News.PALM), onClick = { seen(News.PALM); showPalmistry = true }) else null,
                        ExploreFeature("Library", "${com.orbitara.astrology.data.readables.Readables.ids().size}\u00A0articles and guides", FeaturePlates.library.first, FeaturePlates.library.second, onClick = { showLibrary = true }),
                    ),
                ),
                ExploreGroup(
                    title = "Orbitara Wellness",
                    wellness = true,
                    features = listOfNotNull(
                        if (orbaOn) ExploreFeature("Orba", "One-minute breathing", FeaturePlates.orba.first, FeaturePlates.orba.second, onClick = onNavigateToOrba) else null,
                        if (soundOn) ExploreFeature("Sound", "Tones for sleep and focus", FeaturePlates.sound.first, FeaturePlates.sound.second, onClick = { showSoundSanctuary = true }) else null,
                        if (journalOn) ExploreFeature("Journal", "Your private daily notes", FeaturePlates.journal.first, FeaturePlates.journal.second, onClick = onNavigateToJournal) else null,
                    ),
                ),
            )
            // A group whose every feature is switched off is left out rather than shown empty.
            // Each group arrives as it is scrolled to, the way the page was opened at the top.
            groups.filter { it.features.isNotEmpty() }.forEach { group ->
                Spacer(Modifier.height(40.dp))
                androidx.compose.runtime.key(group.title) {
                    Column(
                        Modifier
                            .then(if (group.wellness) Modifier.bringIntoViewRequester(wellnessTarget) else Modifier)
                            .revealOnView(),
                    ) { ExploreGroupSection(group) }
                }
            }

            // ── The twelve signs ──
            Spacer(Modifier.height(44.dp))
            Column(Modifier.revealOnView()) {
                ExploreLabel("The twelve signs")
                Spacer(Modifier.height(22.dp))
                SignsRow(
                    signs = zodiacSigns,
                    userSignName = sign?.name,
                    onOpen = { selectedZodiacIndex = it },
                    moonSign = live?.moon?.moonSignWestern?.takeIf { it.isNotBlank() }
                        ?: rawPlanets.firstOrNull { it.name == "Moon" }?.let(WesternSky::sign),
                    sunSign = rawPlanets.firstOrNull { it.name == "Sun" }?.let(WesternSky::sign),
                )
            }

            // ── Long reads: the stories behind the sky, three new ones a day ──
            Spacer(Modifier.height(44.dp))
            LongReadsSection(sign = sign?.name, modifier = Modifier.revealOnView(), userProfile = userProfile, onAsk = ::openAskDraft)

            Spacer(Modifier.height(56.dp))
            com.orbitara.astrology.ui.home.today.PageEndMark(Modifier.revealOnView())
            Spacer(modifier = Modifier.height(com.orbitara.astrology.ui.main.mainDockClearance()))
        }
        }

        // Zodiac Detail Bottom Sheet overlay
        AnimatedVisibility(
            visible = selectedZodiac != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            selectedZodiac?.let { zSign ->
                ZodiacDetailSheet(
                    sign = zSign,
                    isUserSign = zSign.name == sign?.name,
                    onDismiss = { selectedZodiacIndex = -1 },
                    onAskAboutSign = { question ->
                        selectedZodiacIndex = -1
                        openAskDraft(question)
                    },
                )
            }
        }

        // Planet pages: one planet at a time, swipe for the next.
        activeStoryIndex?.takeIf { liveTransitStories.isNotEmpty() }?.let { storyIndex ->
            val risingSign by androidx.compose.runtime.produceState<Int?>(null, userProfile) {
                value = runCatching { risingSignOf(userProfile) }.getOrNull()
            }
            PlanetSheet(
                risingSign = risingSign,
                stories = liveTransitStories,
                planets = rawPlanets,
                startIndex = storyIndex,
                userSign = sign?.name,
                upNow = live?.upNow.orEmpty(),
                horizonLabel = live?.horizonLabel,
                onAsk = { question ->
                    activeStoryIndex = null
                    openAskDraft(question)
                },
                onDismiss = { activeStoryIndex = null },
            )
        }

        // Celestial Event Detail Bottom Sheet
        selectedCelestialEvent?.let { event ->
            CelestialEventDetailSheet(
                event = event,
                zone = eventZone,
                onDismiss = { selectedCelestialEvent = null },
                onAskAboutImpact = { question ->
                    selectedCelestialEvent = null
                    openAskDraft(question)
                },
            )
        }

        // Minimalist Feature Information Bottom Sheet overlay
        activeFeatureDetail?.let { detail ->
            FeatureInfoSheet(
                detail = detail,
                onDismiss = { activeFeatureDetail = null },
                onAction = when (detail.id) {
                    "natal_chart" -> { { onNavigateToNatalWheel() } }
                    "tarot" -> { { if (tarotOn) onNavigateToTarot() } }
                    "numerology" -> { { showSoulMetrics = true } }
                    "orba" -> { { if (orbaOn) onNavigateToOrba() } }
                    "sound_sanctuary" -> { { if (soundOn) showSoundSanctuary = true } }
                    "intimacy" -> {
                        {
                            if (isAdult) showIntimacy = true else showIntimacyAgeGate = true
                        }
                    }
                    "palmistry" -> {
                        {
                            activeFeatureDetail = null
                            if (palmistryOn) showPalmistry = true
                        }
                    }
                    "vastu" -> {
                        {
                            activeFeatureDetail = null
                            SubscriptionManager.autoSubmitQuestion.value = "What does Vastu say about my home, and what should I change?"
                            SubscriptionManager.autoCategory.value = "Vastu"
                            onNavigateToAsk()
                        }
                    }
                    else -> null
                }
            )
        }

        com.orbitara.astrology.ui.main.HideTabBarWhile(
            "explore",
            activeFeatureDetail != null || showSoulMetrics || showSoundSanctuary || showPalmistry ||
                showCompatibility || showIntimacy || showIntimacyAgeGate || activeStoryIndex != null,
        )
        androidx.activity.compose.BackHandler(
            enabled = activeFeatureDetail != null || showSoulMetrics || showSoundSanctuary ||
                showPalmistry || showCompatibility || showSkySheet || showEventsSheet ||
                selectedZodiacIndex >= 0 || activeStoryIndex != null ||
                selectedCelestialEvent != null
        ) {
            when {
                activeFeatureDetail != null -> activeFeatureDetail = null
                selectedCelestialEvent != null -> selectedCelestialEvent = null
                showSoundSanctuary -> showSoundSanctuary = false
                showPalmistry -> showPalmistry = false
                showCompatibility -> showCompatibility = false
                showSkySheet -> showSkySheet = false
                showEventsSheet -> showEventsSheet = false
                showSoulMetrics -> showSoulMetrics = false
                activeStoryIndex != null -> activeStoryIndex = null
                selectedZodiacIndex >= 0 -> selectedZodiacIndex = -1
            }
        }

        AnimatedVisibility(
            visible = skyPage != null,
            enter = com.orbitara.astrology.ui.components.PageMotion.enter(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
            exit = com.orbitara.astrology.ui.components.PageMotion.exit(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Keeps the last page on screen while it animates out.
            var shown by remember { mutableStateOf("week") }
            skyPage?.let { shown = it }
            val close = { skyPage = null }
            val practice: (String) -> Unit = { page ->
                skyPage = null
                if (page == "sound") { if (soundOn) showSoundSanctuary = true } else if (orbaOn) onNavigateToOrba()
            }
            val write: (String) -> Unit = { prompt ->
                skyPage = null
                com.orbitara.astrology.data.DeepLinkRouter.pendingJournalPrompt.value = prompt
                onNavigateToJournal()
            }
            com.orbitara.astrology.ui.components.PredictiveBackPage(onBack = close) {
                when (shown) {
                    "skyAhead" -> SkyAheadScreen(userProfile, onBack = close, onAsk = { skyPage = null; openAskDraft(it) })
                    "moonRitual" -> MoonRitualScreen(userProfile, onBack = close, onPractice = practice, onWrite = write)
                    else -> YourWeekScreen(userProfile, onBack = close, onPractice = practice, onWrite = write,
                        onAsk = { skyPage = null; openAskDraft(it) })
                }
            }
        }

        AnimatedVisibility(
            visible = showSoulMetrics,
            enter = com.orbitara.astrology.ui.components.PageMotion.enter(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
            exit = com.orbitara.astrology.ui.components.PageMotion.exit(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
            modifier = Modifier.fillMaxSize(),
        ) {
            com.orbitara.astrology.ui.components.PredictiveBackPage(onBack = { showSoulMetrics = false }) {
                SoulMetricsScreen(
                    userProfile = userProfile,
                    onBack = { showSoulMetrics = false },
                    onAskQuestion = {
                        showSoulMetrics = false
                        openAskDraft(it)
                    }
                )
            }
        }

        if (showSkySheet) {
            androidx.compose.material3.ModalBottomSheet(
                contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
                dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
                onDismissRequest = { showSkySheet = false },
                sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = OrbitaraTheme.colors.canvas,
            ) {
                Column(Modifier.padding(bottom = 28.dp).sheetMaxHeight().verticalScroll(rememberScrollState())) {
                    ExploreLabel("The sky now")
                    Spacer(Modifier.height(14.dp))
                    SkyNowCard(
                        planets = rawPlanets.takeIf { it.isNotEmpty() },
                        unavailableReason = transitError,
                        onRetry = { if (!isRefreshing) { isRefreshing = true; refreshGeneration++ } },
                        onSelect = { p ->
                            val idx = liveTransitStories.indexOfFirst { it.id == p.name.lowercase() }
                            if (idx >= 0) {
                                showSkySheet = false
                                activeStoryIndex = idx
                            }
                        },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
        }

        if (showEventsSheet) {
            androidx.compose.material3.ModalBottomSheet(
                contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
                dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
                onDismissRequest = { showEventsSheet = false },
                sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = OrbitaraTheme.colors.canvas,
            ) {
                Column(Modifier.padding(bottom = 28.dp).sheetMaxHeight().verticalScroll(rememberScrollState())) {
                    ExploreLabel("Coming up in the sky")
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.padding(horizontal = 20.dp)) {
                        EventsList(
                            events = celestialEvents,
                            isUnread = { UserManager.isCelestialEventUnread(context, it.id) },
                            onOpen = { event ->
                                UserManager.markCelestialEventRead(context, event.id)
                                showEventsSheet = false
                                selectedCelestialEvent = event
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showPalmistry && palmistryOn,
            enter = com.orbitara.astrology.ui.components.PageMotion.enter(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
            exit = com.orbitara.astrology.ui.components.PageMotion.exit(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
        ) {
            com.orbitara.astrology.ui.components.PredictiveBackPage(onBack = { showPalmistry = false }) {
                ExploreToolPage(title = "Palm reading", onClose = { showPalmistry = false }) {
                    PalmistryScanner(
                        userProfile = userProfile,
                        onNavigateToAsk = {
                            showPalmistry = false
                            onNavigateToAsk()
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showIntimacy && isAdult,
            enter = com.orbitara.astrology.ui.components.PageMotion.enter(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
            exit = com.orbitara.astrology.ui.components.PageMotion.exit(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
        ) {
            com.orbitara.astrology.ui.components.PredictiveBackPage(onBack = { showIntimacy = false }) {
                ExploreToolPage(title = "Intimacy", onClose = { showIntimacy = false }) {
                    IntimacyQuestions(onAsk = { question ->
                        if (!isPremium) {
                            // The page stays open under the paywall, so the question is still there after.
                            SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy"))
                        } else {
                            showIntimacy = false
                            SubscriptionManager.autoSubmitQuestion.value = question
                            SubscriptionManager.autoCategory.value = com.orbitara.astrology.data.AskQuestionBank.INTIMACY_TAB
                            onNavigateToAsk()
                        }
                    })
                }
            }
        }

        AnimatedVisibility(
            visible = showIntimacyAgeGate,
            enter = com.orbitara.astrology.ui.components.PageMotion.enter(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
            exit = com.orbitara.astrology.ui.components.PageMotion.exit(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
        ) {
            com.orbitara.astrology.ui.components.PredictiveBackPage(onBack = { showIntimacyAgeGate = false }) {
                ExploreToolPage(title = "Intimacy", onClose = { showIntimacyAgeGate = false }) { IntimacyAgeGate() }
            }
        }

        AnimatedVisibility(
            visible = showCompatibility && compatibilityOn,
            enter = com.orbitara.astrology.ui.components.PageMotion.enter(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
            exit = com.orbitara.astrology.ui.components.PageMotion.exit(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
        ) {
            com.orbitara.astrology.ui.components.PredictiveBackPage(onBack = { showCompatibility = false }) {
                ExploreToolPage(title = "Compatibility", onClose = { showCompatibility = false }) {
                    CompatibilityMatcher(
                        userProfile = userProfile,
                        onNavigateToAsk = {
                            showCompatibility = false
                            onNavigateToAsk()
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showSoundSanctuary && soundOn,
            enter = com.orbitara.astrology.ui.components.PageMotion.enter(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
            exit = com.orbitara.astrology.ui.components.PageMotion.exit(com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion),
        ) {
            // The paywall is its own full-screen page with its own Back; this page waits under it.
            com.orbitara.astrology.ui.components.PredictiveBackPage(
                onBack = { showSoundSanctuary = false },
                enabled = !SubscriptionManager.showPaywallDialog.value,
            ) {
                SoundSanctuaryScreen(
                    onBack = { showSoundSanctuary = false }
                )
            }
        }
    }
}

@Composable
private fun ProBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(CosmicRadius.Small.dp))
            .background(AccentGold.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = "PRO",
            style = OrbitaraEyebrow,
            color = AccentGold,
            fontSize = 12.sp
        )
    }
}

/**
 * A heading for one of Explore's three areas.
 *
 * ## Why Explore needed grouping at all
 *
 * It was a flat vertical list of ten large feature blocks in the order they happened to be built:
 * daily card, journal, compatibility, palmistry, transits, tarot, natal chart, weekly report,
 * premium reports, zodiac signs. Nothing told the reader what kind of thing they were scrolling
 * past, so the screen read as a supermarket — every feature shouting at the same volume, and the
 * only way to find anything was to scroll the whole thing and remember where it was.
 *
 * Three areas, because there are genuinely only three questions a reader arrives with. What is
 * happening now (**Understand today**), what am I like (**Know yourself**), and what else can this
 * thing do (**Explore**). The blocks were reordered into those groups without altering a single
 * one of them internally — the surgery here is entirely structural, which is deliberate: mixing a
 * reorganisation with content edits in one pass makes a layout regression impossible to attribute.
 *
 * ## What this does not fix
 *
 * The reorganisation exposed real duplication rather than removing it. **Palmistry appears twice**
 * on this screen — once as a full scanner block and again as a row in the Premium Reports list —
 * and so does **Tarot**, as the hero banner and as another row in the same list. Both pairs
 * navigate to the same destinations. That is a content decision (which entry point is the real
 * one?) rather than a layout one, so it is left visible and documented here instead of being
 * quietly half-resolved. Whoever picks it up should delete the list rows, not the rich blocks: the
 * blocks are the better surfaces and the rows exist only because the list was added later.
 *
 * ## Type
 *
 * Sentence case, not the SCREAMING CAPS the individual sub-headings use, and a size above them.
 * That is what makes these read as the level *containing* those sub-headings rather than as more
 * of the same — iOS grouped tables get their legibility from a clear step between levels, and the
 * previous screen had every label at one weight.
 */
@Composable
private fun ExploreSectionHeading(
    title: String,
    subtitle: String = "",
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CosmicSpacing.Medium.dp)
            .padding(bottom = 12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = LabelPrimary,
            fontWeight = FontWeight.Bold,
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                lineHeight = 18.sp,
            )
        }
    }
}
