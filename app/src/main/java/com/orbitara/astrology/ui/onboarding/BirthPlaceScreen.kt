package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CitySuggestion
import com.orbitara.astrology.data.GeoCoordinates
import com.orbitara.astrology.data.GeoLocationProvider
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.*
import kotlin.math.abs
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.abs
import com.orbitara.astrology.ui.components.OrbitaraIcons

// Curated Worldwide & Indian Metropolises Autocomplete
private val curatedCities = listOf(
    // India Metros & Hubs
    "Mumbai, Maharashtra, India", "Delhi, NCR, India", "Bangalore, Karnataka, India",
    "Hyderabad, Telangana, India", "Ahmedabad, Gujarat, India", "Chennai, Tamil Nadu, India",
    "Kolkata, West Bengal, India", "Pune, Maharashtra, India", "Jaipur, Rajasthan, India",
    "Lucknow, Uttar Pradesh, India", "Noida, Uttar Pradesh, India", "Gurgaon, Haryana, India",
    "Kanpur, Uttar Pradesh, India", "Nagpur, Maharashtra, India", "Indore, Madhya Pradesh, India",
    "Thane, Maharashtra, India", "Bhopal, Madhya Pradesh, India", "Visakhapatnam, Andhra Pradesh, India",
    "Patna, Bihar, India", "Vadodara, Gujarat, India", "Ghaziabad, Uttar Pradesh, India",
    "Ludhiana, Punjab, India", "Agra, Uttar Pradesh, India", "Nashik, Maharashtra, India",
    "Ranchi, Jharkhand, India", "Faridabad, Haryana, India", "Meerut, Uttar Pradesh, India",
    "Rajkot, Gujarat, India", "Varanasi, Uttar Pradesh, India", "Srinagar, Jammu & Kashmir, India",
    "Dehradun, Uttarakhand, India", "Chandigarh, India", "Goa, India", "Surat, Gujarat, India",
    "Coimbatore, Tamil Nadu, India", "Kochi, Kerala, India", "Guwahati, Assam, India",

    // USA & Canada
    "New York, NY, USA", "Los Angeles, CA, USA", "Chicago, IL, USA", "Houston, TX, USA",
    "Phoenix, AZ, USA", "Philadelphia, PA, USA", "San Antonio, TX, USA", "San Diego, CA, USA",
    "Dallas, TX, USA", "San Francisco, CA, USA", "Austin, TX, USA", "Seattle, WA, USA",
    "Boston, MA, USA", "Denver, CO, USA", "Miami, FL, USA", "Toronto, ON, Canada",
    "Vancouver, BC, Canada", "Montreal, QC, Canada", "Calgary, AB, Canada",

    // UK & Europe
    "London, UK", "Manchester, UK", "Birmingham, UK", "Edinburgh, UK", "Paris, France",
    "Berlin, Germany", "Munich, Germany", "Frankfurt, Germany", "Rome, Italy", "Milan, Italy",
    "Amsterdam, Netherlands", "Zurich, Switzerland", "Geneva, Switzerland", "Vienna, Austria",
    "Madrid, Spain", "Barcelona, Spain", "Dublin, Ireland", "Brussels, Belgium", "Stockholm, Sweden",

    // Middle East & Asia Pacific
    "Dubai, UAE", "Abu Dhabi, UAE", "Doha, Qatar", "Riyadh, Saudi Arabia", "Singapore",
    "Tokyo, Japan", "Osaka, Japan", "Seoul, South Korea", "Sydney, NSW, Australia",
    "Melbourne, VIC, Australia", "Brisbane, QLD, Australia", "Auckland, New Zealand",
    "Bangkok, Thailand", "Kuala Lumpur, Malaysia", "Hong Kong", "Taipei, Taiwan"
)

private val popularQuickCities = listOf(
    "Mumbai, India", "Delhi, India", "Bengaluru, India",
    "New York, USA", "London, UK", "Dubai, UAE",
    "San Francisco, USA", "Singapore", "Tokyo, Japan", "Toronto, Canada"
)

