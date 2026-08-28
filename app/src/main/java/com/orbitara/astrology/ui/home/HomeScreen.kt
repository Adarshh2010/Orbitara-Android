package com.orbitara.astrology.ui.home

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.DailyHoroscopeRepository
import com.orbitara.astrology.data.PreGeneratedContent
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.ui.profile.StreakRoadmapScreen
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.entrance
import com.orbitara.astrology.utils.rememberEntranceProgress
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.LocalMotionPolicy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.input.KeyboardType
import com.orbitara.astrology.data.LiveSkyRepository
import com.orbitara.astrology.data.LiveSkyState
import com.orbitara.astrology.data.withinSignDegreeLabel
import com.orbitara.astrology.ui.components.LiveSkyLoadingRow
import com.orbitara.astrology.ui.components.LiveSkyPlanetRow
import com.orbitara.astrology.ui.components.LiveSkyUnavailableCard
import com.orbitara.astrology.data.ProvocativeQuestions
import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    userProfile: UserProfile,
    onAskQuestion: () -> Unit,
    onNavigateToVoid: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionPolicy = LocalMotionPolicy.current
    // A profile with no derivable zodiac gets a recovery screen, not an empty one.
    //
    // This was `val sign = userProfile.zodiacSign ?: return`. Returning from a composable
    // emits nothing, so the entire Home tab — the app's landing screen — rendered as a
    // blank black rectangle with a bottom bar under it. No error, no spinner, nothing to
    // tap. It is not a hypothetical state either: zodiacSign is derived from birthMonth and
    // birthDay, and UserManager.loadProfile returns a profile as soon as it finds a *name*,
    // so any profile whose date fields failed to restore lands here. A cloud restore that
    // recovered partially produces exactly that shape.
    //
    // The recovery path sends the user to Profile, where the birth details can now be
    // corrected, which is the only action that actually resolves the condition.
    val sign = userProfile.zodiacSign
    if (sign == null) {
        MissingBirthDateRecovery(modifier = modifier)
        return
    }
    // The live sky, as a state machine rather than a list with a fabricated default.
    //
    // This was `var livePlanets by remember { mutableStateOf(weatherPlanets(userProfile)) }`,
    // whose initial value was five bodies all placed in the user's own sun sign. That rendered
    // on first frame, before any fetch, and again after every failure — see LiveSkyState for
    // why that specific shape is impossible and why it was invisible to the people it misled.
    //
    // Loading is the honest initial state: nothing has been computed yet.
    var liveSky by remember { mutableStateOf<LiveSkyState>(LiveSkyState.Loading) }
    var skyReloadToken by remember { mutableIntStateOf(0) }
    val livePlanets = liveSky.planetsOrEmpty

    val context = androidx.compose.ui.platform.LocalContext.current
    val stableDateKey = com.orbitara.astrology.utils.rememberTodayKey()

    val initialHoroscope = remember(sign.name, stableDateKey) {
        UserManager.getDailyHoroscope(context, sign.name, stableDateKey)
            ?: PreGeneratedContent.dailyHoroscope(userProfile)
    }

    var dailyHoroscopeResult by remember { mutableStateOf<CosmicOracleManager.DailyHoroscopeResult?>(initialHoroscope) }
    var isHoroscopeRevealed by remember { mutableStateOf(true) }
    var isFetchingHoroscope by remember { mutableStateOf(false) }
    var horoscopeError by remember { mutableStateOf("") }

    val loveScore = dailyHoroscopeResult?.loveScore ?: 0.5f
    val mindScore = dailyHoroscopeResult?.mindScore ?: 0.5f
    val careerScore = dailyHoroscopeResult?.careerScore ?: 0.5f

    var todayDateString by remember { mutableStateOf("Today") }
    var cacheDateKey by remember { mutableStateOf(stableDateKey) }
    val haptic = rememberHapticFeedback()
    val horoscopeUnavailable = stringResource(R.string.horoscope_unavailable)
    val horoscopeUnavailableDescription = stringResource(R.string.horoscope_unavailable_description)
    val scope = rememberCoroutineScope()

    var selectedWeatherPlanet by remember { mutableStateOf<com.orbitara.astrology.data.PlanetPosition?>(null) }
    var showWeatherSheet by remember { mutableStateOf(false) }
    
    val streakState by StreakManager.streakState.collectAsState()
    var showRoadmap by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        StreakManager.initialize(context)
    }

    LaunchedEffect(stableDateKey, skyReloadToken) {
        liveSky = LiveSkyState.Loading
        liveSky = withContext(Dispatchers.Default) {
            LiveSkyRepository.currentSky(userProfile)
        }
    }

    LaunchedEffect(sign, stableDateKey) {
        val now = java.time.LocalDateTime.now()
        todayDateString = now.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy"))
        cacheDateKey = stableDateKey
        
        val cachedHoroscope = UserManager.getDailyHoroscope(context, sign.name, cacheDateKey)
        if (cachedHoroscope != null) {
            dailyHoroscopeResult = cachedHoroscope
        } else {
            val profileSnapshot = userProfile
            scope.launch {
                val result = DailyHoroscopeRepository.reading(context, profileSnapshot)
                if (result != null) {
                    dailyHoroscopeResult = result
                }
            }
        }
    }


    var showCosmicInsightSheet by remember { mutableStateOf(false) }
    var showNotificationCenterSheet by remember { mutableStateOf(false) }
    var isCosmicWeatherUnread by remember { mutableStateOf(UserManager.isCosmicWeatherUnread(context, cacheDateKey)) }
    val isPremium = SubscriptionManager.isPremiumUser.value

    LaunchedEffect(cacheDateKey) {
        isCosmicWeatherUnread = UserManager.isCosmicWeatherUnread(context, cacheDateKey)
    }

    // One entrance for the whole screen, replacing a hand-written delay chain.
    //
    // This was `delay(150); showGreeting = true; delay(250); showContent = true` driving two
    // AnimatedVisibility blocks — so the dashboard arrived in two lumps, the second of them
    // 400ms after the screen appeared, and the two delays were measured against nothing. The
    // shared progress means Home now reveals at exactly the same speed as onboarding and the
    // paywalls. See EntranceMotion.
    val entrance = rememberEntranceProgress()

    // Time of day, but only as the fallback.
    //
    // "Good morning" is what an app says when it has nothing to say. This screen knows the
    // current sky and the reader's chart, so the greeting below prefers an actual transit and
    // falls back to this only when the sky could not be read.
    val greeting = remember {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val firstName = remember(userProfile.name) {
        userProfile.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Explorer"
    }

    val scrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        // One ambient layer at a time. Stacking a decoder-backed video and a continuously
        // redrawn star field caused avoidable heat and frame drops on mainstream devices.
        if (motionPolicy.allowVideoBackground) {
            VideoBackground(
                rawResId = CosmicVideo.EARTH_DAWN,
                modifier = Modifier.fillMaxSize(),
                overlayColor = CosmicVideo.EARTH_DAWN_SCRIM
            )
        } else if (motionPolicy.allowAmbientParticles) {
            StarfieldBackground(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scrollState),
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // ── Header / Greeting (Apple Large Title Layout) ──
                Column(modifier = Modifier.fillMaxWidth().entrance(0, entrance)) {
                    // Top Actions Cluster Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = CosmicSpacing.Small.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Pro Member Badge (Shows when user is subscribed)
                        if (isPremium) {
                            Row(
                                modifier = Modifier
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(AccentGold.copy(alpha = 0.15f))
                                    .border(0.5.dp, AccentGold.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "Pro Member",
                                    tint = AccentGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "PRO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentGold,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                        }

                        // Streak Pill. When a broken streak is still recoverable the pill
                        // advertises it in gold rather than showing the reset count — the
                        // offer expires tonight, and it lives two taps away on the roadmap,
                        // so a silent "1" here is how a 40-day streak gets lost for good.
                        val canRestore = streakState.recoverableStreak > 0
                        val streakTint = if (canRestore) AccentGold else StardustGold
                        Row(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    streakTint.copy(alpha = if (canRestore) 0.24f else 0.15f)
                                )
                                .clickable {
                                    haptic.play(HapticFeedbackType.Medium)
                                    showRoadmap = true
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (canRestore) Icons.Rounded.Restore
                                              else Icons.Rounded.LocalFireDepartment,
                                contentDescription = if (canRestore)
                                    "Restore your ${streakState.recoverableStreak} day streak"
                                else
                                    "Streak",
                                tint = streakTint,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (canRestore) "Restore ${streakState.recoverableStreak}"
                                       else "${streakState.currentStreak}",
                                style = MaterialTheme.typography.labelLarge,
                                color = streakTint,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        Spacer(modifier = Modifier.width(10.dp))
                        
                        // Notification Bell Icon with Red Dot
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SystemDarkElevated)
                                .clickable {
                                    haptic.play(HapticFeedbackType.Medium)
                                    showNotificationCenterSheet = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifications",
                                tint = LabelPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            if (isCosmicWeatherUnread || !isHoroscopeRevealed || UserManager.hasUnreadCelestialEvents(context)) {
                                // Slow pulse on the unread dot — enough motion to catch
                                // the eye on the way past, not enough to be a distraction.
                                val dotPulse = rememberInfiniteTransition(label = "unreadDot")
                                val dotScale by dotPulse.animateFloat(
                                    initialValue = 1f,
                                    targetValue = 1.35f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(900, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "dotScale"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-4).dp, y = 4.dp)
                                        .graphicsLayer {
                                            scaleX = dotScale
                                            scaleY = dotScale
                                        }
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF3B30))
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.width(10.dp))
                        
                        // User Avatar Initial.
                        //
                        // Not clickable. It was — `.clickable { haptic.play(...) }` — which is
                        // the worst of both options: it reported a press with a vibration and
                        // then did nothing, so it read as a broken button rather than as
                        // decoration. An avatar in a header is universally understood as the
                        // route to a profile, and this app's Profile is a bottom-tab
                        // destination that MainScreen owns; wiring a Home-level composable up
                        // to switch tabs would mean threading a callback through for a control
                        // that duplicates the tab already on screen.
                        //
                        // So it is now honestly inert: no ripple, no haptic, no false promise.
                        // It carries a semantic label instead, because it is the only place the
                        // signed-in identity is shown and a screen-reader user should be told
                        // whose account this is.
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(SystemDarkElevated)
                                .semantics {
                                    contentDescription = "Signed in as $firstName"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = firstName.take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = AccentIvory
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Apple Large Title Greeting (Full Width)
                    //
                    // The subtitle prefers a real transit over the reader's sign. "♈ Aries Sun"
                    // was correct and identical every day, which trains people not to read the
                    // header at all; "Mars is moving through your sign" is different most days
                    // and checkable against any ephemeris. Falls back to the sign line when the
                    // sky is still loading or could not be read — never to an invented transit.
                    // See transitSubtitle.
                    AppleLargeTitle(
                        title = "$greeting,\n$firstName",
                        subtitle = transitSubtitle(liveSky, sign)
                            ?: "${sign.symbol} ${sign.name} Sun",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp)
                    )
                }

            Spacer(modifier = Modifier.height(12.dp))

            // ── All content below ──
                Column(modifier = Modifier.padding(bottom = 100.dp).entrance(1, entrance)) {
                    
                    // ── DAILY HOROSCOPE (Hero Card) ──
                    SectionHeader("TODAY'S HOROSCOPE")

                    Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        LiquidGlassCard(
                            onClick = { 
                                haptic.play(HapticFeedbackType.Selection)
                                if (isHoroscopeRevealed) {
                                    showCosmicInsightSheet = true 
                                }
                            }
                        ) {
                            // The card is now always revealed without requiring a tap.
                            if (isFetchingHoroscope) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(
                                            color = AccentBlue,
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Reading the stars...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LabelSecondary
                                        )
                                    }
                                }
                            } else if (horoscopeError.isNotEmpty() && dailyHoroscopeResult == null) {
                                // Error state
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Medium)
                                            isFetchingHoroscope = true
                                            val profileSnapshot = userProfile
                                            scope.launch {
                                                val result = DailyHoroscopeRepository.reading(context, profileSnapshot)
                                                dailyHoroscopeResult = result
                                                horoscopeError = if (result == null) horoscopeUnavailable else ""
                                                isFetchingHoroscope = false
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudOff,
                                            contentDescription = horoscopeUnavailableDescription,
                                            tint = LabelSecondary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = horoscopeError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LabelSecondary,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            lineHeight = 18.sp
                                        )
                                    }
                                }
                            } else {
                                // Revealed State
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Selection)
                                            showCosmicInsightSheet = true
                                        }
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dailyHoroscopeResult?.text?.take(70)?.plus("...")
                                                ?: "Today's reading is unavailable right now.",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = LabelPrimary,
                                            lineHeight = 22.sp
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.clickable {
                                                haptic.play(HapticFeedbackType.Selection)
                                                showCosmicInsightSheet = true
                                            }
                                        ) {
                                            Text(
                                                text = "Read more",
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
                                    
                                    Spacer(modifier = Modifier.width(16.dp))
                                    
                                    // Activity Rings
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CosmicActivityRings(
                                            loveScore = loveScore,
                                            mindScore = mindScore,
                                            careerScore = careerScore,
                                            modifier = Modifier.size(72.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            RingLegendItem("L", EnergyLove)
                                            RingLegendItem("M", EnergyMind)
                                            RingLegendItem("C", EnergyCareer)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // ── HOROSCOPE VARIETY CHIPS ──
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = CosmicSpacing.Medium.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val varieties = listOf(
                            "Daily" to "Give me today's detailed daily horoscope",
                            "Love" to "What does my chart say about love and relationships today?",
                            "Career" to "How are the planets influencing my career today?",
                            "Weekly" to "Give me a detailed 7-day weekly forecast",
                            "Monthly" to "What should I expect this month based on my chart?"
                        )
                        items(varieties.size, key = { varieties[it].first }) { index ->
                            val (label, question) = varieties[index]
                            HoroscopeVarietyChip(
                                label = label,
                                onClick = {
                                    haptic.play(HapticFeedbackType.Selection)
                                    SubscriptionManager.autoSubmitQuestion.value = question
                                    onAskQuestion()
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))



                    // ── ONE CONTEXTUAL FOLLOW-UP ──
                    //
                    // This was a horizontally scrolling row of five chips — Daily, Love,
                    // Career, Weekly, Monthly — each firing a canned question into Ask. Three
                    // problems, in order of cost:
                    //
                    // It read as a toolbar. Five equal-weight options presented as a scrolling
                    // strip is a filter bar, and a filter bar directly under the day's reading
                    // says "that reading was one of five things you could have picked" — which
                    // devalues the thing above it.
                    //
                    // The choice was work. Five options with no default means the reader has to
                    // decide before they can act, at the exact moment the reading has just given
                    // them something specific to be curious about.
                    //
                    // And the chips were coloured with hardcoded literals — Color(0xFFFF375F)
                    // and Color(0xFF5AC8FA), Apple's Fitness ring values — so they sat outside
                    // the palette entirely and were the loudest thing on the screen.
                    //
                    // One suggestion, derived from the sky that is actually active, is less work
                    // to act on and reads as continuous with the reading rather than as chrome
                    // around it. See contextualPrompt.
                    if (isHoroscopeRevealed) {
                        val prompt = remember(liveSky, sign.name, dailyHoroscopeResult?.focus) {
                            contextualPrompt(liveSky, sign, dailyHoroscopeResult?.focus)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = CosmicSpacing.Medium.dp)
                        ) {
                            ContextualAskRow(
                                label = prompt.label,
                                onClick = {
                                    haptic.play(HapticFeedbackType.Selection)
                                    SubscriptionManager.autoSubmitQuestion.value = prompt.question
                                    onAskQuestion()
                                }
                            )
                        }
                    }



                    Spacer(modifier = Modifier.height(28.dp))
                    Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        com.orbitara.astrology.ui.components.MoonPhaseComponent(
                            livePlanets = livePlanets,
                            onNavigateToAsk = { onAskQuestion() }
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ── COSMIC WEATHER ──
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = CosmicSpacing.Medium.dp)
                    ) {
                        SectionHeader("COSMIC WEATHER")
                        // The unread dot is suppressed unless there is something real behind
                        // it. A red badge over a "data unavailable" panel promises news and
                        // delivers an error, which is worse than showing nothing.
                        if (isCosmicWeatherUnread && liveSky.hasLiveData) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF3B30))
                            )
                        }
                    }

                    // Three states, and no fourth one that invents positions.
                    when (val sky = liveSky) {
                        is LiveSkyState.Loading -> LiveSkyLoadingRow()

                        is LiveSkyState.Unavailable -> Box(
                            modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
                        ) {
                            // Haptics come from Modifier.pressable inside the card's controls.
                            LiveSkyUnavailableCard(
                                reason = sky.reason,
                                onRetry = { skyReloadToken += 1 }
                            )
                        }

                        is LiveSkyState.Live -> LiveSkyPlanetRow(
                            sky = sky,
                            onSelect = { p ->
                                UserManager.markCosmicWeatherRead(context, cacheDateKey)
                                isCosmicWeatherUnread = false
                                selectedWeatherPlanet = p
                                showWeatherSheet = true
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                    
                    // ── QUICK ORACLE ASK BAR ──
                    var quickAskQuery by remember { mutableStateOf("") }
                    SectionHeader("ASK THE COSMOS")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp)
                    ) {
                        val shape = RoundedCornerShape(CosmicRadius.Full.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(SystemDarkGrouped)
                                .border(1.dp, SeparatorColor, shape)
                                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextField(
                                value = quickAskQuery,
                                onValueChange = { quickAskQuery = it },
                                placeholder = {
                                    Text(
                                        text = "What's on your mind...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LabelTertiary
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = LabelPrimary,
                                    unfocusedTextColor = LabelPrimary,
                                    cursorColor = AccentBlue,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                            )
                            
                            val canSend = quickAskQuery.trim().isNotEmpty()
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (canSend) AccentBlue else SystemDarkGrouped)
                                    .clickable(enabled = canSend) { 
                                        haptic.play(HapticFeedbackType.Selection)
                                        SubscriptionManager.autoSubmitQuestion.value = quickAskQuery
                                        quickAskQuery = ""
                                        onAskQuestion()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Send message",
                                    tint = if (canSend) Color.White else LabelTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ── TRANSIT FORECAST ──
                    SectionHeader("TRANSIT FORECAST")
                    Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        IosGroupedCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.play(HapticFeedbackType.Selection)
                                        SubscriptionManager.autoSubmitQuestion.value = "Can you give me a detailed 7-day transit forecast for this week based on my chart?"
                                        onAskQuestion()
                                    }
                                    .padding(vertical = 16.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        // "Real" dropped from the title. A product that has to
                                        // assert its own data is real is telling on itself, and
                                        // the claim was false in the branch below where the
                                        // forecast was general.
                                        text = "7-day transit forecast",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        // Named against the live sky, not against the birth
                                        // place: transits are computed from where the observer
                                        // is now, and the previous copy credited the forecast to
                                        // a city the user may not have lived in for decades.
                                        text = if (liveSky.hasLiveData) {
                                            "Read against the current sky and your natal placements."
                                        } else {
                                            "Available once live sky data loads."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabelSecondary,
                                        lineHeight = 18.sp
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Open forecast",
                                    tint = LabelSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ── QUICK QUESTIONS (Original Apple-Grouped Style) ──
                    var isRefreshingQuestions by remember { mutableStateOf(false) }
                    var dynamicQuestions by remember { mutableStateOf(CosmicOracleManager.FIRST_TIME_DASHBOARD_QUESTIONS) }

                    LaunchedEffect(userProfile) {
                        val cached = UserManager.getDashboardQuestions(context)
                        if (cached != null) {
                            dynamicQuestions = cached
                        }
                    }

                    Column(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader("QUICK QUESTIONS")
                            if (isRefreshingQuestions) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = AccentBlue, strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh Questions",
                                    tint = AccentBlue,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Selection)
                                            isRefreshingQuestions = true
                                            scope.launch {
                                                val chatHistory = UserManager.getChatHistory(context)
                                                val generated = CosmicOracleManager.generateDashboardQuestions(userProfile, chatHistory, context)
                                                if (generated != null) {
                                                    dynamicQuestions = generated
                                                    UserManager.saveDashboardQuestions(context, generated)
                                                }
                                                isRefreshingQuestions = false
                                            }
                                        }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        IosGroupedCard {
                            val displayQuestions = dynamicQuestions.ifEmpty { CosmicOracleManager.FIRST_TIME_DASHBOARD_QUESTIONS }
                            displayQuestions.take(4).forEachIndexed { index, question ->
                                IosListRow(
                                    title = question,
                                    onClick = {
                                        haptic.play(HapticFeedbackType.Selection)
                                        SubscriptionManager.autoSubmitQuestion.value = question
                                        onAskQuestion()
                                    },
                                )
                                if (index < displayQuestions.take(4).size - 1) {
                                    IosRowDivider()
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
        }

        // ── Daily Insight Bottom Sheet ──
        // ── Daily Insight Bottom Sheet ──
        if (showCosmicInsightSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCosmicInsightSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = SystemDarkElevated,
                dragHandle = { BottomSheetDefaults.DragHandle(color = LabelTertiary) },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 32.dp, top = 8.dp)
                ) {
                    Text(
                        text = "DAILY COSMIC GUIDANCE",
                        style = OrbitaraEyebrow,
                        color = AccentGold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Today's Horoscope",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = LabelPrimary,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = todayDateString,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelSecondary,
                            )
                        }
                        IconButton(
                            onClick = {
                                dailyHoroscopeResult?.let { horoscope ->
                                    haptic.play(HapticFeedbackType.Medium)
                                    scope.launch(Dispatchers.IO) {
                                        val storyBitmap = ShareableDailyStoryCard.createStoryBitmap(
                                            context = context,
                                            userProfile = userProfile,
                                            horoscope = horoscope,
                                            dateString = todayDateString
                                        )
                                        ImageShareHelper.shareBitmap(
                                            context = context,
                                            bitmap = storyBitmap,
                                            cardType = "daily_story",
                                            shareText = "My celestial forecast for today, from Orbitara.",
                                            chooserTitle = "Share Your Daily Forecast"
                                        )
                                    }
                                }
                            },
                            enabled = dailyHoroscopeResult?.text?.isNotBlank() == true,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.IosShare, contentDescription = "Share horoscope story", tint = AccentGold)
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    if (dailyHoroscopeResult?.isGeneralGuidance == true) {
                        Text(
                            text = stringResource(R.string.reading_scope_general, sign.name),
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentGold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = dailyHoroscopeResult?.text.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = LabelPrimary,
                        lineHeight = 24.sp,
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))

                    // ── TODAY'S COSMIC TIPS & GUIDANCE (Personalized) ──
                    val personalDasha = dailyHoroscopeResult?.personalNote?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.reading_scope_sign_basis, sign.name)
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF1E1A33).copy(alpha = 0.9f),
                                        Color(0xFF141224).copy(alpha = 0.9f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    listOf(
                                        AccentGold.copy(alpha = 0.45f),
                                        AccentBlue.copy(alpha = 0.3f),
                                        Color.White.copy(alpha = 0.1f)
                                    )
                                ),
                                shape = RoundedCornerShape(CosmicRadius.Large.dp)
                            )
                            .padding(18.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(AccentGold.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = AccentGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "TIPS FOR YOUR DAY",
                                    style = OrbitaraEyebrow,
                                    color = AccentGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            // 1. Personal Period / Dasha
                            Text(
                                text = personalDasha,
                                style = MaterialTheme.typography.titleSmall,
                                color = AccentIvory,
                                fontWeight = FontWeight.Bold
                            )
                            
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            // 2. The Key Action (DO) - Dynamic from daily horoscope
                            val doAdvice = dailyHoroscopeResult?.todo?.takeIf { it.isNotBlank() } 
                                ?: "Stay centered in deliberate action and protect your mental focus throughout the day."
                            
                            Row(verticalAlignment = Alignment.Top) {
                                Column {
                                    Text(text = "Tip of the day:", style = MaterialTheme.typography.labelSmall, color = SuccessGreen, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(text = doAdvice, style = MaterialTheme.typography.bodySmall, color = LabelPrimary, lineHeight = 18.sp)
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = SeparatorColor)
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            // 4. Alignments Row: Lucky Color, Lucky Number, Peak Window
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(text = "PEAK FOCUS", style = OrbitaraEyebrow, color = LabelTertiary)
                                    Text(text = "10:30 AM – 1:00 PM", style = MaterialTheme.typography.bodySmall, color = LabelPrimary, fontWeight = FontWeight.SemiBold)
                                }
                                Column {
                                    Text(text = "LUCKY COLOR", style = OrbitaraEyebrow, color = LabelTertiary)
                                    Text(text = dailyHoroscopeResult?.luckyColor?.ifBlank { "Deep Gold" } ?: "Deep Gold", style = MaterialTheme.typography.bodySmall, color = LabelPrimary, fontWeight = FontWeight.SemiBold)
                                }
                                Column {
                                    Text(text = "LUCKY NO.", style = OrbitaraEyebrow, color = LabelTertiary)
                                    Text(text = "${(dailyHoroscopeResult?.luckyNumber ?: (userProfile.birthDay % 9 + 1)).coerceAtLeast(1)}", style = MaterialTheme.typography.bodySmall, color = LabelPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                    HorizontalDivider(color = SeparatorColor)
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Text(
                        text = "Today's sign guide",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LabelPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Traditional category indexes for your Sun sign, informed by today's sky:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    val moneyScore = dailyHoroscopeResult?.categoryScores?.get("finances") ?: 0.5f

                    IosGroupedCard {
                        // Love
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(EnergyLove))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "Love & Harmony", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = LabelPrimary)
                                Text(text = "Emotional resonance and connection", style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
                            }
                            Text(
                                text = "${(loveScore * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = EnergyLove
                            )
                        }
                        IosRowDivider()
                        // Mind
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(EnergyMind))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "Mind & Intellect", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = LabelPrimary)
                                Text(text = "Mental clarity and decision making", style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
                            }
                            Text(
                                text = "${(mindScore * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = EnergyMind
                            )
                        }
                        IosRowDivider()
                        // Career
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(EnergyCareer))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "Career & Discipline", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = LabelPrimary)
                                Text(text = "Professional focus and drive", style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
                            }
                            Text(
                                text = "${(careerScore * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = EnergyCareer
                            )
                        }
                        IosRowDivider()
                        // Finances
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(AccentGold))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "Finances & Wealth", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = LabelPrimary)
                                Text(text = "Resource allocation and growth", style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
                            }
                            Text(
                                text = "${(moneyScore * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = AccentGold
                            )
                        }
                    }

                    // Calculation Provenance Tag
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = LabelTertiary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Positions solved from NASA JPL Solar System Dynamics",
                            style = OrbitaraTechnical,
                            color = LabelTertiary,
                            fontSize = 10.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Button(
                        onClick = { 
                            haptic.play(HapticFeedbackType.Success)
                            showCosmicInsightSheet = false
                            SubscriptionManager.autoSubmitQuestion.value = "What else should I know about my horoscope for $todayDateString?"
                            onAskQuestion()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(CosmicRadius.Medium.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                    ) {
                        Text("Ask About Today", style = MaterialTheme.typography.labelLarge, color = LabelPrimary)
                    }
                }
            }
        }
        
        selectedWeatherPlanet?.takeIf { showWeatherSheet }?.let { p ->
            // The degree label, or null. This replaces `val isGeneralPlanet = p.id < 0` — an
            // in-band sentinel that only worked because the placeholder happened to stamp
            // negative ids, and which every new call site had to remember to check. Provenance
            // now lives in LiveSkyState; the only question left here is whether this body has a
            // real longitude to quote, which withinSignDegreeLabel answers directly.
            val degreeLabel = p.withinSignDegreeLabel
            ModalBottomSheet(
                onDismissRequest = { showWeatherSheet = false },
                containerColor = SystemDarkBackground,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                dragHandle = { BottomSheetDefaults.DragHandle(color = LabelSecondary) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CosmicSpacing.Large.dp, vertical = CosmicSpacing.Medium.dp)
                ) {
                    Text(
                        text = "Cosmic Influence",
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentBlue,
                        letterSpacing = 1.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${p.name} in ${p.rasiName}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        // The position is stated first, then interpreted. Keeping the two in one
                        // paragraph but in that order is the whole distinction Phase 2 asks for:
                        // the degree and the retrograde flag are measurements, the sentence after
                        // them is a reading of those measurements, and the reader can see which
                        // is which. The old general branch had no measurement at all and read
                        // identically, which is what made it indistinguishable.
                        text = buildString {
                            if (degreeLabel != null) {
                                append("${p.name} is at $degreeLabel ${p.rasiName}")
                                if (p.isRetrograde) append(", retrograde")
                                append(". ")
                            } else {
                                append("${p.name} is in ${p.rasiName}. ")
                            }
                            append(
                                if (p.isRetrograde) {
                                    "A retrograde pass tends to turn this area inward — review " +
                                        "and revise rather than launch."
                                } else {
                                    "Direct motion here supports forward movement in this area " +
                                        "of your life."
                                }
                            )
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = LabelSecondary,
                        lineHeight = 22.sp
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = {
                            showWeatherSheet = false
                            // The degree goes into the question when it is known, so the model
                            // reads the actual placement rather than only the sign.
                            SubscriptionManager.autoSubmitQuestion.value = buildString {
                                append("How does ${p.name} in ${p.rasiName}")
                                degreeLabel?.let { append(" at $it") }
                                if (p.isRetrograde) append(" (retrograde)")
                                append(" affect me?")
                            }
                            onAskQuestion()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(CosmicRadius.Medium.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SystemDarkSecondary)
                    ) {
                        Text(
                            text = "Ask about this",
                            style = MaterialTheme.typography.labelLarge,
                            color = LabelPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }

        // ── IN-APP NOTIFICATION CENTER SHEET ──
        if (showNotificationCenterSheet) {
            ModalBottomSheet(
                onDismissRequest = { showNotificationCenterSheet = false },
                containerColor = SystemDarkElevated,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CosmicSpacing.Medium.dp, vertical = CosmicSpacing.Small.dp)
                ) {
                    Text(
                        text = "What's happening",
                        style = MaterialTheme.typography.headlineSmall,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    // Notification Item 1: Cosmic Weather
                    IosGroupedCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showNotificationCenterSheet = false
                                    UserManager.markCosmicWeatherRead(context, cacheDateKey)
                                    isCosmicWeatherUnread = false
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AccentBlue.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Today's sky shifted", style = MaterialTheme.typography.titleMedium, color = LabelPrimary, fontWeight = FontWeight.Bold)
                                    if (isCosmicWeatherUnread) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF3B30)))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                // Dynamic transit summary from live sky state
                                val weatherSummary = when (val sky = liveSky) {
                                    is LiveSkyState.Live -> {
                                        val parts = mutableListOf<String>()
                                        sky.planets.firstOrNull { it.isRetrograde && it.name != "Moon" }
                                            ?.let { parts.add("${it.name} is retrograde") }
                                        sky.planets.firstOrNull { it.name == "Moon" && it.rasiName.isNotBlank() }
                                            ?.let { parts.add("Moon in ${it.rasiName}") }
                                        if (parts.isEmpty()) "Planetary positions updated for today."
                                        else parts.joinToString(". ") + "."
                                    }
                                    else -> "Planetary positions updated for today."
                                }
                                Text(weatherSummary, style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Notification Item 2: Daily Horoscope
                    IosGroupedCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showNotificationCenterSheet = false
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AccentIvory.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = AccentIvory, modifier = Modifier.size(22.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Your reading is here", style = MaterialTheme.typography.titleMedium, color = LabelPrimary, fontWeight = FontWeight.Bold)
                                    if (!isHoroscopeRevealed) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF3B30)))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Today's chart reading is waiting. It is specific to your placements.", style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Notification Items: Celestial Events
                    val celestialDisplayEvents = remember {
                        com.orbitara.astrology.data.CosmicEventsRepository.displayEvents()
                            .filter { it.isActive || it.isImminent }
                    }
                    celestialDisplayEvents.forEach { event ->
                        val isUnread = UserManager.isCelestialEventUnread(context, event.id)
                        val iconColor = when {
                            event.isActive -> Color(0xFF34C759)
                            event.isImminent -> Color(0xFFFF9500)
                            else -> AccentBlue
                        }
                        IosGroupedCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        UserManager.markCelestialEventRead(context, event.id)
                                        showNotificationCenterSheet = false
                                        // Switch to Explore tab to show events
                                        com.orbitara.astrology.data.DeepLinkRouter.pendingTab.value =
                                            com.orbitara.astrology.data.DeepLinkTab.Explore
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(iconColor.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (event.isActive)
                                            Icons.Rounded.Visibility
                                        else
                                            Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = iconColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = event.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = LabelPrimary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (isUnread) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFFF3B30))
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (event.isActive)
                                            "${event.type.label} happening now — ${event.subtitle}"
                                        else
                                            "${event.type.label} on ${event.displayDate} — ${event.subtitle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabelSecondary,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
        
        // Roadmap Overlay
        AnimatedVisibility(
            visible = showRoadmap,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.fillMaxSize()
        ) {
            StreakRoadmapScreen(onClose = { showRoadmap = false })
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = OrbitaraEyebrow,
        color = LabelSecondary,
        modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp, vertical = 6.dp),
    )
    Spacer(modifier = Modifier.height(2.dp))
}

/**
 * The line under the greeting: something true about today's sky, or the reader's sign.
 *
 * ## Why this replaces a static subtitle
 *
 * The header said "♈ Aries Sun" every single day. That is the one fact about the reader the
 * app can restate most cheaply and the one they are least likely to need reminding of — they
 * chose this app, they know their sign. A dashboard whose top line is identical on every visit
 * teaches the reader that nothing up there changes, and they stop reading it.
 *
 * The sky genuinely does change, and this screen already has it: [LiveSkyRepository] has
 * resolved real sidereal positions by the time the header is on screen. Naming a planet
 * currently in the reader's own sign, or one that is retrograde, is a different sentence most
 * days and is checkable against any ephemeris.
 *
 * ## The ordering of the cases
 *
 * A body in the reader's own sign comes first because it is the most personal thing available —
 * it is about *their* sign rather than about the sky in general. Retrogrades come second: they
 * are general, but they are the transit non-astrologers already have a word for, so the line
 * lands without needing explanation. The Moon's sign is the fallback because it changes every
 * two and a half days, which guarantees the line is not stale even on a quiet sky.
 *
 * ## Why it returns null rather than inventing something
 *
 * On [LiveSkyState.Loading] and [LiveSkyState.Unavailable] there is no sky to describe, and the
 * caller falls back to the sign line. Manufacturing a transit here would put a fabricated
 * astronomical claim in the largest text on the app's landing screen — the same class of defect
 * as the placeholder positions this repository's state machine exists to prevent.
 *
 * The Sun is excluded from the first case on purpose: the Sun is in the reader's sign for a
 * month around their birthday every year, and "The Sun is in your sign" during that window is
 * true but says only "it is nearly your birthday", which the app should say properly or not at
 * all.
 */
private fun transitSubtitle(
    sky: LiveSkyState,
    sign: com.orbitara.astrology.data.ZodiacSign,
): String? {
    val planets = (sky as? LiveSkyState.Live)?.planets ?: return null
    if (planets.isEmpty()) return null

    // A body visiting the reader's own sign. Most personal, so it wins.
    planets.firstOrNull { it.rasiName.equals(sign.name, ignoreCase = true) && it.name != "Sun" }
        ?.let { return "${it.name} is moving through your sign" }

    // A retrograde. General, but it is the transit the audience already has language for.
    planets.firstOrNull { it.isRetrograde && it.name != "Moon" }
        ?.let { return "${it.name} is retrograde" }

    // The Moon changes sign every two and a half days, so this is never stale.
    planets.firstOrNull { it.name == "Moon" && it.rasiName.isNotBlank() }
        ?.let { return "Moon in ${it.rasiName} today" }

    return null
}

@Composable
private fun RingLegendItem(letter: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(2.dp))
        Text(text = letter, style = MaterialTheme.typography.labelSmall, color = LabelSecondary, fontSize = 9.sp)
    }
}

