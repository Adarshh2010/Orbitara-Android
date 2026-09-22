package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.ui.components.drawZodiacGlyph
import com.orbitara.astrology.data.AstrologyApiClient
import com.orbitara.astrology.data.ChartCacheManager
import com.orbitara.astrology.data.GeoLocationProvider
import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import kotlinx.coroutines.delay
import java.time.ZoneOffset
import kotlin.math.cos
import kotlin.math.sin

/**
 * "Placing your lights."
 *
 * Haute-couture astronomical alignment experience.
 * Real NASA/Swiss Ephemeris calculation driving a living, multi-layered brass astrolabe
 * with an animated traveling starlight node and sequentially illuminated Lumina badges.
 */
@Composable
fun CosmicProfileBuildingScreen(
    onNext: () -> Unit,
    userName: String = "",
    birthDay: Int = 0,
    birthMonth: Int = 0,
    birthYear: String = "",
    birthTime: String = "",
    birthPlace: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = com.orbitara.astrology.utils.rememberHapticFeedback()

    var progress by remember { mutableFloatStateOf(0f) }
    var chart by remember { mutableStateOf<NatalChartData?>(null) }
    var finished by remember { mutableStateOf(false) }
    var activeLightStage by remember { mutableIntStateOf(0) } // 1 = Sun, 2 = Moon, 3 = Rising
    var showSoulmateBanner by remember { mutableStateOf(false) }
    var showBigThreeReveal by remember { mutableStateOf(false) }

    val year = remember(birthYear) { birthYear.toIntOrNull() ?: 2010 }
    val validDay = remember(birthDay) { if (birthDay in 1..31) birthDay else 3 }
    val validMonth = remember(birthMonth) { if (birthMonth in 1..12) birthMonth else 3 }

    val displayMonthShort = remember(validMonth) {
        when (validMonth) {
            1 -> "Jan"; 2 -> "Feb"; 3 -> "Mar"; 4 -> "Apr"; 5 -> "May"; 6 -> "Jun"
            7 -> "Jul"; 8 -> "Aug"; 9 -> "Sep"; 10 -> "Oct"; 11 -> "Nov"; 12 -> "Dec"
            else -> "Mar"
        }
    }

    val displayCity = remember(birthPlace) {
        if (birthPlace.isBlank()) "" else birthPlace.split(",").firstOrNull()?.trim() ?: birthPlace
    }

    val displayTime = remember(birthTime) {
        if (birthTime.isBlank()) "12:00" else birthTime
    }

    // Coordinates formatted subline: "3 Mar 2010 · 12:00 · City" (omit city if empty)
    val sublineText = remember(validDay, displayMonthShort, year, displayTime, displayCity) {
        if (displayCity.isNotBlank()) {
            "$validDay $displayMonthShort $year  ·  $displayTime  ·  $displayCity"
        } else {
            "$validDay $displayMonthShort $year  ·  $displayTime"
        }
    }

    // Resolved placements
    val defaultSunZodiac = remember(validMonth, validDay) { getZodiacByMonth(validMonth, validDay) }
    var sunSignName by remember { mutableStateOf(defaultSunZodiac.name) }
    var moonSign by remember { mutableStateOf("Libra") }
    var risingSign by remember { mutableStateOf("Gemini") }

    LaunchedEffect(birthPlace, birthDay, birthMonth, birthYear, birthTime) {
        val timeParts = birthTime.split(":")
        val hour = timeParts.getOrNull(0)?.filter(Char::isDigit)?.toIntOrNull() ?: 12
        val minute = timeParts.getOrNull(1)?.filter(Char::isDigit)?.toIntOrNull() ?: 0

        val birthMoment = runCatching {
            java.time.LocalDateTime.of(year, validMonth, validDay, hour, minute)
        }.getOrElse { java.time.LocalDateTime.now() }

        // ── Stage 0: Horizon Calibration ──
        progress = 0.15f
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Selection)
        // Paced around the real work below rather than padded in front of it: if geocoding
        // is slow the user waits no longer than the lookup itself.
        val geoStartedAt = android.os.SystemClock.uptimeMillis()

        val geo = if (birthPlace.isBlank()) {
            com.orbitara.astrology.data.GeoCoordinates(28.6692, 77.4538, "+05:30")
        } else {
            runCatching {
                GeoLocationProvider.getCoordinates(birthPlace, at = birthMoment)
            }.getOrNull() ?: com.orbitara.astrology.data.GeoCoordinates(28.6692, 77.4538, "+05:30")
        }

        com.orbitara.astrology.ui.onboarding.cinematic.holdAtLeast(geoStartedAt, 700)

        // ── Stage 1: Placing Sun Light ──
        activeLightStage = 1
        progress = 0.38f
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.CelestialResonance)
        val castStartedAt = android.os.SystemClock.uptimeMillis()

        val iso = birthMoment.toLocalDate().toString() +
            "T" + "%02d:%02d:00".format(hour, minute) + geo.timezoneOffset

        var castResult = runCatching {
            AstrologyApiClient.getPlanetPositions(iso, geo.timezoneOffset, geo.latitude, geo.longitude)
        }.getOrNull()

        if (castResult == null || castResult.planets.isEmpty()) {
            val zoneOffset = runCatching { ZoneOffset.of(geo.timezoneOffset) }
                .getOrElse { ZoneOffset.ofHoursMinutes(5, 30) }
            castResult = LocalNatalChart.cast(
                birthDate = birthMoment.toLocalDate(),
                birthTime24 = "%02d:%02d".format(hour, minute),
                utcOffset = zoneOffset,
                latitude = geo.latitude,
                longitude = geo.longitude
            )
        }

        com.orbitara.astrology.ui.onboarding.cinematic.holdAtLeast(castStartedAt, 950)

        // ── Stage 2: Placing Moon Light ──
        activeLightStage = 2
        progress = 0.70f
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Light)
        delay(600)

        if (castResult != null && castResult.planets.isNotEmpty()) {
            chart = castResult
            castResult.getPlanet("Sun")?.let { sunSignName = it.rasiName }
            castResult.getPlanet("Moon")?.let { moonSign = it.rasiName }
            if (castResult.ascendant.isNotBlank()) {
                risingSign = castResult.ascendant
            }
        }

        // ── Stage 3: Placing Rising Light ──
        activeLightStage = 3
        progress = 0.95f
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Medium)
        delay(600)

        // Save profile
        val profile = UserProfile(
            name = userName,
            birthDay = validDay,
            birthMonth = validMonth,
            birthYear = year.toString(),
            birthTime = birthTime,
            birthPlace = birthPlace,
            zodiacSign = defaultSunZodiac,
            latitude = geo.latitude,
            longitude = geo.longitude,
        )
        runCatching {
            if (castResult != null) ChartCacheManager.saveChart(context, profile, castResult)
        }

        progress = 1.0f
        finished = true
        showSoulmateBanner = true
        haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.CelestialResonance)

        // A held beat on the completed sky before the Big Three arrive — a payoff, not a wait.
        delay(1200)
        showBigThreeReveal = true
    }

    AnimatedContent(
        targetState = showBigThreeReveal,
        transitionSpec = {
            (fadeIn(tween(450)) + slideInHorizontally(tween(450)) { it / 3 }) togetherWith
                (fadeOut(tween(300)) + slideOutHorizontally(tween(300)) { -it / 3 })
        },
        label = "profileBuildingOrReveal"
    ) { inReveal ->
        if (inReveal) {
            BigThreeRevealView(
                sunSign = sunSignName,
                moonSign = moonSign,
                risingSign = risingSign,
                onComplete = onNext,
                onSkip = onNext,
                modifier = modifier
            )
        } else {
            // Orbitara Signature Celestial Obsidian Sanctuary Ground
            Box(
                modifier = modifier
                    .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF07050E),
                        Color(0xFF0F0B1E),
                        Color(0xFF080612)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // This stage keeps its own deep-space ground, so it keeps its own starfield too.
        androidx.compose.runtime.CompositionLocalProvider(
            com.orbitara.astrology.ui.onboarding.cinematic.LocalCinematicOnboarding provides false
        ) {
            com.orbitara.astrology.ui.components.StarfieldBackground(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // ── Top Optional Floating Soulmate Banner (Orbitara Luxury Glass) ──
            AnimatedVisibility(
                visible = showSoulmateBanner,
                enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { -it },
                exit = fadeOut(tween(300)) + slideOutVertically(tween(300)) { -it }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF171228).copy(alpha = 0.90f))
                        .border(0.6.dp, AccentGold.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Give a friend a glimpse of their soulmate",
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 14.sp,
                            color = com.orbitara.astrology.theme.AccentIvory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = AccentGold,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    val sendIntent = android.content.Intent().apply {
                                        action = android.content.Intent.ACTION_SEND
                                        putExtra(
                                            android.content.Intent.EXTRA_TEXT,
                                            "Discover your cosmic lights and soulmate blueprint on Orbitara: https://orbitara.app"
                                        )
                                        type = "text/plain"
                                    }
                                    context.startActivity(android.content.Intent.createChooser(sendIntent, null))
                                }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = com.orbitara.astrology.theme.LabelTertiary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { showSoulmateBanner = false }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // ── Primary Haute-Couture Title ──
            Text(
                text = "Placing your lights.",
                fontFamily = OrbitaraSerifFamily,
                fontSize = 36.sp,
                fontWeight = FontWeight.Normal,
                color = com.orbitara.astrology.theme.AccentIvory,
                textAlign = TextAlign.Center,
                lineHeight = 44.sp,
            )

            Spacer(modifier = Modifier.height(24.dp))

            // ── Living Multi-Layered Engraved Astrolabe ──
            LivingEngravedAstrolabe(
                activeStage = activeLightStage,
                sunSign = sunSignName,
                moonSign = moonSign,
                risingSign = risingSign,
                progress = progress,
                modifier = Modifier.size(260.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // ── Classical Coordinates & Birth Moment Subline ──
            Text(
                text = sublineText,
                fontFamily = OrbitaraSerifFamily,
                fontSize = 15.sp,
                color = AccentGold.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                letterSpacing = 1.1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(44.dp))

            // ── 3 Illuminated Lumina Badges (Sun · Moon · Rising) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top,
            ) {
                LuminaBadge(
                    label = "SUN",
                    sign = sunSignName,
                    type = LuminaType.SUN,
                    isIlluminated = activeLightStage >= 1,
                    modifier = Modifier.weight(1f)
                )

                LuminaBadge(
                    label = "MOON",
                    sign = moonSign,
                    type = LuminaType.MOON,
                    isIlluminated = activeLightStage >= 2,
                    modifier = Modifier.weight(1f)
                )

                LuminaBadge(
                    label = "RISING",
                    sign = risingSign,
                    type = LuminaType.RISING,
                    isIlluminated = activeLightStage >= 3,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(48.dp))
        }
    }
        }
    }
}

