package com.orbitara.astrology.ui.compatibility

import com.orbitara.astrology.ui.premium.buyGlow
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.theme.ReadingTypography
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.match.MatchStory
import com.orbitara.astrology.theme.OrbitaraNoteFamily
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.theme.serifDisplayMedium
import com.orbitara.astrology.ui.components.FullBleedDialogBars
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/** Chapter numbers spelled out, the way a book sets them. */
internal val CHAPTER_WORDS = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")

/** The two signs, engraved, facing each other across an ampersand. */
@Composable
internal fun CouplePlates(story: MatchStory.Story) {
    val c = rememberTodayColors()
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        PlateWithName(story.userSign, story.you, Modifier.weight(1f))
        Text(
            "&",
            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontStyle = FontStyle.Italic, fontSize = 30.sp),
            color = c.gold,
            modifier = Modifier.padding(horizontal = 6.dp).padding(bottom = 22.dp),
        )
        PlateWithName(story.partnerSign, story.them, Modifier.weight(1f))
    }
}

@Composable
private fun PlateWithName(sign: String, name: String, modifier: Modifier) {
    val c = rememberTodayColors()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(150.dp).clipToBounds()) {
            EngravedSky(plate = SkyPlate.forSign(sign), placement = SkyPlacement.Vignette, intensity = 0.95f, grain = false)
        }
        Spacer(Modifier.height(4.dp))
        Text(name, style = OrbitaraRitual.copy(fontSize = 18.sp, fontStyle = FontStyle.Italic), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sign.uppercase(), style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.4.sp), color = c.inkMuted)
    }
}

/** Three short facts set like a colophon: label left, answer in serif right. */
@Composable
internal fun StoryFacts(rows: List<Pair<String, String>>) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth()) {
        TodayHairline()
        rows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = TodayCaption.copy(fontSize = 13.sp), color = c.inkMuted, modifier = Modifier.width(112.dp))
                Text(
                    value,
                    style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 18.sp, lineHeight = 23.sp),
                    color = c.ink,
                    modifier = Modifier.weight(1f),
                )
            }
            TodayHairline()
        }
    }
}

@Composable
internal fun PullQuote(text: String) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(28.dp).height(1.dp).background(c.gold))
        Spacer(Modifier.height(16.dp))
        Text(
            text,
            style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 31.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 340.dp),
        )
        Spacer(Modifier.height(16.dp))
        Box(Modifier.width(28.dp).height(1.dp).background(c.gold))
    }
}

@Composable
internal fun ScoreBlock(block: MatchStory.Block.Score) {
    val c = rememberTodayColors()
    val love = rememberLovePalette(c)
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(block.label, style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 21.sp), color = c.ink, modifier = Modifier.weight(1f))
            Text("${block.score}", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 21.sp), color = love.rose)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(love.track)) {
            Box(Modifier.fillMaxWidth(block.score.coerceIn(0, 100) / 100f).height(3.dp).clip(CircleShape).background(love.rose))
        }
        Spacer(Modifier.height(12.dp))
        Text(block.text, style = TextStyle(fontFamily = OrbitaraNoteFamily, fontSize = 18.sp, lineHeight = 30.sp), color = c.ink)
    }
}

/**
 * The part of the story the free pages keep folded, set as the last page of a book: an
 * engraving, the remaining chapters as single strong lines, a few lines of the next chapter
 * stopping mid-sentence, and one quiet button. Every line names a chapter the paid report
 * really has.
 */
