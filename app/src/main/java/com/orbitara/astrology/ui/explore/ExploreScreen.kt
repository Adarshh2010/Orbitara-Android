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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
    modifier: Modifier = Modifier,
) {
    val sign = userProfile.zodiacSign
    var selectedZodiacIndex by remember { mutableIntStateOf(-1) }
    val selectedZodiac = if (selectedZodiacIndex >= 0) zodiacSigns[selectedZodiacIndex] else null
    var activeStoryIndex by remember { mutableStateOf<Int?>(null) }
    val isPremium = SubscriptionManager.isPremiumUser.value
    val haptic = rememberHapticFeedback()
    val context = LocalContext.current

    var partnerRefreshTrigger by remember { mutableIntStateOf(0) }
    val liveSkyUnavailable = stringResource(R.string.live_sky_unavailable)

    var showSoulMetrics by remember { mutableStateOf(false) }
    var showVastu by remember { mutableStateOf(false) }
    var showGemstones by remember { mutableStateOf(false) }
    var showComparisonSheet by remember { mutableStateOf(false) }
    var showSoundSanctuary by remember { mutableStateOf(false) }

    // ── Celestial Events state ──
    val celestialEvents = remember { CosmicEventsRepository.displayEvents() }
    var selectedCelestialEvent by remember {
        mutableStateOf<CosmicEventsRepository.CelestialEvent?>(null)
    }

    var isWhisperRevealed by remember { mutableStateOf(false) }
    var isFetchingWhisper by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Daily Card State
    var dailyCard by remember {
        mutableStateOf(
            CosmicCard(
                id = 1,
                title = "DAILY INTENTION",
                message = "",
                symbol = "",
                category = "blessing"
            )
        )
    }

    // Rolls over at midnight so the daily whisper and date label do not stay pinned
    // to the day the screen was first composed.
    val todayKey = com.orbitara.astrology.utils.rememberTodayKey()

    val todayDateString = remember(todayKey) {
        java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("MMMM d, yyyy"))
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

    LaunchedEffect(todayKey, isRefreshing) {
        liveTransitStories = emptyList()
        hasLiveTransitData = false
        transitError = null
        if (isRefreshing) kotlinx.coroutines.delay(1000)
        val now = AstrologyApiClient.nowForEphemeris()
        // The observer's current location, not their birth place, and no silent substitution of
        // New Delhi when geocoding fails — the previous `?: 28.6139 / ?: 77.2090` meant a user
        // whose birth place could not be resolved was shown a sky computed for India and told it
        // was the current sky where they are. ObserverLocation resolves the device zone first and
        // only falls back to the birth place as a hint.
        val geo = ObserverLocation.current(fallbackPlace = userProfile.birthPlace)

        // Check cached Daily Whisper
        if (sign != null) {
            val cachedWhisper = UserManager.getDailyWhisper(context, sign.name, todayKey)
            if (cachedWhisper != null && cachedWhisper != PreGeneratedContent.cosmicWhisper(userProfile)) {
                dailyCard = dailyCard.copy(
                    title = "DAILY INTENTION",
                    message = cachedWhisper
                )
                isWhisperRevealed = true
            } else {
                // New day: the previous day's whisper must not stay revealed.
                isWhisperRevealed = false
            }
        }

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

            // Group planets by sign to detect real active planetary conjunctions
            val conjunctionGroups = chartData.planets
                .filter { it.name.lowercase() in listOf("sun", "moon", "mars", "mercury", "jupiter", "venus", "saturn") }
                .groupBy { it.rasiName }
                .filter { it.value.size >= 2 }

            val conjunctionStories = conjunctionGroups.map { (rasi, planetsInRasi) ->
                val planetNames = planetsInRasi.joinToString(" & ") { it.name }
                val symbols = planetsInRasi.joinToString(" ") { p ->
                    when(p.name.lowercase()) {
                        "sun" -> "☉"
                        "moon" -> "☽"
                        "mars" -> "♂"
                        "mercury" -> "☿"
                        "jupiter" -> "♃"
                        "venus" -> "♀"
                        "saturn" -> "♄"
                        else -> "•"
                    }
                }
                PlanetTransitStory(
                    id = "conjunction-$rasi",
                    name = "Conjunction",
                    symbol = symbols,
                    placement = "$planetNames in $rasi",
                    isPremium = false,
                    backgroundImageRes = R.drawable.planet_sun,
                    slides = listOf(
                        StorySlide(
                            title = "Active Planetary Conjunction",
                            description = "Today in the sky, $planetNames are aligned together in $rasi. This powerful conjunction amplifies intuition, focus, and cosmic momentum for all signs."
                        )
                    )
                )
            }

            val singleTransitStories = chartData.planets.mapIndexed { index, pos ->
                val symbol = when(pos.name.lowercase()) {
                    "sun" -> "☉"
                    "moon" -> "☽"
                    "mars" -> "♂"
                    "mercury" -> "☿"
                    "jupiter" -> "♃"
                    "venus" -> "♀"
                    "saturn" -> "♄"
                    "rahu" -> "☊"
                    "ketu" -> "☋"
                    "uranus" -> "♅"
                    "neptune" -> "♆"
                    "pluto" -> "♇"
                    else -> "*"
                }
                val imageRes = when(pos.name.lowercase()) {
                    "sun" -> R.drawable.planet_sun
                    "moon" -> R.drawable.planet_moon
                    "mars" -> R.drawable.planet_mars
                    "mercury" -> R.drawable.planet_mercury
                    "jupiter" -> R.drawable.planet_jupiter
                    "venus" -> R.drawable.planet_venus
                    "saturn" -> R.drawable.planet_saturn
                    "rahu" -> R.drawable.transit_rahu
                    "ketu" -> R.drawable.transit_ketu
                    "uranus" -> R.drawable.planet_uranus
                    "neptune" -> R.drawable.planet_neptune
                    "pluto" -> R.drawable.planet_pluto
                    else -> R.drawable.planet_sun
                }
                PlanetTransitStory(
                    id = pos.name.lowercase(),
                    name = pos.name,
                    symbol = symbol,
                    placement = "${pos.name} in ${pos.rasiName}",
                    isPremium = index > 3,
                    backgroundImageRes = imageRes,
                    slides = listOf(
                        StorySlide(
                            title = "Current Transit",
                            description = "${pos.name} is currently transiting through ${pos.rasiName} at ${pos.degree}. ${if (pos.isRetrograde) "It is currently in Retrograde, urging internal reflection." else "Its energy is direct and forward-moving."}"
                        )
                    )
                )
            }
            liveTransitStories = conjunctionStories + singleTransitStories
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
            liveTransitStories = emptyList()
        }
        if (isRefreshing) isRefreshing = false
    }


    val scrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        com.orbitara.astrology.ui.components.VideoBackground(
            rawResId = com.orbitara.astrology.theme.CosmicVideo.EARTH_GLOBE,
            modifier = Modifier.matchParentSize(),
            overlayColor = com.orbitara.astrology.theme.CosmicVideo.EARTH_GLOBE_SCRIM
        )
        com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(scrollState),
            ) {
            AppleLargeTitle(
                title = "Explore",
                serifTitle = true,
                modifier = Modifier.padding(start = CosmicSpacing.Medium.dp, top = CosmicSpacing.Medium.dp, bottom = 4.dp, end = CosmicSpacing.Medium.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ── Featured: Daily Card Pull ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TODAY'S CELESTIAL CARD",
                    style = OrbitaraEyebrow,
                    color = LabelSecondary,
                )
                Text(
                    text = todayDateString,
                    style = OrbitaraTechnical,
                    color = LabelTertiary,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                DailyCardPull(
                    card = dailyCard,
                    isFlipped = isWhisperRevealed,
                    isLoading = isFetchingWhisper,
                    onCardClick = {
                        if (!isFetchingWhisper && sign != null) {
                            haptic.play(HapticFeedbackType.Medium)
                            isFetchingWhisper = true
                            scope.launch {
                                val cacheKey = todayKey
                                val transitsContext = if (hasLiveTransitData && rawPlanets.isNotEmpty()) {
                                    rawPlanets.take(5)
                                        .joinToString { "${it.name} in ${it.rasiName}" }
                                } else {
                                    val localChart = LocalNatalChart.castForProfile(userProfile)
                                    localChart.planets.take(5).joinToString { "${it.name} in ${it.rasiName}" }
                                }
                                val whisper = CosmicOracleManager
                                    .generateCosmicWhisper(userProfile, transitsContext)
                                    .ifBlank { PreGeneratedContent.cosmicWhisper(userProfile) }

                                UserManager.saveDailyWhisper(context, sign.name, cacheKey, whisper)
                                dailyCard = dailyCard.copy(
                                    title = "DAILY INTENTION",
                                    message = whisper,
                                    category = "blessing",
                                )
                                isFetchingWhisper = false
                                isWhisperRevealed = true
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── Celestial Events Section ──
            if (celestialEvents.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CosmicSpacing.Medium.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "CELESTIAL EVENTS",
                            style = OrbitaraEyebrow,
                            color = LabelSecondary,
                        )
                        // Red dot if any active/imminent events are unread
                        if (UserManager.hasUnreadCelestialEvents(context)) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF3B30))
                            )
                        }
                    }
                    // Show count of active events
                    val activeCount = celestialEvents.count { it.isActive }
                    if (activeCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF34C759).copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "$activeCount LIVE",
                                style = OrbitaraTechnical,
                                color = Color(0xFF34C759),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = CosmicSpacing.Medium.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    celestialEvents.forEach { event ->
                        val isUnread = UserManager.isCelestialEventUnread(context, event.id)
                        val statusColor = when {
                            event.isActive -> Color(0xFF34C759)
                            event.isImminent -> Color(0xFFFF9500)
                            else -> AccentBlue
                        }

                        Box(
                            modifier = Modifier
                                .width(150.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(SystemDarkElevated)
                                .border(
                                    width = if (event.isActive) 1.5.dp else 0.5.dp,
                                    color = if (event.isActive) statusColor.copy(alpha = 0.5f)
                                           else SeparatorOpaque,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .pressable(haptic = HapticFeedbackType.Selection) {
                                    UserManager.markCelestialEventRead(context, event.id)
                                    selectedCelestialEvent = event
                                }
                        ) {
                            Column {
                                // Hero image — one fixed drawable per event type
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(90.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = event.imageRes),
                                        contentDescription = event.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    // Gradient scrim at the bottom for text legibility
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(30.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        Color.Transparent,
                                                        SystemDarkElevated.copy(alpha = 0.8f),
                                                    )
                                                )
                                            )
                                    )

                                    // Status badge (top-left)
                                    if (event.isActive || event.isImminent) {
                                        Box(
                                            modifier = Modifier
                                                .padding(6.dp)
                                                .align(Alignment.TopStart)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(statusColor.copy(alpha = 0.9f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (event.isActive) "LIVE" else "SOON",
                                                fontSize = 8.sp,
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.5.sp,
                                            )
                                        }
                                    }

                                    // Unread red dot (top-right)
                                    if (isUnread && (event.isActive || event.isImminent)) {
                                        Box(
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .align(Alignment.TopEnd)
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFFF3B30))
                                                .border(1.5.dp, SystemDarkElevated, CircleShape)
                                        )
                                    }
                                }

                                // Event info
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    
                                    var countdownText by remember(event) { mutableStateOf(event.statusLabel) }
                                    LaunchedEffect(event) {
                                        if (event.isUpcoming && !event.isActive) {
                                            while (true) {
                                                val now = LocalDateTime.now()
                                                val eventTime = event.date.atTime(10, 0)
                                                val diff = java.time.Duration.between(now, eventTime)
                                                if (diff.isNegative) {
                                                    countdownText = "Live Now"
                                                    break
                                                } else if (diff.toDays() <= 30) {
                                                    val d = diff.toDays()
                                                    val h = diff.toHours() % 24
                                                    val m = diff.toMinutes() % 60
                                                    countdownText = String.format("In %02dd %02dh %02dm", d, h, m)
                                                } else {
                                                    countdownText = event.statusLabel
                                                    break
                                                }
                                                kotlinx.coroutines.delay(60000)
                                            }
                                        } else {
                                            countdownText = event.statusLabel
                                        }
                                    }

                                    Text(
                                        text = countdownText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(32.dp))

            ExploreSectionHeading(
                title = "Your blueprint",
                subtitle = "The sky the moment you arrived.",
            )

            // ── Natal Chart Access Card ──
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF1A1C3D),
                                    Color(0xFF0F1128),
                                    Color(0xFF1A1C3D)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    AccentBlue.copy(alpha = 0.3f),
                                    AccentPurple.copy(alpha = 0.2f)
                                )
                            ),
                            shape = RoundedCornerShape(CosmicRadius.Large.dp)
                        )
                        .pressable(haptic = HapticFeedbackType.Selection) {
                            onNavigateToNatalWheel()
                        }
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NATAL CHART • SIDEREAL LAHIRI",
                                style = OrbitaraEyebrow,
                                color = AccentGold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "View Your 360° Birth Chart",
                                style = MaterialTheme.typography.titleMedium,
                                color = AccentIvory,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Exact degrees, house cusps, and geometric aspect rays.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = AccentGold.copy(alpha = 0.85f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ── Palmistry Reading Scanner ──
            Column(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                Text(
                    text = "PALMISTRY • 4-AXIS RIDGE GEOMETRY",
                    style = OrbitaraEyebrow,
                    color = LabelSecondary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Biometric analysis of Heart, Head, Life & Fate line vectors.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            PalmistryScanner(
                userProfile = userProfile,
                onNavigateToAsk = onNavigateToAsk,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))
            ExploreSectionHeading(
                title = "Go deeper",
                subtitle = "Tarot. Numerology. The rest of what the chart holds.",
            )

            // ── Hero Tarot Feature Banner ──
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                val infiniteTransition = rememberInfiniteTransition(label = "tarot_banner_glow")
                val glowAlpha by infiniteTransition.animateFloat(
                    initialValue = 0.4f,
                    targetValue = 0.9f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(2500, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "glow"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                        .background(CardBackgroundElevated)
                        .celestialBreathingBorder(
                            shape = RoundedCornerShape(CosmicRadius.Large.dp),
                            baseColor = SeparatorColor,
                            highlightColor = AccentPurple.copy(alpha = 0.85f)
                        )
                        .cosmicPressable {
                            onNavigateToTarot()
                        }
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(AccentPurple.copy(alpha = 0.20f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "CELESTIAL SYNTHESIS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentPurple,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Deep Tarot Reading",
                                style = MaterialTheme.typography.titleMedium,
                                color = AccentIvory,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "78 Cards read against your active chart positions & transits",
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        // Canvas-drawn mini tarot card (no emoji)
                        com.orbitara.astrology.ui.tarot.MiniTarotCardGraphic(
                            modifier = Modifier.size(width = 40.dp, height = 58.dp)
                        )
                    }
                }
            }



            Spacer(modifier = Modifier.height(24.dp))

            // ── Compatibility Matcher ──
            Column(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                Text(
                    text = "RELATIONSHIPS • LOVE COMPATIBILITY",
                    style = OrbitaraEyebrow,
                    color = LabelSecondary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Analyzes Sun, Moon, Rising, Venus & Mars across 12 life areas.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (sign != null) {
                CompatibilityMatcher(
                    userProfile = userProfile,
                    onNavigateToAsk = onNavigateToAsk,
                    modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── Premium Features Group ──
            Text(
                text = "PREMIUM REPORTS",
                style = OrbitaraEyebrow,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    IosListRow(
                        title = "Numerology",
                        subtitle = "Life path and soul number",
                        leadingContent = {
                            IosIconBadge(
                                backgroundColor = AccentTeal,
                                icon = Icons.Rounded.Numbers,
                                contentDescription = "Numerology"
                            )
                        },
                        trailingContent = { ProBadge() },
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            if (isPremium) showSoulMetrics = true else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Numerology"))
                        }
                    )
                    IosRowDivider(startIndent = 58.dp)
                    IosListRow(
                        title = "Vastu Insights",
                        subtitle = "Harmonious living spaces",
                        leadingContent = {
                            IosIconBadge(
                                backgroundColor = Color(0xFF34C759),
                                icon = Icons.Rounded.Home,
                                contentDescription = "Vastu Insights"
                            )
                        },
                        trailingContent = { ProBadge() },
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            if (isPremium) showVastu = true else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Vastu Insights"))
                        }
                    )
                    IosRowDivider(startIndent = 58.dp)
                    IosListRow(
                        title = "Gemstones",
                        subtitle = "Personalized stone recommendations",
                        leadingContent = {
                            IosIconBadge(
                                backgroundColor = AccentPurple,
                                icon = Icons.Rounded.Star,
                                contentDescription = "Gemstones"
                            )
                        },
                        trailingContent = { ProBadge() },
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            if (isPremium) showGemstones = true else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Gemstones"))
                        }
                    )
                    IosRowDivider(startIndent = 58.dp)
                    IosListRow(
                        title = "Orba",
                        subtitle = "Star dissolution meditation for stillness",
                        leadingContent = {
                            IosIconBadge(
                                backgroundColor = StardustGold,
                                icon = Icons.Rounded.Spa,
                                contentDescription = "Orba"
                            )
                        },
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            onNavigateToOrba()
                        }
                    )
                    IosRowDivider(startIndent = 58.dp)
                    IosListRow(
                        title = "Sound Sanctuary",
                        subtitle = "Solfeggio frequency bath & box breathing",
                        leadingContent = {
                            IosIconBadge(
                                backgroundColor = AccentGold,
                                icon = Icons.Rounded.Headphones,
                                contentDescription = "Sound Sanctuary"
                            )
                        },
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            showSoundSanctuary = true
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Zodiac Deep Dives
            Text(
                text = "ZODIAC SIGNS",
                style = OrbitaraEyebrow,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                zodiacSigns.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEachIndexed { _, zodiac ->
                            val globalIndex = zodiacSigns.indexOf(zodiac)
                            val isUserSign = zodiac.name == sign?.name
                            val elementColor = when (zodiac.element.lowercase()) {
                                "fire" -> Color(0xFFFF7043)
                                "earth" -> Color(0xFF81C784)
                                "air" -> Color(0xFF80DEEA)
                                "water" -> Color(0xFF64B5F6)
                                else -> AccentGold
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                if (isUserSign) AccentGold.copy(alpha = 0.22f) else elementColor.copy(alpha = 0.10f),
                                                if (isUserSign) SystemDarkGrouped else SystemDarkElevated
                                            )
                                        )
                                    )
                                    .border(
                                        width = if (isUserSign) 1.2.dp else 0.75.dp,
                                        color = if (isUserSign) AccentGold.copy(alpha = 0.85f) else elementColor.copy(alpha = 0.28f),
                                        shape = RoundedCornerShape(CosmicRadius.Medium.dp)
                                    )
                                    .pressable(haptic = HapticFeedbackType.Selection) {
                                        selectedZodiacIndex = globalIndex
                                    }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    ZodiacVectorGlyph(
                                        signName = zodiac.name,
                                        size = 28.dp,
                                        tint = if (isUserSign) AccentGold else AccentIvory,
                                        showGlow = isUserSign
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = zodiac.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUserSign) AccentGold else LabelPrimary,
                                        fontWeight = if (isUserSign) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = zodiac.element.uppercase(),
                                        style = OrbitaraEyebrow,
                                        color = elementColor.copy(alpha = 0.75f),
                                        fontSize = 7.5.sp,
                                        letterSpacing = 0.6.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── The Orbitara Standard & Ephemeris FAQ (Subtle, un-highlighted line) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp)
                    .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                    .background(SystemDarkElevated)
                    .border(0.5.dp, SeparatorColor, RoundedCornerShape(CosmicRadius.Medium.dp))
                    .iosPressable(hapticType = HapticFeedbackType.Light) {
                        showComparisonSheet = true
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Astronomical Ephemeris & Standards",
                            style = MaterialTheme.typography.titleSmall,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "How Orbitara calculates reality vs. generic astrology apps",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelTertiary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Read standard",
                        tint = LabelTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(130.dp))
        }
        }

        // Zodiac Detail Bottom Sheet overlay
        AnimatedVisibility(
            visible = selectedZodiac != null,
            enter = fadeIn(),
            exit = fadeOut(),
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

        // Planet Story dialog overlay
        activeStoryIndex?.takeIf { liveTransitStories.isNotEmpty() }?.let { storyIndex ->
            PlanetStoryDialog(
                stories = liveTransitStories,
                initialIndex = storyIndex.coerceIn(0, liveTransitStories.lastIndex),
                isPremiumUser = isPremium,
                onDismiss = { activeStoryIndex = null }
            )
        }
        
        // Back closes whichever full-screen overlay is open, before MainScreen's tab
        // handler ever sees the press.
        //
        // These three screens, the zodiac sheet and the planet story are all rendered as
        // overlays inside this tab rather than as navigation destinations, so they had no
        // back handling at all. A back press fell through to MainScreen, which switched to
        // Home and disposed this entire tab — so the user lost the overlay AND the screen
        // behind it, and the only documented way out was a small X in the corner.
        //
        // Ordered most-recent-first is unnecessary here because only one can be open at a
        // time: each is opened by a mutually exclusive tap in the Premium Reports list.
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

        androidx.activity.compose.BackHandler(
            enabled = showSoulMetrics || showVastu || showGemstones || showSoundSanctuary ||
                selectedZodiacIndex >= 0 || activeStoryIndex != null ||
                selectedCelestialEvent != null
        ) {
            when {
                selectedCelestialEvent != null -> selectedCelestialEvent = null
                showSoundSanctuary -> showSoundSanctuary = false
                showSoulMetrics -> showSoulMetrics = false
                showVastu -> showVastu = false
                showGemstones -> showGemstones = false
                activeStoryIndex != null -> activeStoryIndex = null
                selectedZodiacIndex >= 0 -> selectedZodiacIndex = -1
            }
        }

        AnimatedVisibility(
            visible = showSoulMetrics,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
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

        AnimatedVisibility(
            visible = showSoundSanctuary,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            SoundSanctuaryScreen(
                onBack = { showSoundSanctuary = false }
            )
        }
        
        AnimatedVisibility(
            visible = showVastu,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            VastuInsightsScreen(
                userProfile = userProfile,
                onBack = { showVastu = false },
                onAskQuestion = {
                    showVastu = false
                    SubscriptionManager.autoSubmitQuestion.value = it
                    onNavigateToAsk()
                }
            )
        }
        
        AnimatedVisibility(
            visible = showGemstones,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            GemstoneRecommendationsScreen(
                userProfile = userProfile,
                onBack = { showGemstones = false },
                onAskQuestion = {
                    showGemstones = false
                    SubscriptionManager.autoSubmitQuestion.value = it
                    onNavigateToAsk()
                }
            )
        }

        if (showComparisonSheet) {
            OrbitaraComparisonSheet(onDismiss = { showComparisonSheet = false })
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
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CosmicSpacing.Medium.dp)
            .padding(bottom = 14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = LabelPrimary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            lineHeight = 18.sp,
        )
    }
}
