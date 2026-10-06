package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.iosPressable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.orbitara.astrology.ui.onboarding.cinematic.OrbitaraMotion
import com.orbitara.astrology.ui.onboarding.cinematic.LocalCelestialImpulse
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import com.orbitara.astrology.ui.components.OrbitaraIcons

@Composable
fun CosmicFocusScreen(
    onNext: () -> Unit,
    onFocusSelected: (String) -> Unit,
    initialFocus: String = "",
    modifier: Modifier = Modifier,
) {
    val celestialImpulse = LocalCelestialImpulse.current
    val haptic = rememberHapticFeedback()
    var showTitle by remember { mutableStateOf(false) }
    // Selectable immediately. Same reason as ProfessionalStatusScreen: a list that is on
    // screen but not yet composed swallows the first tap.
    var showList by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(200)
        showTitle = true
        delay(300)
        showList = true
    }

    val options = FOCUS_OPTIONS

    // Restored on back navigation. Matched against the known options rather than split on
    // commas, because two of the options contain commas themselves.
    var selectedOptions by remember {
        mutableStateOf(options.filter { initialFocus.contains(it) }.toSet())
    }

    // Keep the parent current on every change, so Back never loses a choice.
    LaunchedEffect(selectedOptions) {
        if (selectedOptions.isNotEmpty()) {
            onFocusSelected(options.filter { it in selectedOptions }.joinToString(", "))
        }
    }

    // A live echo of the choice. The screen answers the tap in words — "we'll start with love" —
    // which is the first moment the app visibly listens.
    val previewLine = remember(selectedOptions) {
        focusPreviewLine(options.filter { it in selectedOptions })
    }

    val isDark = OrbitaraTheme.colors.isDark

    Box(modifier = modifier.fillMaxSize()) {
        if (isDark) {
            StarfieldBackground()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(72.dp))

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
                        text = "What's on your mind lately?",
                        style = MaterialTheme.typography.displaySmall,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AnimatedContent(
                        targetState = previewLine,
                        transitionSpec = {
                            (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 3 }) togetherWith
                                fadeOut(tween(160))
                        },
                        label = "focus_preview",
                    ) { line ->
                        Text(
                            text = line,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = if (selectedOptions.isEmpty()) LabelSecondary else AccentGold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                options.forEachIndexed { index, option ->
                    val isSelected = selectedOptions.contains(option)
                    AnimatedVisibility(
                        visible = showList,
                        enter = fadeIn(
                            tween(400, delayMillis = index * 80)
                        ) + slideInVertically(
                            initialOffsetY = { it / 4 },
                            animationSpec = tween(400, delayMillis = index * 80)
                        )
                    ) {
                        FocusChoiceCard(
                            option = option,
                            isSelected = isSelected,
                            onToggle = {
                                haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Selection)
                                if (isSelected) {
                                    selectedOptions = selectedOptions - option
                                } else {
                                    selectedOptions = selectedOptions + option
                                    celestialImpulse()
                                }
                            },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(96.dp))
            }
        }

        // Pinned Bottom Continue Button with Gradient Scrim
        val scrimCanvas = OrbitaraTheme.colors.canvas
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            scrimCanvas.copy(alpha = 0.88f),
                            scrimCanvas,
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            CinematicContinueButton(
                text = "Continue",
                onClick = {
                    onFocusSelected(options.filter { it in selectedOptions }.joinToString(", "))
                    onNext()
                },
                enabled = selectedOptions.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FocusChoiceCard(
    option: String,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    val targetScale = when {
        isPressed -> 0.975f
        isSelected -> 1.015f
        else -> 1f
    }
    val cardScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (reduceMotion) snap() else OrbitaraMotion.responsive(),
        label = "choice_scale",
    )

    val targetBg = when {
        isSelected -> AccentGold.copy(alpha = if (isDark) 0.16f else 0.20f)
        isDark -> Color(0xFF141624)
        else -> palette.cardElevated
    }
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (reduceMotion) snap() else tween(OrbitaraMotion.Quick),
        label = "choice_bg",
    )

    val targetBorder = when {
        isSelected -> AccentGold
        isDark -> SeparatorColor.copy(alpha = 0.35f)
        else -> SeparatorColor
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = if (reduceMotion) snap() else tween(OrbitaraMotion.Quick),
        label = "choice_border",
    )

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle,
            )
            .padding(horizontal = 20.dp, vertical = 18.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = option,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isSelected) LabelPrimary else LabelSecondary,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f),
            )
            if (isSelected) {
                Icon(
                    imageVector = OrbitaraIcons.Check,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private val FOCUS_OPTIONS = listOf(
    "Love & that one person",
    "Money, wealth & security",
    "Figuring out my life path",
    "Calming my overactive mind",
    "Work, ambition & next steps",
)

private fun focusShortName(option: String): String = when (option) {
    "Love & that one person" -> "love"
    "Money, wealth & security" -> "money"
    "Figuring out my life path" -> "your path"
    "Calming my overactive mind" -> "peace of mind"
    "Work, ambition & next steps" -> "work"
    else -> option.lowercase()
}

/** Plain, warm confirmation of what the readings will lead with. */
private fun focusPreviewLine(picked: List<String>): String {
    val names = picked.map(::focusShortName)
    return when (names.size) {
        0 -> "Pick as many as you like. Your readings will start there."
        1 -> "Got it. Your readings will start with ${names[0]}."
        2 -> "Got it. We'll start with ${names[0]} and ${names[1]}."
        else -> "Got it. We'll cover ${names.dropLast(1).joinToString(", ")} and ${names.last()}."
    }
}
