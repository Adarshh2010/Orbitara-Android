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
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.ui.profile.StreakRoadmapScreen
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    userProfile: UserProfile,
    onAskQuestion: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
    var dynamicQuestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var isRefreshingQuestions by remember { mutableStateOf(false) }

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

    var dailyHoroscopeResult by remember { mutableStateOf<CosmicOracleManager.DailyHoroscopeResult?>(null) }
    var isHoroscopeRevealed by remember { mutableStateOf(false) }
    var isFetchingHoroscope by remember { mutableStateOf(false) }
    var horoscopeError by remember { mutableStateOf("") }

    val loveScore = dailyHoroscopeResult?.loveScore ?: 0.5f
    val mindScore = dailyHoroscopeResult?.mindScore ?: 0.5f
    val careerScore = dailyHoroscopeResult?.careerScore ?: 0.5f

    var todayDateString by remember { mutableStateOf("Today") }
    var cacheDateKey by remember { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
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
    
    // The day key must roll over at midnight, not stay pinned for the lifetime of the
    // composition — otherwise the app left open overnight still shows yesterday.
    val stableDateKey = com.orbitara.astrology.utils.rememberTodayKey()

    // The live sky, resolved on its own effect rather than inside the daily-content block.
    //
    // Separated for two reasons. It has a different lifetime — the sky is worth recomputing on
    // a retry tap without also re-reading the horoscope cache and resetting the reveal state —
    // and it must be cancellable independently, because it is the one part of this screen that
    // makes a network call. Keying on skyReloadToken is what makes the Retry affordance in the
    // unavailable state work without reloading the whole screen.
    //
    // Off the main thread: the ephemeris call is network-bound and the on-device fallback solves
    // Kepler's equation iteratively for seven bodies plus Earth. Neither belongs on the frame.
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
            isHoroscopeRevealed = true
        } else {
            // Cleared, not just hidden: the love/mind/career rings read straight off
            // this object, so leaving it set would show yesterday's scores next to an
            // unrevealed card after the midnight rollover.
            dailyHoroscopeResult = null
            isHoroscopeRevealed = false
        }
        
        // Fetch or Generate Dashboard Questions
        val cachedQuestions = UserManager.getDashboardQuestions(context)
        if (cachedQuestions != null) {
            dynamicQuestions = cachedQuestions
        } else {
            isRefreshingQuestions = true
            val chatHistory = UserManager.getChatHistory(context)
            val generated = CosmicOracleManager.generateDashboardQuestions(userProfile, chatHistory)
            if (generated != null) {
                dynamicQuestions = generated
                UserManager.saveDashboardQuestions(context, generated)
            } else {
                dynamicQuestions = CosmicOracleManager.FIRST_TIME_DASHBOARD_QUESTIONS
            }
            isRefreshingQuestions = false
        }
    }

    var showGreeting by remember { mutableStateOf(false) }
    var showContent by remember { mutableStateOf(false) }
    var showCosmicInsightSheet by remember { mutableStateOf(false) }
    var showNotificationCenterSheet by remember { mutableStateOf(false) }
    var isCosmicWeatherUnread by remember { mutableStateOf(UserManager.isCosmicWeatherUnread(context, cacheDateKey)) }
    val isPremium = SubscriptionManager.isPremiumUser.value

    LaunchedEffect(cacheDateKey) {
        isCosmicWeatherUnread = UserManager.isCosmicWeatherUnread(context, cacheDateKey)
    }

    LaunchedEffect(Unit) {
        delay(150)
        showGreeting = true
        delay(250)
        showContent = true
    }

    // Determine greeting based on time
    val greeting = remember {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val firstName = remember {
        userProfile.name.split(" ").firstOrNull() ?: "Explorer"
    }

    val scrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())
        com.orbitara.astrology.ui.premium.design.CosmicAura(
            modifier = Modifier.fillMaxSize(),
            particleColor = AccentPurple,
            particleCount = 60
        )
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scrollState),
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // ── Header / Greeting (Apple Large Title Layout) ──
            AnimatedVisibility(
                visible = showGreeting,
                enter = fadeIn(tween(500)) + slideInVertically(
                    initialOffsetY = { -it / 4 },
                    animationSpec = tween(500, easing = FastOutSlowInEasing),
                ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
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
                        val streakTint = if (canRestore) AccentGold else AccentOrange
                        val restorePulse = rememberInfiniteTransition(label = "restorePulse")
                        val restoreGlow by restorePulse.animateFloat(
                            initialValue = 0.15f,
                            targetValue = 0.34f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(1100, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "restoreGlow"
                        )
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    streakTint.copy(alpha = if (canRestore) restoreGlow else 0.15f)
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
                                .size(36.dp)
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
                            if (isCosmicWeatherUnread || !isHoroscopeRevealed) {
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
                    AppleLargeTitle(
                        title = "$greeting,\n$firstName",
                        subtitle = "${sign.symbol} ${sign.name} Sun",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ── All content below ──
            AnimatedVisibility(
                visible = showContent,
                enter = fadeIn(tween(400)) + slideInVertically(
                    initialOffsetY = { it / 6 },
                    animationSpec = tween(400, easing = FastOutSlowInEasing),
                ),
            ) {
                Column(modifier = Modifier.padding(bottom = 100.dp)) {
                    
                    // ── DAILY HOROSCOPE (Hero Card) ──
                    SectionHeader("DAILY HOROSCOPE")

                    // ── Premium CTA strip ─────────────────────────────────────
                    // Free: actionable upgrade prompt.  Premium: subtle confirmation badge.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp)
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (!isPremium) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(AccentBlue.copy(alpha = 0.12f))
                                    .border(0.5.dp, AccentBlue.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                                    .clickable {
                                        haptic.play(HapticFeedbackType.Medium)
                                        SubscriptionManager.showPaywall(PaywallContext.Generic)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Explore,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Unlock Deeper Chart",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AccentBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(AccentGold.copy(alpha = 0.10f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AccentGold)
                                )
                                Text(
                                    text = "Deeper Chart Unlocked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentGold.copy(alpha = 0.85f),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        LiquidGlassCard(
                            onClick = { 
                                haptic.play(HapticFeedbackType.Selection)
                                if (isHoroscopeRevealed) {
                                    showCosmicInsightSheet = true 
                                }
                            }
                        ) {
                            if (!isHoroscopeRevealed) {
                                // Tap to Reveal State
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clickable {
                                            if (!isFetchingHoroscope) {
                                                haptic.play(HapticFeedbackType.Medium)
                                                isFetchingHoroscope = true
                                                scope.launch {
                                                    val result = DailyHoroscopeRepository.reading(context, userProfile)
                                                    if (result != null) {
                                                        // UserManager.saveDailyHoroscope is handled inside reading()
                                                        dailyHoroscopeResult = result
                                                        isHoroscopeRevealed = true
                                                        horoscopeError = ""
                                                    } else {
                                                        dailyHoroscopeResult = null
                                                        isHoroscopeRevealed = false
                                                        horoscopeError = horoscopeUnavailable
                                                    }
                                                    isFetchingHoroscope = false
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Blurred placeholder marks behind the locked reading
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.blur(6.dp)
                                    ) {
                                        SparkMark(size = 12.dp, color = LabelPrimary.copy(alpha = 0.3f), glow = 0f)
                                        SparkMark(size = 16.dp, color = LabelPrimary.copy(alpha = 0.3f), glow = 0f)
                                        SparkMark(size = 12.dp, color = LabelPrimary.copy(alpha = 0.3f), glow = 0f)
                                    }
                                    
                                    if (isFetchingHoroscope) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = AccentBlue, strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text(
                                                text = "Reading your chart...",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = AccentBlue,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    } else if (horoscopeError.isNotBlank()) {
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
                                    } else {
                                        // Pulsing icon draws the eye to the reveal action
                                        val revealPulse = rememberInfiniteTransition(label = "reveal_pulse")
                                        val pulseScale by revealPulse.animateFloat(
                                            initialValue = 1f,
                                            targetValue = 1.12f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(1100, easing = FastOutSlowInEasing),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "pulse_scale"
                                        )
                                        val pulseAlpha by revealPulse.animateFloat(
                                            initialValue = 0.15f,
                                            targetValue = 0.28f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(1100, easing = FastOutSlowInEasing),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "pulse_alpha"
                                        )
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .scale(pulseScale)
                                                    .clip(CircleShape)
                                                    .background(AccentBlue.copy(alpha = pulseAlpha)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Explore,
                                                    contentDescription = "Reveal",
                                                    tint = AccentBlue,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text(
                                                text = "Tap to Reveal Today's Reading",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = LabelPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Today's transit report expires at midnight — reveal guidance",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LabelSecondary,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Revealed State
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dailyHoroscopeResult?.text?.take(70)?.plus("...")
                                                ?: "Today's reading is unavailable right now.",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = LabelPrimary,
                                            lineHeight = 22.sp
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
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

                    Spacer(modifier = Modifier.height(20.dp))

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

                    Spacer(modifier = Modifier.height(28.dp))

                    // ── LIVE MOON PHASE & LUNAR MANIFESTATION ──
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

                    // ── WEEKLY FORECAST GRAPH ──
                    //
                    // Only drawn from real positions. The graph derives its curve from planetary
                    // longitudes, so feeding it the old placeholder — every body at longitude
                    // 0.0 — produced a flat, identical line for every user on Earth, presented
                    // as their personal weekly energy.
                    if (liveSky.hasLiveData) {
                        Spacer(modifier = Modifier.height(28.dp))
                        SectionHeader("WEEKLY ENERGY GRAPH")
                        Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                            LiquidGlassCard {
                                WeeklyForecastGraph(livePlanets = livePlanets)
                            }
                        }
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
                                        text = "What does my chart say about...",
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

                    // ── QUICK QUESTIONS ──
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(end = CosmicSpacing.Medium.dp),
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
                                        // Launch coroutine to fetch new questions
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
                    Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        IosGroupedCard {
                            if (dynamicQuestions.isEmpty()) {
                                // First launch has no cached questions, so the oracle call
                                // leaves this card rendering as an empty box. Shimmer rows
                                // hold the shape until the real questions arrive.
                                repeat(4) { index ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                horizontal = CosmicSpacing.Medium.dp,
                                                vertical = 14.dp
                                            )
                                    ) {
                                        ShimmerBlock(
                                            width = when (index) {
                                                0 -> 220.dp
                                                1 -> 178.dp
                                                2 -> 244.dp
                                                else -> 162.dp
                                            },
                                            height = 15.dp
                                        )
                                    }
                                    if (index < 3) {
                                        IosRowDivider()
                                    }
                                }
                            } else {
                                dynamicQuestions.take(4).forEachIndexed { index, question ->
                                    IosListRow(
                                        title = question,
                                        onClick = {
                                            haptic.play(HapticFeedbackType.Selection)
                                            SubscriptionManager.autoSubmitQuestion.value = question
                                            onAskQuestion()
                                        },
                                    )
                                    if (index < dynamicQuestions.size - 1) {
                                        IosRowDivider()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Daily Insight Bottom Sheet ──
        // ── Daily Insight Bottom Sheet ──
        if (showCosmicInsightSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCosmicInsightSheet = false },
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
                        text = "Today's Horoscope",
                        style = MaterialTheme.typography.headlineLarge,
                        color = LabelPrimary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = todayDateString,
                            style = MaterialTheme.typography.titleMedium,
                            color = LabelSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                dailyHoroscopeResult?.text?.let { text ->
                                    haptic.play(HapticFeedbackType.Medium)
                                    com.orbitara.astrology.utils.ShareUtils.shareReading(
                                        context = context,
                                        title = "Today's Horoscope",
                                        body = text,
                                        userName = userProfile.name,
                                    )
                                }
                            },
                            enabled = dailyHoroscopeResult?.text?.isNotBlank() == true,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share horoscope", tint = AccentBlue)
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            // If not premium, show the first ~100 characters clearly, then blur the rest
                            val isPremium = com.orbitara.astrology.data.SubscriptionManager.isPremiumUser.value
                            val fullText = dailyHoroscopeResult?.text ?: ""

                            if (isPremium) {
                                Text(
                                    text = fullText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LabelPrimary,
                                    lineHeight = 24.sp,
                                )
                            } else {
                                val splitIndex = if (fullText.length > 100) fullText.indexOf('.', 100) + 1 else fullText.length
                                val visiblePart = if (splitIndex > 0) fullText.substring(0, splitIndex) else fullText
                                val withheldPart = if (splitIndex > 0 && splitIndex < fullText.length) fullText.substring(splitIndex) else ""
                                
                                Text(
                                    text = visiblePart,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LabelPrimary,
                                    lineHeight = 24.sp,
                                )
                                if (withheldPart.isNotEmpty()) {
                                    // The withheld half is NOT composed.
                                    //
                                    // This previously rendered the real remainder with
                                    // Modifier.blur(8.dp) over it. That modifier does
                                    // nothing below API 31, so on Android 7 through 11 the
                                    // paid text rendered in full, in focus, directly above
                                    // a button asking the reader to pay for it. And on every
                                    // API level, including 31+, the blurred Text remained in
                                    // the semantics tree — TalkBack read the whole paid
                                    // reading aloud, and OCR on a screenshot recovered it.
                                    //
                                    // A placeholder sized from the real text keeps the tease
                                    // (they can see how much is behind it) while leaving
                                    // nothing to defeat: the string is never given to the UI.
                                    Box(contentAlignment = Alignment.Center) {
                                        LockedTextPlaceholder(
                                            lines = lockedLineCountFor(withheldPart.length),
                                            lineHeight = 15.dp,
                                            label = "The rest of today's reading is locked. " +
                                                "Unlock with Orbitara Pro to read it.",
                                        )

                                        Button(
                                            onClick = { 
                                                haptic.play(HapticFeedbackType.Selection)
                                                showCosmicInsightSheet = false
                                                com.orbitara.astrology.data.SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Cosmic Insight"))
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                                            shape = RoundedCornerShape(CosmicRadius.Medium.dp),
                                            modifier = Modifier.padding(top = 24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Unlock",
                                                tint = SystemBlack,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Unlock with Premium",
                                                color = SystemBlack,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                    HorizontalDivider(color = SeparatorColor)
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Text(
                        text = "Today's Energy",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LabelPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "How the planets are influencing your day:",
                        style = MaterialTheme.typography.bodyLarge,
                        color = LabelSecondary,
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    // Love
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(EnergyLove))
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(text = "Love & Harmony (Venus)", style = MaterialTheme.typography.titleMedium, color = LabelPrimary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = "${(loveScore * 100).toInt()}% Energy • Indicates emotional connection and romance.", style = MaterialTheme.typography.bodyMedium, color = LabelSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    
                    // Mind
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(EnergyMind))
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(text = "Mind & Intellect (Mercury)", style = MaterialTheme.typography.titleMedium, color = LabelPrimary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = "${(mindScore * 100).toInt()}% Energy • Governs communication and decision-making.", style = MaterialTheme.typography.bodyMedium, color = LabelSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    
                    // Career
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(EnergyCareer))
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(text = "Career & Discipline (Saturn)", style = MaterialTheme.typography.titleMedium, color = LabelPrimary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = "${(careerScore * 100).toInt()}% Energy • Reflects drive, responsibility, and growth.", style = MaterialTheme.typography.bodyMedium, color = LabelSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    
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
                        text = "Cosmic Notifications",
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
                                    Text("Cosmic Weather Update", style = MaterialTheme.typography.titleMedium, color = LabelPrimary, fontWeight = FontWeight.Bold)
                                    if (isCosmicWeatherUnread) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF3B30)))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Real astronomical planetary positions and transit alignments updated for today.", style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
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
                                    Text("Today's Horoscope Ready", style = MaterialTheme.typography.titleMedium, color = LabelPrimary, fontWeight = FontWeight.Bold)
                                    if (!isHoroscopeRevealed) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF3B30)))
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Your personalized daily reading is ready to reveal.", style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
                            }
                        }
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
        style = MaterialTheme.typography.labelSmall,
        color = LabelSecondary,
        modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp, vertical = 4.dp),
        letterSpacing = 0.5.sp,
    )
    Spacer(modifier = Modifier.height(4.dp))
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
        "Love"    -> Color(0xFFFF375F)
        "Career"  -> Color(0xFF5AC8FA)
        "Weekly"  -> AccentPurple
        "Monthly" -> AccentGold
        else      -> AccentBlue           // Daily
    }
    Box(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
            .background(chipColor.copy(alpha = 0.15f))
            .border(1.dp, chipColor.copy(alpha = 0.4f), RoundedCornerShape(CosmicRadius.Full.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = chipColor,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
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