@Composable
internal fun RestOfStoryCard(
    eyebrow: String,
    headline: String,
    lines: List<String>,
    cta: String,
    note: String?,
    onUnlock: () -> Unit,
    plate: SkyPlate = SkyPlate.CYGNUS,
    excerptLabel: String? = null,
    excerpt: String? = null,
    details: List<String> = emptyList(),
) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(120.dp).clipToBounds()) {
            EngravedSky(plate = plate, placement = SkyPlacement.Vignette, intensity = 0.7f, grain = false)
        }
        Spacer(Modifier.height(6.dp))
        TodayEyebrow(eyebrow)
        Spacer(Modifier.height(10.dp))
        Text(
            headline,
            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 35.sp, letterSpacing = (-0.3).sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 360.dp),
        )
        Spacer(Modifier.height(22.dp))
        TodayHairline()
        lines.forEachIndexed { index, line ->
            Row(Modifier.fillMaxWidth().pressable(onClick = onUnlock).padding(vertical = 20.dp), verticalAlignment = Alignment.Top) {
                Text((index + 1).toString().padStart(2, '0'), style = TodayCaption.copy(fontSize = 12.sp), color = c.gold,
                    modifier = Modifier.width(32.dp).padding(top = 6.dp))
                Column(Modifier.weight(1f)) {
                    Text(line, style = ReadingTypography.forText(line, ReadingTypography.Heading.copy(fontSize = 24.sp, lineHeight = 30.sp)), color = c.ink)
                    details.getOrNull(index)?.let { detail ->
                        Spacer(Modifier.height(7.dp))
                        Text(detail, style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 21.sp), color = c.inkSecondary)
                    }
                }
                Icon(OrbitaraIcons.Lock, "Included in the full report", Modifier.padding(start = 12.dp, top = 7.dp).size(14.dp), tint = c.gold)
            }
            TodayHairline()
        }
        if (excerpt != null) {
            Spacer(Modifier.height(24.dp))
            if (excerptLabel != null) {
                Text(
                    excerptLabel,
                    style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.4.sp),
                    color = c.inkMuted,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
            // The excerpt stops mid-sentence, the way a book's sample page does. No fade.
            Text(
                excerpt,
                style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 26.sp),
                color = c.ink,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .buyGlow(CircleShape)
                .clip(CircleShape)
                .background(c.primaryFill)
                .pressable(onClick = onUnlock),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                cta,
                style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                color = c.primaryInk,
            )
        }
        if (note != null) {
            Spacer(Modifier.height(10.dp))
            Text(note, style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** The compatibility report's folded chapters: what each hides, what each loves, how long they last. */
@Composable
internal fun FoldedReportCard(
    you: String,
    them: String,
    cta: String,
    note: String?,
    onUnlock: () -> Unit,
    teaser: Boolean = false,
    firstChapter: Int = 1,
) {
    RestOfStoryCard(
        eyebrow = "Inside your full report",
        headline = "Written only for ${if (you == "You") "you" else you} and $them",
        lines = listOf(
            "The private patterns and intimacy in your love",
            "What draws $them to you",
            "What draws you to $them",
            "The way you grow together",
        ),
        details = listOf(
            "Chemistry, desire and closeness: what makes each of you feel wanted, and the pace you each need to trust",
            "The qualities your chart brings into this connection",
            "Where their way of loving meets what matters to you",
            "Your shared strengths, recurring tensions and ways to care for the bond",
        ),
        cta = cta,
        note = note,
        onUnlock = onUnlock,
        excerptLabel = if (!teaser) null
            else if (firstChapter > 1) "From chapter ${CHAPTER_WORDS.getOrElse(firstChapter - 1) { "$firstChapter" }}"
            else "From your report",
        excerpt = if (!teaser) null
            else "A connection has more than one rhythm. Your full report brings the two charts together to explore attraction, communication, independence and the choices that help a relationship grow.",
    )
}

/** A free reading entry, featured before the score breakdown and paid chapters. */
@Composable
internal fun ReadMoreRow(
    minutes: Int,
    title: String = "Read more about your match",
    description: String? = null,
    featured: Boolean = false,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth().then(if (featured) Modifier.background(c.gold.copy(alpha = .05f)) else Modifier)) {
        TodayHairline()
        Column(Modifier.fillMaxWidth().pressable(scaleTo = 0.99f, onClick = onClick)
            .padding(horizontal = if (featured) 18.dp else 0.dp, vertical = 20.dp)) {
            if (featured) {
                TodayEyebrow("Your story together")
                Spacer(Modifier.height(10.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = ReadingTypography.Heading.copy(fontSize = if (featured) 24.sp else 21.sp, lineHeight = if (featured) 30.sp else 26.sp), color = c.ink, modifier = Modifier.weight(1f))
                Icon(OrbitaraIcons.ChevronRight, null, Modifier.padding(start = 12.dp).size(18.dp), tint = c.gold)
            }
            if (description != null) {
                Spacer(Modifier.height(10.dp))
                Text(description, style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 21.sp), color = c.inkSecondary)
            }
            Spacer(Modifier.height(8.dp))
            Text("$minutes min read", style = TodayCaption, color = c.gold)
        }
        TodayHairline()
    }
}
