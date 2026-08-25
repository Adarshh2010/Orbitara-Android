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
import androidx.compose.foundation.border
import androidx.compose.ui.text.font.FontWeight
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.data.GeoLocationProvider
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import kotlinx.coroutines.delay

// Comprehensive Worldwide & Indian Metropolises Autocomplete
private val allCities = listOf(
    // USA & Canada
    "New York, NY, USA", "Los Angeles, CA, USA", "Chicago, IL, USA", "Houston, TX, USA",
    "San Francisco, CA, USA", "San Diego, CA, USA", "Austin, TX, USA", "Dallas, TX, USA",
    "Seattle, WA, USA", "Boston, MA, USA", "Miami, FL, USA", "Denver, CO, USA",
    "Atlanta, GA, USA", "Phoenix, AZ, USA", "Philadelphia, PA, USA", "Toronto, ON, Canada",
    "Vancouver, BC, Canada", "Montreal, QC, Canada", "Calgary, AB, Canada",

    // UK & Europe
    "London, UK", "Manchester, UK", "Birmingham, UK", "Edinburgh, UK",
    "Paris, France", "Marseille, France", "Lyon, France",
    "Berlin, Germany", "Munich, Germany", "Frankfurt, Germany", "Hamburg, Germany",
    "Rome, Italy", "Milan, Italy", "Madrid, Spain", "Barcelona, Spain",
    "Amsterdam, Netherlands", "Vienna, Austria", "Zurich, Switzerland", "Geneva, Switzerland",
    "Brussels, Belgium", "Dublin, Ireland", "Stockholm, Sweden", "Oslo, Norway",
    "Copenhagen, Denmark", "Helsinki, Finland", "Athens, Greece", "Lisbon, Portugal",
    "Warsaw, Poland", "Prague, Czech Republic", "Budapest, Hungary",

    // India
    "Mumbai, Maharashtra, India", "Delhi, NCR, India", "Bangalore, Karnataka, India",
    "Hyderabad, Telangana, India", "Ahmedabad, Gujarat, India", "Chennai, Tamil Nadu, India",
    "Kolkata, West Bengal, India", "Pune, Maharashtra, India", "Jaipur, Rajasthan, India",
    "Lucknow, Uttar Pradesh, India", "Kanpur, Uttar Pradesh, India", "Nagpur, Maharashtra, India",
    "Indore, Madhya Pradesh, India", "Thane, Maharashtra, India", "Bhopal, Madhya Pradesh, India",
    "Visakhapatnam, Andhra Pradesh, India", "Patna, Bihar, India", "Vadodara, Gujarat, India",
    "Ghaziabad, Uttar Pradesh, India", "Ludhiana, Punjab, India", "Agra, Uttar Pradesh, India",
    "Nashik, Maharashtra, India", "Ranchi, Jharkhand, India", "Faridabad, Haryana, India",
    "Meerut, Uttar Pradesh, India", "Rajkot, Gujarat, India", "Varanasi, Uttar Pradesh, India",
    "Srinagar, Jammu & Kashmir, India", "Amritsar, Punjab, India", "Chandigarh, India",
    "Guwahati, Assam, India", "Mysore, Karnataka, India", "Surat, Gujarat, India",
    "Coimbatore, Tamil Nadu, India", "Kochi, Kerala, India", "Dehradun, Uttarakhand, India",
    "Udaipur, Rajasthan, India", "Goa, India", "Noida, Uttar Pradesh, India",

    // Middle East & Africa
    "Dubai, UAE", "Abu Dhabi, UAE", "Doha, Qatar", "Riyadh, Saudi Arabia",
    "Jeddah, Saudi Arabia", "Kuwait City, Kuwait", "Muscat, Oman", "Manama, Bahrain",
    "Istanbul, Turkey", "Cairo, Egypt", "Johannesburg, South Africa", "Cape Town, South Africa",
    "Nairobi, Kenya", "Casablanca, Morocco", "Lagos, Nigeria",

    // Asia & Pacific
    "Singapore", "Tokyo, Japan", "Osaka, Japan", "Kyoto, Japan", "Seoul, South Korea",
    "Bangkok, Thailand", "Kuala Lumpur, Malaysia", "Jakarta, Indonesia", "Manila, Philippines",
    "Hong Kong", "Taipei, Taiwan", "Sydney, NSW, Australia", "Melbourne, VIC, Australia",
    "Brisbane, QLD, Australia", "Perth, WA, Australia", "Auckland, New Zealand"
)

