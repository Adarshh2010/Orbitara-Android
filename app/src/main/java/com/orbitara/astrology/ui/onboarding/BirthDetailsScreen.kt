package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.rememberLazyListState
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import kotlinx.coroutines.delay
import com.orbitara.astrology.ui.components.OrbitaraIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthDetailsScreen(
    onNext: () -> Unit,
    initialName: String = "",
    initialDay: Int = 0,
    initialMonth: Int = 0,
    initialYear: String = "",
    initialGender: String = "",
    onDetailsCollected: (name: String, day: Int, month: Int, year: String, gender: String, time: String, place: String) -> Unit = { _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    val initialFirst = remember(initialName) { initialName.split(" ").firstOrNull().orEmpty() }
    val initialLast = remember(initialName) {
        val parts = initialName.split(" ")
        if (parts.size > 1) parts.drop(1).joinToString(" ") else ""
    }
    var firstName by rememberSaveable(initialFirst) { mutableStateOf(initialFirst) }
    var lastName by rememberSaveable(initialLast) { mutableStateOf(initialLast) }
    // Unset until the user chooses (0 / blank), as before. A pre-filled default date let people
    // continue without ever entering their own birthday and receive someone else's chart.
    var selectedDay by rememberSaveable(initialDay) { mutableIntStateOf(initialDay) }
    var selectedMonth by rememberSaveable(initialMonth) { mutableIntStateOf(initialMonth) }
    var selectedYear by rememberSaveable(initialYear) { mutableStateOf(initialYear) }
    var selectedGender by rememberSaveable(initialGender) { mutableStateOf(initialGender) }
    
    var showZodiacReveal by remember { mutableStateOf(false) }
    var showPercentages by remember { mutableStateOf(false) }
    var showTitle by remember { mutableStateOf(false) }
    // The form is present immediately. It gates the name fields, the date pickers *and* the
    // Continue button, so a ~500ms delay here meant the highest-intent screen in the funnel —
    // the one that collects the data every reading depends on — could not be typed into yet.
    // The zodiac reveal below still animates; the input does not wait for it.
    var showForm by remember { mutableStateOf(true) }

    // Keep parent updated whenever user inputs any details so back navigation never loses state
    LaunchedEffect(firstName, lastName, selectedDay, selectedMonth, selectedYear, selectedGender) {
        val fullName = "$firstName $lastName".trim()
        onDetailsCollected(fullName, selectedDay, selectedMonth, selectedYear, selectedGender, "", "")
    }

    LaunchedEffect(Unit) {
        delay(200)
        showTitle = true
        delay(300)
        showForm = true
    }

    // Auto-reveal zodiac when valid date entered
    LaunchedEffect(selectedMonth, selectedDay) {
        if (selectedMonth in 1..12 && selectedDay in 1..31) {
            delay(350)
            showZodiacReveal = true
            delay(600)
            showPercentages = true
        }
    }

    val zodiacSign = if (selectedMonth in 1..12 && selectedDay in 1..31) {
        getZodiacByMonth(selectedMonth, selectedDay)
    } else null

    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    val days = (1..31).toList()

    Box(modifier = modifier.fillMaxSize()) {
        if (isDark) {
            StarfieldBackground()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(58.dp))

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
                        text = "Tell us about you",
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Normal,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Your name, who you are and the day you arrived.",
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 16.sp,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Form
            AnimatedVisibility(
                visible = showForm,
                enter = fadeIn(tween(400)) + slideInVertically(
                    initialOffsetY = { it / 4 },
                    animationSpec = tween(400),
                ),
            ) {
                Column {
                    // Name fields
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CosmicTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = "First name",
                            modifier = Modifier.weight(1f)
                        )
                        CosmicTextField(
                            value = lastName,
                            onValueChange = { lastName = it },
                            label = "Last name (optional)",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Month, Day & Year selectors in 3 Apple dropdown boxes
                    val yearsList = remember { (2013 downTo 1940).map { it.toString() } }
                    val currentYearIndex = remember(selectedYear) {
                        val idx = yearsList.indexOf(selectedYear)
                        if (idx >= 0) idx + 1 else 0
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CosmicDropdown(
                            selectedIndex = selectedMonth,
                            items = listOf("Month") + months,
                            onSelect = { selectedMonth = it },
                            modifier = Modifier.weight(1.15f),
                        )

                        CosmicDropdown(
                            selectedIndex = selectedDay,
                            items = listOf("Day") + days.map { it.toString() },
                            onSelect = { selectedDay = it },
                            modifier = Modifier.weight(0.85f),
                        )

                        CosmicDropdown(
                            selectedIndex = currentYearIndex,
                            items = listOf("Year") + yearsList,
                            onSelect = { index ->
                                selectedYear = if (index > 0) yearsList[index - 1] else ""
                            },
                            modifier = Modifier.weight(1.0f),
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Required. Readings, starter questions and timing advice are written differently
                    // for a 24-year-old woman and a 40-year-old man; without it every answer has to
                    // hedge. Three honest options, no "prefer not to say" escape hatch.
                    Text(
                        text = "I am",
                        style = MaterialTheme.typography.labelLarge,
                        color = LabelSecondary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GENDER_OPTIONS.forEach { (option, label) ->
                            val isSelected = selectedGender.equals(option, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) AccentGold.copy(alpha = 0.18f)
                                        else CardBackgroundSubtle
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) AccentGold else SeparatorColor,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedGender = option }
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) LabelPrimary else LabelSecondary,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // ── Dynamic Psychological Archetype Reveal ──
                    AnimatedVisibility(
                        visible = showZodiacReveal && zodiacSign != null,
                        enter = fadeIn(tween(600)) + scaleIn(
                            initialScale = 0.9f,
                            animationSpec = tween(600, easing = FastOutSlowInEasing),
                        ),
                    ) {
                        zodiacSign?.let { sign ->
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp, horizontal = 14.dp),
                                ) {
                                    com.orbitara.astrology.ui.components.ZodiacVectorGlyph(
                                        signName = sign.name,
                                        size = 46.dp,
                                        tint = AccentGold,
                                        showGlow = true
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "${sign.name} Sun · ${getArchetypeForSign(sign.name)}",
                                        fontFamily = OrbitaraSerifFamily,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AccentGold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    // Living Astrological Constellation Map (Star Dotted)
                                    com.orbitara.astrology.ui.components.ConstellationMapVisual(
                                        signName = sign.name,
                                        height = 110.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = zodiacTease(sign.name),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LabelSecondary,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 20.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }

        // Fixed docked Continue button on top so user never has to scroll
        AnimatedVisibility(
            visible = showForm,
            enter = fadeIn(tween(400)) + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = tween(400, easing = FastOutSlowInEasing),
            ),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                OrbitaraTheme.colors.canvas.copy(alpha = 0.88f),
                                OrbitaraTheme.colors.canvas,
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                CinematicContinueButton(
                    text = "Continue",
                    onClick = {
                        val fullName = "$firstName $lastName".trim()
                        onDetailsCollected(fullName, selectedDay, selectedMonth, selectedYear, selectedGender, "", "")
                        onNext()
                    },
                    enabled = zodiacSign != null && firstName.isNotBlank() && selectedGender in GENDER_VALUES && selectedYear.isNotBlank() && isValidCalendarDate(selectedDay, selectedMonth, selectedYear.toIntOrNull()),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun CosmicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val shape = RoundedCornerShape(12.dp)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = LabelTertiary,
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(shape),
        shape = shape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = LabelPrimary,
            unfocusedTextColor = LabelPrimary,
            cursorColor = AccentGold,
            focusedBorderColor = AccentGold,
            unfocusedBorderColor = SeparatorColor,
            focusedContainerColor = CardBackground,
            unfocusedContainerColor = CardBackgroundSubtle,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CosmicDropdown(
    selectedIndex: Int,
    items: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSheet by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)

    // Bail out rather than index an empty list.
    //
    // Every read below assumed at least one entry — `items[0]` for the placeholder, and
    // `items(items.size - 1)` in the sheet, which asks LazyColumn for -1 items. Both throw. The
    // current callers always pass a placeholder plus a range so this cannot fire today, but the
    // component is generic and one empty list is a crash on the second screen of onboarding.
    if (items.isEmpty()) return

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(CardBackgroundSubtle)
                .border(1.dp, SeparatorColor, shape)
                .iosPressable(hapticType = HapticFeedbackType.Selection) { showSheet = true }
                .padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Index clamped, not trusted. `selectedIndex` is caller state and the list it
            // indexes is rebuilt on recomposition, so the two can disagree for a frame — a day
            // of 31 held while the list shrinks is an out-of-bounds read on a hot path.
            val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
            Text(
                text = items[safeIndex],
                style = MaterialTheme.typography.bodyMedium,
                color = if (safeIndex > 0) LabelPrimary else LabelTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (showSheet) OrbitaraIcons.ChevronUp else OrbitaraIcons.ChevronDown,
                contentDescription = null,
                tint = LabelTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            containerColor = SystemDarkElevated,
            dragHandle = { BottomSheetDefaults.DragHandle(color = LabelTertiary) }
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp)) {
                Text(
                    text = items[0],
                    style = MaterialTheme.typography.titleMedium,
                    color = LabelSecondary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                )
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = if (selectedIndex > 3) (selectedIndex - 3).coerceAtMost(items.size - 2) else 0
                )
                androidx.compose.foundation.lazy.LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
                ) {
                    items(
                        count = items.size - 1,
                        key = { items[it + 1] },
                        contentType = { "dropdown_item" }
                    ) { idx ->
                        val index = idx + 1
                        val item = items[index]
                        val isSelected = selectedIndex == index
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) AccentGold.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable {
                                    onSelect(index)
                                    showSheet = false
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) AccentGold else LabelPrimary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Stored value to label. Values stay "Female"/"Male" so existing profiles keep working. */
private val GENDER_OPTIONS = listOf("Female" to "Woman", "Male" to "Man", "Non-binary" to "Non-binary")
private val GENDER_VALUES = GENDER_OPTIONS.map { it.first }.toSet()

private fun zodiacTease(signName: String): String = when (signName.lowercase()) {
    "aries" -> "Bold, fiercely loyal, and completely incapable of waiting for a reply."
    "taurus" -> "Warm-hearted, deeply loyal, refuses to move when cozy, and secretly right about everything."
    "gemini" -> "Quick-witted, charming, knows a little about everything, and has 47 tabs open in your head right now."
    "cancer" -> "Deeply intuitive, fiercely protective of your people, and remembers exactly how someone looked at you in 2019."
    "leo" -> "Generous heart, magnetic presence, loves being adored (even when you pretend to be humble)."
    "virgo" -> "Thoughtful, notices every detail others miss, and chronically stressed about things out of your control."
    "libra" -> "Effortlessly charming, obsessed with aesthetics, but takes 20 minutes to pick what to eat."
    "scorpio" -> "Intense, deeply perceptive, senses fake vibes in seconds, and protects your soft heart fiercely."
    "sagittarius" -> "Free-spirited, painfully honest, hilarious storyteller, and allergic to being told what to do."
    "capricorn" -> "Incredibly capable, secretly sentimental, carries everyone's weight, and needs to unclench your jaw."
    "aquarius" -> "Original thinker, delightfully eccentric, cares deeply about humanity, but takes 3 days to text back."
    "pisces" -> "Poetic soul, dangerously empathetic, lives half in this world and half in your dreams."
    else -> "Let's see what your chart says."
}

private fun getArchetypeForSign(signName: String): String = when (signName.lowercase()) {
    "aries" -> "the fiery pioneer"
    "taurus" -> "the grounded anchor"
    "gemini" -> "the curious heart"
    "cancer" -> "the tender sanctuary"
    "leo" -> "the radiant sovereign"
    "virgo" -> "the devoted alchemist"
    "libra" -> "the harmonic seeker"
    "scorpio" -> "the intense mystic"
    "sagittarius" -> "the boundless wanderer"
    "capricorn" -> "the timeless architect"
    "aquarius" -> "the visionary rebel"
    "pisces" -> "the poetic dreamer"
    else -> "the celestial seeker"
}


