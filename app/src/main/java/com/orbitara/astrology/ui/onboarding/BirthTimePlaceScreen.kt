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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.GeoCoordinates
import com.orbitara.astrology.data.GeoLocationProvider
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.CelestialAstrolabeVisual
import com.orbitara.astrology.ui.components.CelestialCityBeaconVisual
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.abs

// Comprehensive Worldwide & Indian Metropolises Autocomplete
private val allCities = listOf(
    // India
    "Ghaziabad, Uttar Pradesh, India", "Delhi, NCR, India", "Mumbai, Maharashtra, India",
    "Bangalore, Karnataka, India", "Hyderabad, Telangana, India", "Ahmedabad, Gujarat, India",
    "Chennai, Tamil Nadu, India", "Kolkata, West Bengal, India", "Pune, Maharashtra, India",
    "Jaipur, Rajasthan, India", "Lucknow, Uttar Pradesh, India", "Noida, Uttar Pradesh, India",
    "Kanpur, Uttar Pradesh, India", "Nagpur, Maharashtra, India", "Indore, Madhya Pradesh, India",
    "Patna, Bihar, India", "Bhopal, Madhya Pradesh, India", "Vadodara, Gujarat, India",
    "Ludhiana, Punjab, India", "Agra, Uttar Pradesh, India", "Varanasi, Uttar Pradesh, India",
    "Dehradun, Uttarakhand, India", "Chandigarh, India", "Goa, India", "Surat, Gujarat, India",

    // USA & Canada
    "New York, NY, USA", "Los Angeles, CA, USA", "Chicago, IL, USA", "San Francisco, CA, USA",
    "Seattle, WA, USA", "Boston, MA, USA", "Austin, TX, USA", "Toronto, ON, Canada",
    "Vancouver, BC, Canada", "Montreal, QC, Canada",

    // UK & Europe
    "London, UK", "Manchester, UK", "Edinburgh, UK", "Paris, France", "Berlin, Germany",
    "Rome, Italy", "Amsterdam, Netherlands", "Zurich, Switzerland", "Vienna, Austria",
    "Madrid, Spain", "Barcelona, Spain", "Dublin, Ireland",

    // Middle East & Asia Pacific
    "Dubai, UAE", "Abu Dhabi, UAE", "Singapore", "Tokyo, Japan", "Sydney, NSW, Australia",
    "Melbourne, VIC, Australia", "Auckland, New Zealand", "Bangkok, Thailand"
)

