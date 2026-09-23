package com.orbitara.astrology.ui.home

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.DailyHoroscopeRepository
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.data.ObserverLocation
import com.orbitara.astrology.data.PreGeneratedContent
import com.orbitara.astrology.data.RecommendedQuestions
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.StaggeredReveal
import com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox
import com.orbitara.astrology.ui.home.today.DailyQuestionCard
import com.orbitara.astrology.ui.home.today.HoroscopeCard
import com.orbitara.astrology.ui.home.today.MoonCard
import com.orbitara.astrology.ui.home.today.TodayCompactBar
import com.orbitara.astrology.ui.home.today.TodayLargeHeader
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.rememberTodayKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Today — the screen people open every day.
 *
 * Three things, in the order a person wants them:
 *   1. Today's reading for their sign, with the placement it came from.
 *   2. Tonight's Moon, computed on the device for where they are.
 *   3. One question worth asking, and a way into Ask for anything else.
 *
 * Everything else the old Home carried — streak roadmap, notification centre, insight banners,
 * category grids — competed with those three for the same ten seconds of attention and has
 * been taken off this surface. The behaviour behind it stays: streaks still tick, the
 * notification permission is still requested, and all twelve signs are still pre-warmed so
 * the reading turns over at local midnight with no wait.
 */
