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
import com.orbitara.astrology.theme.serifHeadline
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.delay

/**
 * One labelled part of a reading.
 *
 * @param label "Past", "Present", "Future", "Together", or null for unlabelled prose.
 * @param title Optional heading shown under the label, such as the card's name.
 */
data class ReadingSection(val label: String?, val body: String, val title: String? = null)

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

    data class Hit(val label: String, val start: Int, val bodyStart: Int)
    val hits = mutableListOf<Hit>()
    for (label in labels) {
        val regex = Regex("""(?m)^(?:\*\*)?$label(?:\*\*)?(?:\s*:\s*|\s*-\s*|\s*—\s*)""", RegexOption.IGNORE_CASE)
        val match = regex.find(text)
        if (match != null) {
            hits.add(Hit(label, match.range.first, match.range.last + 1))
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
 */
@Composable
fun TarotReadingBody(
    reading: String,
    modifier: Modifier = Modifier,
) {
    val sections = remember(reading) { parseReadingSections(reading) }
    TarotReadingSections(sections = sections, modifier = modifier)
}

/**
 * Already-structured reading sections: label, optional title, body. Used directly by the
 * three-card spread, which knows each card's position and does not need to parse text.
 */
@Composable
fun TarotReadingSections(
    sections: List<ReadingSection>,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    var visibleCount by remember(sections) {
        mutableIntStateOf(if (motion.reduceMotion) sections.size else 0)
    }

    LaunchedEffect(sections) {
        if (motion.reduceMotion) {
            visibleCount = sections.size
            return@LaunchedEffect
        }
        // Calm staggered reveal, one section at a time.
        for (i in 1..sections.size) {
            visibleCount = i
            delay(120)
        }
        visibleCount = sections.size
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        sections.forEachIndexed { index, section ->
            AnimatedVisibility(
                visible = index < visibleCount,
                enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 8 },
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
                                color = c.gold,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.4.sp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(0.8.dp)
                                    .background(c.hairline),
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    if (section.title != null) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.serifHeadline,
                            color = c.ink,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = section.body,
                        style = TodayBody,
                        // The synthesis is the conclusion, so it carries the primary weight while
                        // the positions that lead to it sit one step back.
                        color = if (section.label == "Together") c.ink else c.inkSecondary,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = visibleCount >= sections.size && sections.isNotEmpty(),
            enter = fadeIn(tween(500)),
        ) {
            Text(
                // A plain statement of method. The draw is random; the text for each card is
                // written in advance from its traditional meaning, not generated for this user.
                text = "Cards are drawn at random from a full 78-card deck. " +
                    "Each reading is based on the card\u2019s traditional meaning.",
                style = TodayCaption,
                color = c.inkMuted,
            )
        }
    }
}
