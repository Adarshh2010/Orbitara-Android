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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthDetailsScreen(
    onNext: () -> Unit,
    onDetailsCollected: (name: String, day: Int, month: Int, year: String, time: String, place: String) -> Unit = { _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var selectedDay by rememberSaveable { mutableIntStateOf(0) }
    var selectedMonth by rememberSaveable { mutableIntStateOf(0) }
    var selectedYear by rememberSaveable { mutableStateOf("") }
    
    var showZodiacReveal by remember { mutableStateOf(false) }
    var showPercentages by remember { mutableStateOf(false) }
    var showTitle by remember { mutableStateOf(false) }
    // The form is present immediately. It gates the name fields, the date pickers *and* the
    // Continue button, so a ~500ms delay here meant the highest-intent screen in the funnel —
    // the one that collects the data every reading depends on — could not be typed into yet.
    // The zodiac reveal below still animates; the input does not wait for it.
    var showForm by remember { mutableStateOf(true) }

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
            com.orbitara.astrology.utils.SoundEffectEngine.playChime()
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
        StarfieldBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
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
                        text = "Tell Us Your Origin Story",
                        style = MaterialTheme.typography.serifDisplayMedium,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "The exact moment Earth was blessed (and slightly stressed) by your arrival",
                        style = MaterialTheme.typography.bodyMedium,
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
                            label = "First Name",
                            modifier = Modifier.weight(1f)
                        )
                        CosmicTextField(
                            value = lastName,
                            onValueChange = { lastName = it },
                            label = "Last Name",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Month & Day selectors
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                    ) {
                        CosmicDropdown(
                            selectedIndex = selectedMonth,
                            items = listOf("Month") + months,
                            onSelect = { selectedMonth = it },
                            modifier = Modifier.weight(1.1f),
                        )

                        val yearsList = (2013 downTo 1950).map { it.toString() }

                        CosmicDropdown(
                            selectedIndex = selectedDay,
                            items = listOf("Day") + days.map { it.toString() },
                            onSelect = { selectedDay = it },
                            modifier = Modifier.weight(0.7f),
                        )

                        CosmicDropdown(
                            selectedIndex = if (selectedYear.isNotEmpty()) yearsList.indexOf(selectedYear) + 1 else 0,
                            items = listOf("Year") + yearsList,
                            onSelect = { 
                                if (it > 0) selectedYear = yearsList[it - 1]
                                else selectedYear = ""
                            },
                            modifier = Modifier.weight(0.9f),
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    // Zodiac reveal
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
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    com.orbitara.astrology.ui.components.ZodiacVectorGlyph(
                                        signName = sign.name,
                                        size = 46.dp,
                                        tint = AccentGold,
                                        showGlow = true
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Ah, a ${sign.name}!",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    // Living Astrological Constellation Map
                                    com.orbitara.astrology.ui.components.ConstellationMapVisual(
                                        signName = sign.name,
                                        height = 110.dp,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "${sign.name} energy reveals your unique cosmic blueprint... let's see what the stars hold.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabelSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(48.dp)) // Added proper space after zodiac

                    GoldenButton(
                        text = "Unlock My Cosmic Blueprint",
                        onClick = {
                            val fullName = "$firstName $lastName".trim()
                            onDetailsCollected(fullName, selectedDay, selectedMonth, selectedYear, "", "")
                            onNext()
                        },
                        enabled = zodiacSign != null && firstName.isNotBlank() && lastName.isNotBlank() && selectedYear.isNotBlank(),
                    )

                    Spacer(modifier = Modifier.height(32.dp))
                }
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
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (showSheet) androidx.compose.material.icons.Icons.Rounded.KeyboardArrowUp else androidx.compose.material.icons.Icons.Rounded.KeyboardArrowDown,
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
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                )
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)
                ) {
                    items(items.size - 1) { idx ->
                        val index = idx + 1
                        val item = items[index]
                        androidx.compose.foundation.text.ClickableText(
                            text = androidx.compose.ui.text.AnnotatedString(item),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = if (selectedIndex == index) AccentGold else LabelPrimary,
                                textAlign = TextAlign.Center
                            ),
                            onClick = {
                                onSelect(index)
                                showSheet = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                        )
                    }
                }
            }
        }
    }
}
