package com.orbitara.astrology.ui.explore

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.Brush
import com.orbitara.astrology.R
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Product-level grouping used by the screen and pinned by a regression test. */
internal object ExploreInformationArchitecture {
    const val KNOW_YOURSELF = "Know yourself"
    const val UNDERSTAND_TODAY = "Understand today"
    const val EXPLORE = "Explore"

    val features: Map<String, List<String>> = linkedMapOf(
        KNOW_YOURSELF to listOf("Birth chart", "Numerology", "Palmistry"),
        UNDERSTAND_TODAY to listOf("Daily reading", "Transits", "Weekly forecast"),
        EXPLORE to listOf("Ask Orbitara", "Tarot", "Compatibility", "Vastu", "Gemstones"),
    )
}

@Composable
fun ExploreScreen(
    userProfile: UserProfile,
    modifier: Modifier = Modifier,
    onNavigateToAsk: () -> Unit = {},
    onNavigateToTarot: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
) {
    val sign = userProfile.zodiacSign
    var selectedZodiacIndex by remember { mutableIntStateOf(-1) }
    val selectedZodiac = if (selectedZodiacIndex >= 0) zodiacSigns[selectedZodiacIndex] else null
    var activeStoryIndex by remember { mutableStateOf<Int?>(null) }
    val isPremium = SubscriptionManager.isPremiumUser.value
    val haptic = rememberHapticFeedback()
    val context = LocalContext.current
    val liveSkyUnavailable = stringResource(R.string.live_sky_unavailable)

    var showSoulMetrics by remember { mutableStateOf(false) }
    var showVastu by remember { mutableStateOf(false) }
    var showGemstones by remember { mutableStateOf(false) }

    var isWhisperRevealed by remember { mutableStateOf(false) }
    var isFetchingWhisper by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Daily Card State
    var dailyCard by remember {
        mutableStateOf(
            CosmicCard(
                id = 1,
                title = sign?.let { "${it.name.uppercase()} DAILY" } ?: "COSMIC WHISPER",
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

    LaunchedEffect(todayKey) {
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

        // Check cached Daily Whisper
        if (sign != null) {
            val cachedWhisper = UserManager.getDailyWhisper(context, sign.name, todayKey)
            if (cachedWhisper != null && cachedWhisper != PreGeneratedContent.cosmicWhisper(userProfile)) {
                dailyCard = dailyCard.copy(
                    title = "${sign.name.uppercase()} DAILY",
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

            // A shared sign is not a conjunction: bodies can be almost 30° apart inside one
            // sign. Compare their actual longitudes with the same explicit 8° orb used by the
            // transit engine, including wrap-around at 0°/360°.
            val aspectBodies = chartData.planets
                .filter { it.name.lowercase() in listOf("sun", "moon", "mars", "mercury", "jupiter", "venus", "saturn") }
            val conjunctionPairs = aspectBodies.flatMapIndexed { index, first ->
                aspectBodies.drop(index + 1).mapNotNull { second ->
                    val separation = PlanetaryTransitEngine.angularSeparation(
                        first.longitude,
                        second.longitude,
                    )
                    if (separation <= 8.0) Triple(first, second, separation) else null
                }
            }

            val conjunctionStories = conjunctionPairs.map { (first, second, separation) ->
                val planetNames = "${first.name} & ${second.name}"
                val symbols = listOf(first, second).joinToString(" ") { planet ->
                    when(planet.name.lowercase()) {
                        "sun" -> "☉"
                        "moon" -> "☽"
                        "mars" -> "♂"
                        "mercury" -> "☿"
                        "jupiter" -> "♃"
                        "venus" -> "♀"
                        "saturn" -> "♄"
                        else -> "☄"
                    }
                }
                val separationLabel = String.format(java.util.Locale.US, "%.1f°", separation)
                PlanetTransitStory(
                    id = "conjunction-${first.name.lowercase()}-${second.name.lowercase()}",
                    name = "Conjunction",
                    symbol = symbols,
                    placement = "$planetNames · $separationLabel apart",
                    isPremium = false,
                    backgroundImageRes = R.drawable.transit_sun,
                    slides = listOf(
                        StorySlide(
                            title = "Current Sky Conjunction",
                            description = "$planetNames are $separationLabel apart in the current sky, " +
                                "within Orbitara's 8° conjunction orb. This describes the live sky; " +
                                "a personal interpretation requires comparison with your natal chart."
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
                    "sun" -> R.drawable.transit_sun
                    "moon" -> R.drawable.transit_moon
                    "mars" -> R.drawable.transit_mars
                    "mercury" -> R.drawable.transit_mercury
                    "jupiter" -> R.drawable.transit_jupiter
                    "venus" -> R.drawable.transit_venus
                    "saturn" -> R.drawable.transit_saturn
                    "rahu" -> R.drawable.transit_rahu
                    "ketu" -> R.drawable.transit_ketu
                    "uranus" -> R.drawable.transit_uranus
                    "neptune" -> R.drawable.transit_neptune
                    "pluto" -> R.drawable.transit_pluto
                    else -> R.drawable.transit_sun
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
    }


    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            AppleLargeTitle(
                title = "Explore",
                modifier = Modifier.padding(start = CosmicSpacing.Medium.dp, top = CosmicSpacing.Medium.dp, bottom = CosmicSpacing.Small.dp, end = CosmicSpacing.Medium.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            ExploreSectionHeading(
                title = ExploreInformationArchitecture.KNOW_YOURSELF,
                subtitle = "Your chart, numbers and traditional self-reflection tools.",
            )

            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    IosListRow(
                        title = "Birth chart",
                        subtitle = "Your planets, signs and calculated placements",
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            onNavigateToProfile()
                        },
                    )
                    IosRowDivider()
                    IosListRow(
                        title = "Numerology",
                        subtitle = "Traditional life path and personal-year calculations",
                        trailingContent = { ProBadge() },
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            if (isPremium) showSoulMetrics = true
                            else SubscriptionManager.showPaywall(
                                PaywallContext.FeatureGate("Numerology")
                            )
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "TRADITIONAL PALM READING",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            PalmistryScanner(
                userProfile = userProfile,
                onNavigateToAsk = onNavigateToAsk,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
            )

            Spacer(modifier = Modifier.height(32.dp))

            ExploreSectionHeading(
                title = ExploreInformationArchitecture.UNDERSTAND_TODAY,
                subtitle = "What the sky is doing, and what it means for you now.",
            )

            // ── Featured: Daily Card Pull ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TODAY'S CARD",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = todayDateString,
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    letterSpacing = 0.5.sp,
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
                                // Same key the read above used, so a whisper generated now is
                                // the one found on the next open — and a new one is generated
                                // after midnight instead of replaying yesterday's.
                                val cacheKey = todayKey
                                val transitsContext = if (hasLiveTransitData) {
                                    rawPlanets.take(5)
                                        .joinToString { "${it.name} in ${it.rasiName}" }
                                } else {
                                    ""
                                }
                                if (transitsContext.isNotBlank()) {
                                    val whisper = CosmicOracleManager
                                        .generateCosmicWhisper(userProfile, transitsContext)
                                    if (whisper.isNotBlank()) {
                                        UserManager.saveDailyWhisper(context, sign.name, cacheKey, whisper)
                                        dailyCard = dailyCard.copy(
                                            title = "${sign.name.uppercase()} DAILY",
                                            message = whisper,
                                            category = "blessing",
                                        )
                                    } else {
                                        dailyCard = dailyCard.copy(
                                            title = "${sign.name.uppercase()} DAILY",
                                            message = "Today's card is unavailable right now. " +
                                                "Refresh and try again.",
                                            category = "unavailable",
                                        )
                                    }
                                } else {
                                    // Root cause from the bug report: this path previously used a
                                    // canned PreGeneratedContent whisper that looked like a real
                                    // computed card. Show an explicit unavailable state instead.
                                    dailyCard = dailyCard.copy(
                                        title = "${sign.name.uppercase()} DAILY",
                                        message = "Today's card is unavailable right now. " +
                                            "Refresh and try again.",
                                        category = "unavailable",
                                    )
                                }
                                isFetchingWhisper = false
                                isWhisperRevealed = true
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── Evening Journal ──
            Text(
                text = "EVENING REFLECTION",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                LiquidGlassCard(
                    onClick = {
                        haptic.play(HapticFeedbackType.Light)
                        SubscriptionManager.autoSubmitQuestion.value = "I want to journal about this prompt: What energy did I give away today?"
                        onNavigateToAsk()
                    }
                ) {
                    Column {
                        Text(
                            text = "What energy did you give away today that you should have kept for yourself?",
                            style = MaterialTheme.typography.bodyLarge,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 22.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Icons.Rounded.Share was wrong: this row opens the journal composer,
                            // it does not share anything. A share glyph on a write action tells
                            // the user their private reflection is about to leave the phone —
                            // the exact opposite of what the Journal tab promises two screens over.
                            Icon(imageVector = Icons.Rounded.EditNote, contentDescription = "Start journal entry", tint = AccentBlue, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Start Journal Entry",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── Transit Stories ──
            Text(
                text = "CURRENT TRANSITS",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (liveTransitStories.isEmpty()) {
                Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                    LiquidGlassCard {
                        Text(
                            text = stringResource(R.string.current_transits_unavailable),
                            style = MaterialTheme.typography.titleSmall,
                            color = LabelPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = transitError ?: stringResource(R.string.live_sky_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            lineHeight = 18.sp
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = CosmicSpacing.Medium.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    liveTransitStories.forEachIndexed { index, story ->
                        val showLockedOverlay = story.isPremium && !isPremium

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable {
                                    haptic.play(HapticFeedbackType.Selection)
                                    activeStoryIndex = index
                                }
                        ) {
                            Box(
                                modifier = Modifier.size(68.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    if (showLockedOverlay) {
                                        drawCircle(
                                            color = SystemDarkGrouped,
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                    } else {
                                        drawCircle(
                                            color = AccentBlue,
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(SystemDarkElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = story.symbol,
                                        fontSize = 28.sp,
                                        color = if (showLockedOverlay) LabelTertiary else AccentIvory
                                    )
                                }

                                if (showLockedOverlay) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(SystemBlack)
                                            .border(1.dp, SeparatorOpaque, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "PRO",
                                            color = AccentBlue,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = story.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showLockedOverlay) LabelTertiary else LabelSecondary,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ── Weekly Cosmic Report ──
            Text(
                text = "WEEKLY REPORT",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                LiquidGlassCard(
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        val currentTransitsContext = liveTransitStories.take(3).joinToString { "${it.name} in ${it.placement.split(" in ").last()}" }
                        SubscriptionManager.autoSubmitQuestion.value = if (currentTransitsContext.isNotBlank()) {
                            "Can you give me my 7-day transit forecast and weekly cosmic report? My key current transits are: $currentTransitsContext"
                        } else {
                            "Give me a calm 7-day general cosmic plan for this week."
                        }
                        onNavigateToAsk()
                    }
                ) {
                    Column {
                        val currentWeek = java.time.LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                        val formattedWeek = currentWeek.format(java.time.format.DateTimeFormatter.ofPattern("MMMM d"))
                        Text(
                            text = "Week of $formattedWeek",
                            style = MaterialTheme.typography.titleMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val weeklySummary = if (liveTransitStories.isNotEmpty()) {
                            val currentTransits = liveTransitStories.take(2).joinToString(" and ") { "${it.name} in ${it.placement.split(" in ").last()}" }
                            "Current focus: $currentTransits. Open the full report for a deeper weekly guide."
                        } else {
                            stringResource(R.string.weekly_report_requires_transits)
                        }

                        Text(
                            text = weeklySummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelSecondary,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Read full report",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = AccentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            ExploreSectionHeading(
                title = ExploreInformationArchitecture.EXPLORE,
                subtitle = "Questions, symbolic tools and relationship reflection.",
            )

            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    IosListRow(
                        title = "Ask Orbitara",
                        subtitle = "Interpret your chart and current context",
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            onNavigateToAsk()
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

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
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF2C1C4D),
                                    Color(0xFF4A1E6D),
                                    Color(0xFF1F1133)
                                )
                            )
                        )
                        .border(
                            width = 1.5.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    AccentGold.copy(alpha = glowAlpha),
                                    AccentPurple.copy(alpha = glowAlpha),
                                    AccentBlue.copy(alpha = glowAlpha)
                                )
                            ),
                            shape = RoundedCornerShape(CosmicRadius.Large.dp)
                        )
                        .clickable {
                            haptic.play(HapticFeedbackType.Medium)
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
                                        .background(AccentGold.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "DAILY ORACLE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentGold,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Cosmic Tarot Reading",
                                style = MaterialTheme.typography.titleMedium,
                                color = AccentIvory,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Seek instant cosmic clarity & 3-card daily spreads",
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

            Spacer(modifier = Modifier.height(16.dp))

            // ── Compatibility Matcher ──
            Text(
                text = "RELATIONSHIPS",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (sign != null) {
                CompatibilityMatcher(
                    userProfile = userProfile,
                    onNavigateToAsk = onNavigateToAsk,
                    modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))


            // ── Additional interpretive tools ──
            Text(
                text = "MORE TO EXPLORE",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    IosListRow(
                        title = "Vastu Insights",
                        subtitle = "Traditional spatial guidance",
                        trailingContent = { ProBadge() },
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            if (isPremium) showVastu = true else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Vastu Insights"))
                        }
                    )
                    IosRowDivider()
                    IosListRow(
                        title = "Gemstones",
                        subtitle = "Traditional stone guide by Sun sign",
                        trailingContent = { ProBadge() },
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            if (isPremium) showGemstones = true else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Gemstones"))
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Zodiac Deep Dives
            Text(
                text = "ZODIAC SIGNS",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp),
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))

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
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                                    .background(
                                        if (zodiac.name == sign?.name) SystemDarkGrouped
                                        else SystemDarkElevated
                                    )
                                    .border(
                                        1.dp,
                                        if (zodiac.name == sign?.name) AccentBlue.copy(alpha = 0.5f) else Color.Transparent,
                                        RoundedCornerShape(CosmicRadius.Medium.dp)
                                    )
                                    .clickable {
                                        haptic.play(HapticFeedbackType.Selection)
                                        selectedZodiacIndex = globalIndex
                                    }
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = zodiac.symbol,
                                        fontSize = 24.sp,
                                        color = if (zodiac.name == sign?.name) AccentIvory else LabelSecondary,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = zodiac.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LabelSecondary,
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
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
        androidx.activity.compose.BackHandler(
            enabled = showSoulMetrics || showVastu || showGemstones ||
                selectedZodiacIndex >= 0 || activeStoryIndex != null
        ) {
            when {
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
    }
}

@Composable
private fun ProBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(CosmicRadius.Small.dp))
            .background(AccentBlue.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = "PRO",
            style = MaterialTheme.typography.labelSmall,
            color = AccentBlue,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * A heading for one of Explore's three areas.
 *
 * ## Why Explore needed grouping at all
 *
 * Three areas answer three distinct intents: understand yourself, understand today, and explore
 * symbolic or relationship tools. Their membership is declared in
 * [ExploreInformationArchitecture], which prevents later feature additions from silently
 * rebuilding the flat “feature supermarket” this hierarchy replaced.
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
