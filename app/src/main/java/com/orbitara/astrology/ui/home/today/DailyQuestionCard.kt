package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.RecommendedQuestions
import com.orbitara.astrology.data.RecommendedQuestions.InsightCategory
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import androidx.compose.ui.text.TextStyle
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * Ask about today: the day's question, two more, and a way to ask your own.
 *
 * Three questions, the same all day. A shuffling wall of topics and lines read as a menu
 * anyone gets; three chosen for this reader's focus, gender and age read as picked for
 * them. The rest of the questions live behind Ask's ideas button.
 *
 * Set like the contents page of a printed almanac, not a menu: a serif title, the day's
 * question large in italic, the other two as serif lines between hairlines.
 */
@Composable
fun DailyQuestionCard(
    questions: List<RecommendedQuestions.QuestionCard>,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val featured = questions.firstOrNull()
    val more = questions.drop(1).distinctBy { it.category }.filter { it.category != featured?.category }.take(2)

    val sendNow: (RecommendedQuestions.QuestionCard) -> Unit = { card ->
        SubscriptionManager.autoSubmitQuestion.value = card.question
        // A tab name from AskQuestionBank.askTabs, so the question lands on a real tab.
        SubscriptionManager.autoCategory.value = card.category.askTab
        onAsk("")
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Ask about today",
            style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 35.sp),
            color = c.ink,
        )
        Spacer(Modifier.height(14.dp))

        if (featured != null) {
            Text(
                text = "“${featured.question}”",
                style = OrbitaraRitual.copy(fontSize = 28.sp, lineHeight = 36.sp),
                color = c.ink,
            )
            Spacer(Modifier.height(10.dp))
            TopicTag(featured.category)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Ask this",
                style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = c.gold,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .pressable(role = Role.Button, onClick = { sendNow(featured) })
                    .padding(vertical = 12.dp),
            )
        }

        if (more.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            TodayHairline()
            more.forEachIndexed { i, card ->
                if (i > 0) TodayHairline()
                Text(
                    text = card.question,
                    style = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 26.sp),
                    color = c.ink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressable(role = Role.Button, onClick = { sendNow(card) })
                        .semantics { contentDescription = "Ask: ${card.question}" }
                        .padding(vertical = 16.dp),
                )
            }
        }

        // ── Anything else ──
        TodayHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(role = Role.Button, onClick = { onAsk("") })
                .padding(top = 16.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Or ask your own",
                style = OrbitaraRitual.copy(fontSize = 19.sp, lineHeight = 24.sp),
                color = c.gold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = OrbitaraIcons.ArrowRight,
                contentDescription = null,
                tint = c.gold,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Which part of life the featured question is about, as a word in the margin. */
@Composable
private fun TopicTag(category: InsightCategory) {
    val c = rememberTodayColors()
    Text(
        text = "on ${category.displayName.lowercase()}",
        style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 20.sp),
        color = c.inkMuted,
    )
}
