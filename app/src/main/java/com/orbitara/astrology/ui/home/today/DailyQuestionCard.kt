package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.RecommendedQuestions
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.pressable

/**
 * Today's featured question, a shelf of ready questions from other parts of life, and a way to
 * ask anything else.
 *
 * The featured question carries the card; the shelf underneath is for the user who already
 * knows what they want to ask about (love, work, pressure...) and should reach it in one tap.
 * Every tap goes straight to the astrologer with the question filled in.
 *
 * [onAsk] receives the question text, or "" for the open-ended row.
 */
@Composable
fun DailyQuestionCard(
    questions: List<RecommendedQuestions.QuestionCard>,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val featured = questions.firstOrNull()
    val more = questions.drop(1)

    TodayCard(modifier = modifier) {
        TodayEyebrow("A question for today")
        Spacer(Modifier.height(14.dp))

        if (featured != null) {
            Text(
                text = "“${featured.question}”",
                style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 31.sp),
                color = c.ink,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = featured.category.displayName,
                style = TodayCaption.copy(fontWeight = FontWeight.Medium),
                color = c.inkMuted,
            )
            Spacer(Modifier.height(20.dp))
            TodayPrimaryPill(text = "Ask this", onClick = { onAsk(featured.question) })
        }

        if (more.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = "More to ask",
                style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = c.ink,
            )
            Spacer(Modifier.height(12.dp))
            // The shelf bleeds to the card's edges so tiles scroll under them rather than
            // being cut off at the padding, and the first tile still lines up with the text.
            Row(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val bleed = CardInset.roundToPx()
                        val placeable = measurable.measure(
                            constraints.copy(maxWidth = constraints.maxWidth + bleed * 2)
                        )
                        layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed, 0) }
                    }
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = CardInset),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                more.forEach { card ->
                    QuestionTile(card = card, onClick = { onAsk(card.question) })
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        TodayHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(role = Role.Button, onClick = { onAsk("") })
                .padding(top = 16.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Or ask about anything on your mind",
                style = TodayBody.copy(fontSize = 15.sp),
                color = c.inkSecondary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = c.gold,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Matches TodayCard's default content padding. */
private val CardInset = 22.dp

/** One ready question: its area of life on top, the question below, the whole tile tappable. */
@Composable
private fun QuestionTile(
    card: RecommendedQuestions.QuestionCard,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .width(196.dp)
            .height(132.dp)
            .clip(shape)
            .border(0.8.dp, c.hairline.copy(alpha = if (c.isDark) 0.55f else 1f), shape)
            .pressable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Ask: ${card.question}" }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = card.category.displayName.uppercase(),
            style = TodayCaption.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp),
            color = c.gold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = card.question,
            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 21.sp),
            color = c.ink,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Ask",
                style = TodayCaption.copy(fontWeight = FontWeight.SemiBold),
                color = c.inkSecondary,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = c.inkSecondary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}
