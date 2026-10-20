package com.orbitara.astrology.ui.compatibility

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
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
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors

internal val ROMAN = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII")

/** The two signs, engraved, facing each other across an ampersand. */
@Composable
internal fun CouplePlates(story: MatchStory.Story) {
    val c = rememberTodayColors()
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        PlateWithName(story.userSign, story.you, Modifier.weight(1f))
        Text(
            "&",
            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontStyle = FontStyle.Italic, fontSize = 34.sp),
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
        Text(name, style = OrbitaraRitual.copy(fontSize = 18.sp, fontStyle = FontStyle.Normal), color = c.ink, maxLines = 1)
        Text(sign.uppercase(), style = TodayCaption.copy(fontSize = 11.sp, letterSpacing = 1.4.sp), color = c.inkMuted)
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
                    style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 17.sp, lineHeight = 22.sp),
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
            style = OrbitaraRitual.copy(fontSize = 23.sp, lineHeight = 30.sp),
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
        Text(block.text, style = TextStyle(fontFamily = OrbitaraNoteFamily, fontSize = 17.sp, lineHeight = 28.sp), color = c.ink)
    }
}

/**
 * The part of the story the free pages keep folded, set as the last page of a book: an
 * engraving, the remaining chapters as a contents list that carries on from the free ones
 * ([firstChapter] is the numeral the list starts at), a few lines of the next chapter fading
 * out, and one quiet button. Every entry names a chapter the full report really has.
 */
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
    val c = rememberTodayColors()
    val canvas = OrbitaraTheme.colors.canvas
    val serif = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 21.sp, lineHeight = 26.sp)
    val chapters = listOf(
        "Dark secrets" to "What $them keeps hidden in love, and the thing you hide too.",
        "What $them loves" to "The part of you $them adores and rarely says out loud.",
        "What you love" to "Why you chose $them, in words you haven't found yet.",
        "How long you last" to "What keeps you two together for years, and what could wear you down.",
    )
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(120.dp).clipToBounds()) {
            EngravedSky(plate = SkyPlate.CYGNUS, placement = SkyPlacement.Vignette, intensity = 0.7f, grain = false)
        }
        Spacer(Modifier.height(6.dp))
        TodayEyebrow("The rest of your story")
        Spacer(Modifier.height(10.dp))
        Text(
            "Written only for ${if (you == "You") "you" else you} and $them",
            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 28.sp, lineHeight = 33.sp, letterSpacing = (-0.3).sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 360.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "From both full charts, planet by planet.",
            style = OrbitaraRitual.copy(fontSize = 17.sp, lineHeight = 23.sp),
            color = c.inkSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        TodayHairline()
        chapters.forEachIndexed { i, (title, line) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
                Text(
                    ROMAN.getOrElse(firstChapter - 1 + i) { "${firstChapter + i}" },
                    style = OrbitaraRitual.copy(fontSize = 17.sp, lineHeight = 26.sp),
                    color = c.gold,
                    modifier = Modifier.width(44.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(title, style = serif, color = c.ink)
                    Spacer(Modifier.height(3.dp))
                    Text(line, style = TextStyle(fontFamily = OrbitaraNoteFamily, fontSize = 15.sp, lineHeight = 22.sp), color = c.inkSecondary)
                }
            }
            TodayHairline()
        }
        if (teaser) {
            Spacer(Modifier.height(24.dp))
            Text(
                "From chapter ${ROMAN.getOrElse(firstChapter - 1) { "$firstChapter" }}",
                style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.4.sp),
                color = c.inkMuted,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth()) {
                Text(
                    "$them has a way of loving you that you have only half noticed. It shows up in the small " +
                        "things first: the way $them waits for you to speak, the thing $them always remembers, " +
                        "the moment every evening when",
                    style = OrbitaraRitual.copy(fontSize = 19.sp, lineHeight = 27.sp),
                    color = c.ink,
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .background(Brush.verticalGradient(0f to canvas.copy(alpha = 0f), 0.35f to canvas.copy(alpha = 0.15f), 1f to canvas)),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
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

/** The quiet row under the report card that opens the long read. */
@Composable
internal fun ReadMoreRow(minutes: Int, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth()) {
        TodayHairline()
        Row(
            Modifier.fillMaxWidth().pressable(scaleTo = 0.99f, onClick = onClick).padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Read more about your match", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 21.sp, lineHeight = 26.sp), color = c.ink)
                Spacer(Modifier.height(3.dp))
                Text("How you each love, your chemistry, and what to do when it gets hard · $minutes min", style = TodayCaption, color = c.inkMuted)
            }
            Spacer(Modifier.width(12.dp))
            Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.gold, modifier = Modifier.size(18.dp))
        }
        TodayHairline()
    }
}
