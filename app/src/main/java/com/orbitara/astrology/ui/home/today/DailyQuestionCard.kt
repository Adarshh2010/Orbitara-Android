package com.orbitara.astrology.ui.home.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.RecommendedQuestions
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.LocalMotionPreferences

/**
 * One question worth asking today, and a way to ask anything else.
 *
 * A single question rather than a grid of six: a grid asks the user to choose, a single well-
 * written question asks them to reflect — and the second is what makes someone tap. "Another"
 * cycles through today's set without leaving the card.
 *
 * [onAsk] receives the question text, or "" for the open-ended "ask anything" row.
 */
@Composable
fun DailyQuestionCard(
    questions: List<RecommendedQuestions.QuestionCard>,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    var index by rememberSaveable { mutableIntStateOf(0) }
    val current = questions.getOrNull(if (questions.isEmpty()) 0 else index % questions.size)

    TodayCard(modifier = modifier) {
        TodayEyebrow("A question for today")
        Spacer(Modifier.height(14.dp))

        if (current != null) {
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    if (motion.reduceMotion) {
                        fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                    } else {
                        (fadeIn(tween(320, delayMillis = 90)) + slideInVertically(tween(420)) { it / 6 }) togetherWith
                            (fadeOut(tween(160)) + slideOutVertically(tween(260)) { -it / 8 })
                    }
                },
                label = "daily_question",
            ) { card ->
                androidx.compose.foundation.layout.Column {
                    Text(
                        text = "“${card.question}”",
                        style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 31.sp),
                        color = c.ink,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = card.category.displayName,
                        style = TodayCaption.copy(fontWeight = FontWeight.Medium),
                        color = c.inkMuted,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TodayPrimaryPill(text = "Ask this", onClick = { onAsk(current.question) })
                if (questions.size > 1) {
                    Spacer(Modifier.width(10.dp))
                    TodaySecondaryPill(text = "Another", onClick = { index += 1 })
                }
            }
            Spacer(Modifier.height(20.dp))
            TodayHairline()
        }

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
