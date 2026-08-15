package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.GeoLocationProvider
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import kotlinx.coroutines.delay

// Major Indian cities + key global cities for autocomplete
private val allCities = listOf(
    "Mumbai, Maharashtra", "Delhi, NCR", "Bangalore, Karnataka",
    "Hyderabad, Telangana", "Ahmedabad, Gujarat", "Chennai, Tamil Nadu",
    "Kolkata, West Bengal", "Pune, Maharashtra", "Jaipur, Rajasthan",
    "Lucknow, Uttar Pradesh", "Kanpur, Uttar Pradesh", "Nagpur, Maharashtra",
    "Indore, Madhya Pradesh", "Thane, Maharashtra", "Bhopal, Madhya Pradesh",
    "Visakhapatnam, Andhra Pradesh", "Patna, Bihar", "Vadodara, Gujarat",
    "Ghaziabad, Uttar Pradesh", "Ludhiana, Punjab", "Agra, Uttar Pradesh",
    "Nashik, Maharashtra", "Ranchi, Jharkhand", "Faridabad, Haryana",
    "Meerut, Uttar Pradesh", "Rajkot, Gujarat", "Varanasi, Uttar Pradesh",
    "Srinagar, Jammu & Kashmir", "Aurangabad, Maharashtra", "Dhanbad, Jharkhand",
    "Amritsar, Punjab", "Navi Mumbai, Maharashtra", "Allahabad, Uttar Pradesh",
    "Howrah, West Bengal", "Gwalior, Madhya Pradesh", "Jabalpur, Madhya Pradesh",
    "Coimbatore, Tamil Nadu", "Vijayawada, Andhra Pradesh", "Jodhpur, Rajasthan",
    "Madurai, Tamil Nadu", "Raipur, Chhattisgarh", "Kota, Rajasthan",
    "Chandigarh, Punjab", "Guwahati, Assam", "Solapur, Maharashtra",
    "Hubli, Karnataka", "Mysore, Karnataka", "Tiruchirappalli, Tamil Nadu",
    "Bareilly, Uttar Pradesh", "Aligarh, Uttar Pradesh", "Tiruppur, Tamil Nadu",
    "Moradabad, Uttar Pradesh", "Jalandhar, Punjab", "Bhubaneswar, Odisha",
    "Salem, Tamil Nadu", "Warangal, Telangana", "Guntur, Andhra Pradesh",
    "Bhiwandi, Maharashtra", "Saharanpur, Uttar Pradesh", "Gorakhpur, Uttar Pradesh",
    "Bikaner, Rajasthan", "Amravati, Maharashtra", "Noida, Uttar Pradesh",
    "Jamshedpur, Jharkhand", "Bhilai, Chhattisgarh", "Cuttack, Odisha",
    "Firozabad, Uttar Pradesh", "Kochi, Kerala", "Nellore, Andhra Pradesh",
    "Bhavnagar, Gujarat", "Dehradun, Uttarakhand", "Durgapur, West Bengal",
    "Asansol, West Bengal", "Rourkela, Odisha", "Nanded, Maharashtra",
    "Kolhapur, Maharashtra", "Ajmer, Rajasthan", "Loni, Uttar Pradesh",
    "Siliguri, West Bengal", "Jhansi, Uttar Pradesh", "Ulhasnagar, Maharashtra",
    "Jammu, Jammu & Kashmir", "Sangli, Maharashtra", "Mangalore, Karnataka",
    "Erode, Tamil Nadu", "Belgaum, Karnataka", "Ambattur, Tamil Nadu",
    "Tirunelveli, Tamil Nadu", "Malegaon, Maharashtra", "Gaya, Bihar",
    "Udaipur, Rajasthan", "Thiruvananthapuram, Kerala",
    "New York, USA", "London, UK", "Dubai, UAE", "Singapore",
    "Toronto, Canada", "Sydney, Australia", "San Francisco, USA",
)

