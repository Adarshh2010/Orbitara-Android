package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
 * What readers said, on the pages where something is bought (Pro, question packs, the 2027 and
 * compatibility reports; never the birth chart report). Only [SocialProof.verifiedReviews]:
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
            RealByHeart()
            Spacer(Modifier.height(10.dp))
        }
        if (showRating) EarlyReaderRating()
    }
}

/** One quote, compact: for the small action area of a report page. Nothing when none exist. */
@Composable
fun ReaderVoiceLine(topic: ReviewTopic, modifier: Modifier = Modifier) {
    val review = SocialProof.featured(topic, 1).firstOrNull() ?: return
    val c = rememberTodayColors()
    Column(modifier.fillMaxWidth()) {
        Text(
            text = "“${review.quote}”",
            style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 22.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            maxLines = 3,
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

/** "★★★★★ 4.9 · rated by Orbitarians", the private beta's own result. */
@Composable
fun EarlyReaderRating(modifier: Modifier = Modifier, centered: Boolean = false) {
    val c = rememberTodayColors()
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = c.gold, fontStyle = FontStyle.Normal, letterSpacing = 2.sp, fontSize = 13.sp)) { append("★★★★★") }
            append("   ${SocialProof.EARLY_READER_RATING} · rated by Orbitarians")
        },
        // Lining figures: the serif's old-style "4.9" sits small and low beside the stars.
        style = OrbitaraRitual.copy(fontSize = 17.sp, lineHeight = 22.sp, fontFeatureSettings = "lnum"),
        color = c.inkSecondary,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        maxLines = 1,
        modifier = modifier
            .fillMaxWidth()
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
        Text(text = "“${review.quote}”", style = TodayReading, color = c.ink)
        Spacer(Modifier.height(8.dp))
        Text(text = byline(review), style = TodayCaption, color = c.inkMuted)
    }
}

/** "Sana, 27 · United Kingdom": the name and description exactly as the reviewer agreed. */
private fun byline(review: VerifiedReview): String =
    listOf(review.author.trim(), review.about.trim()).filter { it.isNotEmpty() }.joinToString(", ")

/** The owner's line under real reviews: "Real, by heart", with a drawn heart, never an emoji. */
@Composable
private fun RealByHeart() {
    val c = rememberTodayColors()
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.material3.Icon(
            OrbitaraIcons.Heart,
            contentDescription = null,
            tint = c.gold,
            modifier = Modifier.padding(end = 8.dp).then(Modifier.height(14.dp)),
        )
        Text(
            text = "Not the made-up reviews other apps show. Real, by heart.",
            style = TodayCaption,
            color = c.inkSecondary,
        )
    }
}