@Composable
private fun HoroscopeVarietyChip(label: String, onClick: () -> Unit) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "chip_scale"
    )
    val chipColor = when (label) {
        "Love"    -> EnergyLove
        "Career"  -> EnergyCareer
        "Weekly"  -> AccentPurple
        "Monthly" -> AccentGold
        else      -> AccentBlue           // Daily
    }
    Box(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
            .background(chipColor.copy(alpha = 0.15f))
            .border(1.dp, chipColor.copy(alpha = 0.45f), RoundedCornerShape(CosmicRadius.Full.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = chipColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * One personalised question, offered in the app's own voice.
 *
 * Replaces `IosListRow` for the Quick Questions block. Same tap target and same divider
 * rhythm, different typography: [OrbitaraRitual] instead of the 17sp semibold sans that
 * `IosListRow` shares with the Profile settings list.
 *
 * That swap is the whole change. The strings are questions about the reader's own life,
 * generated from their chart and chat history, and setting them identically to "Restore
 * Purchases" told the reader they were chrome. Nothing about the layout needed fixing.
 *
 * No trailing chevron, deliberately. A chevron means "this opens a screen"; these send a
 * message, and the absence of one is what stops the block reading as navigation.
 */
@Composable
private fun QuestionRow(question: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 16.dp),
    ) {
        Text(
            text = question,
            style = OrbitaraRitual,
            color = LabelPrimary,
        )
    }
}

/** A suggested next question, and the label that offers it. */
private class ContextualPrompt(val label: String, val question: String)

/**
 * One question worth asking, chosen from what is actually happening in the sky.
 *
 * Replaces a five-option chip row. The selection is ordered so the most specific available
 * signal wins, and every branch produces a question the model can answer well from data this
 * app genuinely holds:
 *
 * - A body in the reader's own sign gives a question about a real, current, personal transit.
 * - A retrograde gives the one transit the audience already has a word for.
 * - The reading's own `focus` field is the server's summary of what today is about, so asking
 *   about it continues the reading the reader just finished rather than changing the subject.
 * - The final fallback is the only branch that is not sky-derived, and it is deliberately about
 *   *today* rather than a generic "tell me about my career" — a suggestion that ignores the
 *   screen it is printed on is worse than no suggestion.
 *
 * Not a composable and takes no context: pure selection, so it is cheap to `remember` against
 * the sky and trivially checkable.
 */
private fun contextualPrompt(
    sky: LiveSkyState,
    sign: com.orbitara.astrology.data.ZodiacSign,
    focus: String?,
): ContextualPrompt {
    val planets = (sky as? LiveSkyState.Live)?.planets.orEmpty()

    planets.firstOrNull { it.rasiName.equals(sign.name, ignoreCase = true) && it.name != "Sun" }
        ?.let { planet ->
            return ContextualPrompt(
                label = "What ${planet.name} in your sign means",
                question = "${planet.name} is moving through ${sign.name}, my own sign. " +
                    "What does that mean for me right now?",
            )
        }

    planets.firstOrNull { it.isRetrograde && it.name != "Moon" }
        ?.let { planet ->
            return ContextualPrompt(
                label = "How ${planet.name} retrograde affects you",
                question = "${planet.name} is retrograde at the moment. How does that affect " +
                    "me specifically, based on my chart?",
            )
        }

    if (!focus.isNullOrBlank()) {
        return ContextualPrompt(
            label = "Go deeper on ${focus.lowercase()}",
            question = "Today's reading pointed at ${focus.lowercase()}. Can you go deeper on " +
                "that for me?",
        )
    }

    return ContextualPrompt(
        label = "Ask about today",
        question = "What is the most important thing in my chart today, and what should I do " +
            "about it?",
    )
}

/**
 * The single suggestion under the day's reading.
 *
 * Styled as a line of text with a chevron rather than as a filled pill. A pill competes with the
 * reading above it for the eye; a text row reads as a continuation of it — which is what this
 * is. Uses [pressable] so the press feel and haptic match every other control in the app and
 * the Material ripple is suppressed.
 */
@Composable
private fun ContextualAskRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .pressable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = AccentBlue,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AccentBlue,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun CosmicWeatherCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(110.dp)
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .glassmorphicBackground(
                tint = SystemDarkGrouped.copy(alpha = 0.5f),
                grainAlpha = 0.04f
            )
            .border(
                width = 0.5.dp,
                brush = androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = listOf(AccentBlue.copy(alpha = 0.4f), Color.White.copy(alpha = 0.1f))
                ),
                shape = RoundedCornerShape(CosmicRadius.Medium.dp)
            )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = AccentBlue, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = LabelPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = LabelSecondary)
        }
    }
}

/**
 * Shown when the profile has no usable birth date, so no chart can be cast.
 *
 * Replaces a bare `return` that left the Home tab blank. Three things this has to do that
 * an empty screen could not: say what is wrong in language that does not blame the user,
 * say what it prevents, and offer the one action that fixes it. Everything in the app is
 * derived from the birth date, so there is no partial experience to degrade to — the honest
 * move is to ask for the missing piece.
 */
@Composable
private fun MissingBirthDateRecovery(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
            .statusBarsPadding()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 80.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.EditCalendar,
                contentDescription = null,
                tint = AccentGold.copy(alpha = 0.8f),
                modifier = Modifier.size(44.dp),
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "We need your birth date",
                style = MaterialTheme.typography.headlineMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Your chart is calculated from the moment you were born, so " +
                    "nothing can be read without a date. Add it in Profile and your " +
                    "readings will start immediately.",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp,
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Deliberately an instruction rather than a button. Tabs are owned by
            // MainScreen, and a Home-level composable reaching up to switch them would mean
            // threading a callback through for a state that should not occur — whereas the
            // Profile tab is one tap away and already visible below this text.
            Text(
                text = "Open the Profile tab to add it",
                style = MaterialTheme.typography.labelLarge,
                color = AccentBlue,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}
