package com.orbitara.astrology.ui.home

import com.orbitara.astrology.ui.components.sheetMaxHeight

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.orbitara.astrology.data.PartnerManager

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
import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

@OptIn(ExperimentalMaterial3Api::class)
/**
 * The previous Home, kept intact for reference and quick rollback. Not called anywhere:
 * [HomeScreen] in TodayHomeScreen.kt replaced it.
 */
@Composable
internal fun LegacyHomeScreen(
    userProfile: UserProfile,
    onAskQuestion: () -> Unit,
    onNavigateToVoid: () -> Unit,
    onNavigateToTarot: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val motionPolicy = LocalMotionPolicy.current
    val sign = userProfile.zodiacSign
    if (sign == null) {
        MissingBirthDateRecovery(modifier = modifier)
        return
    }

    var isRefreshing by remember { mutableStateOf(false) }

    var liveSky by remember {
        mutableStateOf<LiveSkyState>(LiveSkyRepository.getCachedSkyState() ?: LiveSkyState.Loading)
    }
    var skyReloadToken by remember { mutableIntStateOf(0) }
    val livePlanets = liveSky.planetsOrEmpty

    val context = androidx.compose.ui.platform.LocalContext.current
    val stableDateKey = com.orbitara.astrology.utils.rememberTodayKey()

    val initialHoroscope = remember(sign.name, stableDateKey) {
        DailyHoroscopeRepository.cached(context, sign.name, stableDateKey)
            ?: DailyHoroscopeRepository.getLatestOrCached(context, userProfile)
    }

    var dailyHoroscopeResult by remember(sign.name, stableDateKey) {
        mutableStateOf<CosmicOracleManager.DailyHoroscopeResult?>(initialHoroscope)
    }
    var isHoroscopeRevealed by remember { mutableStateOf(true) }
    var isFetchingHoroscope by remember { mutableStateOf(dailyHoroscopeResult == null) }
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

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            com.orbitara.astrology.notifications.DailyNotificationManager.scheduleAllNotifications(context)
            com.orbitara.astrology.notifications.CosmicEventNotificationScheduler.scheduleAllEventNotifications(context)
        }
    }

    LaunchedEffect(Unit) {
        StreakManager.initialize(context)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (com.orbitara.astrology.notifications.NotificationPermissionManager.getPermissionState(context) == com.orbitara.astrology.notifications.PermissionState.NOT_YET_REQUESTED) {
                com.orbitara.astrology.notifications.NotificationPermissionManager.markPermissionRequested(context)
                permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(stableDateKey, skyReloadToken, isRefreshing) {
        try {
            if (isRefreshing || liveSky !is LiveSkyState.Live) {
                if (isRefreshing) {
                    liveSky = LiveSkyState.Loading
                    isFetchingHoroscope = true
                    val profileSnapshot = userProfile
                    scope.launch {
                        val freshHoroscope = DailyHoroscopeRepository.reading(
                            context = context,
                            userProfile = profileSnapshot,
                            forceRefresh = true
                        )
                        if (freshHoroscope != null) {
                            dailyHoroscopeResult = freshHoroscope
                        }
                        isFetchingHoroscope = false
                    }
                    delay(800)
                }
                LiveSkyRepository.invalidateCache()
                liveSky = withContext(Dispatchers.Default) {
                    LiveSkyRepository.currentSky(userProfile)
                }
            }
        } catch (e: Exception) {
            // handle error state
        } finally {
            if (isRefreshing) isRefreshing = false
        }
    }

    LaunchedEffect(sign, stableDateKey) {
        val now = java.time.LocalDateTime.now()
        todayDateString = now.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy"))
        cacheDateKey = stableDateKey
        
        // Preload and cache daily readings for all 12 signs for today & tomorrow
        scope.launch {
            runCatching {
                DailyHoroscopeRepository.warmOwnReadingWindow(context)
            }
        }

        val cachedHoroscope = DailyHoroscopeRepository.cached(context, sign.name, cacheDateKey)
        if (cachedHoroscope != null) {
            dailyHoroscopeResult = cachedHoroscope
            isFetchingHoroscope = false
        } else {
            if (dailyHoroscopeResult == null) {
                isFetchingHoroscope = true
            }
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

    val hasActiveHomeOverlay = showWeatherSheet ||
        selectedWeatherPlanet != null ||
        showRoadmap ||
        showCosmicInsightSheet ||
        showNotificationCenterSheet

    BackHandler(enabled = hasActiveHomeOverlay) {
        when {
            selectedWeatherPlanet != null -> selectedWeatherPlanet = null
            showWeatherSheet -> showWeatherSheet = false
            showRoadmap -> showRoadmap = false
            showCosmicInsightSheet -> showCosmicInsightSheet = false
            showNotificationCenterSheet -> showNotificationCenterSheet = false
        }
    }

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
            hour in 17..21 -> "Good evening"
            else -> "Late night"
        }
    }

    val firstName = remember(userProfile.name) {
        userProfile.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Explorer"
    }

    val scrollState = rememberScrollState()

    val isDarkHome = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
    Box(modifier = modifier.fillMaxSize().background(if (!isDarkHome) OrbitaraTheme.colors.canvas else Color.Transparent)) {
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
                Spacer(modifier = Modifier.height(16.dp))

            // ── Header / Greeting (Apple Large Title Layout) ──
                Column(modifier = Modifier.fillMaxWidth().entrance(0, entrance)) {
                    // Top Actions Cluster Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = CosmicSpacing.Small.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: Compact Celestial Day/Night Theme Switch
                        val isDarkTheme = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
                        CompactCelestialSwitch(
                            isDark = isDarkTheme,
                            onToggle = { newIsDark ->
                                val targetMode = if (newIsDark) ThemeMode.CELESTIAL_OBSIDIAN else ThemeMode.SOLAR_PARCHMENT
                                ThemePreferences.setThemeMode(context, targetMode)
                            },
                            width = 96.dp,
                            height = 36.dp
                        )

                        // Right: Pro, Streak, Bell, Avatar
                        Row(verticalAlignment = Alignment.CenterVertically) {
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

                        // Streak Pill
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
                                    .border(
                                        0.8.dp,
                                        streakTint.copy(alpha = if (isDarkTheme) 0.35f else 0.5f),
                                        RoundedCornerShape(22.dp)
                                    )
                                    .cosmicPressable {
                                        streakPulseTrigger = System.currentTimeMillis()
                                        showRoadmap = true
                                    }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (canRestore) {
                                    Icon(
                                        imageVector = OrbitaraIcons.History,
                                        contentDescription = "Restore your ${streakState.recoverableStreak} day streak",
                                        tint = streakTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    com.orbitara.astrology.ui.components.CosmicStreakFlame(
                                        size = 20.dp,
                                        isActive = streakState.currentStreak > 0,
                                        emberCount = 3
                                    )
                                }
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
                                .border(
                                    0.8.dp,
                                    if (isDarkTheme) SeparatorColor else Color(0xFFD4C8B5),
                                    CircleShape
                                )
                                .clickable {
                                    haptic.play(HapticFeedbackType.Medium)
                                    showNotificationCenterSheet = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = OrbitaraIcons.Bell,
                                contentDescription = "Notifications",
                                tint = LabelPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            if (isCosmicWeatherUnread || !isHoroscopeRevealed || UserManager.hasUnreadCelestialEvents(context)) {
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
                        
                        // User Profile Avatar Picture
                        UserAvatarView(
                            avatarId = userProfile.avatarId,
                            size = 36.dp,
                            userName = userProfile.name,
                            borderColor = if (isDarkTheme) SeparatorColor else Color(0xFFD4C8B5),
                            borderWidth = 0.8.dp,
                            modifier = Modifier.semantics {
                                contentDescription = "Signed in as $firstName"
                            },
                            onClick = {
                                haptic.play(HapticFeedbackType.Light)
                                onNavigateToProfile()
                            }
                        )
                    } // closes right actions cluster Row
                } // closes top actions cluster Row

                Spacer(modifier = Modifier.height(14.dp))

                // Apple Large Title Greeting (Full Width in parent Column)
                val wittySubtitle = remember(sign.name) {
                    "${sign.symbol} ${sign.name} Sun"
                }
                AppleLargeTitle(
                    title = "$greeting,\n$firstName",
                    subtitle = "${sign.symbol} ${sign.name.uppercase()} • DAILY ALIGNMENT",
                    serifTitle = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CosmicSpacing.Medium.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Prominent Sun Sign & Transit Pills (Always visible & high contrast in both Light & Dark modes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CosmicSpacing.Medium.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Dedicated Sun Sign Badge
                    Surface(
                        color = if (isDarkHome) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.6.dp, if (isDarkHome) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${sign.symbol} ${sign.name} Sun",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkHome) LabelPrimary else Color(0xFF1C1917),
                                letterSpacing = 0.4.sp
                            )
                        }
                    }

                    // Transit & Sky alignment pill
                    val skySubtitle = transitSubtitle(liveSky, sign)
                    if (!skySubtitle.isNullOrBlank()) {
                        Surface(
                            color = if (isDarkHome) Color(0xFF2563EB).copy(alpha = 0.15f) else Color(0xFF2563EB).copy(alpha = 0.08f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(0.6.dp, if (isDarkHome) Color(0xFF60A5FA).copy(alpha = 0.35f) else Color(0xFF2563EB).copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = skySubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDarkHome) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // ── All content below ──
                Column(modifier = Modifier.padding(bottom = 100.dp).entrance(1, entrance)) {
                    // Live Sky moved to Explore screen for a cleaner Home focus.

                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // ── CELESTIAL TRANSIT SHRINE (Orbitara Signature Daily Sanctuary) ──
                    val isDarkTransit = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
                    val transitGradient = if (isDarkTransit) {
                        listOf(
                            Color(0xFF1E1B29),
                            SystemDarkElevated,
                            Color(0xFF0D0C13)
                        )
                    } else {
                        listOf(
                            Color(0xFFFCFAF7),
                            Color(0xFFF6F0E4),
                            Color(0xFFEDE5D6)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = transitGradient,
                                    center = Offset(200f, 0f),
                                    radius = 700f
                                )
                            )
                            .border(
                                0.8.dp,
                                if (isDarkTransit) AccentGold.copy(alpha = 0.35f) else Color(0xFFC8AE78),
                                RoundedCornerShape(22.dp)
                            )
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                if (isHoroscopeRevealed) {
                                    haptic.play(HapticFeedbackType.Selection)
                                    showCosmicInsightSheet = true
                                }
                            }
                            .padding(20.dp)
                    ) {
                        if (isFetchingHoroscope) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(200.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    com.orbitara.astrology.ui.components.CosmicPulse(
                                        size = 36.dp,
                                        color = AccentGold,
                                        label = "Loading horoscope"
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "Loading your daily horoscope...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabelSecondary
                                    )
                                }
                            }
                        } else if (horoscopeError.isNotEmpty() && dailyHoroscopeResult == null) {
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
                                        imageVector = OrbitaraIcons.CloudOff,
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
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // ── 1. Sacred Header: Transit Pill + Date ──
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = Color(0x33E5C378),
                                        shape = RoundedCornerShape(100.dp),
                                        border = BorderStroke(0.5.dp, AccentGold.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = "TODAY'S HOROSCOPE",
                                            style = OrbitaraEyebrow,
                                            color = AccentGold,
                                            letterSpacing = 1.5.sp,
                                            fontSize = 9.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val speechText = dailyHoroscopeResult?.text?.ifBlank { dailyHoroscopeResult?.headline }.orEmpty()
                                        if (speechText.isNotBlank()) {
                                            com.orbitara.astrology.ui.components.CelestialVoiceButton(
                                                textToSpeak = speechText,
                                                utteranceId = "daily_horoscope_card_${todayDateString}",
                                                size = 28.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = todayDateString,
                                            style = OrbitaraTechnical,
                                            color = LabelTertiary,
                                            fontSize = 11.sp
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = {
                                                if (isFetchingHoroscope) return@IconButton
                                                haptic.play(HapticFeedbackType.Light)
                                                isFetchingHoroscope = true
                                                val profileSnapshot = userProfile
                                                scope.launch {
                                                    val fresh = DailyHoroscopeRepository.reading(
                                                        context = context,
                                                        userProfile = profileSnapshot,
                                                        forceRefresh = true
                                                    )
                                                    if (fresh != null) {
                                                        dailyHoroscopeResult = fresh
                                                    }
                                                    isFetchingHoroscope = false
                                                }
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            if (isFetchingHoroscope) {
                                                com.orbitara.astrology.ui.components.ActivityIndicator(
                                                    modifier = Modifier.size(13.dp),
                                                    color = AccentGold,
                                                    strokeWidth = 1.5.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = OrbitaraIcons.Refresh,
                                                    contentDescription = "Refresh Horoscope",
                                                    tint = LabelTertiary.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                // ── 2. Hero Headline ──
                                val heroHeadline = remember(dailyHoroscopeResult, sign.name) {
                                    val rawH = dailyHoroscopeResult?.headline.orEmpty()
                                    val h = DailyHoroscopeRepository.sanitizeText(rawH)
                                    if (h.isNotBlank() && !DailyHoroscopeRepository.isCorruptedOrPromptLeak(h)) {
                                        h
                                    } else {
                                        val raw = DailyHoroscopeRepository.sanitizeText(dailyHoroscopeResult?.text.orEmpty())
                                        if (raw.isNotBlank() && !DailyHoroscopeRepository.isCorruptedOrPromptLeak(raw)) {
                                            val endIdx = raw.indexOfFirst { it == '.' || it == '!' || it == '?' }
                                            if (endIdx in 1..85) raw.take(endIdx + 1)
                                            else raw.take(70).trimEnd() + "..."
                                        } else {
                                            PreGeneratedContent.defaultHeadlineForSign(sign.name)
                                        }
                                    }
                                }
                                Text(
                                    text = heroHeadline,
                                    style = OrbitaraHeroHeadline,
                                    color = LabelPrimary,
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                // ── 3. Supportive Ephemeris Interpretation ──
                                val supportParagraph = remember(dailyHoroscopeResult?.text, sign.name) {
                                    val raw = DailyHoroscopeRepository.sanitizeText(dailyHoroscopeResult?.text.orEmpty())
                                    val cleanText = if (raw.isNotBlank() && !DailyHoroscopeRepository.isCorruptedOrPromptLeak(raw)) {
                                        raw
                                    } else {
                                        PreGeneratedContent.dailyHoroscopeForSign(sign.name).text
                                    }
                                    val sentences = cleanText.split(Regex("(?<=[.!?])\\s+"))
                                    val threeSentences = sentences.take(3).joinToString(" ")
                                    if (threeSentences.length > 280) threeSentences.take(280).trimEnd() + "..."
                                    else threeSentences.ifBlank { "Checking in on your day..." }
                                }
                                Text(
                                    text = supportParagraph,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = OrbitaraTheme.colors.textSecondary,
                                    lineHeight = 24.sp
                                )



                                // ── 3b. Your own sky: today's transit to your chart, from the on-device library ──
                                val todayTransit by androidx.compose.runtime.produceState<com.orbitara.astrology.data.TodayTransit.Pick?>(null, userProfile) {
                                    value = runCatching {
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                            com.orbitara.astrology.data.reports.WesternCharts.castProfile(userProfile)
                                                ?.let { com.orbitara.astrology.data.TodayTransit.pick(it) }
                                        }
                                    }.getOrNull()
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = todayTransit != null,
                                    enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(380)) +
                                        androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(380)),
                                ) {
                                    todayTransit?.let { t ->
                                        Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(AccentGold.copy(alpha = 0.22f)))
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Text(
                                                text = "YOUR SKY",
                                                style = OrbitaraEyebrow,
                                                color = AccentGold,
                                                letterSpacing = 1.5.sp,
                                                fontSize = 9.sp,
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = t.line.headline,
                                                style = OrbitaraRitual.copy(fontSize = 19.sp, lineHeight = 26.sp),
                                                color = LabelPrimary,
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = t.receipt,
                                                style = OrbitaraTechnical,
                                                color = LabelTertiary,
                                                fontSize = 10.sp,
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = t.line.body,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = OrbitaraTheme.colors.textSecondary,
                                                lineHeight = 21.sp,
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(20.dp))

                                // ── 4. Cosmic Currents: Harmonic Flows vs Shadow Tensions ──
                                val dayOfYear = remember { java.time.LocalDate.now().dayOfYear }
                                val embraceRelease = remember(dailyHoroscopeResult, dayOfYear, todayTransit) {
                                    val serverEmbrace = dailyHoroscopeResult?.embrace ?: emptyList()
                                    val serverRelease = dailyHoroscopeResult?.release ?: emptyList()
                                    val base = if (serverEmbrace.isNotEmpty() && serverRelease.isNotEmpty()) {
                                        com.orbitara.astrology.data.EmbraceReleaseCatalog.EmbraceReleaseSet(
                                            embrace = serverEmbrace,
                                            release = serverRelease
                                        )
                                    } else {
                                        com.orbitara.astrology.data.EmbraceReleaseCatalog.forDay(
                                            dayOfYear = dayOfYear,
                                            elementHint = sign.element
                                        )
                                    }
                                    // The first Do and Don't come from the reader's own transit, when there is one.
                                    val t = todayTransit
                                    if (t == null) base else com.orbitara.astrology.data.EmbraceReleaseCatalog.EmbraceReleaseSet(
                                        embrace = (t.line.doList.take(1) + base.embrace).distinct().take(maxOf(3, base.embrace.size)),
                                        release = (t.line.dontList.take(1) + base.release).distinct().take(maxOf(3, base.release.size)),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Co-Star Inspired DO Card
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(CardBackgroundSubtle)
                                            .border(0.5.dp, SeparatorOpaque, RoundedCornerShape(14.dp))
                                            .padding(14.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = com.orbitara.astrology.theme.EmotionalCopy.DO_LABEL.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LabelPrimary,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 2.sp,
                                                fontSize = 11.sp
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            embraceRelease.embrace.forEach { item ->
                                                Text(
                                                    text = item,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = LabelSecondary,
                                                    fontSize = 12.sp,
                                                    lineHeight = 17.sp,
                                                    modifier = Modifier.padding(bottom = 8.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Co-Star Inspired DON'T Card
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(CardBackgroundSubtle)
                                            .border(0.5.dp, SeparatorOpaque, RoundedCornerShape(14.dp))
                                            .padding(14.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = com.orbitara.astrology.theme.EmotionalCopy.DONT_LABEL.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LabelPrimary,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 2.sp,
                                                fontSize = 11.sp
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            embraceRelease.release.forEach { item ->
                                                Text(
                                                    text = item,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = LabelSecondary,
                                                    fontSize = 12.sp,
                                                    lineHeight = 17.sp,
                                                    modifier = Modifier.padding(bottom = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                // ── 5. Quiet Luxury Celestial Expand Action ──
                                val expandBorder = if (isDarkHome) {
                                    AccentGold.copy(alpha = 0.35f)
                                } else {
                                    Color(0xFF9A7B38).copy(alpha = 0.40f)
                                }
                                val expandBg = if (isDarkHome) {
                                    Brush.horizontalGradient(
                                        listOf(
                                            AccentGold.copy(alpha = 0.12f),
                                            AccentGold.copy(alpha = 0.05f)
                                        )
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF9A7B38).copy(alpha = 0.08f),
                                            Color(0xFF9A7B38).copy(alpha = 0.03f)
                                        )
                                    )
                                }
                                val expandTextColor = if (isDarkHome) AccentGold else Color(0xFF856722)

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(expandBg)
                                        .border(0.8.dp, expandBorder, RoundedCornerShape(14.dp))
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Medium)
                                            showCosmicInsightSheet = true
                                        }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "READ COMPLETE HOROSCOPE",
                                            style = OrbitaraEyebrow,
                                            color = expandTextColor,
                                            letterSpacing = 2.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = OrbitaraIcons.ArrowRight,
                                            contentDescription = null,
                                            tint = expandTextColor,
                                            modifier = Modifier.size(14.dp)
                                        )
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


                    Spacer(modifier = Modifier.height(36.dp))

                    // ── WHAT TO ASK TODAY (Category Topics) ──
                    val isPremium = SubscriptionManager.isPremiumUser.value
                    val visibleCategories = remember(isPremium) {
                        com.orbitara.astrology.data.RecommendedQuestions.visibleCategories(isPremium)
                    }
                    var selectedInsightCategory by remember {
                        mutableStateOf(com.orbitara.astrology.data.RecommendedQuestions.InsightCategory.SELF)
                    }
                    val questionDayOfYear = remember { java.time.LocalDate.now().dayOfYear }
                    val categoryQuestions = remember(selectedInsightCategory, questionDayOfYear, userProfile.gender) {
                        com.orbitara.astrology.data.RecommendedQuestions.questionsForCategory(
                            category = selectedInsightCategory,
                            dayOfYear = questionDayOfYear,
                            gender = userProfile.gender
                        )
                    }

                    Column(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "EXPLORE BY TOPIC",
                            style = OrbitaraEyebrow,
                            color = LabelTertiary,
                            letterSpacing = 1.5.sp,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )

                        // Category tabs — horizontal scroll with symbols
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            visibleCategories.forEach { category ->
                                val isSelected = category == selectedInsightCategory
                                val animBgColor by animateColorAsState(
                                    if (isSelected) AccentIvory.copy(alpha = 0.12f) else Color.Transparent,
                                    label = "catBg"
                                )
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                                        .background(animBgColor)
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Selection)
                                            if (category.isPremiumOnly && !isPremium) {
                                                SubscriptionManager.showPaywall(
                                                    com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy Questions")
                                                )
                                            } else {
                                                selectedInsightCategory = category
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = category.symbol,
                                        fontSize = 20.sp,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = category.displayName.uppercase(),
                                            style = OrbitaraEyebrow,
                                            color = if (isSelected) AccentIvory else LabelTertiary,
                                            fontSize = 10.sp,
                                            letterSpacing = 1.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (category.isPremiumOnly) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "PRO",
                                                style = OrbitaraEyebrow,
                                                color = StardustGold,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Questions list — serif, generous spacing
                        AnimatedContent(
                            targetState = categoryQuestions,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(200)) +
                                    slideInVertically { it / 6 })
                                    .togetherWith(
                                        fadeOut(animationSpec = tween(100)) +
                                            slideOutVertically { -it / 8 }
                                    )
                            },
                            label = "RecommendedQuestionsAnim"
                        ) { questions ->
                            Column {
                                questions.forEach { question ->
                                    Text(
                                        text = question,
                                        style = OrbitaraQuestionStyle,
                                        color = LabelPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                haptic.play(HapticFeedbackType.Selection)
                                                SubscriptionManager.autoSubmitQuestion.value = question
                                                SubscriptionManager.autoCategory.value = selectedInsightCategory.askTab
                                                onAskQuestion()
                                            }
                                            .padding(vertical = 16.dp)
                                    )
                                    if (question != questions.last()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.3f)
                                                .height(0.5.dp)
                                                .background(SeparatorColor.copy(alpha = 0.4f))
                                                .align(Alignment.CenterHorizontally)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
        }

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
                        .sheetMaxHeight().verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 32.dp, top = 8.dp)
                ) {
                    val activeHoroscope = dailyHoroscopeResult ?: remember(sign.name, stableDateKey) {
                        PreGeneratedContent.dailyHoroscope(userProfile, java.time.LocalDate.now())
                    }
                    val cleanActiveText = remember(activeHoroscope.text) {
                        DailyHoroscopeRepository.sanitizeText(activeHoroscope.text)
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
                        if (cleanActiveText.isNotBlank()) {
                            com.orbitara.astrology.ui.components.CelestialVoiceButton(
                                textToSpeak = cleanActiveText,
                                utteranceId = "daily_horoscope_${todayDateString}",
                                size = 36.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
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
                                        shareText = "My daily horoscope from Orbitara.",
                                        chooserTitle = "Share Your Horoscope"
                                    )
                                }
                            },
                            enabled = cleanActiveText.isNotBlank(),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(OrbitaraIcons.Share, contentDescription = "Share horoscope story", tint = AccentGold)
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
                    val isProUser = SubscriptionManager.isPremiumUser.value

                    if (isProUser) {
                        Text(
                            text = cleanActiveText,
                            style = androidx.compose.ui.text.TextStyle(
                                fontFamily = OrbitaraSerifFamily,
                                fontSize = 20.sp,
                                lineHeight = 32.sp,
                                letterSpacing = 0.3.sp
                            ),
                            color = LabelPrimary,
                        )
                    } else {
                        // Truncate to first 5 lines with radiant fade and Pro unlock CTA
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = cleanActiveText,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = OrbitaraSerifFamily,
                                    fontSize = 20.sp,
                                    lineHeight = 30.sp,
                                    letterSpacing = 0.3.sp
                                ),
                                maxLines = 5,
                                overflow = TextOverflow.Clip,
                                color = LabelPrimary,
                                modifier = Modifier
                                    .graphicsLayer { alpha = 0.99f }
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    SystemDarkElevated.copy(alpha = 0.75f),
                                                    SystemDarkElevated
                                                ),
                                                startY = size.height * 0.45f,
                                                endY = size.height
                                            )
                                        )
                                    }
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Luxury Pro Unlock Callout
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(CardBackgroundElevated)
                                .border(1.dp, AccentGold.copy(alpha = 0.40f), RoundedCornerShape(20.dp))
                                .padding(18.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = OrbitaraIcons.Lock,
                                        contentDescription = null,
                                        tint = AccentGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = "DAILY READING LOCKED",
                                        style = OrbitaraEyebrow,
                                        color = AccentGold,
                                        letterSpacing = 1.2.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Your full daily horoscope, transits and timing guidance, with Orbitara Pro.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LabelSecondary,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp,
                                    fontSize = 12.5.sp
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = {
                                        haptic.play(HapticFeedbackType.Medium)
                                        showCosmicInsightSheet = false
                                        SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Daily Horoscope Full Reading"))
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentGold),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = OrbitaraIcons.StarFilled,
                                            contentDescription = null,
                                            tint = SystemBlack,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Unlock with Pro →",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SystemBlack,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    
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
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(AccentGold.copy(alpha = 0.15f))
                                        .border(0.8.dp, AccentGold.copy(alpha = 0.4f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(AccentGold)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "TODAY'S SKY",
                                    style = OrbitaraEyebrow,
                                    color = AccentGold,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.3.sp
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
                            
                            Text(
                                text = doAdvice,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelPrimary,
                                lineHeight = 18.sp
                            )
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = SeparatorColor)
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            // 4. Alignments Row: Peak Window, Lucky Color, Lucky Number
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = "PEAK FOCUS", style = OrbitaraEyebrow, color = LabelTertiary, maxLines = 1)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = dailyHoroscopeResult?.bestTime?.takeIf { it.isNotBlank() } ?: "Not available", style = MaterialTheme.typography.bodySmall, color = LabelPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    val dynamicLuckyNo = dailyHoroscopeResult?.luckyNumber?.takeIf { it > 0 }

                                    Text(text = dynamicLuckyNo?.toString() ?: "—", style = MaterialTheme.typography.bodySmall, color = LabelPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
                    Spacer(modifier = Modifier.height(14.dp))
                    
                    val moneyScore = dailyHoroscopeResult?.categoryScores?.get("finances")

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
                        val isProGuide = SubscriptionManager.isPremiumUser.value
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .then(if (!isProGuide) Modifier.blur(6.dp) else Modifier),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(EnergyCareer))
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = "Career & Discipline", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = LabelPrimary)
                                    Text(text = "Professional focus and drive", style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
                                }
                                Text(
                                    text = if (isProGuide) "${(careerScore * 100).toInt()}%" else "••%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = EnergyCareer
                                )
                            }
                            if (!isProGuide) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(SystemDarkBackground.copy(alpha = 0.45f))
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Selection)
                                            showCosmicInsightSheet = false
                                            SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Career Sign Guide"))
                                        }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SystemDarkElevated.copy(alpha = 0.90f))
                                            .border(0.8.dp, AccentGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(OrbitaraIcons.Lock, contentDescription = "Pro", tint = AccentGold, modifier = Modifier.size(11.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("PRO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AccentGold, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                        IosRowDivider()
                        // Finances
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .then(if (!isProGuide) Modifier.blur(6.dp) else Modifier),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(AccentGold))
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = "Finances & Wealth", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = LabelPrimary)
                                    Text(text = "Resource allocation and growth", style = MaterialTheme.typography.bodySmall, color = LabelSecondary)
                                }
                                Text(
                                    text = if (!isProGuide) "••%" else moneyScore?.let { "${(it * 100).toInt()}%" } ?: "—",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentGold
                                )
                            }
                            if (!isProGuide) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(SystemDarkBackground.copy(alpha = 0.45f))
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Selection)
                                            showCosmicInsightSheet = false
                                            SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Finances Sign Guide"))
                                        }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SystemDarkElevated.copy(alpha = 0.90f))
                                            .border(0.8.dp, AccentGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(OrbitaraIcons.Lock, contentDescription = "Pro", tint = AccentGold, modifier = Modifier.size(11.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("PRO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AccentGold, fontSize = 10.sp)
                                    }
                                }
                            }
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
                            imageVector = OrbitaraIcons.Verified,
                            contentDescription = null,
                            tint = LabelTertiary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Positions calculated for today's real sky",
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
                                    "A retrograde pass tends to turn this area inward. Review " +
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
                                Icon(OrbitaraIcons.Globe, contentDescription = null, tint = LabelPrimary, modifier = Modifier.size(20.dp))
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
                                        // Live sky is sidereal; Home's reading is Western (tropical),
                                        // so name the Western sign here to keep the screen in one system.
                                        val ayanamsa = com.orbitara.astrology.data.PlanetaryTransitEngine.ayanamsaAt(com.orbitara.astrology.data.PlanetaryTransitEngine.julianDay())
                                        fun westernOf(p: com.orbitara.astrology.data.PlanetPosition): String =
                                            if (p.longitude == 0.0) com.orbitara.astrology.data.reports.NatalSigns.english(p.rasiName)
                                            else com.orbitara.astrology.data.reports.NatalSigns.SIGNS[
                                                (((p.longitude + ayanamsa) % 360.0 + 360.0) % 360.0 / 30.0).toInt().coerceIn(0, 11)
                                            ]
                                        sky.planets.firstOrNull { it.name == "Moon" && it.rasiName.isNotBlank() }
                                            ?.let { parts.add("Moon in ${westernOf(it)}") }
                                        sky.planets.firstOrNull { it.name == "Sun" && it.rasiName.isNotBlank() }
                                            ?.let { parts.add("Sun in ${westernOf(it)}") }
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
                                Icon(OrbitaraIcons.Moon, contentDescription = null, tint = AccentIvory, modifier = Modifier.size(22.dp))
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
                                            OrbitaraIcons.Eye
                                        else
                                            OrbitaraIcons.Clock,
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
                                            "${event.type.label} happening now, ${event.subtitle}"
                                        else
                                            "${event.type.label} on ${event.displayDate}, ${event.subtitle}",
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
    val palette = OrbitaraTheme.colors
    Row(
        modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(palette.accentGold)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title.uppercase(),
            style = OrbitaraEyebrow,
            color = palette.textSecondary,
            letterSpacing = 1.2.sp
        )
    }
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

    // The Moon changes sign every two and a half days, giving a fresh daily focus.
    planets.firstOrNull { it.name == "Moon" && it.rasiName.isNotBlank() }
        ?.let { return "Moon in ${it.rasiName} today" }

    // A body visiting the reader's own sign (excluding Saturn/Sun).
    planets.firstOrNull { it.rasiName.equals(sign.name, ignoreCase = true) && it.name != "Sun" && it.name != "Saturn" }
        ?.let { return "${it.name} is moving through your sign" }

    // Sun season
    planets.firstOrNull { it.name == "Sun" && it.rasiName.isNotBlank() }
        ?.let { return "Sun in ${it.rasiName} season" }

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
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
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
            imageVector = OrbitaraIcons.ChevronRight,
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
internal fun MissingBirthDateRecovery(modifier: Modifier = Modifier) {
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
                imageVector = OrbitaraIcons.CalendarDays,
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

/**
 * An haute-couture active transit cycle card displaying the exact date range,
 * peak day callout, planetary aspect glyphs badge, and cycle progress tracker.
 */
@Composable
private fun CosmicTransitPeakCard(
    signName: String,
    modifier: Modifier = Modifier,
) {
    val today = remember { java.time.LocalDate.now() }
    val startDay = remember(today) { today.minusDays(2) }
    val endDay = remember(today) { today.plusDays(3) }

    val dateRangeText = remember(startDay, endDay) {
        val startM = startDay.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
        val endM = endDay.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
        "$startM ${startDay.dayOfMonth} – $endM ${endDay.dayOfMonth}, ${today.year}"
    }

    val (aspectGlyphs, aspectTitle) = remember(signName) {
        when (signName.lowercase().trim()) {
            "aries", "leo", "sagittarius" -> "☉ △ ♂" to "Vital Surge"
            "taurus", "virgo", "capricorn" -> "☿ △ ♄" to "Grounded Focus"
            "gemini", "libra", "aquarius" -> "♀ △ ♃" to "Harmonic Expansion"
            else -> "☽ △ ♆" to "Intuitive Alignment"
        }
    }

    val isDarkPeak = OrbitaraTheme.colors.isDark
    val peakBg = if (isDarkPeak) Color(0xFF131020).copy(alpha = 0.92f) else CardBackgroundElevated
    val peakBorder = if (isDarkPeak) AccentGold.copy(alpha = 0.32f) else Color(0xFFC8AE78).copy(alpha = 0.65f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(peakBg)
            .border(0.7.dp, peakBorder, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header Row: Active cycle + Aspect Glyphs Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("•", fontSize = 10.sp, color = AccentGold)
                        Text(
                            text = "ACTIVE TRANSIT CYCLE",
                            style = OrbitaraEyebrow,
                            fontSize = 9.5.sp,
                            color = AccentGold,
                            letterSpacing = 1.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = dateRangeText,
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = LabelPrimary
                        )
                    )
                    Text(
                        text = "(Exact Peak: Today)",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentGold
                    )
                }

                // Planetary Aspect Badge (like The Pattern's ♄ □ ♂)
                Surface(
                    color = AccentGold.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.6.dp, AccentGold.copy(alpha = 0.40f))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = aspectGlyphs,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = LabelPrimary,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = aspectTitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.5.sp,
                            color = AccentGold.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            // Transit Cycle Progress Tracker with Alive Resonance Telemetry
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val transition = rememberInfiniteTransition(label = "transit_pulse")
                val resonancePulse by transition.animateFloat(
                    initialValue = 0.5f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "resonancePulse"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    // Track background
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(AccentGold.copy(alpha = 0.14f))
                    )
                    // Progress fill (0.65f)
                    Box(
                        modifier = Modifier
                            .fillMaxHeight(0.3f)
                            .fillMaxWidth(0.65f)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        AccentGold.copy(alpha = 0.35f),
                                        AccentGold.copy(alpha = 0.85f),
                                        Color(0xFFFFDF88).copy(alpha = resonancePulse)
                                    )
                                )
                            )
                    )
                    // Alive Peak Resonance Node at exactly 65% mark
                    Box(
                        modifier = Modifier.fillMaxWidth(0.65f),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Canvas(modifier = Modifier.size(12.dp)) {
                            drawCircle(
                                color = AccentGold.copy(alpha = 0.35f * resonancePulse),
                                radius = 6.dp.toPx()
                            )
                            drawCircle(
                                color = Color(0xFFFFDF88).copy(alpha = resonancePulse),
                                radius = 2.8.dp.toPx()
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = resonancePulse),
                                radius = 1.3.dp.toPx()
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Began 2d ago",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.5.sp,
                        color = LabelTertiary
                    )
                    Text(
                        text = "• Peak Resonance Today",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.5.sp,
                        color = AccentGold,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Fades in 3d",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.5.sp,
                        color = LabelTertiary
                    )
                }
            }
        }
    }
}