@Composable
fun BirthTimePlaceScreen(
    onNext: () -> Unit,
    onTimePlaceCollected: (time: String, place: String) -> Unit = { _, _ -> },
    initialPlace: String = "",
    initialTime: String = "",
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = rememberHapticFeedback()
    val scrollState = rememberScrollState()

    var selectedHour by rememberSaveable { mutableIntStateOf(12) }
    var selectedMinute by rememberSaveable { mutableIntStateOf(0) }
    var selectedAmPm by rememberSaveable { mutableIntStateOf(2) } // 2 = PM
    var birthPlace by rememberSaveable { mutableStateOf(initialPlace.ifBlank { "Amsterdam, Netherlands" }) }
    var isTimeKnown by rememberSaveable { mutableStateOf(true) }
    var isEditingPlace by rememberSaveable { mutableStateOf(false) }

    // Coordinates of selected city
    var coordinates by remember { mutableStateOf<GeoCoordinates?>(null) }

    LaunchedEffect(birthPlace) {
        val q = birthPlace.trim()
        if (q.length >= 2) {
            val coords = runCatching {
                GeoLocationProvider.getCoordinates(q)
            }.getOrNull()
            if (coords != null) {
                coordinates = coords
            }
        }
    }

    // Autocomplete matching with coordinates preservation
    val localSuggestions = remember(birthPlace) {
        val q = birthPlace.trim()
        if (q.length >= 2) {
            allCities.filter { it.contains(q, ignoreCase = true) }.take(5).map { name ->
                val coords = com.orbitara.astrology.data.OFFLINE_CITIES_BACKUP.firstOrNull {
                    it.name.equals(name, ignoreCase = true) || it.name.contains(name, ignoreCase = true)
                }
                com.orbitara.astrology.data.CitySuggestion(
                    displayName = name,
                    latitude = coords?.latitude ?: 52.3676,
                    longitude = coords?.longitude ?: 4.9041
                )
            }
        } else {
            emptyList()
        }
    }

    var remoteSuggestions by remember { mutableStateOf<List<com.orbitara.astrology.data.CitySuggestion>>(emptyList()) }
    var suppressLookup by remember { mutableStateOf(false) }

    LaunchedEffect(birthPlace) {
        if (suppressLookup) {
            suppressLookup = false
            return@LaunchedEffect
        }
        val q = birthPlace.trim()
        if (q.length < 2) {
            remoteSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(160)
        remoteSuggestions = GeoLocationProvider.searchCities(q)
    }

    val citySuggestions = remember(remoteSuggestions, localSuggestions) {
        (remoteSuggestions + localSuggestions).distinctBy { it.displayName }.take(5)
    }

    fun getTimeString(): String {
        if (!isTimeKnown) return ""
        val isPm = selectedAmPm == 2
        val hour24 = when {
            selectedHour == 12 && !isPm -> 0
            selectedHour == 12 -> 12
            isPm -> selectedHour + 12
            else -> selectedHour
        }
        return String.format(java.util.Locale.US, "%02d:%02d", hour24, selectedMinute)
    }

    val cityNameOnly = remember(birthPlace) {
        val parts = birthPlace.split(",")
        parts.firstOrNull()?.trim() ?: birthPlace
    }

    val stateCountry = remember(birthPlace) {
        val parts = birthPlace.split(",")
        if (parts.size > 1) {
            parts.drop(1).joinToString(",").trim()
        } else {
            "" // No hardcoded fallback — prevents "Amsterdam, India" bug
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
            .imePadding()
    ) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            Spacer(modifier = Modifier.height(56.dp))

            // ── Scrollable Body ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                // Alive Celestial Astrolabe & Meridian Horizon Illustration
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CelestialAstrolabeVisual(
                        size = 118.dp
                    )
                }

                // Primary Title
                Text(
                    text = "When & where were you born?",
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Normal,
                    color = LabelPrimary,
                    lineHeight = 38.sp,
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Poetic Astronomical Subtitle
                Text(
                    text = "Your chart is drawn from the sky above your first breath.",
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 17.sp,
                    color = LabelSecondary,
                    lineHeight = 24.sp,
                )

                Spacer(modifier = Modifier.height(24.dp))

                // ── TIME OF ARRIVAL (Tactile Analog Clock Dial) ──
                Text(
                    text = "TIME OF ARRIVAL",
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                    letterSpacing = 1.5.sp,
                    fontSize = 11.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))

                AnimatedVisibility(
                    visible = isTimeKnown,
                    enter = fadeIn(tween(250)) + expandVertically(),
                    exit = fadeOut(tween(200)) + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        com.orbitara.astrology.ui.components.AnalogClockPicker(
                            initialHour = selectedHour,
                            initialMinute = selectedMinute,
                            initialIsAm = selectedAmPm == 1,
                            onTimeChanged = { h, m, am ->
                                selectedHour = h
                                selectedMinute = m
                                selectedAmPm = if (am) 1 else 2
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { isTimeKnown = !isTimeKnown }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = !isTimeKnown,
                        onClick = { isTimeKnown = !isTimeKnown },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = AccentGold,
                            unselectedColor = LabelTertiary
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "I don't know my exact birth time",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (!isTimeKnown) LabelPrimary else LabelSecondary
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                // ── BIRTH PLACE SECTION ──
                Text(
                    text = "PLACE OF ARRIVAL",
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                    letterSpacing = 1.5.sp,
                    fontSize = 11.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))

                // ── Selected City Presentation / Search Field ──
                if (!isEditingPlace && birthPlace.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            // Alive Astronomical Beacon / Radar Pin
                            CelestialCityBeaconVisual(
                                size = 32.dp
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = cityNameOnly,
                                    fontFamily = OrbitaraSerifFamily,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LabelPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stateCountry,
                                    fontFamily = OrbitaraSansFamily,
                                    fontSize = 14.sp,
                                    color = LabelSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Clear / Change Button
                        IconButton(
                            onClick = {
                                isEditingPlace = true
                                birthPlace = ""
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Change city",
                                tint = LabelSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = Color(0xFF323444),
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                } else {
                    // Search Input Field
                    val shape = RoundedCornerShape(12.dp)
                    OutlinedTextField(
                        value = birthPlace,
                        onValueChange = { birthPlace = it },
                        placeholder = {
                            Text(
                                text = "Search city... e.g. London, Mumbai, New York",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelTertiary,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape),
                        shape = shape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LabelPrimary,
                            unfocusedTextColor = LabelPrimary,
                            cursorColor = AccentGold,
                            focusedBorderColor = AccentGold,
                            unfocusedBorderColor = SeparatorColor,
                            focusedContainerColor = CardBackgroundElevated,
                            unfocusedContainerColor = SystemDarkElevated,
                        ),
                        singleLine = true,
                    )

                    // Autocomplete Suggestions
                    if (citySuggestions.isNotEmpty() && birthPlace.trim().length >= 2) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SystemDarkElevated)
                                .border(0.8.dp, AccentGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        ) {
                            citySuggestions.forEachIndexed { index, item ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .iosPressable(hapticType = HapticFeedbackType.Selection) {
                                            suppressLookup = true
                                            birthPlace = item.displayName
                                            coordinates = GeoCoordinates(
                                                latitude = item.latitude,
                                                longitude = item.longitude,
                                                timezoneOffset = "+00:00"
                                            )
                                            isEditingPlace = false
                                            remoteSuggestions = emptyList()
                                            keyboardController?.hide()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            tint = AccentGold,
                                            modifier = Modifier.size(16.dp).padding(end = 6.dp)
                                        )
                                        Text(
                                            text = item.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = LabelPrimary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (index < citySuggestions.lastIndex) {
                                    HorizontalDivider(color = SeparatorColor, thickness = 0.5.dp)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }

                // ── Multi-Layered Celestial Night-Sky Map Card (from Amora screenshot) ──
                CelestialLocationRadarCard(
                    cityName = cityNameOnly,
                    stateCountry = stateCountry,
                    coordinates = coordinates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Poetic Confirmation Text
                Text(
                    text = "The sky over $cityNameOnly, the moment you arrived.",
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 17.sp,
                    color = Color(0xFFD4CDC3),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))
            }

            // ── Bottom Controls ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                var lastContinueClick by remember { mutableLongStateOf(0L) }
                // Warm Pill Continue Button (Amora-style quiet luxury)
                Button(
                    onClick = {
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - lastContinueClick >= 350L) {
                            lastContinueClick = now
                            haptic.play(HapticFeedbackType.Selection)
                            com.orbitara.astrology.utils.SoundEffectEngine.playWhoosh()
                            keyboardController?.hide()
                            onTimePlaceCollected(getTimeString(), birthPlace)
                            onNext()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(27.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEFE8DC),
                        contentColor = Color(0xFF1C1917),
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                ) {
                    Text(
                        text = "Continue",
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1C1917),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

/**
 * Multi-layered authentic astronomical coordinate radar card.
 *
 * Real astronomical telemetry:
 * - Layer 0: Nocturnal abyss backdrop (#0C0E16)
 * - Layer 1: Celestial meridian and latitude coordinate grid lines
 * - Layer 2: Cardinal axes & living radar sonar reticle
 * - Layer 3: City, country, and precise sidereal coordinate telemetry
 */
@Composable
private fun CelestialLocationRadarCard(
    cityName: String,
    stateCountry: String,
    coordinates: GeoCoordinates?,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    // Multi-layered radar pulse animation
    val infiniteTransition = rememberInfiniteTransition(label = "sonar_ping")
    val pulse1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse1"
    )

    val pulse2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, delayMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse2"
    )

    // Dynamic reticle position derived from true latitude and longitude
    val targetXRatio = remember(coordinates) {
        if (coordinates != null) {
            // Longitude maps [-180, 180] smoothly across the horizontal grid [0.20, 0.80]
            (0.50f + (coordinates.longitude / 180.0) * 0.30f).toFloat().coerceIn(0.20f, 0.80f)
        } else 0.50f
    }
    val targetYRatio = remember(coordinates) {
        if (coordinates != null) {
            // Latitude maps [+90, -90] smoothly across the vertical grid [0.22, 0.70]
            (0.46f - (coordinates.latitude / 90.0) * 0.22f).toFloat().coerceIn(0.22f, 0.70f)
        } else 0.46f
    }
    val animatedX by animateFloatAsState(
        targetValue = targetXRatio,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "radar_x"
    )
    val animatedY by animateFloatAsState(
        targetValue = targetYRatio,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "radar_y"
    )

    val formattedCoord = remember(coordinates) {
        if (coordinates != null) {
            val latDir = if (coordinates.latitude >= 0) "N" else "S"
            val lonDir = if (coordinates.longitude >= 0) "E" else "W"
            String.format(
                java.util.Locale.US,
                "%.2f° %s  ·  %.2f° %s",
                abs(coordinates.latitude),
                latDir,
                abs(coordinates.longitude),
                lonDir
            )
        } else {
            "Locating sidereal coordinates…"
        }
    }

    val quadrantTag = remember(coordinates) {
        if (coordinates != null) {
            val ns = if (coordinates.latitude >= 0) "NORTH" else "SOUTH"
            val ew = if (coordinates.longitude >= 0) "EAST" else "WEST"
            "$ns · $ew QUADRANT"
        } else "SIDEREAL RETICLE"
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0C0E16))
            .border(0.8.dp, Color(0xFF262838), RoundedCornerShape(18.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val targetCenter = Offset(w * animatedX, h * animatedY)

            // ── Layer 1: Astronomical Coordinate Grid ──
            val gridColor = Color(0xFF242738).copy(alpha = 0.65f)
            val strokeFine = Stroke(width = 0.8.dp.toPx())

            // Celestial Equator and Meridian Axis lines
            drawLine(
                color = gridColor,
                start = Offset(0f, targetCenter.y),
                end = Offset(w, targetCenter.y),
                strokeWidth = 0.8.dp.toPx()
            )
            drawLine(
                color = gridColor,
                start = Offset(targetCenter.x, 0f),
                end = Offset(targetCenter.x, h),
                strokeWidth = 0.8.dp.toPx()
            )

            // Curved celestial parallel arcs
            drawArc(
                color = gridColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = strokeFine
            )

            drawArc(
                color = gridColor.copy(alpha = 0.45f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = strokeFine
            )

            // ── Layer 2: Subtle Cardinal Meridian Ticks ──
            val labelStyle = TextStyle(
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFF6B728E).copy(alpha = 0.8f),
                fontWeight = FontWeight.Medium
            )

            val textN = textMeasurer.measure("N", labelStyle)
            drawText(textN, topLeft = Offset(targetCenter.x - 4.dp.toPx(), 8.dp.toPx()))

            val textE = textMeasurer.measure("E", labelStyle)
            drawText(textE, topLeft = Offset(w - 14.dp.toPx(), targetCenter.y - 6.dp.toPx()))

            val textW = textMeasurer.measure("W", labelStyle)
            drawText(textW, topLeft = Offset(8.dp.toPx(), targetCenter.y - 6.dp.toPx()))

            // ── Layer 3: Living Sonar Radar Target Ping ──
            val maxRadarR = 36.dp.toPx()

            // Radar Ring 1
            val r1 = pulse1 * maxRadarR
            val alpha1 = (1f - pulse1).coerceIn(0f, 1f)
            drawCircle(
                color = AccentGold.copy(alpha = alpha1 * 0.45f),
                radius = r1,
                center = targetCenter,
                style = Stroke(width = 1.1.dp.toPx())
            )

            // Radar Ring 2
            val r2 = pulse2 * maxRadarR
            val alpha2 = (1f - pulse2).coerceIn(0f, 1f)
            drawCircle(
                color = AccentGold.copy(alpha = alpha2 * 0.45f),
                radius = r2,
                center = targetCenter,
                style = Stroke(width = 1.1.dp.toPx())
            )

            // Inner target pin ring
            drawCircle(
                color = AccentGold,
                radius = 7.dp.toPx(),
                center = targetCenter,
                style = Stroke(width = 1.5.dp.toPx())
            )
            // Golden pinpoint core
            drawCircle(
                color = Color(0xFFFBF8F2),
                radius = 3.dp.toPx(),
                center = targetCenter
            )
        }

        // ── Top-End Hemisphere Tag ──
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF161824))
                .border(0.5.dp, Color(0xFF2E3144), RoundedCornerShape(4.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = quadrantTag,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = AccentGold,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // ── Layer 4: Card Bottom Telemetry Overlay ──
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
        ) {
            Text(
                text = if (stateCountry.isNotBlank()) "$cityName, $stateCountry" else cityName,
                fontFamily = OrbitaraSerifFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = AccentGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formattedCoord,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = Color(0xFF9E9EA8),
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
