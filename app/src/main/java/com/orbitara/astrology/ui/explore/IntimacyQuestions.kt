package com.orbitara.astrology.ui.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AskQuestionBank
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTitle
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * The Intimacy page (adults): the questions people feel unsure about up close. Anyone 18 or
 * over can read them; asking one is part of Pro, which the caller decides in [onAsk].
 *
 * Five at a time, a different five on every visit, set like the questions on Today: serif
 * lines between hairlines, no boxes. "All questions" opens the rest in place. Every question
 * goes to Ask under the Intimacy category, where the answer is read from the reader's chart.
 */
@Composable
internal fun IntimacyQuestions(onAsk: (String) -> Unit) {
    val c = rememberTodayColors()
    val order = remember(com.orbitara.astrology.data.AskedQuestions.keys) { AskQuestionBank.intimacyShuffled() }
    var showAll by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        com.orbitara.astrology.ui.components.SkyPhoto("horsehead", Modifier.padding(bottom = 22.dp))
        Text(
            "The things you wonder about and never ask.",
            style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 29.sp),
            color = c.inkSecondary,
        )
        Spacer(Modifier.height(22.dp))
        TodayHairline()
        order.take(5).forEach { question -> QuestionLine(question, onAsk) }
        AnimatedVisibility(visible = showAll, enter = fadeIn() + expandVertically()) {
            Column { order.drop(5).forEach { question -> QuestionLine(question, onAsk) } }
        }
        if (!showAll) {
            Text(
                "All questions",
                style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = c.gold,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .pressable(role = Role.Button, onClick = { showAll = true })
                    .padding(vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun QuestionLine(question: String, onAsk: (String) -> Unit) {
    val c = rememberTodayColors()
    Text(
        question,
        style = OrbitaraTitle,
        color = c.ink,
        modifier = Modifier
            .fillMaxWidth()
            .pressable(role = Role.Button, onClick = { onAsk(question) })
            .semantics { contentDescription = "Ask: $question" }
            .padding(vertical = 16.dp),
    )
    TodayHairline()
}

/**
 * What a reader under 18 sees in place of the Intimacy page: the shape of a page, blurred, with
 * "18+" over it. The lines behind are placeholders, never the real questions, so nothing is
 * readable on phones that cannot blur.
 */
@Composable
internal fun IntimacyAgeGate() {
    val c = rememberTodayColors()
    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().heightIn(min = 560.dp)) {
        // Bars only, and a blur with no edge: with hairlines and a clipped blur the notice sat
        // on a visible pale rectangle with a hard bottom line.
        Column(
            Modifier
                .fillMaxWidth()
                .blur(14.dp, edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
                .semantics { contentDescription = "" },
        ) {
            repeat(8) {
                Spacer(Modifier.height(26.dp))
                com.orbitara.astrology.ui.home.today.SkeletonLines(lines = 1, lastLineFraction = if (it % 2 == 0) 0.8f else 0.6f, lineHeight = 18)
                Spacer(Modifier.height(26.dp))
            }
        }
        Column(
            Modifier.align(androidx.compose.ui.Alignment.Center).fillMaxWidth(),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        ) {
            Text("18+", style = com.orbitara.astrology.theme.OrbitaraHeroHeadline.copy(fontSize = 44.sp, lineHeight = 48.sp), color = c.ink)
            Spacer(Modifier.height(10.dp))
            Text(
                "Intimacy opens on your 18th birthday.",
                style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 29.sp),
                color = c.inkSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