@Composable
fun BirthPlaceScreen(
    onNext: () -> Unit,
    initialPlace: String = "",
    onPlaceCollected: (place: String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = rememberHapticFeedback()

    var searchQuery by rememberSaveable { mutableStateOf(initialPlace) }
    var selectedPlace by rememberSaveable { mutableStateOf(initialPlace) }
    var isPlaceConfirmed by rememberSaveable { mutableStateOf(initialPlace.isNotBlank()) }
    var isSearchFocused by rememberSaveable { mutableStateOf(false) }
    var coordinates by remember { mutableStateOf<GeoCoordinates?>(null) }
    var remoteSuggestions by remember { mutableStateOf<List<CitySuggestion>>(emptyList()) }
    var suppressLookup by remember { mutableStateOf(false) }
    // The birth place is compulsory: Continue needs a place chosen from the results *and* real
    // coordinates for it, because the rising sign and every house are computed from them.
    var resolving by remember { mutableStateOf(false) }
    var lookupFailed by remember { mutableStateOf(false) }
    var searchHint by remember { mutableStateOf<String?>(null) }

    // Resolve coordinates whenever selectedPlace changes
    LaunchedEffect(selectedPlace) {
        val q = selectedPlace.trim()
        lookupFailed = false
        if (q.length >= 2) {
            resolving = coordinates == null
            val coords = try {
                GeoLocationProvider.getCoordinates(q)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) { null }
            if (coords != null) {
                coordinates = coords
            } else if (coordinates == null) {
                lookupFailed = true
            }
            resolving = false
        } else {
            resolving = false
        }
    }
    val canContinue = isPlaceConfirmed && selectedPlace.isNotBlank() && coordinates != null

    // Instant local suggestions (0ms latency, priority prefix matches)
    val localSuggestions = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.length >= 2) {
            val prefixMatches = curatedCities.filter { it.startsWith(q, ignoreCase = true) }
            val containsMatches = curatedCities.filter { !it.startsWith(q, ignoreCase = true) && it.contains(q, ignoreCase = true) }
            (prefixMatches + containsMatches).take(15).map { name ->
                val coords = com.orbitara.astrology.data.OFFLINE_CITIES_BACKUP.firstOrNull {
                    it.name.equals(name, ignoreCase = true) || it.name.contains(name, ignoreCase = true)
                }
                // No offline coordinates: NaN, resolved by the geocoder once chosen, never a stand-in city.
                CitySuggestion(
                    displayName = name,
                    latitude = coords?.latitude ?: Double.NaN,
                    longitude = coords?.longitude ?: Double.NaN
                )
            }
        } else {
            emptyList()
        }
    }

    // Live geocoding query with 150ms debounce (Geoapify + Open-Meteo)
    LaunchedEffect(searchQuery) {
        if (suppressLookup) {
            suppressLookup = false
            return@LaunchedEffect
        }
        val q = searchQuery.trim()
        if (q.length < 2) {
            remoteSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(150)
        remoteSuggestions = GeoLocationProvider.searchCities(q, limit = 15)
    }

    // Combined 10-15 suggestions list
    val citySuggestions = remember(remoteSuggestions, localSuggestions) {
        (localSuggestions + remoteSuggestions)
            .distinctBy { it.displayName.lowercase() }
            .take(15)
    }

    val cityNameOnly = remember(selectedPlace) {
        val parts = selectedPlace.split(",")
        parts.firstOrNull()?.trim() ?: selectedPlace
    }

    val stateCountry = remember(selectedPlace) {
        val parts = selectedPlace.split(",")
        if (parts.size > 1) {
            parts.drop(1).joinToString(",").trim()
        } else {
            ""
        }
    }

    val isDark = OrbitaraTheme.colors.isDark

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                com.orbitara.astrology.ui.onboarding.cinematic.onboardingGround(
                    if (isDark) Color(0xFF080808) else Color(0xFFFAF7F2)
                )
            )
    ) {
        if (isDark) {
            StarfieldBackground(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(60.dp))

            // Eyebrow
            Text(
                text = "PLACE OF ARRIVAL",
                style = OrbitaraEyebrow,
                color = AccentGold,
                letterSpacing = 1.6.sp,
                fontSize = 12.sp,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Title
            Text(
                text = "Where were you born?",
                fontFamily = OrbitaraSerifFamily,
                fontSize = 30.sp,
                fontWeight = FontWeight.Normal,
                color = LabelPrimary,
                lineHeight = 36.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ── TOP SEARCH BAR ──
            val searchShape = RoundedCornerShape(14.dp)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    searchHint = null
                    if (isPlaceConfirmed) {
                        isPlaceConfirmed = false
                        coordinates = null
                    }
                    if (!isSearchFocused) isSearchFocused = true
                },
                placeholder = {
                    Text(
                        text = "Search for the city you were born in",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelTertiary,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = OrbitaraIcons.Search,
                        contentDescription = "Search",
                        tint = LabelSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(
                            onClick = {
                                searchQuery = ""
                                selectedPlace = ""
                                isPlaceConfirmed = false
                                coordinates = null
                                remoteSuggestions = emptyList()
                            }
                        ) {
                            Icon(
                                imageVector = OrbitaraIcons.Close,
                                contentDescription = "Clear search",
                                tint = LabelSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(searchShape),
                shape = searchShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = LabelPrimary,
                    unfocusedTextColor = LabelPrimary,
                    cursorColor = AccentGold,
                    // An iOS search field: a filled well with no outline at rest, a fine gold
                    // ring only while typing.
                    focusedBorderColor = AccentGold.copy(alpha = 0.55f),
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = if (isDark) Color(0xFF1C1C22) else Color(0x14767680),
                    unfocusedContainerColor = if (isDark) Color(0xFF1C1C22) else Color(0x14767680),
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Search,
                    capitalization = KeyboardCapitalization.Words
                ),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        val q = searchQuery.trim()
                        if (q.isNotBlank()) {
                            val matchedSuggestion = citySuggestions.firstOrNull()
                            if (matchedSuggestion != null) {
                                haptic.play(HapticFeedbackType.Selection)
                                suppressLookup = true
                                selectedPlace = matchedSuggestion.displayName
                                searchQuery = matchedSuggestion.displayName
                                coordinates = matchedSuggestion.coordinatesOrNull()
                                isPlaceConfirmed = true
                                isSearchFocused = false
                                remoteSuggestions = emptyList()
                                keyboardController?.hide()
                            } else {
                                // Free text is never accepted as a birth place: it has no coordinates.
                                searchHint = "Choose your city from the list as it appears."
                            }
                        }
                    }
                ),
            )

            searchHint?.let { hint ->
                Text(
                    text = hint,
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 13.sp,
                    color = LabelSecondary,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ── 10–15 SUGGESTIONS DROPDOWN (As user types) ──
            val showSuggestions = !isPlaceConfirmed && searchQuery.trim().length >= 2 && citySuggestions.isNotEmpty()
            if (showSuggestions) {
                val dropdownShape = RoundedCornerShape(16.dp)
                Card(
                    shape = dropdownShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) Color(0xFF121110) else CardBackgroundElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 320.dp)
                        .border(
                            0.8.dp,
                            if (isDark) StardustGold.copy(alpha = 0.35f) else SeparatorColor,
                            dropdownShape
                        ),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(citySuggestions) { index, item ->
                            val parts = item.displayName.split(",")
                            val mainCity = parts.firstOrNull()?.trim() ?: item.displayName
                            val subRegion = if (parts.size > 1) parts.drop(1).joinToString(",").trim() else ""

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .iosPressable(hapticType = HapticFeedbackType.Selection) {
                                        haptic.play(HapticFeedbackType.Selection)
                                        suppressLookup = true
                                        selectedPlace = item.displayName
                                        searchQuery = item.displayName
                                        coordinates = item.coordinatesOrNull()
                                        isPlaceConfirmed = true
                                        isSearchFocused = false
                                        remoteSuggestions = emptyList()
                                        keyboardController?.hide()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 13.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = OrbitaraIcons.MapPin,
                                        contentDescription = null,
                                        tint = AccentGold.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mainCity,
                                            fontFamily = OrbitaraSerifFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LabelPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (subRegion.isNotBlank()) {
                                            Text(
                                                text = subRegion,
                                                fontFamily = OrbitaraSansFamily,
                                                fontSize = 13.sp,
                                                color = LabelSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                            if (index < citySuggestions.lastIndex) {
                                HorizontalDivider(
                                    color = if (isDark) Color(0xFF262422) else SeparatorColor.copy(alpha = 0.4f),
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            } else if (isPlaceConfirmed && selectedPlace.isNotBlank()) {
                // ── SELECTED PLACE CONFIRMATION (Clean Coordinates & Place Card with Real Map) ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(16.dp))

                    SelectedPlaceCard(
                        cityName = cityNameOnly,
                        stateCountry = stateCountry,
                        coordinates = coordinates,
                        onChangeClick = {
                            selectedPlace = ""
                            searchQuery = ""
                            isPlaceConfirmed = false
                            coordinates = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    PlaceStatus(resolving = resolving && coordinates == null, failed = lookupFailed && coordinates == null)

                    Text(
                        text = "Geographic coordinates determine your rising sign and the precise placement of your astrological houses.",
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 13.sp,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    )
                }
            } else {
                // ── NO PLACE SELECTED YET: THE MAP, THEN POPULAR CITIES ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    // The whole world until a city is chosen; the confirmed card then flies to it.
                    WorldMapPreview(isDark = OrbitaraTheme.colors.isDark)
                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "POPULAR CITIES",
                        style = OrbitaraEyebrow,
                        color = LabelSecondary,
                        fontSize = 12.sp,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Row 1 of popular cities
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "New York, USA",
                            "London, UK",
                            "Toronto, Canada",
                            "Sydney, Australia",
                            "Los Angeles, USA",
                            "Paris, France",
                            "Berlin, Germany",
                            "Dublin, Ireland"
                        ).forEach { city ->
                            CityChip(
                                city = city,
                                onClick = {
                                    haptic.play(HapticFeedbackType.Selection)
                                    suppressLookup = true
                                    selectedPlace = city
                                    searchQuery = city
                                    isPlaceConfirmed = true
                                    val exact = com.orbitara.astrology.data.OFFLINE_CITIES_BACKUP.firstOrNull {
                                        it.name.contains(city.split(",").first().trim(), ignoreCase = true)
                                    }
                                    coordinates = exact?.let { GeoCoordinates(it.latitude, it.longitude, it.timezoneOffset) }
                                    keyboardController?.hide()
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Row 2 of popular international cities
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Chicago, USA",
                            "Manchester, UK",
                            "Melbourne, Australia",
                            "Vancouver, Canada",
                            "San Francisco, USA",
                            "Amsterdam, Netherlands",
                            "Madrid, Spain",
                            "Auckland, New Zealand"
                        ).forEach { city ->
                            CityChip(
                                city = city,
                                onClick = {
                                    haptic.play(HapticFeedbackType.Selection)
                                    suppressLookup = true
                                    selectedPlace = city
                                    searchQuery = city
                                    isPlaceConfirmed = true
                                    val exact = com.orbitara.astrology.data.OFFLINE_CITIES_BACKUP.firstOrNull {
                                        it.name.contains(city.split(",").first().trim(), ignoreCase = true)
                                    }
                                    coordinates = exact?.let { GeoCoordinates(it.latitude, it.longitude, it.timezoneOffset) }
                                    keyboardController?.hide()
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Or type your birth city in the search bar above to select from global locations.",
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 13.sp,
                        color = LabelSecondary.copy(alpha = 0.8f),
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(96.dp))
                }
            }
        }

        // Keep the shared onboarding sky visible around the pinned action.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(com.orbitara.astrology.ui.onboarding.cinematic.onboardingGround(
                    if (isDark) Color(0xFF080808) else Color(0xFFFAF7F2)
                ))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (!canContinue) {
                    Text(
                        text = "Choose your birthplace from the search results to continue.",
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 13.sp,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    )
                }
                CinematicContinueButton(
                    text = "Continue",
                    onClick = {
                        if (!canContinue) return@CinematicContinueButton
                        haptic.play(HapticFeedbackType.Selection)
                        keyboardController?.hide()
                        onPlaceCollected(selectedPlace)
                        onNext()
                    },
                    enabled = canContinue,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Luxury Selected Place Card displaying exact resolved coordinates, real map, and animated celestial pin drop.
 */
@Composable
private fun SelectedPlaceCard(
    cityName: String,
    stateCountry: String,
    coordinates: GeoCoordinates?,
    onChangeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = OrbitaraTheme.colors.isDark
    val cardShape = RoundedCornerShape(20.dp)
    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF11100F) else CardBackgroundElevated
        ),
        border = BorderStroke(
            0.9.dp,
            if (isDark) StardustGold.copy(alpha = 0.35f) else SeparatorColor
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BIRTHPLACE",
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                    fontSize = 12.sp,
                    letterSpacing = 1.4.sp
                )

                Text(
                    text = "Change",
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = AccentGold,
                    modifier = Modifier
                        .clickable { onChangeClick() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = cityName,
                fontFamily = OrbitaraSerifFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = LabelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (stateCountry.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stateCountry,
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 15.sp,
                    color = LabelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // ── Official Google Map Container ──
            Spacer(modifier = Modifier.height(16.dp))
            val effectiveCoords = coordinates ?: com.orbitara.astrology.data.OFFLINE_CITIES_BACKUP.firstOrNull {
                it.name.contains(cityName, ignoreCase = true)
            }?.let { GeoCoordinates(it.latitude, it.longitude, it.timezoneOffset) }

            // No place yet means no pin: the map shows the whole world rather than pretending the
            // reader was born in any particular city.
            val latLng = remember(effectiveCoords) {
                effectiveCoords?.let { LatLng(it.latitude, it.longitude) }
            }
            val cameraTarget = latLng ?: LatLng(20.0, 0.0)
            val cameraZoom = if (latLng != null) 11.5f else 1.2f

            val cameraPositionState = rememberCameraPositionState(key = cameraTarget.toString()) {
                position = CameraPosition.fromLatLngZoom(cameraTarget, cameraZoom)
            }
            LaunchedEffect(cameraTarget) {
                cameraPositionState.position = CameraPosition.fromLatLngZoom(cameraTarget, cameraZoom)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) Color(0xFF0C0B0A) else Color(0xFFEFE9DC))
                    .border(
                        0.8.dp,
                        if (isDark) StardustGold.copy(alpha = 0.30f) else SeparatorColor,
                        RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    uiSettings = remember {
                        MapUiSettings(
                            zoomControlsEnabled = false,
                            compassEnabled = false,
                            myLocationButtonEnabled = false,
                            mapToolbarEnabled = false,
                            scrollGesturesEnabled = false,
                            zoomGesturesEnabled = false,
                            rotationGesturesEnabled = false,
                            tiltGesturesEnabled = false,
                        )
                    },
                    properties = remember(isDark) {
                        MapProperties(
                            mapStyleOptions = if (isDark) MapStyleOptions(DARK_MAP_STYLE_JSON) else null
                        )
                    }
                ) {
                    if (latLng != null) {
                        Marker(
                            state = remember(latLng) { MarkerState(position = latLng) },
                            title = cityName,
                        )
                    }
                }

                // Subtle luxury gradient vignette for editorial polish
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.12f))
                )
            }

            // ── Astrological Precision Coordinates Bar (Increases Trust & Credibility) ──
            if (effectiveCoords != null) {
                val latDir = if (effectiveCoords.latitude >= 0) "N" else "S"
                val lonDir = if (effectiveCoords.longitude >= 0) "E" else "W"
                val latFormatted = String.format(java.util.Locale.US, "%.4f° %s", abs(effectiveCoords.latitude), latDir)
                val lonFormatted = String.format(java.util.Locale.US, "%.4f° %s", abs(effectiveCoords.longitude), lonDir)
                val tzFormatted = remember(effectiveCoords.timezoneOffset) {
                    val raw = effectiveCoords.timezoneOffset
                    if (raw.isBlank()) null
                    else if (raw.startsWith("UTC") || raw.startsWith("GMT")) raw
                    else "UTC $raw"
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDark) Color(0xFF141312) else CardBackgroundSubtle)
                        .border(
                            0.7.dp,
                            if (isDark) StardustGold.copy(alpha = 0.28f) else SeparatorColor,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "LATITUDE",
                            style = OrbitaraEyebrow,
                            fontSize = 12.sp,
                            color = AccentGold.copy(alpha = 0.85f),
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = latFormatted,
                            fontFamily = OrbitaraSansFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LabelPrimary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(0.8.dp)
                            .height(22.dp)
                            .background(if (isDark) StardustGold.copy(alpha = 0.22f) else SeparatorColor)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "LONGITUDE",
                            style = OrbitaraEyebrow,
                            fontSize = 12.sp,
                            color = AccentGold.copy(alpha = 0.85f),
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = lonFormatted,
                            fontFamily = OrbitaraSansFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LabelPrimary
                        )
                    }

                    if (tzFormatted != null) {
                        Box(
                            modifier = Modifier
                                .width(0.8.dp)
                                .height(22.dp)
                                .background(if (isDark) StardustGold.copy(alpha = 0.22f) else SeparatorColor)
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "TIME ZONE",
                                style = OrbitaraEyebrow,
                                fontSize = 12.sp,
                                color = AccentGold.copy(alpha = 0.85f),
                                letterSpacing = 1.2.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tzFormatted,
                                fontFamily = OrbitaraSansFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LabelPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CityChip(
    city: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = OrbitaraTheme.colors.isDark
    val chipShape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(chipShape)
            .background(if (isDark) Color(0xFF141312) else CardBackgroundElevated)
            .border(
                0.8.dp,
                if (isDark) StardustGold.copy(alpha = 0.28f) else SeparatorColor,
                chipShape
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = OrbitaraIcons.MapPin,
                contentDescription = null,
                tint = AccentGold.copy(alpha = 0.7f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = city,
                fontFamily = OrbitaraSansFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = LabelPrimary
            )
        }
    }
}

private const val DARK_MAP_STYLE_JSON = """
[
  {"elementType": "geometry", "stylers": [{"color": "#121110"}]},
  {"elementType": "labels.icon", "stylers": [{"visibility": "off"}]},
  {"elementType": "labels.text.fill", "stylers": [{"color": "#c4beaf"}]},
  {"elementType": "labels.text.stroke", "stylers": [{"color": "#121110"}]},
  {"featureType": "administrative", "elementType": "geometry", "stylers": [{"color": "#3a3633"}]},
  {"featureType": "poi", "elementType": "labels.text.fill", "stylers": [{"color": "#8f897e"}]},
  {"featureType": "road", "elementType": "geometry.fill", "stylers": [{"color": "#23201d"}]},
  {"featureType": "road", "elementType": "labels.text.fill", "stylers": [{"color": "#9e978a"}]},
  {"featureType": "water", "elementType": "geometry", "stylers": [{"color": "#080706"}]}
]
"""

/** The world, on the night or day map style, before a birth place is chosen. No pin, no gestures. */
@Composable
private fun WorldMapPreview(isDark: Boolean) {
    val camera = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(LatLng(20.0, 10.0), 0.6f) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF0C0B0A) else Color(0xFFEFE9DC))
            .border(0.8.dp, if (isDark) StardustGold.copy(alpha = 0.30f) else SeparatorColor, RoundedCornerShape(16.dp)),
    ) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = camera,
            uiSettings = remember {
                MapUiSettings(
                    zoomControlsEnabled = false, compassEnabled = false, myLocationButtonEnabled = false,
                    mapToolbarEnabled = false, scrollGesturesEnabled = false, zoomGesturesEnabled = false,
                    rotationGesturesEnabled = false, tiltGesturesEnabled = false,
                )
            },
            properties = remember(isDark) {
                MapProperties(mapStyleOptions = if (isDark) MapStyleOptions(DARK_MAP_STYLE_JSON) else null)
            },
        )
    }
}

/** Coordinates a suggestion actually carries, or null so the geocoder resolves them. */
private fun CitySuggestion.coordinatesOrNull(): GeoCoordinates? =
    if (latitude.isFinite() && longitude.isFinite()) GeoCoordinates(latitude, longitude, timezoneOffset = "+00:00") else null

/** A calm line while the chosen place resolves, or when it cannot be found. */
@Composable
private fun PlaceStatus(resolving: Boolean, failed: Boolean) {
    val text = when {
        failed -> "We couldn\u2019t find coordinates for this place. Try the nearest larger city."
        resolving -> "Finding the coordinates for this place\u2026"
        else -> return
    }
    Text(
        text = text,
        fontFamily = OrbitaraSansFamily,
        fontSize = 13.sp,
        color = if (failed) LabelPrimary else LabelSecondary,
        textAlign = TextAlign.Center,
        lineHeight = 18.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp),
    )
}
