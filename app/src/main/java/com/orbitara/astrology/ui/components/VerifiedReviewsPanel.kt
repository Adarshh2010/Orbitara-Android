package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ReviewSource
import com.orbitara.astrology.data.SocialProof
import com.orbitara.astrology.data.VerifiedReview
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraEyebrow

/**
 * Real reviews, or nothing at all.
 *
 * ### The one design rule here
 *
 * **There is no empty state and no placeholder.** When [SocialProof.verifiedReviews] is empty this
 * composable emits nothing — not a skeleton, not a "be the first to review" prompt, not sample data.
 *
 * That is the whole point of the component. The five fabricated testimonials this replaces existed
 * because a screen had a testimonial-shaped hole in it and no real reviews to fill it, so someone
 * wrote some. Any placeholder recreates that pressure. A surface that simply disappears until there
 * is something true to put in it cannot be filled with an invention.
 *
 * ### Star ratings are read from the review
 *
 * The deleted component drew five filled stars above every quote regardless of what the reviewer
 * actually gave. Here the count comes from [VerifiedReview.ratingStars] and unfilled stars are drawn
 * as outlines, so a genuine four-star review displays as four. Hardcoding five over a four-star quote
 * is its own misrepresentation, independent of whether the quote is real.
 *
 * ### Attribution is not optional
 *
 * Every card names the source. A Google Play review is labelled as one, which is both the honest
 * disclosure and the thing that makes the quote checkable — a reader can open the listing and find
 * it. Unverifiable praise is worth less than verifiable praise, which is the argument for doing this
 * properly rather than the obstacle to it.
 */
@Composable
fun VerifiedReviewsPanel(
    modifier: Modifier = Modifier,
    limit: Int = 3,
) {
    // No `else`. Nothing to show means nothing is shown.
    if (!SocialProof.hasVerifiedReviews) return

    val reviews = SocialProof.featured(limit)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            // "REAL STORIES" was the old heading, over invented ones. This says where they are
            // from, which is a claim the entries can actually support.
            text = "FROM THE PLAY STORE",
            style = OrbitaraEyebrow,
            color = LabelSecondary,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            reviews.forEach { review ->
                ReviewCard(review = review)
            }
        }
    }
}

@Composable
private fun ReviewCard(review: VerifiedReview) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 12.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "${review.ratingStars} star review from " +
                        "${review.author}: ${review.quote}"
                },
        ) {
            StarRow(filled = review.ratingStars)

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "\u201C${review.quote}\u201D",
                style = MaterialTheme.typography.bodySmall,
                color = LabelPrimary,
                fontStyle = FontStyle.Italic,
                lineHeight = 19.sp,
            )

            Spacer(modifier = Modifier.height(9.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(AccentIvory.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        // First character of the display name the reviewer chose. Not a
                        // stand-in for a name we invented — there is a real name behind it.
                        text = review.author.trim().take(1).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentIvory,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = review.author,
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentIvory,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = review.sourceLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 10.sp,
                )
            }
        }
    }
}

/**
 * Filled stars up to [filled], outlines for the rest.
 *
 * Always draws five positions so the row reads as a rating out of five rather than as a variable
 * number of stars, which is what makes a four-star review legible *as* four rather than looking like
 * a rendering error.
 */
@Composable
private fun StarRow(filled: Int) {
    val safeFilled = filled.coerceIn(0, 5)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(5) { index ->
            Icon(
                imageVector = if (index < safeFilled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = null,
                tint = if (index < safeFilled) AccentGold else LabelTertiary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

/**
 * How the review is attributed on screen.
 *
 * Always names the source and the date. A Play review labelled as one is checkable — a reader can
 * open the listing and find it — and that checkability is the entire reason a real review is worth
 * more than an invented one.
 */
private fun VerifiedReview.sourceLabel(): String = when (source) {
    ReviewSource.GOOGLE_PLAY -> "Google Play \u00B7 $publishedOn"
    ReviewSource.IN_APP_WITH_CONSENT -> "Orbitara user \u00B7 $publishedOn"
    // Says "shared with permission" rather than naming the channel it arrived on. Accurate, and it
    // does not expose that a named individual messaged the developer privately — which is the
    // reviewer's business, not the reader's.
    ReviewSource.DIRECT_WITH_CONSENT -> "Verified user \u00B7 shared with permission"
}
