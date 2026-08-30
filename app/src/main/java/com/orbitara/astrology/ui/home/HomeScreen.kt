package com.orbitara.astrology.ui.home

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import com.orbitara.astrology.data.QuickQuestionsPool
import com.orbitara.astrology.data.PartnerManager
import com.orbitara.astrology.ui.partner.SetPartnerSheet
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
            ?: PreGeneratedContent.dailyHoroscope(userProfile, java.time.LocalDate.now())
    }

    var dailyHoroscopeResult by remember(sign.name, stableDateKey) {
        mutableStateOf<CosmicOracleManager.DailyHoroscopeResult?>(initialHoroscope)
    }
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
            isFetchingHoroscope = true
            val profileSnapshot = userProfile
            scope.launch {
                val result = DailyHoroscopeRepository.reading(context, profileSnapshot)
                dailyHoroscopeResult = result ?: PreGeneratedContent.dailyHoroscope(profileSnapshot, java.time.LocalDate.now())
                isFetchingHoroscope = false
            }
        }
    }


    var showCosmicInsightSheet by remember { mutableStateOf(false) }
    var showNotificationCenterSheet by remember { mutableStateOf(false) }
    var showSetPartnerSheet by remember { mutableStateOf(false) }
    var partnerRefreshTrigger by remember { mutableIntStateOf(0) }
    var isCosmicWeatherUnread by remember { mutableStateOf(UserManager.isCosmicWeatherUnread(context, cacheDateKey)) }
    val isPremium = SubscriptionManager.isPremiumUser.value
    var streakPulseTrigger by remember { mutableStateOf(0L) }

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
            hour in 5..11 -> "Good morning"
            hour in 12..16 -> "Good afternoon"
            hour in 17..22 -> "Good evening"
            else -> "Late night overthinking?"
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
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(LabelPrimary.copy(alpha = 0.12f))
                                    .border(0.5.dp, LabelPrimary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PRO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LabelPrimary,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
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
                        StreakPulseBurst(trigger = streakPulseTrigger) {
                            Row(
                                modifier = Modifier
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        streakTint.copy(alpha = if (canRestore) 0.24f else 0.15f)
                                    )
                                    .cosmicPressable {
                                        streakPulseTrigger = System.currentTimeMillis()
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
                    val wittySubtitle = remember(sign.name) {
                        val pool = listOf(
                            "The stars were gossiping about you...",
                            "Mercury is taking notes on your mood today.",
                            "Your cosmic forecast: 100% chance of drama & luck.",
                            "Venus is rooting for you today, don't mess it up!",
                            "${sign.name} season or not, you're the main character."
                        )
                        pool.random()
                    }
                    AppleLargeTitle(
                        title = "$greeting,\n$firstName",
                        subtitle = transitSubtitle(liveSky, sign)
                            ?: wittySubtitle,
                        serifTitle = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp)
                    )
                }

            Spacer(modifier = Modifier.height(12.dp))

            // ── All content below ──
                Column(modifier = Modifier.padding(bottom = 100.dp).entrance(1, entrance)) {
                    // ── LIVE SKY (Hero Card) ──
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = CosmicSpacing.Medium.dp)
                    ) {
                        SectionHeader("LIVE SKY")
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

                    when (val sky = liveSky) {
                        is LiveSkyState.Loading -> LiveSkyLoadingRow()

                        is LiveSkyState.Unavailable -> Box(
                            modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
                        ) {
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

                    Spacer(modifier = Modifier.height(16.dp))

                    // ── YOUR PERSON (SYNASTRY & LOYALTY) ──
                    Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        val existingPartner = remember(partnerRefreshTrigger) { PartnerManager.getPartner(context) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                                .background(CardBackgroundElevated)
                                .border(
                                    width = 0.5.dp,
                                    color = if (existingPartner != null) Color(0xFFFF2D55).copy(alpha = 0.5f) else StardustGold.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(CosmicRadius.Large.dp)
                                )
                                .clickable {
                                    haptic.play(HapticFeedbackType.Selection)
                                    showSetPartnerSheet = true
                                }
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF2D55).copy(alpha = 0.15f))
                                        .border(1.dp, Color(0xFFFF2D55).copy(alpha = 0.5f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = "Your Person",
                                        tint = Color(0xFFFF2D55),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (existingPartner != null) "LOCKED IN · 100% LOYALTY" else "ADD YOUR PERSON · LOVE MATCH",
                                        style = OrbitaraEyebrow,
                                        color = Color(0xFFFF2D55),
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (existingPartner != null) "Tied to ${existingPartner.name}" else "Who Holds Your Heart?",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AccentIvory,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (existingPartner != null)
                                            "Tap to view daily connection & relationship insights"
                                        else
                                            "Add their name & birthday to unlock deep compatibility insights",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabelSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Open Partner",
                                    tint = if (existingPartner != null) Color(0xFFFF2D55) else StardustGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    
                    // ── DAILY HOROSCOPE ──
                    SectionHeader("TODAY'S HOROSCOPE")
                    Text(
                        text = "Your unvarnished cosmic forecast — no sugarcoating.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp, vertical = 2.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        LiquidGlassCard(
                            modifier = Modifier
                                .celestialBreathingBorder(
                                    shape = RoundedCornerShape(CosmicRadius.Large.dp),
                                    baseColor = SeparatorColor,
                                    highlightColor = StardustGold.copy(alpha = 0.85f)
                                )
                                .cosmicPressable {
                                    if (isHoroscopeRevealed) {
                                        showCosmicInsightSheet = true
                                    }
                                },
                            onClick = null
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
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Selection)
                                            showCosmicInsightSheet = true
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    // Spaced Header Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "DAILY FOCUS · ${sign.name.uppercase()}",
                                            style = OrbitaraEyebrow,
                                            color = LabelSecondary,
                                            letterSpacing = 1.2.sp
                                        )
                                        Text(
                                            text = todayDateString,
                                            style = OrbitaraTechnical,
                                            color = LabelTertiary,
                                            fontSize = 11.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // Full-Width Generous Reading Excerpt
                                    val horoscopeExcerpt = remember(dailyHoroscopeResult?.text) {
                                        val raw = dailyHoroscopeResult?.text.orEmpty()
                                        if (raw.length > 180) raw.take(180).trimEnd() + "..." else raw.ifBlank { "Today's reading is unavailable right now." }
                                    }
                                    Text(
                                        text = horoscopeExcerpt,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontFamily = OrbitaraSerifFamily,
                                            fontSize = 19.sp,
                                            lineHeight = 28.sp,
                                            letterSpacing = 0.2.sp
                                        ),
                                        color = LabelPrimary
                                    )

                                    Spacer(modifier = Modifier.height(18.dp))

                                    // Bottom Row: "Read full reading →" and Monochrome Activity Rings
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Read full reading",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = LabelPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = LabelPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CosmicActivityRings(
                                                loveScore = loveScore,
                                                mindScore = mindScore,
                                                careerScore = careerScore,
                                                modifier = Modifier.size(42.dp),
                                                ringWidth = 4.dp,
                                                spacing = 2.dp
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                RingLegendItem("L", EnergyLove)
                                                RingLegendItem("M", EnergyMind)
                                                RingLegendItem("C", EnergyCareer)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))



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

                    Spacer(modifier = Modifier.height(14.dp))
                    // ── COMPACT ORBA ACTION ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CosmicRadius.Full.dp))
                                .background(SystemDarkElevated)
                                .border(0.5.dp, StardustGold.copy(alpha = 0.35f), RoundedCornerShape(CosmicRadius.Full.dp))
                                .clickable {
                                    haptic.play(HapticFeedbackType.Selection)
                                    onNavigateToVoid()
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(StardustGold)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Orba Sanctuary",
                                    style = OrbitaraEyebrow,
                                    color = StardustGold,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = StardustGold,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }


                    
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
                                    cursorColor = LabelPrimary,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                            )
                            
                            val canSend = quickAskQuery.trim().isNotEmpty()
                            val sendScale by animateFloatAsState(
                                targetValue = if (canSend) 1f else 0.84f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "quick_ask_send_scale"
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .scale(sendScale)
                                    .clip(CircleShape)
                                    .background(if (canSend) StardustGold else Color(0xFF1E1E24))
                                    .cosmicPressable(enabled = canSend) { 
                                        SubscriptionManager.autoSubmitQuestion.value = quickAskQuery
                                        quickAskQuery = ""
                                        onAskQuestion()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Send message",
                                    tint = if (canSend) Color(0xFF0F1014) else LabelTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ── QUICK QUESTIONS (Original Apple-Grouped Style) ──
                    var refreshCount by remember { mutableStateOf(0) }
                    val refreshRotation by animateFloatAsState(
                        targetValue = refreshCount * 360f,
                        animationSpec = spring(
                            stiffness = Spring.StiffnessLow,
                            dampingRatio = Spring.DampingRatioMediumBouncy
                        ),
                        label = "QuickQuestionsRefreshRotation"
                    )

                    val existingPartner = remember { PartnerManager.getPartner(context) }
                    val questionCategories = remember {
                        listOf("All", "Love", "Money", "Career", "Health", "Future", "Partner", "Success")
                    }
                    var selectedCategory by remember { mutableStateOf("All") }
                    var dynamicQuestions by remember(userProfile) {
                        mutableStateOf(
                            QuickQuestionsPool.getShuffledQuickQuestions(
                                userProfile = userProfile,
                                count = 4,
                                partnerName = existingPartner?.name
                            )
                        )
                    }

                    // Automatically shuffle a fresh, age-relevant set of questions every time user opens the screen
                    LaunchedEffect(userProfile, selectedCategory) {
                        val catEnum = if (selectedCategory == "All") null else QuickQuestionsPool.QuestionCategory.fromString(selectedCategory)
                        dynamicQuestions = QuickQuestionsPool.getShuffledQuickQuestions(
                            userProfile = userProfile,
                            count = 4,
                            category = catEnum,
                            partnerName = existingPartner?.name
                        )
                        UserManager.saveDashboardQuestions(context, dynamicQuestions)
                    }

                    Column(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                SectionHeader("QUICK QUESTIONS")
                                Text(
                                    text = "Tap what's keeping you awake at 2 AM. The stars already know.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LabelSecondary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Questions",
                                tint = LabelSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        rotationZ = refreshRotation
                                    }
                                    .clickable {
                                        haptic.play(HapticFeedbackType.Selection)
                                        refreshCount++
                                        val catEnum = if (selectedCategory == "All") null else QuickQuestionsPool.QuestionCategory.fromString(selectedCategory)
                                        dynamicQuestions = QuickQuestionsPool.getShuffledQuickQuestions(
                                            userProfile = userProfile,
                                            count = 4,
                                            category = catEnum,
                                            exclude = dynamicQuestions,
                                            partnerName = existingPartner?.name
                                        )
                                        UserManager.saveDashboardQuestions(context, dynamicQuestions)
                                    }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        // Category Filter Pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            questionCategories.forEach { category ->
                                val isSelected = category == selectedCategory
                                val animatedBgColor by animateColorAsState(
                                    if (isSelected) AccentGold.copy(alpha = 0.16f) else SystemDarkElevated,
                                    label = "CategoryBgAnim"
                                )
                                val animatedTextColor by animateColorAsState(
                                    if (isSelected) AccentIvory else LabelSecondary,
                                    label = "CategoryTextAnim"
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                                        .background(animatedBgColor)
                                        .border(
                                            width = if (isSelected) 1.dp else 0.5.dp,
                                            color = if (isSelected) AccentGold else SeparatorColor,
                                            shape = RoundedCornerShape(CosmicRadius.Large.dp)
                                        )
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Selection)
                                            selectedCategory = category
                                            refreshCount++
                                            val catEnum = if (category == "All") null else QuickQuestionsPool.QuestionCategory.fromString(category)
                                            dynamicQuestions = QuickQuestionsPool.getShuffledQuickQuestions(
                                                userProfile = userProfile,
                                                count = 4,
                                                category = catEnum,
                                                partnerName = existingPartner?.name
                                            )
                                            UserManager.saveDashboardQuestions(context, dynamicQuestions)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = animatedTextColor,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        AnimatedContent(
                            targetState = dynamicQuestions,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(260)) +
                                        slideInVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioLowBouncy)) { it / 4 })
                                    .togetherWith(
                                        fadeOut(animationSpec = tween(130)) +
                                                slideOutVertically(animationSpec = tween(130)) { -it / 5 }
                                    )
                            },
                            label = "QuickQuestionsAnimContent"
                        ) { questionsList ->
                            IosGroupedCard {
                                questionsList.take(4).forEachIndexed { index, question ->
                                    IosListRow(
                                        title = question,
                                        onClick = {
                                            haptic.play(HapticFeedbackType.Selection)
                                            SubscriptionManager.autoSubmitQuestion.value = question
                                            SubscriptionManager.autoCategory.value = when (selectedCategory) {
                                                "Love", "Partner" -> "Love"
                                                "Money", "Success" -> "Career"
                                                "Career" -> "Career"
                                                "Health" -> "Health"
                                                "Future" -> "Future"
                                                else -> "Astrology"
                                            }
                                            onAskQuestion()
                                        },
                                    )
                                    if (index < questionsList.take(4).size - 1) {
                                        IosRowDivider()
                                    }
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
                    val activeHoroscope = dailyHoroscopeResult ?: remember(sign.name, stableDateKey) {
                        PreGeneratedContent.dailyHoroscope(userProfile, java.time.LocalDate.now())
                    }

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
                                val horoscope = activeHoroscope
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
                            },
                            enabled = activeHoroscope.text.isNotBlank(),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.IosShare, contentDescription = "Share horoscope story", tint = AccentGold)
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    if (activeHoroscope.isGeneralGuidance) {
                        Text(
                            text = stringResource(R.string.reading_scope_general, sign.name),
                            style = MaterialTheme.typography.labelMedium,
                            color = LabelSecondary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text(
                        text = activeHoroscope.text,
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 20.sp,
                            lineHeight = 32.sp,
                            letterSpacing = 0.3.sp
                        ),
                        color = LabelPrimary,
                    )
                    
                    Spacer(modifier = Modifier.height(28.dp))

                    // ── TODAY'S COSMIC TIPS & GUIDANCE (Personalized) ──
                    val personalDasha = dailyHoroscopeResult?.personalNote?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.reading_scope_sign_basis, sign.name)
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                            .background(CardBackgroundElevated)
                            .border(
                                width = 0.5.dp,
                                color = SeparatorColor,
                                shape = RoundedCornerShape(CosmicRadius.Large.dp)
                            )
                            .padding(20.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(LabelPrimary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = LabelPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "TIPS FOR YOUR DAY",
                                    style = OrbitaraEyebrow,
                                    color = LabelPrimary,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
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
                        shape = androidx.compose.foundation.shape.CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = LabelPrimary)
                    ) {
                        Text("Ask About Today", style = MaterialTheme.typography.bodyLarge, color = SystemBlack, fontWeight = FontWeight.SemiBold)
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
                        text = "Planetary Influence",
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
                                Icon(Icons.Rounded.Public, contentDescription = null, tint = LabelPrimary, modifier = Modifier.size(20.dp))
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
                                    showCosmicInsightSheet = true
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

        if (showSetPartnerSheet) {
            SetPartnerSheet(
                userName = userProfile.name,
                onDismiss = { showSetPartnerSheet = false },
                onPartnerSaved = {
                    partnerRefreshTrigger++
                    showSetPartnerSheet = false
                },
                onAskQuestionDirectly = { partner, question ->
                    showSetPartnerSheet = false
                    SubscriptionManager.autoSubmitQuestion.value = question
                    SubscriptionManager.autoCategory.value = "Love"
                    onAskQuestion()
                }
            )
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
            color = LabelPrimary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = LabelSecondary,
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
                    colors = listOf(LabelPrimary.copy(alpha = 0.25f), Color.White.copy(alpha = 0.05f))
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
            Icon(imageVector = icon, contentDescription = title, tint = LabelPrimary, modifier = Modifier.size(28.dp))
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
