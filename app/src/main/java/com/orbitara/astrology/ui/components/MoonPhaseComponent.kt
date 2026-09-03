package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.orbitara.astrology.data.SubscriptionManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.orbitara.astrology.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawWithCache
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.data.ObserverLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

data class MoonPhaseData(
    val phaseName: String,
    val illuminationPercent: Int,
    val moonAgeDays: Double,
    val manifestationTip: String,
    val phaseRatio: Float, // 0.0 (New Moon) to 1.0 (Full Moon) back to 0.0
    /**
     * True while the Moon is filling toward full.
     *
     * Carried explicitly because [phaseRatio] cannot express it: it was set to
     * `illumination / 100`, which is identical for a waxing and a waning crescent, so the orb
     * had no way to draw the lit side on the correct edge and a 20%-lit Moon three days after
     * new looked the same as one three days before it.
     */
    val isWaxing: Boolean = true,
    /** Apparent rotation of the lit edge for this observer. See [LocalMoonSky.brightLimbTiltDeg]. */
    val brightLimbTiltDeg: Float = 0f,
    val moonrise: java.time.LocalTime? = null,
    val moonset: java.time.LocalTime? = null,
    val isUpNow: Boolean = true,
    /** Where this was computed, e.g. "Kolkata". Blank when the zone names no city. */
    val placeLabel: String = "",
)

/**
 * Reads a [LocalMoonSky] into the card's view model, with the tip bank below.
 *
 * [hasObserver] gates the observer-specific half. Phase, illumination, age and direction are
 * identical for every observer on Earth and can always be shown; moonrise, moonset, altitude
 * and the tilt of the lit edge mean nothing without real coordinates.
 *
 * That distinction is not theoretical. The card seeded itself at 0°N 0°E while still labelling
 * the result with the city from the device time zone, so a reader in Kolkata was shown a
 * moonset computed for the Gulf of Guinea — about six hours out, since longitude enters the
 * hour angle directly — with " · Kolkata" printed next to it. Usually it was corrected within
 * a second, but when the location never resolves (offline, or a time zone that names no city
 * and no birth place to fall back on) it was permanent.
 */
private fun LocalMoonSky.toMoonPhaseData(hasObserver: Boolean): MoonPhaseData = MoonPhaseData(
    phaseName = phaseName,
    illuminationPercent = illuminatedPercent,
    moonAgeDays = ageDays,
    manifestationTip = manifestationTipFor(phaseName),
    phaseRatio = illuminatedFraction.toFloat().coerceIn(0f, 1f),
    isWaxing = isWaxing,
    // Withheld rather than approximated. A null rise/set hides the row entirely, and a zero
    // tilt draws the terminator on the vertical — the generic depiction, which claims nothing
    // about where the reader is standing.
    brightLimbTiltDeg = if (hasObserver) brightLimbTiltDeg.toFloat() else 0f,
    moonrise = if (hasObserver) moonrise else null,
    moonset = if (hasObserver) moonset else null,
    isUpNow = hasObserver && isUpNow,
    placeLabel = if (hasObserver) placeLabel else "",
)

private fun manifestationTipFor(phaseName: String): String = when (phaseName) {
    "New Moon" -> "New Moon Portal: The ideal phase for setting bold new intentions, starting fresh projects, and planting seeds of growth."
    "Waxing Crescent" -> "Building Momentum: Focus on taking early steps toward your goals while confidence and mental energy build."
    "First Quarter" -> "Overcoming Obstacles: Channel physical drive to push past doubts and make decisive progress."
    "Waxing Gibbous" -> "Refining Details: Fine-tune your plans, trust your intuition, and prepare for culmination."
    "Full Moon" -> "Full Moon Culmination: Peak energy for releasing emotional clutter, celebrating progress, and manifestation."
    "Waning Gibbous" -> "Gratitude & Sharing: Express appreciation for your wins, give back, and share wisdom with others."
    "Last Quarter", "Third Quarter" -> "Clearing & Forgiveness: Release old habits, forgive past missteps, and make room for fresh energy."
    else -> "Rest & Restoration: Recharge your mind and body, engage in quiet reflection, and prepare for the next cycle."
}

// `AstronomicalMoonCalculator` used to live here: a hardcoded-UTC port of the backend's
// mean-synodic-cycle arithmetic, carrying the same Julian Day defect (the Meeus formula's two
// INT() truncations were dropped, adding a spurious fractional term worth up to a day). It has
// been replaced by com.orbitara.astrology.data.LocalMoon, which computes the true elongation
// from the app's own ephemeris and adds everything that actually varies by location — the
// observer's own date, moonrise and moonset, whether the Moon is up, and the tilt of the lit
// edge. Three independent phase implementations are now one.

