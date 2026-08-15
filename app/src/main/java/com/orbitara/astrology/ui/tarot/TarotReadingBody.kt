package com.orbitara.astrology.ui.tarot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import kotlinx.coroutines.delay

/**
 * One labelled part of a reading.
 *
 * @param label "Past", "Present", "Future", "Together", or null for unlabelled prose.
 */
data class ReadingSection(val label: String?, val body: String)

/**
 * Split a reading into its labelled sections.
 *
 * The prompt in `CosmicOracleManager.generateTarotReading` asks for exactly `Past:`, `Present:`,
 * `Future:` and `Together:` labels on a three-card spread, so this parses those and nothing else.
 * Anything it cannot place — a single-card reading, or a model that ignored the format — comes
 * back as one unlabelled section and renders as plain prose.
 *
 * Deliberately tolerant rather than strict. A parser that dropped text it did not recognise would
 * silently truncate a reading the user paid for, which is a far worse failure than losing the
 * section headings. Every input therefore produces output containing all of its text.
 */
fun parseReadingSections(raw: String): List<ReadingSection> {
    val labels = listOf("Past", "Present", "Future", "Together")
    val text = raw.trim()
    if (text.isEmpty()) return emptyList()

    // Locate each label that appears at the start of a line, in order.
    data class Hit(val label: String, val start: Int, val bodyStart: Int)
    val hits = mutableListOf<Hit>()
    for (label in labels) {
        // Matched with the colon so the word "present" inside a sentence is not a heading.
        val marker = "$label:"
        var index = text.indexOf(marker, ignoreCase = true)
        while (index >= 0) {
            val atLineStart = index == 0 || text[index - 1] == '\n'
            if (atLineStart) {
                hits.add(Hit(label, index, index + marker.length))
                break
            }
            index = text.indexOf(marker, index + 1, ignoreCase = true)
        }
    }

    if (hits.isEmpty()) return listOf(ReadingSection(null, text))

    hits.sortBy { it.start }

    val sections = mutableListOf<ReadingSection>()

    // Any prose before the first heading is kept rather than discarded.
    val preamble = text.substring(0, hits.first().start).trim()
    if (preamble.isNotEmpty()) sections.add(ReadingSection(null, preamble))

    hits.forEachIndexed { i, hit ->
        val end = if (i + 1 < hits.size) hits[i + 1].start else text.length
        val body = text.substring(hit.bodyStart, end).trim()
        if (body.isNotEmpty()) sections.add(ReadingSection(hit.label, body))
    }

    return sections
}

/**
 * A tarot reading, rendered as structured sections rather than one block of text.
 *
 * ## Why this exists
 *
 * The reading was previously piped straight into a single `TypewriterText` over the whole string.
 * With a three-card spread that produced a wall of prose in which "Past:", "Present:" and
 * "Future:" appeared as inline words — the structure the prompt had asked for was present in the
 * text and invisible on screen. The reader had to find the boundaries themselves, mid-animation.
 *
 * Sections make the spread legible as a spread: three positions and a synthesis, each with its
 * own heading, so the reading can be scanned as well as read. That matters most for the
 * "Together" section, which is the part that makes three cards a reading rather than three
 * definitions, and which was previously the least visible thing on the screen.
 *
 * ## The reveal
 *
 * Sections appear in sequence, one every 220 ms, each sliding a short distance up as it fades in.
 * This replaces the character-by-character typewriter over the full text, for two reasons. A
 * typewriter over several hundred words takes long enough that users scroll away and, on this
 * screen, that used to leave the reading half-drawn. And a per-section reveal reads as a reader
 * turning over one position at a time, which is what is actually happening, whereas a typewriter
 * reads as a machine printing.
 *
 * The stagger is short on purpose. It is pacing, not suspense — the prompt no longer manufactures
 * suspense in the text and the animation should not reintroduce it.
 */
@Composable
fun TarotReadingBody(
    reading: String,
    modifier: Modifier = Modifier,
) {
    val sections = remember(reading) { parseReadingSections(reading) }
    var visibleCount by remember(reading) { mutableIntStateOf(0) }

    LaunchedEffect(reading) {
        visibleCount = 0
        repeat(sections.size) {
            visibleCount = it + 1
            delay(220)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        sections.forEachIndexed { index, section ->
            AnimatedVisibility(
                visible = index < visibleCount,
                enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 6 },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (section.label != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            Text(
                                text = section.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentGold,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.4.sp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(AccentGold.copy(alpha = 0.18f)),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = section.body,
                        style = MaterialTheme.typography.bodyLarge,
                        // The synthesis is the conclusion, so it carries the primary weight while
                        // the three positions that lead to it sit one step back. Hierarchy doing
                        // the job a heading alone cannot.
                        color = if (section.label == "Together") LabelPrimary else LabelSecondary,
                        lineHeight = 26.sp,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = visibleCount >= sections.size && sections.isNotEmpty(),
            enter = fadeIn(tween(500)),
        ) {
            Text(
                // The disclosure the EU AI Act asks for, placed where it is actually read, and
                // worded as a statement of method rather than a warning. The cards and their
                // traditional meanings are a fixed deck; the reading over them is generated.
                text = "Cards drawn at random from a full 78-card deck. " +
                    "The reading is generated from those cards and your chart.",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                lineHeight = 16.sp,
            )
        }
    }
}