@Composable
fun BirthTimePlaceScreen(
    onNext: () -> Unit,
    onTimePlaceCollected: (time: String, place: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val haptic = rememberHapticFeedback()

    var selectedHour by remember { mutableIntStateOf(0) }
    var selectedMinute by remember { mutableIntStateOf(0) }
    var selectedAmPm by remember { mutableIntStateOf(0) }
    var birthPlace by remember { mutableStateOf("") }
    var isTimeKnown by remember { mutableStateOf(true) }

    // Instant local matches
    val localMatches = remember(birthPlace) {
        if (birthPlace.trim().length >= 2) {
            allCities.filter { it.contains(birthPlace.trim(), ignoreCase = true) }.take(6)
        } else {
            emptyList()
        }
    }

    var remoteMatches by remember { mutableStateOf<List<String>>(emptyList()) }
    var suppressLookup by remember { mutableStateOf(false) }

    LaunchedEffect(birthPlace) {
        if (suppressLookup) {
            suppressLookup = false
            return@LaunchedEffect
        }
        if (birthPlace.trim().length < 2) {
            remoteMatches = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        remoteMatches = GeoLocationProvider.searchCities(birthPlace).map { it.displayName }
    }

    val citySuggestions = remember(remoteMatches, localMatches) {
        (remoteMatches + localMatches).distinct().take(6)
    }

    fun getTimeString(): String {
        if (!isTimeKnown) return ""
        if (selectedHour !in 1..12 || selectedAmPm !in 1..2) return ""
        val isPm = selectedAmPm == 2
        val hour24 = when {
            selectedHour == 12 && !isPm -> 0
            selectedHour == 12 -> 12
            isPm -> selectedHour + 12
            else -> selectedHour
        }
        return String.format(java.util.Locale.US, "%02d:%02d", hour24, selectedMinute)
    }

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "TIME & PLACE",
                style = OrbitaraEyebrow,
                color = AccentGold,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "When and where did you arrive?",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    lineHeight = 30.sp
                ),
                color = LabelPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Scrollable Form
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                // Analog Clock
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

                Spacer(modifier = Modifier.height(12.dp))

                // Time Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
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

                Spacer(modifier = Modifier.height(20.dp))

                // City Input Field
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

                // Instant Autocomplete Suggestion Cards
                if (citySuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SystemDarkElevated)
                            .border(0.5.dp, SeparatorColor, RoundedCornerShape(12.dp))
                    ) {
                        citySuggestions.forEachIndexed { index, city ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.play(HapticFeedbackType.Selection)
                                        suppressLookup = true
                                        birthPlace = city
                                        remoteMatches = emptyList()
                                        keyboardController?.hide()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "📍",
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(end = 10.dp)
                                    )
                                    Text(
                                        text = city,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LabelPrimary,
                                        maxLines = 1,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            if (index < citySuggestions.lastIndex) {
                                HorizontalDivider(color = SeparatorColor, thickness = 0.5.dp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Bottom Continue CTA
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GoldenButton(
                    text = "Continue",
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        keyboardController?.hide()
                        onTimePlaceCollected(getTimeString(), birthPlace)
                        onNext()
                    },
                    enabled = birthPlace.trim().length >= 2,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Skip for now",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            keyboardController?.hide()
                            onTimePlaceCollected("", "")
                            onNext()
                        }
                        .padding(6.dp),
                )
            }
        }
    }
}
