package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CosmicOracleManager.DailyHoroscopeResult
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIndigo
import com.orbitara.astrology.theme.AccentMint
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.SystemBlack
import com.orbitara.astrology.utils.ReadingTeaser
import com.orbitara.astrology.ui.components.glassmorphicBackground
import com.orbitara.astrology.ui.components.AnimatedCosmicAura
import kotlinx.coroutines.delay

/**
 * One titled part of a reading.
 *
 * [label] is short and plain on purpose — "Why this is happening", not "Astrological Context".
 * The whole point of splitting the reading up is that a reader can skim the labels and know
 * where to look, and a label they have to decode defeats that.
 */
data class ReadingSection(
    val label: String,
    val body: String,
    val accent: Color,
)

/**
 * The three parts the server writes, in reading order, skipping any it did not send.
 *
 * `text` is always present and is a complete short reading on its own, so a response carrying
 * only that renders as a single card rather than as one card and two empty boxes.
 */
fun readingSections(result: DailyHoroscopeResult): List<ReadingSection> = listOfNotNull(
    ReadingSection("Today", result.text, AccentBlue).takeIf { result.text.isNotBlank() },
    ReadingSection("Why", result.why, AccentGold).takeIf { result.why.isNotBlank() },
    ReadingSection("Do this today", result.todo, AccentMint).takeIf { result.todo.isNotBlank() },
    // Horoscope metadata — mood, focus, lucky color/number. Shown as a compact summary
    // so the daily reading feels complete rather than just 2-3 cards.
    buildHoroscopeMeta(result)?.let { ReadingSection("Today's energy", it, AccentIndigo) },
)

/**
 * Compact one-line summary of mood, focus, color, and number when the server provides them.
 * Returns null if none are available, so the card is simply omitted.
 */
private fun buildHoroscopeMeta(result: DailyHoroscopeResult): String? {
    val parts = mutableListOf<String>()
    if (result.mood.isNotBlank()) parts += "Mood: ${result.mood}"
    if (result.focus.isNotBlank()) parts += "Focus: ${result.focus}"
    if (result.luckyColor.isNotBlank()) parts += "Colour: ${result.luckyColor}"
    if (result.luckyNumber > 0) parts += "Number: ${result.luckyNumber}"
    return parts.joinToString(" · ").takeIf { it.isNotBlank() }
}

/**
 * The daily reading as two or three cards instead of one block of prose.
 *
 * WHY CARDS
 *
 * The reading used to render as a single `Text`. Even at three sentences that is a wall on a
 * phone, and readers skip walls — which made the length of the reading irrelevant, because none
 * of it was being read. Separating the parts gives each one a title the reader can skim, an
 * accent colour that tells them at a glance which is the action item, and enough whitespace that
 * the eye has somewhere to rest.
 *
 * It also fixes the paywall. Cutting prose at a character offset produced a free half that ended
 * mid-thought; cutting at a card boundary means the free reader gets whole, finished ideas and
 * can see precisely how many cards are behind the lock. See [ReadingTeaser].
 *
 * The withheld text is never passed to this composable's children. Only a count and a length
 * reach [LockedTextPlaceholder], so there is no string in the semantics tree for a screen reader
 * to read out and nothing on screen for OCR to recover — the same rule the previous
 * implementation arrived at the hard way, kept.
 */
@Composable
fun DailyReadingCards(
    result: DailyHoroscopeResult,
    isPremium: Boolean,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sections = remember(result) { readingSections(result) }
    if (sections.isEmpty()) return

    val split = remember(sections, isPremium) {
        if (isPremium) {
            ReadingTeaser.Split(sections, lockedCount = 0, lockedCharacters = 0)
        } else {
            // Free users: show only first 2-3 lines of the first card, lock everything else.
            // This makes the paywall clearly visible and motivates Pro upgrade.
            val firstSection = sections.first()
            val text = firstSection.body
            // Show roughly 2-3 lines (about 120 characters, cut at sentence boundary)
            val cutPoint = text.indexOf('.', 80).let { if (it > 0) it + 1 else minOf(120, text.length) }
            val visibleText = text.substring(0, cutPoint).trim()
            val lockedChars = sections.sumOf { it.body.length } - visibleText.length
            ReadingTeaser.Split(
                visible = listOf(firstSection.copy(body = visibleText)),
                lockedCount = sections.size,
                lockedCharacters = lockedChars
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        split.visible.forEachIndexed { index, section ->
            ReadingCard(section = section, appearDelayMs = 90L * index)
        }

        if (split.lockedCount > 0) {
            LockedReadingCard(
                lockedCharacters = split.lockedCharacters,
                lockedCount = split.lockedCount,
                appearDelayMs = 90L * split.visible.size,
                onUnlock = onUnlock,
            )
        }
    }
}

@Composable
private fun ReadingCard(section: ReadingSection, appearDelayMs: Long) {
    // Staggered spring entrance. Cards arriving together read as a page load; arriving one after
    // another reads as a reading being laid out, which is the same reason the chat paces its
    // bubbles. Cheap: one Animatable per card, and they are two or three.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(section.label) {
        delay(appearDelayMs)
        entrance.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entrance.value.coerceIn(0f, 1f)
                translationY = (1f - entrance.value) * 18f
                scaleX = 0.97f + 0.03f * entrance.value
                scaleY = 0.97f + 0.03f * entrance.value
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
            .glassmorphicBackground(
                tint = section.accent.copy(alpha = 0.07f),
                grainAlpha = 0.02f
            )
            .border(
                width = 1.dp,
                color = section.accent.copy(alpha = 0.22f),
                shape = RoundedCornerShape(CosmicRadius.Large.dp),
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(section.accent),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = section.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = section.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    // Wide tracking on a very short uppercase label reads as a section marker
                    // rather than as shouting, and separates it from the body beneath.
                    letterSpacing = 1.4.sp,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = section.body,
                style = MaterialTheme.typography.bodyLarge,
                color = LabelPrimary,
                fontSize = 16.sp,
                // 26sp against a 16sp body. Generous leading is what makes a short reading feel
                // unhurried instead of cramped, and it is the cheapest readability win there is.
                lineHeight = 26.sp,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun LockedReadingCard(
    lockedCharacters: Int,
    lockedCount: Int,
    appearDelayMs: Long,
    onUnlock: () -> Unit,
) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(lockedCharacters) {
        delay(appearDelayMs)
        entrance.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
    }

    val label = "Unlock Pro to see your full daily reading."

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entrance.value.coerceIn(0f, 1f)
                translationY = (1f - entrance.value) * 18f
            }
            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
            .border(
                width = 1.dp,
                color = AccentGold.copy(alpha = 0.22f),
                shape = RoundedCornerShape(CosmicRadius.Large.dp),
            )
    ) {
        // Magical aura trapped behind the lock
        AnimatedCosmicAura(
            modifier = Modifier.matchParentSize(),
            color1 = AccentGold.copy(alpha = 0.1f),
            color2 = AccentBlue.copy(alpha = 0.05f)
        )
        
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Sized from the withheld length, never from the withheld text. The reader sees how
            // much is behind the lock without the string ever reaching the UI.
            LockedTextPlaceholder(
                lines = lockedLineCountFor(lockedCharacters),
                lineHeight = 15.dp,
                label = "$label Unlock with Orbitara Pro to read it.",
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onUnlock,
                colors = ButtonDefaults.buttonColors(containerColor = AccentGold),
                shape = RoundedCornerShape(CosmicRadius.Medium.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = SystemBlack,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Read the full reading",
                    color = SystemBlack,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}