@Composable
fun HomeScreen(
    userProfile: UserProfile,
    onAskQuestion: () -> Unit,
    onNavigateToVoid: () -> Unit,
    onNavigateToTarot: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val sign = userProfile.zodiacSign
    if (sign == null) {
        MissingBirthDateRecovery(modifier = modifier)
        return
    }

    val context = LocalContext.current
    val colors = rememberTodayColors()
    val dateKey = rememberTodayKey()
    val today = remember(dateKey) { LocalDate.now() }

    // ── Retention plumbing carried over from the previous Home ──
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            com.orbitara.astrology.notifications.DailyNotificationManager.scheduleAllNotifications(context)
            com.orbitara.astrology.notifications.CosmicEventNotificationScheduler.scheduleAllEventNotifications(context)
        }
    }
    LaunchedEffect(Unit) {
        StreakManager.initialize(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val manager = com.orbitara.astrology.notifications.NotificationPermissionManager
            if (manager.getPermissionState(context) ==
                com.orbitara.astrology.notifications.PermissionState.NOT_YET_REQUESTED
            ) {
                manager.markPermissionRequested(context)
                permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // ── Today's reading ──
    // Starts from the local cache, so a returning user sees today's reading on the first frame.
    var reading by remember(sign.name, dateKey) {
        mutableStateOf<CosmicOracleManager.DailyHoroscopeResult?>(
            DailyHoroscopeRepository.cached(context, sign.name, dateKey)
        )
    }
    LaunchedEffect(sign.name, dateKey) {
        if (reading == null) {
            val fetched = withTimeoutOrNull(9_000) {
                runCatching { DailyHoroscopeRepository.reading(context, userProfile) }.getOrNull()
            }
            // Never leave the hero empty: the curated general reading is the last resort, and it
            // is labelled as general on the card.
            reading = fetched
                ?: DailyHoroscopeRepository.cached(context, sign.name, dateKey)
                ?: PreGeneratedContent.dailyHoroscope(userProfile, today).copy(isGeneralGuidance = true)
        }
        // Tomorrow's shared reading, fetched once now so the card turns over at local midnight
        // with nothing to wait for. Served from cache on every later visit.
        launch(Dispatchers.IO) {
            runCatching { DailyHoroscopeRepository.reading(context, userProfile, today.plusDays(1)) }
        }
    }

    // If today's shared reading was not ready, look again a few times in the background and
    // swap it in when it lands. Bounded: three tries per visit, spaced out.
    LaunchedEffect(reading?.isGeneralGuidance, dateKey) {
        if (reading?.isGeneralGuidance != true) return@LaunchedEffect
        repeat(3) { attempt ->
            delay(20_000L * (attempt + 1))
            val fresh = runCatching { DailyHoroscopeRepository.reading(context, userProfile) }.getOrNull()
            if (fresh != null && !fresh.isGeneralGuidance) {
                reading = fresh
                return@LaunchedEffect
            }
        }
    }

    // ── Tonight's Moon ──
    var refreshToken by remember { mutableIntStateOf(0) }
    var moonSky by remember(dateKey) { mutableStateOf<LocalMoonSky?>(null) }
    var hasLocalHorizon by remember { mutableStateOf(false) }
    var moonLat by remember { mutableStateOf(0.0) }
    var moonLon by remember { mutableStateOf(0.0) }
    var showMoonHistory by remember { mutableStateOf(false) }
    LaunchedEffect(dateKey, refreshToken) {
        val located = withTimeoutOrNull(4_000) {
            runCatching { ObserverLocation.current(userProfile.birthPlace) }.getOrNull()
        }
        val latitude = located?.latitude ?: userProfile.latitude
        val longitude = located?.longitude ?: userProfile.longitude
        hasLocalHorizon = latitude != null && longitude != null
        moonLat = latitude ?: 0.0
        moonLon = longitude ?: 0.0
        moonSky = withContext(Dispatchers.Default) {
            // Phase and illumination are the same everywhere on Earth; only rise and set need
            // a real horizon, and those are hidden when there isn't one.
            runCatching { LocalMoon.at(latitude ?: 0.0, longitude ?: 0.0) }.getOrNull()
        }
    }

    // ── Pull to refresh ──
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) return@LaunchedEffect
        val fresh = withTimeoutOrNull(12_000) {
            runCatching {
                DailyHoroscopeRepository.reading(context, userProfile, forceRefresh = true)
            }.getOrNull()
        }
        if (fresh != null) reading = fresh
        refreshToken += 1
        isRefreshing = false
    }

    // ── Today's question ──
    val isPremium = SubscriptionManager.isPremiumUser.value
    val questions = remember(dateKey, isPremium, userProfile.gender) {
        RecommendedQuestions.forToday(
            dayOfYear = today.dayOfYear,
            isPremium = isPremium,
            count = 8,
            gender = userProfile.gender,
        )
    }
    val ask: (String) -> Unit = { question ->
        if (question.isNotBlank()) SubscriptionManager.prefillQuestion.value = question.take(300)
        onAskQuestion()
    }

    // ── Header ──
    val firstName = remember(userProfile.name) {
        userProfile.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() }
    }
    val salutation = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Still up"
    }
    val greeting = if (firstName != null) "$salutation, $firstName" else salutation
    val dateLine = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    }
    val shortDate = remember(today) {
        today.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }

    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val compactProgress by remember {
        derivedStateOf {
            val start = with(density) { 56.dp.toPx() }
            val span = with(density) { 36.dp.toPx() }
            ((scroll.value - start) / span).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (colors.isDark) Color.Transparent else OrbitaraTheme.colors.canvas),
    ) {
        com.orbitara.astrology.ui.home.today.HomeBackdrop(signName = sign.name, scroll = scroll)
        OrbitaraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .statusBarsPadding(),
            ) {
                Spacer(Modifier.height(20.dp))
                StaggeredReveal(index = 0) {
                    TodayLargeHeader(
                        dateLine = dateLine,
                        greeting = greeting,
                        avatarId = userProfile.avatarId,
                        userName = userProfile.name,
                        isDark = colors.isDark,
                        onToggleTheme = { dark ->
                            com.orbitara.astrology.theme.ThemePreferences.toggleFromUser(context, dark)
                        },
                        onProfile = onNavigateToProfile,
                    )
                }
                Spacer(Modifier.height(50.dp))
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    StaggeredReveal(index = 1) {
                        HoroscopeCard(
                            signName = sign.name,
                            dateLabel = shortDate,
                            reading = reading,
                            onShare = {
                                reading?.let { r ->
                                    com.orbitara.astrology.utils.ShareUtils.shareReading(
                                        context = context,
                                        title = r.headline.ifBlank { "${sign.name} today" },
                                        body = r.text,
                                        userName = userProfile.name,
                                        provenance = listOfNotNull(r.why.takeIf { it.isNotBlank() }),
                                        avatarId = userProfile.avatarId,
                                    )
                                }
                            },
                        )
                    }
                    StaggeredReveal(index = 2) {
                        MoonCard(
                            sky = moonSky,
                            hasLocalHorizon = hasLocalHorizon,
                            onOpenHistory = { showMoonHistory = true },
                            onAskImpact = ask,
                        )
                    }
                    StaggeredReveal(index = 3) {
                        DailyQuestionCard(
                            questions = questions,
                            onAsk = ask,
                            gender = userProfile.gender,
                            dayOfYear = today.dayOfYear,
                        )
                    }
                }
                // Clearance for the floating tab bar.
                Spacer(Modifier.height(140.dp))
            }
        }
        TodayCompactBar(progress = compactProgress, modifier = Modifier.align(Alignment.TopCenter))
    }

    if (showMoonHistory) {
        com.orbitara.astrology.ui.home.today.MoonHistorySheet(
            latitude = moonLat,
            longitude = moonLon,
            onDismiss = { showMoonHistory = false },
            onAskImpact = { question ->
                showMoonHistory = false
                ask(question)
            },
        )
    }
}
