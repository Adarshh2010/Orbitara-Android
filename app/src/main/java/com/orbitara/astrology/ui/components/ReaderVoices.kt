package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ReviewTopic
import com.orbitara.astrology.data.SocialProof
import com.orbitara.astrology.data.VerifiedReview
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.home.today.TodayReading

/**
 * What readers said, on the pages where something is bought (Pro, question packs, the birth chart,
 * the 2027 and compatibility reports), two at most, each page its own. Only [SocialProof.verifiedReviews]:
 * real words from real readers who agreed to be shown, with how they agreed to be named. With
 * none recorded the quotes are simply absent and only the early readers' rating remains.
 *
 * Set like a page of the app, not a carousel of cards: each quote in the reading serif between
 * hairlines, the name small under it, then the rating once.
 */
@Composable
fun ReaderVoices(
    topic: ReviewTopic,
    modifier: Modifier = Modifier,
    limit: Int = 3,
    showRating: Boolean = true,
) {
    ReaderVoices(SocialProof.featured(topic, limit), modifier, showRating)
}

/** The same section for a given list: the screen passes the real reviews; a design render passes samples. */
@Composable
internal fun ReaderVoices(
    reviews: List<VerifiedReview>,
    modifier: Modifier = Modifier,
    showRating: Boolean = true,
) {
    if (reviews.isEmpty() && !showRating) return
    Column(modifier.fillMaxWidth()) {
        if (reviews.isNotEmpty()) {
            TodayHairline()
            reviews.forEach { review ->
                ReviewLine(review)
                TodayHairline()
            }
            Spacer(Modifier.height(14.dp))
        }
        if (showRating) EarlyReaderRating(modifier = Modifier.padding(top = 2.dp))
    }
}

/**
 * One quote at a time, compact, for the small action area of a report page: the page's two
 * readers take turns every eight seconds in the same space, so the dock never grows. Still
 * under reduce-motion. Nothing when none exist.
 */
@Composable
fun ReaderVoiceLine(topic: ReviewTopic, modifier: Modifier = Modifier) {
    val reviews = remember(topic) { SocialProof.featured(topic, 2) }
    if (reviews.isEmpty()) return
    val c = rememberTodayColors()
    val still = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(reviews.size, still) {
        if (still || reviews.size < 2) return@LaunchedEffect
        while (true) { kotlinx.coroutines.delay(8000); index = (index + 1) % reviews.size }
    }
    androidx.compose.animation.Crossfade(targetState = reviews[index], animationSpec = androidx.compose.animation.core.tween(600), label = "reader_voice", modifier = modifier.fillMaxWidth()) { review ->
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = "“${review.quote}”",
                style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 22.sp),
                color = c.ink,
                textAlign = TextAlign.Center,
                minLines = 3,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = byline(review),
                style = TodayCaption.copy(fontSize = 12.sp),
                color = c.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * "★ 4.9 · rated by Orbitarians", the private beta's own result, said quietly: one star, small,
 * at reduced strength under the readers' words, never a banner.
 */
@Composable
fun EarlyReaderRating(modifier: Modifier = Modifier, centered: Boolean = false) {
    val c = rememberTodayColors()
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = c.gold)) { append("★") }
            append("  ${SocialProof.EARLY_READER_RATING}  ·  rated by Orbitarians")
        },
        style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = "lnum"),
        color = c.inkMuted,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        maxLines = 1,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = 0.8f }
            .semantics { contentDescription = "Rated ${SocialProof.EARLY_READER_RATING} out of 5 by Orbitarians" },
    )
}

@Composable
private fun ReviewLine(review: VerifiedReview) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        if (review.ratingStars in 1..5) {
            Text(
                text = "★".repeat(review.ratingStars),
                style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 2.sp),
                color = c.gold,
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(text = "“${review.quote}”", style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 27.sp), color = c.ink)
        Spacer(Modifier.height(10.dp))
        Text(text = "— " + byline(review), style = TodayCaption.copy(fontSize = 13.sp), color = c.inkMuted)
    }
}

/** "Sana, 27 · United Kingdom": the name and description exactly as the reviewer agreed. */
private fun byline(review: VerifiedReview): String =
    listOf(review.author.trim(), review.about.trim()).filter { it.isNotEmpty() }.joinToString(", ")

