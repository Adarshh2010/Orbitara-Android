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

/**
 * Name and date of birth.
 *
 * @param onDetailsCollected reports the four fields this screen owns. It deliberately does
 *   **not** carry birth time or birth place: this screen does not collect them, and reporting
 *   them as empty strings was destroying data the next screen had already gathered. See the
 *   note at the call site of this callback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthDetailsScreen(
    onNext: () -> Unit,
    onDetailsCollected: (name: String, day: Int, month: Int, year: String) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var selectedDay by remember { mutableIntStateOf(0) }
    var selectedMonth by remember { mutableIntStateOf(0) }
    var selectedYear by remember { mutableStateOf("") }
    
    val showTitle = true
    // The form is present immediately. It gates the name fields, the date pickers *and* the
    // Continue button, so a ~500ms delay here meant the highest-intent screen in the funnel —
    // the one that collects the data every reading depends on — could not be typed into yet.
    // The zodiac reveal below still animates; the input does not wait for it.
    val showForm = true

    val isValidBirthDate = isValidCalendarDate(
        day = selectedDay,
        month = selectedMonth,
        year = selectedYear.toIntOrNull(),
    )
    val zodiacSign = if (isValidBirthDate) {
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
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(72.dp))

            // Header
            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(CosmicMotion.Deliberate)) + slideInVertically(
                    initialOffsetY = { -it / 4 },
                    animationSpec = tween(CosmicMotion.Deliberate, easing = CosmicMotion.Easing),
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Your Birth Details",
                        style = MaterialTheme.typography.displaySmall,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Enter your details for a personalized reading",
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
                enter = fadeIn(tween(CosmicMotion.Standard)) + slideInVertically(
                    initialOffsetY = { it / 4 },
                    animationSpec = tween(CosmicMotion.Standard),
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
                        visible = zodiacSign != null,
                        enter = fadeIn(tween(CosmicMotion.Deliberate)) + scaleIn(
                            initialScale = 0.9f,
                            animationSpec = tween(CosmicMotion.Deliberate, easing = CosmicMotion.Easing),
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
                                    Text(
                                        text = sign.symbol,
                                        style = MaterialTheme.typography.displayLarge,
                                        color = AccentIvory,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "You're a ${sign.name}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = sign.dateRange + " · ${sign.element}",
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
                        text = "Continue",
                        onClick = {
                            val fullName = "$firstName $lastName".trim()
                            onDetailsCollected(fullName, selectedDay, selectedMonth, selectedYear)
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

internal fun isValidCalendarDate(day: Int, month: Int, year: Int?): Boolean {
    if (month !in 1..12 || day < 1) return false
    val leapYear = year?.let { it % 400 == 0 || (it % 4 == 0 && it % 100 != 0) } ?: true
    val daysInMonth = when (month) {
        2 -> if (leapYear) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }
    return day <= daysInMonth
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
            cursorColor = AccentBlue,
            focusedBorderColor = AccentBlue,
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
                .clickable { showSheet = true }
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
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = if (selectedIndex == index) AccentBlue else LabelPrimary,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(index)
                                    showSheet = false
                                }
                                .padding(vertical = 16.dp)
                        )
                    }
                }
            }
        }
    }
}