@Composable
fun MoonPhaseComponent(
    livePlanets: List<PlanetPosition> = emptyList(),
    onNavigateToAsk: ((String) -> Unit)? = null,
    /** Last-resort coordinates when the device zone names no city. */
    birthPlace: String = "",
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    // Seeded with the global half only — phase, illumination, age and direction, which are the
    // same for every observer at this instant — then refined once real coordinates resolve.
    // hasObserver = false is what keeps the placeholder coordinates below from reaching the UI.
    // Seeded empty and filled by the effect below, rather than computed in the `remember`
    // initialiser.
    //
    // `LocalMoon.at` scans the whole local day at ten-minute steps to find moonrise and moonset
    // — about 145 iterations, each evaluating the lunar series, the obliquity and an
    // ecliptic-to-equatorial transform. That is well over a thousand trig operations, and a
    // `remember` initialiser runs on the main thread during composition, so it landed as a
    // hitch the first time Home was drawn.
    var moonDataState by remember { mutableStateOf<MoonPhaseData?>(null) }
    var showLunarCalendar by remember { mutableStateOf(false) }

    // The backend /moon-phase override is deliberately gone. It answered in UTC with no
    // latitude, longitude or timezone, so it could only ever return one global answer — and it
    // overwrote a locally computed one that was already better. A server cannot know where the
    // user is standing; the device can.
    LaunchedEffect(birthPlace) {
        // The global half first, so the card fills in immediately, then the local half once the
        // observer's coordinates resolve. Both hops run on Dispatchers.Default: the rise/set scan
        // is over a thousand trig operations and a LaunchedEffect body otherwise runs on the main
        // dispatcher, which would move the hitch rather than remove it.
        moonDataState = withContext(Dispatchers.Default) {
            LocalMoon.at(latitude = 0.0, longitude = 0.0).toMoonPhaseData(hasObserver = false)
        }
        val geo = ObserverLocation.current(birthPlace) ?: return@LaunchedEffect
        moonDataState = withContext(Dispatchers.Default) {
            LocalMoon.at(
                latitude = geo.latitude,
                longitude = geo.longitude,
                placeLabel = ObserverLocation.label(),
            ).toMoonPhaseData(hasObserver = true)
        }
    }

    // Nothing to show until the first computation lands — a frame or two. Reserving the card's
    // height keeps the Home scroll from jumping when it arrives.
    // Shadowed as a non-null local so the whole card body below reads it directly, with no
    // null checks threaded through twenty call sites.
    val moonData = moonDataState ?: run {
        Spacer(modifier = modifier.fillMaxWidth().height(260.dp))
        return
    }

    // The Moon's sign: real, or absent. Never "Cancer".
    //
    // This was `livePlanets.find { it.name == "Moon" }?.rasiName ?: "Cancer"`, printed as a
    // "Moon Sign" metric under a header reading LIVE MOON PHASE, and interpolated into the AI
    // prompt at the bottom of this card. So whenever the planet list was empty — which, before
    // LiveSkyState, was every offline launch — a quarter of the users of this app were told the
    // Moon was in Cancer and the model was told the same thing and wrote a reading around it.
    // Cancer is the Moon's own sign, which is presumably why it was chosen, and it is wrong
    // about eleven twelfths of the time.
    //
    // There is no need for a default: the Moon's sidereal longitude is computed on this device
    // by the same solver that drives the transit alerts, needs no network, and takes microseconds.
    // So the fallback is not a guess, it is the real calculation — and if even that fails, the
    // sign is null and the row is dropped rather than invented.
    val liveMoonSign = remember(livePlanets) {
        livePlanets.find { it.name.equals("Moon", ignoreCase = true) }
            ?.rasiName
            ?.takeIf { it.isNotBlank() }
    }
    var computedMoonSign by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(liveMoonSign) {
        if (liveMoonSign != null) {
            computedMoonSign = null
            return@LaunchedEffect
        }
        computedMoonSign = withContext(Dispatchers.Default) {
            runCatching {
                com.orbitara.astrology.data.PlanetaryTransitEngine.currentPositions()
                    .find { it.name.equals("Moon", ignoreCase = true) }
                    ?.rashiName
                    ?.takeIf { it.isNotBlank() }
            }.getOrNull()
        }
    }
    val moonSign: String? = liveMoonSign ?: computedMoonSign

    // The card's own "breathing glow" transition was declared here and never read either — a
    // second Choreographer subscription driving nothing. Home had two of them.

    IosGroupedCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header Row (iOS Style)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LIVE MOON PHASE",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelSecondary,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = moonData.phaseName,
                        style = MaterialTheme.typography.titleLarge,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Translucent iOS Pill Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(SystemDarkGrouped)
                        .border(0.5.dp, GlassThin, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AccentMint)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${moonData.illuminationPercent}% ILLUMINATED",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 3D Animated Moon Orb + Key Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Custom Animated 3D Lunar Orb
                Realistic3DMoonOrb(moonData = moonData)

                Spacer(modifier = Modifier.width(20.dp))

                // Lunar Metrics Grid with iOS Hairline Separators
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // ☽ stays: it is the astronomical sign for the Moon, not decoration.
                    //
                    // The row is omitted entirely when the sign is unknown. Everything else in
                    // this column — phase, illumination, age, direction — is computed from the
                    // Sun-Earth-Moon geometry and is always available, so dropping one row
                    // leaves a coherent card rather than an obviously broken one.
                    if (moonSign != null) {
                        LunarMetricRow(label = "Moon Sign", value = "$moonSign ☽")
                        HorizontalDivider(color = GlassThin, thickness = 0.5.dp)
                    }
                    LunarMetricRow(label = "Lunar Age", value = "${moonData.moonAgeDays} days")
                    HorizontalDivider(color = GlassThin, thickness = 0.5.dp)
                    // Read from the ephemeris rather than inferred from age. The old
                    // `moonAgeDays < 14.8` test compared against half a *mean* lunation, so it
                    // could label a waning Moon "Waxing" for hours around full.
                    LunarMetricRow(
                        label = "Cycle State",
                        value = if (moonData.isWaxing) "Waxing" else "Waning",
                        trailingIcon = if (moonData.isWaxing) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                    )
                    // The genuinely local facts. Same Moon, same percentage lit, different
                    // sky: these are what an Indian and a UK reader do not share.
                    val timeFormat = remember {
                        java.time.format.DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.US)
                    }
                    val rise = moonData.moonrise
                    val set = moonData.moonset
                    if (rise != null || set != null) {
                        HorizontalDivider(color = GlassThin, thickness = 0.5.dp)
                        LunarMetricRow(
                            label = if (moonData.isUpNow) "Sets" else "Rises",
                            value = buildString {
                                val next = if (moonData.isUpNow) set ?: rise else rise ?: set
                                append(next?.format(timeFormat) ?: "—")
                                if (moonData.placeLabel.isNotBlank()) {
                                    append(" · ${moonData.placeLabel}")
                                }
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Action Row: "Know Moon's Impact Today" -> Redirects to Ask with ready prompt
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        // The sign is stated to the model only when it is known. Interpolating
                        // a default here was worse than the visible row: the model treats the
                        // prompt as fact and writes a confident reading about a placement that
                        // was never computed, which is a fabrication laundered through the AI.
                        val signClause = moonSign?.let { " in $it" }.orEmpty()
                        val questionPrompt = "How does today's ${moonData.phaseName} " +
                            "(${moonData.illuminationPercent}% illuminated$signClause) " +
                            "affect my energy, decisions, and emotions today?"
                        SubscriptionManager.autoCategory.value = "Astrology"
                        SubscriptionManager.autoSubmitQuestion.value = questionPrompt
                        onNavigateToAsk?.invoke(questionPrompt)
                    }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Know Moon's Impact Today",
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentGold,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Ask Cosmic Guide",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentBlue,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Daily Manifestation Guidance Card (iOS Glass Banner)
            val isPremium = SubscriptionManager.isPremiumUser.value
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SystemDarkGrouped)
                    .border(0.5.dp, GlassThin, RoundedCornerShape(16.dp))
                    .clickable {
                        if (!isPremium) {
                            SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Moon Insights"))
                        }
                    }
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LUNAR MANIFESTATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentIvory,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        if (!isPremium) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Unlock Full Ritual",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentBlue,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = moonData.manifestationTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        lineHeight = 19.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Tap target for 30-Day Lunar Horizon Calendar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showLunarCalendar = true
                    }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Explore 30-Day Lunar Horizon & Void Moon",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentGold,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }

    if (showLunarCalendar) {
        LunarCalendarSheet(onDismiss = { showLunarCalendar = false })
    }
}

