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
import androidx.compose.material.icons.filled.WbSunny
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

    var showSoulMetrics by remember { mutableStateOf(false) }
    var showSoundSanctuary by remember { mutableStateOf(false) }

    // ── Celestial Events state ──
    val celestialEvents = remember { CosmicEventsRepository.displayEvents() }
    var selectedCelestialEvent by remember {
        mutableStateOf<CosmicEventsRepository.CelestialEvent?>(null)
    }

    var activeFeatureDetail by remember { mutableStateOf<ExploreFeatureDetail?>(null) }

    val scope = rememberCoroutineScope()

    // Rolls over at midnight so the date label does not stay pinned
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

    val isDarkExplore = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
    Box(modifier = modifier.fillMaxSize().background(if (!isDarkExplore) OrbitaraTheme.colors.canvas else Color.Transparent)) {
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.ARGO,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.HeaderStart,
            intensity = 0.9f,
            scrollPx = { scrollState.value },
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
                modifier = Modifier
                    .entrance(0, entrance)
                    .padding(start = CosmicSpacing.Medium.dp, top = CosmicSpacing.Medium.dp, bottom = 4.dp, end = CosmicSpacing.Medium.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ── Featured: Tarot Reading Hero ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "TAROT READING",
                        style = OrbitaraEyebrow,
                        color = LabelSecondary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    FeatureInfoBadge(onClick = { activeFeatureDetail = ExploreFeatureCatalog.TAROT })
                }
                Text(
                    text = todayDateString,
                    style = OrbitaraTechnical,
                    color = LabelTertiary,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    OrbitaraTheme.colors.cardElevated,
                                    OrbitaraTheme.colors.cardInset
                                )
                            )
                        )
                        .border(
                            width = 0.8.dp,
                            color = OrbitaraTheme.colors.accentGold.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(CosmicRadius.Large.dp)
                        )
                        .pressable(haptic = HapticFeedbackType.Selection) {
                            onNavigateToTarot()
                        }
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Draw Your Sacred Archetype",
                                style = MaterialTheme.typography.titleMedium,
                                color = OrbitaraTheme.colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "78 cards · Rich readings ",
                                style = MaterialTheme.typography.bodySmall,
                                color = OrbitaraTheme.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFFD4AF37),
                                                Color(0xFFE2C992)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Draw Cards",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF1A1200),
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = Color(0xFF1A1200),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        com.orbitara.astrology.ui.tarot.MiniTarotCardGraphic(
                            modifier = Modifier.size(width = 44.dp, height = 64.dp)
                        )
                    }
                }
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
                        Spacer(modifier = Modifier.width(6.dp))
                        FeatureInfoBadge(onClick = { activeFeatureDetail = ExploreFeatureCatalog.CELESTIAL_EVENTS })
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
                                // Hero visual — bespoke high-art Canvas illustration per event type
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(90.dp)
                                ) {
                                    com.orbitara.astrology.ui.components.CelestialEventVisual(
                                        eventType = event.type,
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

                Spacer(modifier = Modifier.height(28.dp))
            }

            // ── Featured: 2027 Celestial Year-Ahead Dossier ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "2027 FORECAST",
                        style = OrbitaraEyebrow,
                        color = LabelSecondary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AccentGold.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "NEW",
                            style = OrbitaraTechnical,
                            color = AccentGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    text = "28-PAGE DOSSIER",
                    style = OrbitaraTechnical,
                    color = LabelTertiary,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    OrbitaraTheme.colors.cardElevated,
                                    OrbitaraTheme.colors.cardInset
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = AccentGold.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(CosmicRadius.Large.dp)
                        )
                        .pressable(haptic = HapticFeedbackType.Selection) {
                            SubscriptionManager.showForecast2027Paywall.value = true
                        }
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "2027 Celestial Year-Ahead",
                                style = MaterialTheme.typography.titleMedium,
                                color = OrbitaraTheme.colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "28-page master annual guide · Solar return mandala · Real ephemeris",
                                style = MaterialTheme.typography.bodySmall,
                                color = OrbitaraTheme.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AccentGold.copy(alpha = 0.15f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (SubscriptionManager.hasForecast2027Access) "Open Your Dossier" else "Preview Dossier · $14.99",
                                    style = OrbitaraTechnical,
                                    color = AccentGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = AccentGold,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Brush.radialGradient(listOf(AccentGold, AccentGold.copy(alpha = 0.75f)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "2027",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF14140F)
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── LIVE SKY (Planetary Positions — Moved from Home) ──
            val liveSky: LiveSkyState = remember(hasLiveTransitData, rawPlanets, transitError) {
                when {
                    hasLiveTransitData && rawPlanets.isNotEmpty() -> LiveSkyState.Live(
                        planets = rawPlanets,
                        source = LiveSkyState.Source.ON_DEVICE,
                        computedAtMs = System.currentTimeMillis()
                    )
                    transitError != null -> LiveSkyState.Unavailable(transitError ?: "Live sky unavailable")
                    else -> LiveSkyState.Loading
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE SKY • CURRENT TRANSITS",
                    style = OrbitaraEyebrow,
                    color = LabelSecondary,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            when (liveSky) {
                is LiveSkyState.Loading -> LiveSkyLoadingRow()
                is LiveSkyState.Unavailable -> Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                    LiveSkyUnavailableCard(reason = liveSky.reason, onRetry = { isRefreshing = true })
                }
                is LiveSkyState.Live -> LiveSkyPlanetRow(
                    sky = liveSky,
                    onSelect = { p ->
                        val idx = liveTransitStories.indexOfFirst { it.name.equals(p.name, ignoreCase = true) }
                        if (idx >= 0) activeStoryIndex = idx
                    }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            ExploreSectionHeading(
                title = "Your Blueprint",
            )

            // ── Natal Chart Access Card ──
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    OrbitaraTheme.colors.cardElevated,
                                    OrbitaraTheme.colors.cardInset
                                )
                            )
                        )
                        .border(
                            width = 0.8.dp,
                            color = OrbitaraTheme.colors.accentGold.copy(alpha = 0.35f),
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "NATAL CHART • SIDEREAL LAHIRI",
                                    style = OrbitaraEyebrow,
                                    color = OrbitaraTheme.colors.accentGold,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                FeatureInfoBadge(onClick = { activeFeatureDetail = ExploreFeatureCatalog.NATAL_CHART })
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "View Your 360° Birth Chart",
                                style = MaterialTheme.typography.titleMedium,
                                color = OrbitaraTheme.colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Explore planets, signs, houses & aspects",
                                style = MaterialTheme.typography.bodySmall,
                                color = OrbitaraTheme.colors.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(OrbitaraTheme.colors.accentGold.copy(alpha = 0.14f))
                                .border(0.6.dp, OrbitaraTheme.colors.accentGold.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = OrbitaraTheme.colors.accentGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ── Palmistry Reading Scanner ──
            Row(
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PALMISTRY • WRITTEN IN YOUR HANDS",
                    style = OrbitaraEyebrow,
                    color = LabelSecondary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                FeatureInfoBadge(onClick = { activeFeatureDetail = ExploreFeatureCatalog.PALMISTRY })
            }
            Spacer(modifier = Modifier.height(10.dp))
            PalmistryScanner(
                userProfile = userProfile,
                onNavigateToAsk = onNavigateToAsk,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // ── Compatibility Matcher ──
            Column(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                Text(
                    text = "RELATIONSHIPS • LOVE COMPATIBILITY",
                    style = OrbitaraEyebrow,
                    color = LabelSecondary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Elemental chemistry, modality rhythms, and four core bond facets.",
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
                        subtitle = "Your Life Path number & secret vibration",
                        leadingContent = {
                            IosIconBadge(
                                backgroundColor = AccentTeal,
                                icon = Icons.Rounded.Numbers,
                                contentDescription = "Numerology"
                            )
                        },
                        trailingContent = { ProBadge() },
                        onInfoClick = { activeFeatureDetail = ExploreFeatureCatalog.NUMEROLOGY },
                        onClick = {
                            if (isPremium) showSoulMetrics = true else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Numerology"))
                        }
                    )
                    IosRowDivider(startIndent = 58.dp)
                    IosListRow(
                        title = "Intimacy Inquiry",
                        subtitle = "The real truth about how you love and connect",
                        leadingContent = {
                            IosIconBadge(
                                backgroundColor = AccentPurple,
                                icon = Icons.Rounded.Favorite,
                                contentDescription = "Intimacy Inquiry"
                            )
                        },
                        trailingContent = { ProBadge() },
                        onInfoClick = { activeFeatureDetail = ExploreFeatureCatalog.INTIMACY },
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            if (isPremium) {
                                SubscriptionManager.autoSubmitQuestion.value = "What is my biggest vulnerability in intimacy?"
                                SubscriptionManager.autoCategory.value = "Love"
                                onNavigateToAsk()
                            } else {
                                SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy Inquiry"))
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "ORBITARA WELLNESS",
                style = OrbitaraEyebrow,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    IosListRow(
                        title = "Orba",
                        subtitle = "Feeling stressed? Get your mind relaxed in 60 seconds.",
                        leadingContent = {
                            IosIconBadge(
                                backgroundColor = StardustGold,
                                icon = Icons.Rounded.Spa,
                                contentDescription = "Orba"
                            )
                        },
                        onInfoClick = { activeFeatureDetail = ExploreFeatureCatalog.ORBA },
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            onNavigateToOrba()
                        }
                    )
                    IosRowDivider(startIndent = 58.dp)
                    IosListRow(
                        title = "Sound Sanctuary",
                        subtitle = "Healing sound frequencies for calm & heart bond",
                        leadingContent = {
                            IosIconBadge(
                                backgroundColor = AccentGold,
                                icon = Icons.Rounded.Headphones,
                                contentDescription = "Sound Sanctuary"
                            )
                        },
                        onInfoClick = { activeFeatureDetail = ExploreFeatureCatalog.SOUND_SANCTUARY },
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            showSoundSanctuary = true
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Zodiac Deep Dives — Sleek horizontal carousel
            Text(
                text = "ZODIAC SIGNS",
                style = OrbitaraEyebrow,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                zodiacSigns.forEach { zodiac ->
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
                            .width(82.dp)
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
                            .padding(vertical = 14.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ZodiacVectorGlyph(
                                signName = zodiac.name,
                                size = 26.dp,
                                tint = if (isUserSign) AccentGold else AccentIvory,
                                showGlow = isUserSign
                            )
                            Spacer(modifier = Modifier.height(6.dp))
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
                                fontSize = 8.sp,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }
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
                    "tarot" -> { { onNavigateToTarot() } }
                    "numerology" -> { { if (isPremium) showSoulMetrics = true else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Numerology")) } }
                    "orba" -> { { onNavigateToOrba() } }
                    "sound_sanctuary" -> { { showSoundSanctuary = true } }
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
                        }
                    }
                    "vastu" -> {
                        {
                            activeFeatureDetail = null
                            SubscriptionManager.autoSubmitQuestion.value = "Analyze the energetic layout and Vastu balance of my current living space."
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
                selectedZodiacIndex >= 0 || activeStoryIndex != null ||
                selectedCelestialEvent != null
        ) {
            when {
                activeFeatureDetail != null -> activeFeatureDetail = null
                selectedCelestialEvent != null -> selectedCelestialEvent = null
                showSoundSanctuary -> showSoundSanctuary = false
                showSoulMetrics -> showSoulMetrics = false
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