@Composable
fun BirthTimePlaceScreen(
    onNext: () -> Unit,
    onTimePlaceCollected: (time: String, place: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var selectedHour by remember { mutableIntStateOf(0) }
    var selectedMinute by remember { mutableIntStateOf(0) }
    var selectedAmPm by remember { mutableIntStateOf(0) }
    var birthPlace by remember { mutableStateOf("") }
    var showTitle by remember { mutableStateOf(false) }
    // Both present immediately. showSkip gated the "I don't know my birth time" link behind
    // ~1s, which is the one control on this screen a user who genuinely does not know their
    // birth time needs — and the delay made it look like the field was mandatory.
    var showForm by remember { mutableStateOf(true) }
    var showSkip by remember { mutableStateOf(true) }
    var isTimeKnown by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(200)
        showTitle = true
        delay(300)
        showForm = true
        delay(500)
        showSkip = true
    }

    // Local shortlist, shown instantly while the network result is still in flight and
    // used on its own when the device is offline.
    val localMatches = remember(birthPlace) {
        if (birthPlace.length >= 3) {
            allCities.filter { it.contains(birthPlace, ignoreCase = true) }.take(6)
        } else {
            emptyList()
        }
    }

    /**
     * Live suggestions from the geocoding service.
     *
     * Debounced by 320 ms and keyed on the query, so [LaunchedEffect] cancels the
     * in-flight lookup on every keystroke — a fast typist produces one request, not one
     * per letter. A picked suggestion suppresses the next lookup, otherwise selecting a
     * city would immediately re-search for its own full name.
     */
    var remoteMatches by remember { mutableStateOf<List<String>>(emptyList()) }
    var suppressLookup by remember { mutableStateOf(false) }

    LaunchedEffect(birthPlace) {
        if (suppressLookup) {
            suppressLookup = false
            return@LaunchedEffect
        }
        if (birthPlace.trim().length < 3) {
            remoteMatches = emptyList()
            return@LaunchedEffect
        }
        delay(320)
        remoteMatches = GeoLocationProvider.searchCities(birthPlace).map { it.displayName }
    }

    // Remote results lead because they resolve to real coordinates; the local shortlist
    // fills in behind them so the row is never empty while a request is in flight.
    val citySuggestions = remember(remoteMatches, localMatches) {
        (remoteMatches + localMatches).distinct().take(8)
    }

    /**
     * The birth time in canonical 24-hour "HH:MM", or "" when there is no time to record.
     *
     * This used to return the *display* string the clock face shows — "1:16 AM". That
     * string was stored on the profile and then interpolated straight into the ISO-8601
     * datetime sent to the ephemeris service, producing "1990-05-12T1:16 AM:00+05:30".
     * Nothing parses that, so every chart request carrying a birth time failed, and the
     * screen quietly drew a fabricated chart in its place. What is written here is the
     * format the service actually reads.
     *
     * [Locale.US] pins the digits: `%02d` renders Arabic-Indic numerals on an ar-EG
     * device, and this string is machine-facing.
     */
    fun getTimeString(): String {
        if (!isTimeKnown) return ""
        // 0 is the untouched sentinel — the clock reports 1..12, and only once the user
        // has actually moved it. An unset dial is an unknown birth time, not 01:16.
        if (selectedHour !in 1..12 || selectedAmPm !in 1..2) return ""

        // 12 AM is midnight and 12 PM is noon — the one hour that does not simply add
        // twelve.
        val isPm = selectedAmPm == 2
        val hour24 = when {
            selectedHour == 12 && !isPm -> 0
            selectedHour == 12 -> 12
            isPm -> selectedHour + 12
            else -> selectedHour
        }
        return String.format(java.util.Locale.US, "%02d:%02d", hour24, selectedMinute)
    }

    Box(modifier = modifier.fillMaxSize()) {
        StarfieldBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(72.dp))

            // Header
            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(600)) + slideInVertically(
                    initialOffsetY = { -it / 4 },
                    animationSpec = tween(600, easing = FastOutSlowInEasing),
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Time & Place",
                        style = MaterialTheme.typography.displaySmall,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "For a more precise reading",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Scrollable form area — takes all remaining space above the button
            AnimatedVisibility(
                visible = showForm,
                enter = fadeIn(tween(400)) + slideInVertically(
                    initialOffsetY = { it / 4 },
                    animationSpec = tween(400),
                ),
                modifier = Modifier.weight(1f),
            ) {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    // ── Birth Time Section ──
                    Text(
                        text = "BIRTH TIME",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelTertiary,
                        letterSpacing = 1.5.sp,
                        fontSize = 11.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Knowing your exact birth time allows a complete chart with rising sign and house placements.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelTertiary,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Time picker row: Tactile Analog Clock Face (Co-Star Style)
                    if (isTimeKnown) {
                        com.orbitara.astrology.ui.components.AnalogClockPicker(
                            initialHour = 1,
                            initialMinute = 16,
                            initialIsAm = true,
                            onTimeChanged = { h, m, am ->
                                selectedHour = h
                                selectedMinute = m
                                selectedAmPm = if (am) 1 else 2
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { isTimeKnown = !isTimeKnown }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = !isTimeKnown,
                            onClick = { isTimeKnown = !isTimeKnown },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = AccentBlue,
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

                    Spacer(modifier = Modifier.height(24.dp))

                    // ── Birth Place Section ──
                    Text(
                        text = "BIRTH PLACE",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelTertiary,
                        letterSpacing = 1.5.sp,
                        fontSize = 11.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Your birth location determines the exact planetary positions at the moment you were born.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelTertiary,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Place text field
                    val shape = RoundedCornerShape(12.dp)
                    OutlinedTextField(
                        value = birthPlace,
                        onValueChange = { birthPlace = it },
                        label = {
                            Text(
                                text = "Start typing your city... e.g. Mumbai, Amsterdam",
                                style = MaterialTheme.typography.bodySmall,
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
                            cursorColor = AccentBlue,
                            focusedBorderColor = AccentBlue,
                            unfocusedBorderColor = SeparatorColor,
                            focusedContainerColor = CardBackground,
                            unfocusedContainerColor = CardBackgroundSubtle,
                        ),
                        singleLine = true,
                    )

                    // City suggestions (horizontal scrolling chips)
                    AnimatedVisibility(
                        visible = citySuggestions.isNotEmpty(),
                        enter = fadeIn(tween(200)) + expandVertically(),
                        exit = fadeOut(tween(150)) + shrinkVertically(),
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                citySuggestions.forEach { city ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(CardBackgroundElevated)
                                            .clickable {
                                                suppressLookup = true
                                                birthPlace = city
                                                remoteMatches = emptyList()
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                    ) {
                                        Text(
                                            text = city,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LabelPrimary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }

            // Buttons — always pinned at bottom
            AnimatedVisibility(
                visible = showForm,
                enter = fadeIn(tween(400)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GoldenButton(
                        text = "Continue",
                        onClick = {
                            onTimePlaceCollected(getTimeString(), birthPlace)
                            onNext()
                        },
                        enabled = birthPlace.length >= 3,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AnimatedVisibility(
                        visible = showSkip,
                        enter = fadeIn(tween(300)),
                    ) {
                        Text(
                            text = "Skip for now",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .clickable {
                                    onTimePlaceCollected("", "")
                                    onNext()
                                }
                                .padding(8.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
