package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.roundToInt

/**
 * Copy and human psychological alignment for each scale level (0-10).
 */
data class AlignmentLevelData(
    val title: String,
    val subtitle: String,
    val narrative: String,
    val cosmicTruth: String,
    val tag: String
)

val ALIGNMENT_LEVELS = listOf(
    AlignmentLevelData(
        title = "In The Silent Void",
        subtitle = "Ground Zero · Raw Untapped Essence",
        narrative = "You feel completely drained, carrying heavy silent battles that no one asks you about. But acknowledge this: the darkest part of the night is always the exact threshold right before the dawn.",
        cosmicTruth = "Your birth chart indicates you have endured heavy Saturnian testing. You are not broken — you are regenerating.",
        tag = "Reset & Rebirth"
    ),
    AlignmentLevelData(
        title = "Carrying The Weight Alone",
        subtitle = "Survivor Frequency",
        narrative = "You've been the strong one for everyone else for so long, pouring from an empty cup while secretly wondering when it will finally be your turn to receive that same devotion.",
        cosmicTruth = "Your energy has been giving away its power. It is time to call your celestial sovereignty back home.",
        tag = "Quiet Resilience"
    ),
    AlignmentLevelData(
        title = "The Faint Ember",
        subtitle = "Awakening From Exhaustion",
        narrative = "The world has underestimated you, and perhaps you've even doubted yourself lately. Yet deep beneath the tiredness, an stubborn ember refuses to go out. That ember is your destiny.",
        cosmicTruth = "A rare transit is clearing past karmic debts. You are shedding what was never meant for you.",
        tag = "Subtle Shift"
    ),
    AlignmentLevelData(
        title = "The Quiet Yearning",
        subtitle = "Aware Of The Gap",
        narrative = "You know in your bones you are meant for a far bigger life than the one you're currently living. The routine feels claustrophobic because your spirit has outgrown your circumstances.",
        cosmicTruth = "Jupiter is preparing to activate your expansion sector. Trust this divine impatience.",
        tag = "Inner Hunger"
    ),
    AlignmentLevelData(
        title = "At The Breakthrough Edge",
        subtitle = "Building The Pressure",
        narrative = "You've done the internal shadow work and you sense the invisible barrier weakening. You're simply tired of waiting for the pieces to fall into place on their own.",
        cosmicTruth = "The universe is testing your readiness. Consistency right now will trigger exponential momentum.",
        tag = "Momentum Brewing"
    ),
    AlignmentLevelData(
        title = "The Cosmic Crossroads",
        subtitle = "Halfway To Your True Self",
        narrative = "You stand squarely in the middle: you can never go back to who you were, but the new reality isn't fully anchored yet. This threshold requires courageous clarity.",
        cosmicTruth = "Rahu and Ketu are shifting your karmic axis. Every choice you make this month echoes for years.",
        tag = "The Pivot Point"
    ),
    AlignmentLevelData(
        title = "The Rising Current",
        subtitle = "Syncing With Synchronicity",
        narrative = "You are noticing the recurring numbers, the strange coincidences, the gut feelings that prove right every single time. Your inner compass is waking up and demanding to lead.",
        cosmicTruth = "Your Mercury and Moon are in acute harmonious alignment. Trust your first instinct.",
        tag = "Intuition Online"
    ),
    AlignmentLevelData(
        title = "The Magnetic Flow",
        subtitle = "High Resonance & Favor",
        narrative = "Opportunities, unexpected encounters, and lucky breaks are starting to orbit you. People feel drawn to your aura even when you say very little. You know your power.",
        cosmicTruth = "Your solar signature is illuminating your 10th and 11th houses. You are meant to be seen.",
        tag = "Magnetic Aura"
    ),
    AlignmentLevelData(
        title = "The Architect of Reality",
        subtitle = "Intentional & Grounded",
        narrative = "You have stopped waiting for permission. You move through life with quiet confidence, manifesting decisions with speed and watching the universe organize itself around your goals.",
        cosmicTruth = "Your personal planets are in high dignity. Your thoughts are condensing into physical reality.",
        tag = "High Elevation"
    ),
    AlignmentLevelData(
        title = "Unstoppable Radiance",
        subtitle = "Apex Creative Flow",
        narrative = "You radiate undeniable light. You feel deeply connected to your ancestors, the stars, and your purpose. You are ready to mentor, conquer, and leave an enduring legacy.",
        cosmicTruth = "Your natal chart indicates rare spiritual and worldly equilibrium. Claim your highest timeline.",
        tag = "Sovereign Light"
    ),
    AlignmentLevelData(
        title = "Cosmically Invincible",
        subtitle = "Transcendent Divine Command",
        narrative = "Unapologetic, sovereign, and radiant. You know who you are, what world you are building, and that no setback can derail your destiny. The cosmos moves with you.",
        cosmicTruth = "A 10/10 resonance is sacred. Orbitara will help you protect and channel this divine power into legacy.",
        tag = "Pure Alignment"
    )
)

/**
 * "Rate yourself on a scale of 0 to 10" Onboarding Screen.
 * Inspired by the minimalist tick-mark meditation timer slider (media_1789037321785.png).
 */
