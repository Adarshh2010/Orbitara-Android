package com.orbitara.astrology.ui.partner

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.cosmicPressable
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Minimalist, handcrafted, motion-rich Partner Setup Bottom Sheet.
 *
 * Allows user to set their one and only partner, displays dynamic zodiac calculations,
 * and surfaces 3–4 shuffled viral relationship questions with a Shuffle button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetPartnerSheet(
    onDismiss: () -> Unit,
    onPartnerSaved: (PartnerProfile) -> Unit,
    onAskQuestionDirectly: (PartnerProfile, String) -> Unit,
    userName: String = "You",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val existingPartner = remember { PartnerManager.getPartner(context) }

    var name by rememberSaveable { mutableStateOf(existingPartner?.name ?: "") }
    var dayText by rememberSaveable { mutableStateOf(if ((existingPartner?.birthDay ?: 0) > 0) existingPartner!!.birthDay.toString() else "") }
    var monthText by rememberSaveable { mutableStateOf(if ((existingPartner?.birthMonth ?: 0) > 0) existingPartner!!.birthMonth.toString() else "") }
    var yearText by rememberSaveable { mutableStateOf(existingPartner?.birthYear ?: "") }

    var placeText by rememberSaveable { mutableStateOf(existingPartner?.birthPlace ?: "") }
    var placeSuggestions by remember { mutableStateOf<List<CitySuggestion>>(emptyList()) }

    LaunchedEffect(placeText) {
        val query = placeText.trim()
        if (query.length >= 2) {
            kotlinx.coroutines.delay(260)
            placeSuggestions = GeoLocationProvider.searchCities(query, limit = 5)
        } else {
            placeSuggestions = emptyList()
        }
    }

    var errorMessage by remember { mutableStateOf("") }

    val day = dayText.toIntOrNull() ?: 0
    val month = monthText.toIntOrNull() ?: 0
    val computedZodiac = remember(day, month) {
        if (month in 1..12 && day in 1..31) {
            getZodiacByMonth(month, day)
        } else null
    }

    // Shuffled viral questions
    var shuffleTrigger by remember { mutableStateOf(0) }
    val shuffleRotation by animateFloatAsState(
        targetValue = shuffleTrigger * 180f,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "ShuffleRotation"
    )
    val viralQuestions = remember(name, shuffleTrigger) {
        PartnerQuestionsPool.getShuffledQuestions(name.ifBlank { "my partner" }, count = 4)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF13121E),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
            )
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "YOUR PERSON · RELATIONSHIP MATCH",
                        style = OrbitaraEyebrow,
                        color = Color(0xFFFF2D55),
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Who Holds Your Heart?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AccentIvory
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = "Add their name and birth date to map both of your charts together for deep, honest relationship guidance and daily love insights.",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                lineHeight = 18.sp
            )

            // Visual Synastry Orbit Map
            SynastryOrbitVisual(
                userName = userName,
                partnerName = name.ifBlank { "Partner" },
                hasPartnerName = name.isNotBlank()
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Partner Name Field
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = ""
                },
                label = { Text("Partner's Name or Nickname") },
                placeholder = { Text("e.g. Ananya, Rahul, Alex...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFFF2D55),
                    unfocusedBorderColor = SeparatorColor,
                    focusedTextColor = AccentIvory,
                    unfocusedTextColor = AccentIvory,
                    focusedContainerColor = Color(0xFF181628),
                    unfocusedContainerColor = Color(0xFF181628)
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Date of Birth Row
            Text(
                text = "DATE OF BIRTH",
                style = OrbitaraEyebrow,
                color = LabelTertiary,
                fontSize = 10.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = dayText,
                    onValueChange = {
                        if (it.length <= 2 && it.all { c -> c.isDigit() }) dayText = it
                        errorMessage = ""
                    },
                    placeholder = { Text("DD") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFFF2D55),
                        unfocusedBorderColor = SeparatorColor,
                        focusedTextColor = AccentIvory,
                        unfocusedTextColor = AccentIvory,
                        focusedContainerColor = Color(0xFF181628),
                        unfocusedContainerColor = Color(0xFF181628)
                    )
                )

                OutlinedTextField(
                    value = monthText,
                    onValueChange = {
                        if (it.length <= 2 && it.all { c -> c.isDigit() }) monthText = it
                        errorMessage = ""
                    },
                    placeholder = { Text("MM") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFFF2D55),
                        unfocusedBorderColor = SeparatorColor,
                        focusedTextColor = AccentIvory,
                        unfocusedTextColor = AccentIvory,
                        focusedContainerColor = Color(0xFF181628),
                        unfocusedContainerColor = Color(0xFF181628)
                    )
                )

                OutlinedTextField(
                    value = yearText,
                    onValueChange = {
                        if (it.length <= 4 && it.all { c -> c.isDigit() }) yearText = it
                        errorMessage = ""
                    },
                    placeholder = { Text("YYYY") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1.4f),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFFF2D55),
                        unfocusedBorderColor = SeparatorColor,
                        focusedTextColor = AccentIvory,
                        unfocusedTextColor = AccentIvory,
                        focusedContainerColor = Color(0xFF181628),
                        unfocusedContainerColor = Color(0xFF181628)
                    )
                )
            }

            // Real-Time Zodiac Badge
            AnimatedVisibility(
                visible = computedZodiac != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                if (computedZodiac != null) {
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF201B30))
                            .border(0.8.dp, StardustGold.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${computedZodiac.name} (${computedZodiac.dateRange})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = StardustGold
                            )
                            Text(
                                text = "${computedZodiac.element} Element",
                                style = OrbitaraTechnical,
                                color = LabelSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Optional Birth Place with Live Dropdown
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = placeText,
                onValueChange = {
                    placeText = it
                    errorMessage = ""
                },
                label = { Text("Birth City or Country (Optional)") },
                placeholder = { Text("e.g. Mumbai, London, New York...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFFF2D55),
                    unfocusedBorderColor = SeparatorColor,
                    focusedTextColor = AccentIvory,
                    unfocusedTextColor = AccentIvory,
                    focusedContainerColor = Color(0xFF181628),
                    unfocusedContainerColor = Color(0xFF181628)
                )
            )

            // Location Suggestions Dropdown Card
            AnimatedVisibility(
                visible = placeSuggestions.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1E1B2E))
                        .border(0.5.dp, SeparatorColor, RoundedCornerShape(12.dp))
                ) {
                    placeSuggestions.forEachIndexed { index, suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .iosPressable(hapticType = HapticFeedbackType.Selection) {
                                    placeText = suggestion.displayName
                                    placeSuggestions = emptyList()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFFFF2D55),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = suggestion.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = AccentIvory,
                                maxLines = 1
                            )
                        }
                        if (index < placeSuggestions.lastIndex) {
                            HorizontalDivider(color = SeparatorColor.copy(alpha = 0.4f), thickness = 0.5.dp)
                        }
                    }
                }
            }

            if (errorMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFF453A),
                    fontSize = 12.sp
                )
            }

            // ── Viral Questions Section ──
            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "QUESTIONS YOU CRAVE TO KNOW",
                    style = OrbitaraEyebrow,
                    color = Color(0xFFFF2D55),
                    fontSize = 10.sp
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .clickable {
                            haptic.play(HapticFeedbackType.Light)
                            shuffleTrigger++
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = StardustGold,
                        modifier = Modifier
                            .size(13.dp)
                            .graphicsLayer { rotationZ = shuffleRotation }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Shuffle",
                        style = OrbitaraTechnical,
                        color = StardustGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Question Chips with physics transition
            AnimatedContent(
                targetState = viralQuestions,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(280)) +
                            slideInVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioLowBouncy)) { it / 3 })
                        .togetherWith(
                            fadeOut(animationSpec = tween(140)) +
                                    slideOutVertically(animationSpec = tween(140)) { -it / 4 }
                        )
                },
                label = "QuestionsShuffleAnim"
            ) { questionsList ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    questionsList.forEach { question ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1A1828))
                                .border(0.6.dp, Color(0xFFFF2D55).copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                .cosmicPressable {
                                    if (name.isBlank()) {
                                        errorMessage = "Please enter your partner's name first"
                                        return@cosmicPressable
                                    }
                                    val profile = PartnerProfile(
                                        name = name.trim(),
                                        birthDay = day,
                                        birthMonth = month,
                                        birthYear = yearText.trim(),
                                        birthTime = "",
                                        birthPlace = placeText.trim(),
                                        zodiacSign = computedZodiac
                                    )
                                    PartnerManager.savePartner(context, profile)
                                    haptic.play(HapticFeedbackType.Medium)
                                    onAskQuestionDirectly(profile, question)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = question,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentIvory,
                                    modifier = Modifier.weight(1f),
                                    lineHeight = 18.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Ask",
                                    tint = Color(0xFFFF2D55),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Lock In Button
            GoldenButton(
                text = if (existingPartner != null) "Update & Lock In My Person" else "Lock In My Person (Stay On One)",
                onClick = {
                    if (name.isBlank()) {
                        errorMessage = "Please enter your partner's name"
                        return@GoldenButton
                    }
                    val profile = PartnerProfile(
                        name = name.trim(),
                        birthDay = day,
                        birthMonth = month,
                        birthYear = yearText.trim(),
                        birthTime = "",
                        birthPlace = placeText.trim(),
                        zodiacSign = computedZodiac
                    )
                    PartnerManager.savePartner(context, profile)
                    haptic.play(HapticFeedbackType.CelestialResonance)
                    onPartnerSaved(profile)
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SynastryOrbitVisual(
    userName: String,
    partnerName: String,
    hasPartnerName: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "OrbitPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "SynastryPulse"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "SynastryGlow"
    )
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OrbitAngle"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(105.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF1B192E),
                        Color(0xFF141322)
                    )
                )
            )
            .border(
                1.dp,
                Brush.horizontalGradient(
                    listOf(
                        StardustGold.copy(alpha = 0.35f),
                        Color(0xFFFF2D55).copy(alpha = if (hasPartnerName) 0.6f else 0.25f)
                    )
                ),
                RoundedCornerShape(16.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val leftCenterX = size.width * 0.34f
            val rightCenterX = size.width * 0.66f
            val baseRadius = 32.dp.toPx()

            // Harmonic connection line
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(StardustGold.copy(alpha = 0.45f), Color(0xFFFF2D55).copy(alpha = 0.55f))
                ),
                start = Offset(leftCenterX, centerY),
                end = Offset(rightCenterX, centerY),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
            )

            // Left Orbit (User)
            drawCircle(
                color = StardustGold.copy(alpha = 0.1f),
                radius = baseRadius * pulse,
                center = Offset(leftCenterX, centerY)
            )
            drawCircle(
                color = StardustGold.copy(alpha = 0.55f),
                radius = baseRadius,
                center = Offset(leftCenterX, centerY),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Left Orbiting Particle
            val radLeft = Math.toRadians(orbitAngle.toDouble())
            val pLeftX = (leftCenterX + baseRadius * Math.cos(radLeft)).toFloat()
            val pLeftY = (centerY + baseRadius * Math.sin(radLeft)).toFloat()
            drawCircle(
                color = StardustGold,
                radius = 2.5.dp.toPx(),
                center = Offset(pLeftX, pLeftY)
            )
            drawCircle(
                color = StardustGold.copy(alpha = 0.4f),
                radius = 5.dp.toPx(),
                center = Offset(pLeftX, pLeftY)
            )

            // Right Orbit (Partner)
            drawCircle(
                color = Color(0xFFFF2D55).copy(alpha = if (hasPartnerName) 0.18f else 0.08f),
                radius = baseRadius * (if (hasPartnerName) pulse else 1f),
                center = Offset(rightCenterX, centerY)
            )
            drawCircle(
                color = Color(0xFFFF2D55).copy(alpha = if (hasPartnerName) 0.8f else 0.35f),
                radius = baseRadius,
                center = Offset(rightCenterX, centerY),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Right Orbiting Particle
            val radRight = Math.toRadians((orbitAngle + 180.0))
            val pRightX = (rightCenterX + baseRadius * Math.cos(radRight)).toFloat()
            val pRightY = (centerY + baseRadius * Math.sin(radRight)).toFloat()
            drawCircle(
                color = Color(0xFFFF2D55),
                radius = 2.5.dp.toPx(),
                center = Offset(pRightX, pRightY)
            )
            drawCircle(
                color = Color(0xFFFF2D55).copy(alpha = 0.4f),
                radius = 5.dp.toPx(),
                center = Offset(pRightX, pRightY)
            )

            // Center spark / node at intersection
            val midX = (leftCenterX + rightCenterX) / 2f
            drawCircle(
                color = Color(0xFFFF2D55).copy(alpha = glowAlpha),
                radius = 6.dp.toPx(),
                center = Offset(midX, centerY)
            )
            drawCircle(
                color = Color.White,
                radius = 2.5.dp.toPx(),
                center = Offset(midX, centerY)
            )
        }

        // Labels positioned over orbits
        Row(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "YOU",
                    style = OrbitaraEyebrow,
                    color = StardustGold,
                    fontSize = 9.sp
                )
                Text(
                    text = userName.take(8),
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentIvory,
                    fontWeight = FontWeight.Bold
                )
            }

            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = Color(0xFFFF2D55),
                modifier = Modifier.size(16.dp)
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "PARTNER",
                    style = OrbitaraEyebrow,
                    color = Color(0xFFFF2D55),
                    fontSize = 9.sp
                )
                Text(
                    text = partnerName.take(8),
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentIvory,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