@Composable
private fun LunarMetricRow(
    label: String,
    value: String,
    trailingIcon: ImageVector? = null,
    iconTint: Color = AccentBlue,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold
            )
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun Realistic3DMoonOrb(
    moonData: MoonPhaseData,
    modifier: Modifier = Modifier
) {
    // From the ephemeris, not inferred from age. `moonAgeDays < 14.8` compared against half a
    // mean lunation, so it drew a waning Moon lit on the wrong side for hours around full.
    val isWaxing = moonData.isWaxing
    val illuminatedFraction = moonData.phaseRatio

    // `glowAlpha` used to be declared here and never read. An unread infinite transition still
    // registers a frame callback with the Choreographer for as long as it is composed, so it
    // kept the frame loop awake on the app's landing screen and drove nothing at all. Deleted.
    val infiniteTransition = rememberInfiniteTransition(label = "moon_pulse")
    val floatY by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )
    val floatRot by infiniteTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_rot"
    )

    Box(
        modifier = modifier.size(100.dp),
        contentAlignment = Alignment.Center
    ) {
        val moonPainter = painterResource(id = R.drawable.real_moon_hd)
        
        Image(
            painter = moonPainter,
            contentDescription = "Real Moon Phase",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(90.dp)
                // Both animated values are read *inside* graphicsLayer, which is a draw-phase
                // lambda. That is the whole performance fix on this screen.
                //
                // The float used to be `Modifier.offset(y = floatY.dp)` — the non-lambda
                // overload, which reads the animation during *composition*. So this composable
                // recomposed at the display's refresh rate, forever, and the draw block below
                // re-ran with it: four Path allocations, two radial gradients, and a Skia
                // `Path.op` boolean — the most expensive primitive available — sixty to a
                // hundred and twenty times a second, on the app's landing screen. It competed
                // for the main thread with the Home scroll, which is exactly where the lag was
                // most visible.
                //
                // Read here instead, the animation never invalidates composition or layout —
                // only the layer's transform, which the GPU applies for free.
                //
                // rotationZ also carries the observer's bright-limb angle: the terminator below
                // is built on a vertical axis, which is only what a mid-northern-latitude viewer
                // sees. Sign is negated because the tilt is measured anticlockwise from the
                // observer's zenith while Compose's rotationZ runs clockwise.
                .graphicsLayer {
                    translationY = floatY.dp.toPx()
                    rotationZ = floatRot - moonData.brightLimbTiltDeg
                }
                // drawWithCache, not drawWithContent: the build block runs only when the size or
                // one of the values it reads changes, and the phase changes once a day. Every
                // path, gradient and the path boolean are now computed once instead of per
                // frame, and the per-frame work is four cheap draw calls against cached objects.
                .drawWithCache {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    val earthshine = Brush.radialGradient(
                        colors = listOf(Color(0xFF1C1E26), Color(0xFF07080A)),
                        center = Offset(center.x - radius * 0.4f, center.y - radius * 0.4f),
                        radius = radius * 1.5f,
                    )
                    val vignette = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Transparent, Color(0xCC000000)),
                        center = center,
                        radius = radius * 1.02f,
                    )

                    val discRect = androidx.compose.ui.geometry.Rect(
                        center.x - radius, center.y - radius,
                        center.x + radius, center.y + radius,
                    )
                    val discClip = Path().apply { addOval(discRect) }

                    val litSidePath = Path().apply {
                        if (isWaxing) {
                            addRect(
                                androidx.compose.ui.geometry.Rect(
                                    center.x, center.y - radius, center.x + radius, center.y + radius
                                )
                            )
                        } else {
                            addRect(
                                androidx.compose.ui.geometry.Rect(
                                    center.x - radius, center.y - radius, center.x, center.y + radius
                                )
                            )
                        }
                    }
                    val ellipseWidth = radius * kotlin.math.abs((illuminatedFraction - 0.5f) * 2f)
                    val terminatorPath = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                center.x - ellipseWidth, center.y - radius,
                                center.x + ellipseWidth, center.y + radius,
                            )
                        )
                    }
                    val litPath = Path().apply {
                        op(
                            litSidePath,
                            terminatorPath,
                            if (illuminatedFraction < 0.5f) {
                                androidx.compose.ui.graphics.PathOperation.Difference
                            } else {
                                androidx.compose.ui.graphics.PathOperation.Union
                            },
                        )
                    }

                    val edgeStroke = Stroke(width = 0.8.dp.toPx())

                    onDrawWithContent {
                        drawCircle(brush = earthshine, radius = radius, center = center)
                        clipPath(discClip) {
                            clipPath(litPath) {
                                this@onDrawWithContent.drawContent()
                            }
                        }
                        drawCircle(brush = vignette, radius = radius, center = center)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.25f),
                            radius = radius,
                            center = center,
                            style = edgeStroke,
                        )
                    }
                }
        )
    }
}