enum class LuminaType { SUN, MOON, RISING }

/**
 * Circular illuminated Lumina chip with multi-layered breathing vector artwork.
 */
@Composable
private fun LuminaBadge(
    label: String,
    sign: String,
    type: LuminaType,
    isIlluminated: Boolean,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (isIlluminated) 1f else 0.85f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "lumina_scale"
    )

    val alpha by animateFloatAsState(
        targetValue = if (isIlluminated) 1f else 0.25f,
        animationSpec = tween(600),
        label = "lumina_alpha"
    )

    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Circular Chip
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color(0xFF140F24).copy(alpha = if (isIlluminated) 0.95f else 0.45f))
                .border(
                    width = if (isIlluminated) 1.2.dp else 0.6.dp,
                    color = if (isIlluminated) AccentGold else Color(0xFF382F4E),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(32.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val strokeColor = if (isIlluminated) AccentGold else Color(0xFF8C7D9E)

                when (type) {
                    LuminaType.SUN -> {
                        // Central solar disc
                        drawCircle(
                            color = strokeColor,
                            radius = 6.dp.toPx(),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                        drawCircle(
                            color = strokeColor.copy(alpha = 0.25f),
                            radius = 4.dp.toPx(),
                        )
                        // 8 solar rays
                        for (i in 0 until 8) {
                            val angle = Math.toRadians(i * 45.0)
                            val r1 = 8.5.dp.toPx()
                            val r2 = 12.dp.toPx()
                            drawLine(
                                color = strokeColor,
                                start = Offset(
                                    center.x + r1 * cos(angle).toFloat(),
                                    center.y + r1 * sin(angle).toFloat()
                                ),
                                end = Offset(
                                    center.x + r2 * cos(angle).toFloat(),
                                    center.y + r2 * sin(angle).toFloat()
                                ),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    LuminaType.MOON -> {
                        // Classical crescent moon path
                        val r = 9.dp.toPx()
                        val moonPath = Path().apply {
                            moveTo(center.x + r * 0.4f, center.y - r)
                            // Outer arc
                            cubicTo(
                                center.x - r * 1.3f, center.y - r * 0.7f,
                                center.x - r * 1.3f, center.y + r * 0.7f,
                                center.x + r * 0.4f, center.y + r
                            )
                            // Inner cut arc
                            cubicTo(
                                center.x - r * 0.3f, center.y + r * 0.5f,
                                center.x - r * 0.3f, center.y - r * 0.5f,
                                center.x + r * 0.4f, center.y - r
                            )
                            close()
                        }
                        drawPath(moonPath, color = strokeColor)
                    }

                    LuminaType.RISING -> {
                        // Rising diagonal starlight arrow passing through the horizon
                        val r = 10.dp.toPx()
                        // Horizon line
                        drawLine(
                            color = strokeColor.copy(alpha = 0.55f),
                            start = Offset(center.x - r * 0.8f, center.y + r * 0.35f),
                            end = Offset(center.x + r * 0.8f, center.y + r * 0.35f),
                            strokeWidth = 1.2.dp.toPx()
                        )
                        // Ascending vector arrow
                        drawLine(
                            color = strokeColor,
                            start = Offset(center.x, center.y + r * 0.35f),
                            end = Offset(center.x, center.y - r * 0.8f),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        // Arrow head
                        val arrowHead = Path().apply {
                            moveTo(center.x, center.y - r * 0.9f)
                            lineTo(center.x - 4.dp.toPx(), center.y - r * 0.4f)
                            lineTo(center.x + 4.dp.toPx(), center.y - r * 0.4f)
                            close()
                        }
                        drawPath(arrowHead, color = strokeColor)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Badge Label (SUN / MOON / RISING)
        Text(
            text = label,
            fontFamily = OrbitaraSerifFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = AccentGold.copy(alpha = if (isIlluminated) 0.90f else 0.45f),
            letterSpacing = 2.4.sp,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(3.dp))

        // Sign Name
        Text(
            text = sign,
            fontFamily = OrbitaraSerifFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = com.orbitara.astrology.theme.AccentIvory.copy(alpha = alpha),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Living Antique Engraved Astrolabe.
 *
 * Multi-layered procedural Canvas:
 * - Layer 0: Solar Atmospheric Aura (breathing radial gradient)
 * - Layer 1: Concentric Brass Hairline Dials (0.8dp & 1.2dp)
 * - Layer 2: 12 Zodiac Houses with engraved classical glyphs
 * - Layer 3: 72 Sunburst Degree Ticks with subtle mechanical rotation drift
 * - Layer 4: Innermost Sacred Void
 * - Layer 5: Travelling Luminous Starlight Node with 4-point diffraction spike flare
 */
@Composable
private fun LivingEngravedAstrolabe(
    activeStage: Int,
    sunSign: String,
    moonSign: String,
    risingSign: String,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val zodiacOrder = remember {
        listOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces")
    }

    // Determine target angle for travelling starlight node
    val targetSign = when (activeStage) {
        1 -> sunSign
        2 -> moonSign
        3 -> risingSign
        else -> sunSign
    }

    val targetSignIndex = remember(targetSign) {
        val idx = zodiacOrder.indexOfFirst { it.equals(targetSign, ignoreCase = true) }
        if (idx != -1) idx else 11 // Pisces by default
    }

    val targetAngleDeg = remember(targetSignIndex) {
        // Center of the sign's 30-degree sector (0° starts at 3 o'clock / East)
        (targetSignIndex * 30f + 15f) - 90f
    }

    val animatedNodeAngle by animateFloatAsState(
        targetValue = targetAngleDeg,
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "astrolabe_node_angle"
    )

    // Breathing solar aura transition
    val infiniteTransition = rememberInfiniteTransition(label = "astrolabe_life")
    val auraBreath by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(3800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_breath"
    )

    // Slow mechanical gear drift
    val tickDriftAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(140000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tick_drift"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension / 2f - 4.dp.toPx()
        val bronze = AccentGold
        val bronzeMuted = AccentGold.copy(alpha = 0.40f)
        val brassHairline = 0.9.dp.toPx()

        // ── Layer 0: Solar Atmospheric Aura ──
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AccentGold.copy(alpha = 0.22f),
                    Color(0xFF8B6C38).copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = maxR * 1.05f * auraBreath
            )
        )

        // ── Layer 1: Concentric Brass Dials ──
        // Outermost boundary ring
        drawCircle(
            color = bronze,
            radius = maxR,
            style = Stroke(width = brassHairline * 1.3f)
        )
        // Outer decorative track ring
        drawCircle(
            color = bronzeMuted,
            radius = maxR - 2.5.dp.toPx(),
            style = Stroke(width = brassHairline * 0.7f)
        )
        // Zodiac inner boundary ring
        val zodiacInnerR = maxR * 0.72f
        drawCircle(
            color = bronze,
            radius = zodiacInnerR,
            style = Stroke(width = brassHairline)
        )

        // ── Layer 2: 12 Zodiac Houses & Engraved Glyphs ──
        for (i in 0 until 12) {
            val spokeAngleRad = Math.toRadians(i * 30.0 - 90.0)
            val p1 = Offset(
                center.x + zodiacInnerR * cos(spokeAngleRad).toFloat(),
                center.y + zodiacInnerR * sin(spokeAngleRad).toFloat()
            )
            val p2 = Offset(
                center.x + maxR * cos(spokeAngleRad).toFloat(),
                center.y + maxR * sin(spokeAngleRad).toFloat()
            )
            // Radial dividing spoke
            drawLine(
                color = bronzeMuted,
                start = p1,
                end = p2,
                strokeWidth = brassHairline * 0.75f
            )

            // Engraved Zodiac Vector Glyph in sector center (zero emoji, pure horological vector)
            val glyphAngleRad = Math.toRadians(i * 30.0 + 15.0 - 90.0)
            val glyphR = (maxR + zodiacInnerR) / 2f
            val glyphCenter = Offset(
                center.x + glyphR * cos(glyphAngleRad).toFloat(),
                center.y + glyphR * sin(glyphAngleRad).toFloat()
            )

            drawZodiacGlyph(
                signName = zodiacOrder[i],
                center = glyphCenter,
                size = 12.dp.toPx(),
                color = AccentGold.copy(alpha = 0.85f),
                strokeWidth = 1.1.dp.toPx()
            )
        }

        // ── Layer 3: 72 Sunburst Degree Ticks ──
        val innerVoidR = maxR * 0.38f
        // Circular ring separating ticks and central void
        drawCircle(
            color = bronze,
            radius = innerVoidR,
            style = Stroke(width = brassHairline)
        )

        rotate(tickDriftAngle, center) {
            for (t in 0 until 72) {
                val tickAngleRad = Math.toRadians(t * 5.0)
                val isMajor = t % 6 == 0
                val tickStartR = zodiacInnerR - 1.dp.toPx()
                val tickEndR = if (isMajor) innerVoidR + 4.dp.toPx() else innerVoidR + 14.dp.toPx()

                drawLine(
                    color = if (isMajor) bronze else bronzeMuted.copy(alpha = 0.35f),
                    start = Offset(
                        center.x + tickStartR * cos(tickAngleRad).toFloat(),
                        center.y + tickStartR * sin(tickAngleRad).toFloat()
                    ),
                    end = Offset(
                        center.x + tickEndR * cos(tickAngleRad).toFloat(),
                        center.y + tickEndR * sin(tickAngleRad).toFloat()
                    ),
                    strokeWidth = if (isMajor) brassHairline else brassHairline * 0.55f
                )
            }
        }

        // ── Layer 4: Innermost Sanctuary Void ──
        drawCircle(
            color = Color(0xFF0A0714),
            radius = innerVoidR - 0.5.dp.toPx()
        )
        drawCircle(
            color = Color(0xFF161028),
            radius = innerVoidR * 0.65f
        )
        // Central sacred anchor point
        drawCircle(
            color = bronze,
            radius = 2.dp.toPx()
        )

        // ── Layer 5: Travelling Luminous Starlight Node ──
        val nodeAngleRad = Math.toRadians(animatedNodeAngle.toDouble())
        val nodeR = maxR - 1.2.dp.toPx()
        val nodePos = Offset(
            center.x + nodeR * cos(nodeAngleRad).toFloat(),
            center.y + nodeR * sin(nodeAngleRad).toFloat()
        )

        // Starlight lens flare corona
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White,
                    AccentGold.copy(alpha = 0.7f),
                    Color.Transparent
                ),
                center = nodePos,
                radius = 12.dp.toPx()
            )
        )

        // 4-point gold star diffraction spike
        val spikeLen = 8.dp.toPx()
        drawLine(
            color = AccentGold,
            start = Offset(nodePos.x - spikeLen, nodePos.y),
            end = Offset(nodePos.x + spikeLen, nodePos.y),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = AccentGold,
            start = Offset(nodePos.x, nodePos.y - spikeLen),
            end = Offset(nodePos.x, nodePos.y + spikeLen),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Solid golden core
        drawCircle(
            color = Color(0xFFFAF7F0),
            radius = 3.2.dp.toPx(),
            center = nodePos
        )
        drawCircle(
            color = bronze,
            radius = 3.2.dp.toPx(),
            center = nodePos,
            style = Stroke(width = 0.9.dp.toPx())
        )
    }
}