@Composable
fun SelfRatingScreen(
    onNext: () -> Unit,
    onRatingSelected: (Int) -> Unit = {},
    initialScore: Int = 7,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    var score by remember { mutableIntStateOf(initialScore.coerceIn(0, 10)) }
    val levelData = ALIGNMENT_LEVELS[score]

    val animatedScore = animateFloatAsState(
        targetValue = score.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "animated_score"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(28.dp))

        // Category Eyebrow
        Text(
            text = "SOUL ALIGNMENT INDEX",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = AccentGold,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Main Title
        Text(
            text = "Where is your spirit today?",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp
            ),
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Slide to calibrate your resonance with the universe on a scale from 0 to 10.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Big Bold Number & Sublabel
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${score}",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 68.sp
                ),
                color = palette.textPrimary
            )
            Text(
                text = "out of 10",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                letterSpacing = 1.sp
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ── TICK-MARK SLIDER (Inspired by Meditation Reference Image) ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            contentAlignment = Alignment.Center
        ) {
            TickMarkRulerSlider(
                currentValue = score,
                onValueChange = { newScore ->
                    if (newScore != score) {
                        score = newScore
                        haptic.play(HapticFeedbackType.Selection)
                        onRatingSelected(score)
                    }
                },
                isDark = isDark,
                accentColor = AccentGold
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // ── TOUCHY, HUMAN-LIKE DYNAMIC NARRATIVE CARD ──
        AnimatedContent(
            targetState = levelData,
            transitionSpec = {
                (fadeIn(animationSpec = tween(280)) + slideInVertically { it / 4 }) togetherWith
                        (fadeOut(animationSpec = tween(200)))
            },
            label = "narrative_transition"
        ) { data ->
            val cardShape = RoundedCornerShape(24.dp)
            val cardBg = if (isDark) Color(0xFF141724) else Color(0xFFFAF7F0)
            val borderColor = if (isDark) Color(0xFF2B3148) else Color(0xFFE4DFD5)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 8.dp, shape = cardShape, spotColor = Color.Black.copy(alpha = 0.2f))
                    .clip(cardShape)
                    .background(cardBg)
                    .border(1.dp, borderColor, cardShape)
                    .padding(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = data.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        fontSize = 17.sp
                    )

                    // Pill Tag
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AccentGold.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = data.tag,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentGold,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = data.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AccentGold.copy(alpha = 0.9f),
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Emotive prose
                Text(
                    text = data.narrative,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    lineHeight = 22.sp,
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Cosmic Truth footer quote
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardElevated.copy(alpha = 0.6f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(AccentGold)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = data.cosmicTruth,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(36.dp))

        // CTA Button (Revolut Pill)
        GoldenButton(
            text = "Continue with My Score",
            onClick = {
                haptic.play(HapticFeedbackType.Selection)
                onRatingSelected(score)
                onNext()
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Your response calibrates your AI birth chart interpretations.",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textQuaternary,
            textAlign = TextAlign.Center,
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

/**
 * Minimalist Tick-Mark Ruler Slider inspired by audio / timer apps.
 * Features 11 main notches (0 to 10) with sub-ticks, responsive drag and tap.
 */
@Composable
private fun TickMarkRulerSlider(
    currentValue: Int,
    onValueChange: (Int) -> Unit,
    isDark: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val totalSteps = 10
    val tickColor = if (isDark) Color(0xFF6B7280) else Color(0xFF9CA3AF)
    val activeColor = accentColor

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val widthPx = constraints.maxWidth.toFloat()
        val stepWidth = widthPx / (totalSteps + 2)
        val startOffset = stepWidth

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val relativeX = offset.x - startOffset
                        val tappedValue = (relativeX / (stepWidth * totalSteps) * 10)
                            .roundToInt()
                            .coerceIn(0, 10)
                        onValueChange(tappedValue)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val relativeX = change.position.x - startOffset
                        val draggedValue = (relativeX / (stepWidth * totalSteps) * 10)
                            .roundToInt()
                            .coerceIn(0, 10)
                        onValueChange(draggedValue)
                    }
                }
        ) {
            val h = size.height
            val centerY = h / 2f

            // Baseline guide line
            drawLine(
                color = tickColor.copy(alpha = 0.2f),
                start = Offset(startOffset, centerY),
                end = Offset(startOffset + stepWidth * totalSteps, centerY),
                strokeWidth = 1.dp.toPx()
            )

            // Draw ticks from 0 to 10
            for (i in 0..totalSteps) {
                val tickX = startOffset + (i * stepWidth)
                val isSelected = i == currentValue
                val isMajor = i % 5 == 0 || isSelected

                val tickHeight = when {
                    isSelected -> 38.dp.toPx()
                    isMajor -> 26.dp.toPx()
                    else -> 16.dp.toPx()
                }

                val strokeWidth = when {
                    isSelected -> 3.5.dp.toPx()
                    isMajor -> 2.dp.toPx()
                    else -> 1.2.dp.toPx()
                }

                val color = when {
                    isSelected -> activeColor
                    i <= currentValue -> activeColor.copy(alpha = 0.6f)
                    else -> tickColor.copy(alpha = 0.4f)
                }

                drawLine(
                    color = color,
                    start = Offset(tickX, centerY - tickHeight / 2f),
                    end = Offset(tickX, centerY + tickHeight / 2f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            }

            // Highlighting glowing cursor under active tick
            val selectedX = startOffset + (currentValue * stepWidth)
            drawCircle(
                color = activeColor,
                radius = 3.dp.toPx(),
                center = Offset(selectedX, centerY + 26.dp.toPx())
            )
        }
    }
}
