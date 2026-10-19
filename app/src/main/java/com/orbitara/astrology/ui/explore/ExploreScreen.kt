package com.orbitara.astrology.ui.explore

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
import kotlinx.coroutines.launch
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
import java.time.LocalDateTime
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
    var showSoundSanctuary by remember { mutableStateOf(false) }
    var showPalmistry by remember { mutableStateOf(false) }
    var showCompatibility by remember { mutableStateOf(false) }
    // A tool switched off while open closes, so its back handler does not linger.
    LaunchedEffect(palmistryOn, soundOn, compatibilityOn) {
        if (!palmistryOn) showPalmistry = false
        if (!soundOn) showSoundSanctuary = false
        if (!compatibilityOn) showCompatibility = false
    }
    // A long read asked for by a notification.
    val pendingRead by com.orbitara.astrology.data.DeepLinkRouter.pendingReadable
    var linkedRead by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingRead) {
        if (pendingRead != null) {
            linkedRead = pendingRead
            com.orbitara.astrology.data.DeepLinkRouter.pendingReadable.value = null
        }
    }
    linkedRead?.let { com.orbitara.astrology.ui.components.ReadableDialog(startId = it, onDismiss = { linkedRead = null }) }

    // A tool asked for from elsewhere (an Ask suggestion, a link): palm or numerology.
    val pendingTool by com.orbitara.astrology.data.DeepLinkRouter.pendingExploreTool
    LaunchedEffect(pendingTool) {
        when (pendingTool) {
            "palm" -> if (palmistryOn) showPalmistry = true
            "numerology" -> if (isPremium) showSoulMetrics = true
                else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Numerology"))
        }
        if (pendingTool != null) com.orbitara.astrology.data.DeepLinkRouter.pendingExploreTool.value = null
    }
    // "Open Compatibility" from the report paywall when no partner was entered yet.
    val openCompatRequested by com.orbitara.astrology.data.CompatibilityReportSubject.openToolRequested
    LaunchedEffect(openCompatRequested) {
        if (openCompatRequested) {
            showCompatibility = true
            com.orbitara.astrology.data.CompatibilityReportSubject.openToolRequested.value = false
        }
    }
    var showSkySheet by remember { mutableStateOf(false) }
    var liveUpNow by remember { mutableStateOf<Set<String>>(emptySet()) }
    var liveKnowsHorizon by remember { mutableStateOf(false) }
    var showEventsSheet by remember { mutableStateOf(false) }

    // ── Celestial Events state ──
    val celestialEvents = remember { CosmicEventsRepository.displayEvents() }
    var selectedCelestialEvent by remember {
        mutableStateOf<CosmicEventsRepository.CelestialEvent?>(null)
    }

    var activeFeatureDetail by remember { mutableStateOf<ExploreFeatureDetail?>(null) }
    var bigThreeAt by remember { mutableStateOf<com.orbitara.astrology.data.SignReadings.Point?>(null) }

    // A notification about the sky lands on the sky: one event when it names one, else the list.
    val openSky by com.orbitara.astrology.data.DeepLinkRouter.openSky
    LaunchedEffect(openSky) {
        if (!openSky) return@LaunchedEffect
        val eventId = com.orbitara.astrology.data.DeepLinkRouter.pendingSkyEventId.value
        val event = eventId?.let { CosmicEventsRepository.findById(it) }
        if (event != null) selectedCelestialEvent = event else showEventsSheet = true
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

    var liveTransitStories by remember { mutableStateOf<List<PlanetTransitStory>>(emptyList()) }

    // Empty, not fabricated.
    //
    // This was seeded with `PreGeneratedContent.weatherPlanets(userProfile)` — five bodies all
    // in the user's own sun sign at longitude 0.0. See the deletion note in PreGeneratedContent
    // and the KDoc on LiveSkyState. An empty list is the truthful starting point, and every
    // consumer of `rawPlanets` already has to handle a body being absent.
    var rawPlanets by remember { mutableStateOf<List<PlanetPosition>>(emptyList()) }
    var hasLiveTransitData by remember { mutableStateOf(false) }
    var transitError by remember { mutableStateOf<String?>(null) }
    
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshGeneration by remember { mutableStateOf(0) }

    LaunchedEffect(todayKey, refreshGeneration) {
        liveTransitStories = emptyList()
        hasLiveTransitData = false
        transitError = null
        val now = AstrologyApiClient.nowForEphemeris()
        // The observer's current location, not their birth place, and no silent substitution of
        // New Delhi when geocoding fails — the previous `?: 28.6139 / ?: 77.2090` meant a user
        // whose birth place could not be resolved was shown a sky computed for India and told it
        // was the current sky where they are. ObserverLocation resolves the device zone first and
        // only falls back to the birth place as a hint.
        val geo = ObserverLocation.current(fallbackPlace = userProfile.birthPlace)

        // Fetch real astronomical planetary transits & conjunctions.
        //
        // No coordinates means no request. Guessing them produced a chart for somewhere the user
        // is not, which is worse than not having one, because the resulting conjunctions and
        // degrees below would all be real numbers about the wrong place.
        val chartData = geo?.let {
            AstrologyApiClient.getPlanetPositions(now, it.timezoneOffset, it.latitude, it.longitude)
        }
        if (chartData != null && chartData.planets.isNotEmpty()) {
            rawPlanets = chartData.planets
            hasLiveTransitData = true

            liveTransitStories = WesternSky.stories(chartData.planets)
        } else {
            // The ephemeris did not answer. Before falling back to general guidance, try the
            // on-device solver — it is real astronomy, needs no network, and covers every body
            // shown here. Only if that also fails does this become general content, and then it
            // is labelled as such rather than presented as the current sky.
            val onDevice = LiveSkyRepository.currentSky(userProfile)
            if (onDevice is LiveSkyState.Live) {
                rawPlanets = onDevice.planets
                hasLiveTransitData = true
                transitError = null
            } else {
                rawPlanets = emptyList()
                hasLiveTransitData = false
                transitError = liveSkyUnavailable
            }
            // Stories for whichever source answered, so every row of the sky opens.
            liveTransitStories = WesternSky.stories(rawPlanets)
        }
        if (isRefreshing) isRefreshing = false
    }


    val scrollState = rememberScrollState()

    val isDarkExplore = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
    Box(modifier = modifier.fillMaxSize().background(if (!isDarkExplore) OrbitaraTheme.colors.canvas else Color.Transparent)) {
        com.orbitara.astrology.ui.components.sky.LowerSky(
            plate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("explore_foot", com.orbitara.astrology.ui.components.sky.SkyRotation.COMPANIONS),
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.FooterEnd,
            intensity = 0.4f,
        )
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
            val upcoming = remember(celestialEvents) {
                celestialEvents.filter { it.isActive || it.isUpcoming }.sortedBy { it.date }
            }
            val bigThree by produceState<BigThree?>(initialValue = null, userProfile) {
                value = runCatching { computeBigThree(userProfile) }.getOrNull()
            }
            val mercury by produceState<MercuryStatus?>(initialValue = null, todayKey) {
                value = runCatching { mercuryStatus() }.getOrNull()
            }
            val livePlanets = if (hasLiveTransitData && rawPlanets.isNotEmpty()) rawPlanets else null
            val live = rememberLiveSky(userProfile.birthPlace, livePlanets)
            LaunchedEffect(live.upNow, live.ascendant) {
                liveUpNow = live.upNow
                liveKnowsHorizon = live.ascendant != null
            }
            TonightCard(
                planets = if (hasLiveTransitData && rawPlanets.isNotEmpty()) rawPlanets else if (transitError != null) emptyList() else null,
                unavailableReason = transitError,
                nextEvent = upcoming.firstOrNull(),
                eventCount = upcoming.size,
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
            bigThree?.let { b ->
                BigThreeRow(bigThree = b, onOpenPoint = { bigThreeAt = it })
                bigThreeAt?.let { point ->
                    com.orbitara.astrology.ui.natal.BigThreeDialog(
                        sun = b.sun, moon = b.moon, rising = b.rising,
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
            val intimacyTool = ExploreFeature(
                "Intimacy", "How you love", FeaturePlates.intimacy.first, FeaturePlates.intimacy.second, isPro = true,
                onClick = {
                    haptic.play(HapticFeedbackType.Medium)
                    if (isPremium) {
                        SubscriptionManager.autoSubmitQuestion.value = "What is my biggest vulnerability in intimacy?"
                        SubscriptionManager.autoCategory.value = "Love"
                        onNavigateToAsk()
                    } else {
                        SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy Inquiry"))
                    }
                },
            )
            val groups = listOf(
                ExploreGroup(
                    title = "Your chart",
                    features = listOfNotNull(
                        ExploreFeature("Birth chart", "Your chart", FeaturePlates.birthChart.first, FeaturePlates.birthChart.second, onClick = onNavigateToNatalWheel),
                        if (forecast2027On) ExploreFeature(
                            "Year ahead", "2027 forecast", FeaturePlates.yearAhead.first, FeaturePlates.yearAhead.second,
                            onClick = { SubscriptionManager.showForecast2027Paywall.value = true },
                        ) else null,
                    ),
                ),
                ExploreGroup(
                    title = "Love and connection",
                    features = listOfNotNull(
                        if (sign != null && compatibilityOn) ExploreFeature("Compatibility", "Love and friends", FeaturePlates.compatibility.first, FeaturePlates.compatibility.second, onClick = { showCompatibility = true }) else null,
                        intimacyTool,
                    ),
                ),
                ExploreGroup(
                    title = "Readings",
                    features = listOfNotNull(
                        if (tarotOn) ExploreFeature("Tarot", "Draw a card", FeaturePlates.tarot.first, FeaturePlates.tarot.second, onClick = onNavigateToTarot) else null,
                        if (palmistryOn) ExploreFeature("Palm reading", "Scan your hand", FeaturePlates.palm.first, FeaturePlates.palm.second, onClick = { showPalmistry = true }) else null,
                        ExploreFeature(
                            "Numerology", "Life path", FeaturePlates.numerology.first, FeaturePlates.numerology.second, isPro = true,
                            onClick = {
                                if (isPremium) showSoulMetrics = true
                                else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Numerology"))
                            },
                        ),
                    ),
                ),
                ExploreGroup(
                    title = "Orbitara Wellness",
                    wellness = true,
                    features = listOfNotNull(
                        if (orbaOn) ExploreFeature("Orba", "A 60-second reset", FeaturePlates.orba.first, FeaturePlates.orba.second, onClick = onNavigateToOrba) else null,
                        if (soundOn) ExploreFeature("Sound", "Calm frequencies", FeaturePlates.sound.first, FeaturePlates.sound.second, onClick = { showSoundSanctuary = true }) else null,
                        if (journalOn) ExploreFeature("Journal", "Write it down", FeaturePlates.journal.first, FeaturePlates.journal.second, onClick = onNavigateToJournal) else null,
                    ),
                ),
            )
            // A group whose every feature is switched off is left out rather than shown empty.
            groups.filter { it.features.isNotEmpty() }.forEach { group ->
                Spacer(Modifier.height(40.dp))
                ExploreGroupSection(group)
            }

            // ── The twelve signs ──
            Spacer(Modifier.height(44.dp))
            ExploreLabel("The twelve signs")
            Spacer(Modifier.height(22.dp))
            SignsRow(
                signs = zodiacSigns,
                userSignName = sign?.name,
                onOpen = { selectedZodiacIndex = it },
                moonSign = live.moon?.moonSignWestern?.takeIf { it.isNotBlank() }
                    ?: livePlanets?.firstOrNull { it.name.equals("Moon", ignoreCase = true) }?.let { WesternSky.sign(it) },
                sunSign = livePlanets?.firstOrNull { it.name.equals("Sun", ignoreCase = true) }?.let { WesternSky.sign(it) },
            )

            // ── Long reads: the stories behind the sky, three new ones a day ──
            Spacer(Modifier.height(44.dp))
            LongReadsSection(sign = sign?.name)

            Spacer(modifier = Modifier.height(130.dp))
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
                        SubscriptionManager.autoSubmitQuestion.value = question
                        onNavigateToAsk()
                    },
                )
            }
        }

        // Planet pages: one planet at a time, swipe for the next.
        activeStoryIndex?.takeIf { liveTransitStories.isNotEmpty() }?.let { storyIndex ->
            PlanetSheet(
                stories = liveTransitStories,
                planets = rawPlanets,
                startIndex = storyIndex,
                isPremium = isPremium,
                userSign = sign?.name,
                upNow = liveUpNow,
                knowHorizon = liveKnowsHorizon,
                onAsk = { question ->
                    activeStoryIndex = null
                    SubscriptionManager.autoSubmitQuestion.value = question
                    onNavigateToAsk()
                },
                onUnlock = {
                    activeStoryIndex = null
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Planetary Story"))
                },
                onDismiss = { activeStoryIndex = null },
            )
        }

        // Celestial Event Detail Bottom Sheet
        selectedCelestialEvent?.let { event ->
            CelestialEventDetailSheet(
                event = event,
                onDismiss = { selectedCelestialEvent = null },
                onAskAboutImpact = { question ->
                    selectedCelestialEvent = null
                    SubscriptionManager.autoSubmitQuestion.value = question
                    onNavigateToAsk()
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
                    "numerology" -> { { if (isPremium) showSoulMetrics = true else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Numerology")) } }
                    "orba" -> { { if (orbaOn) onNavigateToOrba() } }
                    "sound_sanctuary" -> { { if (soundOn) showSoundSanctuary = true } }
                    "intimacy" -> {
                        {
                            SubscriptionManager.autoSubmitQuestion.value = "What is my biggest vulnerability in intimacy?"
                            SubscriptionManager.autoCategory.value = "Love"
                            onNavigateToAsk()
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
            visible = showSoulMetrics,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            SoulMetricsScreen(
                userProfile = userProfile,
                onBack = { showSoulMetrics = false },
                onAskQuestion = {
                    showSoulMetrics = false
                    SubscriptionManager.autoSubmitQuestion.value = it
                    onNavigateToAsk()
                }
            )
        }

        if (showSkySheet) {
            androidx.compose.material3.ModalBottomSheet(
                onDismissRequest = { showSkySheet = false },
                sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = OrbitaraTheme.colors.canvas,
            ) {
                Column(Modifier.padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
                    ExploreLabel("The sky now")
                    Spacer(Modifier.height(14.dp))
                    SkyNowCard(
                        planets = if (hasLiveTransitData && rawPlanets.isNotEmpty()) rawPlanets else null,
                        unavailableReason = transitError,
                        onRetry = { if (!isRefreshing) { isRefreshing = true; refreshGeneration++ } },
                        onSelect = { p ->
                            val idx = liveTransitStories.indexOfFirst { it.id == p.name.lowercase() }
                            if (idx >= 0) {
                                showSkySheet = false
                                activeStoryIndex = idx
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }

        if (showEventsSheet) {
            androidx.compose.material3.ModalBottomSheet(
                onDismissRequest = { showEventsSheet = false },
                sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = OrbitaraTheme.colors.canvas,
            ) {
                Column(Modifier.padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
                    ExploreLabel("Coming up in the sky")
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.padding(horizontal = 20.dp)) {
                        EventsList(
                            events = celestialEvents.filter { it.isActive || it.isUpcoming }.sortedBy { it.date },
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
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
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

        AnimatedVisibility(
            visible = showCompatibility && compatibilityOn,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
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

        AnimatedVisibility(
            visible = showSoundSanctuary && soundOn,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            SoundSanctuaryScreen(
                onBack = { showSoundSanctuary = false }
            )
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
            fontSize = 10.sp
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
