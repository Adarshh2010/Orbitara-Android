package com.orbitara.astrology.ui.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraWordmark
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.theme.serifDisplayMedium
import com.orbitara.astrology.ui.components.CelestialOrbitSystem
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.entrance
import com.orbitara.astrology.utils.rememberEntranceProgress

/**
 * The first screen. One image, one sentence, one action.
 *
 * ## What changed and why
 *
 * The previous version stacked a 100dp logo bitmap, a wordmark, a two-line headline, a
 * three-clause subtitle ("Your real birth chart. Interpreted by real astronomy. No fluff, no
 * filler — just your chart, clearly read."), a swipe-to-unlock slider and a login link, revealed
 * by a hand-written `delay(150)/delay(350)/delay(300)` chain driving three separate
 * `AnimatedVisibility` blocks.
 *
 * Three problems, in order of how much they cost:
 *
 * **The subtitle argued.** "No fluff, no filler" is a product defending itself before anyone has
 * doubted it, and a first screen that argues reads as a landing page. The strongest thing this
 * app can say at this moment is not a claim about its data quality — the reader cannot evaluate
 * that yet and does not care — it is the one idea that makes someone want an astrology app at
 * all.
 *
 * **The swipe-to-unlock was a toll.** A slider is the right control for a destructive or
 * irreversible action, where deliberate effort is the point. Used on "begin", it is friction
 * charged at the highest-drop-off moment in the funnel, and it is the single most-copied dark
 * pattern in this category. A button is one tap and cannot be mis-swiped.
 *
 * **The reveal chain was ~800ms of nothing.** The headline could not be read until 500ms in.
 * That is time spent on the screen where the user has the least reason to stay.
 *
 * ## What it is now
 *
 * The orbital system, the wordmark, one line in the serif, and a button. The line is the product
 * thesis stated once, without adjectives. Everything reveals on the shared 520ms entrance so
 * this screen and every other screen in the app move at the same speed — see
 * [com.orbitara.astrology.utils.EntranceMotion] for why that consistency is most of what reads
 * as considered.
 */
@Composable
fun WelcomeScreen(
    onNext: () -> Unit,
    onLoginClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val entrance = rememberEntranceProgress()

    Box(modifier = modifier.fillMaxSize()) {
        // No `orbitaraGround()` here: CelestialOrbitSystem paints its own ground by default, and
        // stacking the two would put the grain under a second full-screen gradient for no gain.
        CelestialOrbitSystem(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(0.9f))

            Text(
                text = "ORBITARA",
                style = OrbitaraWordmark,
                color = AccentIvory,
                textAlign = TextAlign.Center,
                // The wordmark is the brand name, so it is announced as such. Without this,
                // TalkBack reads the letterspaced string character by character.
                modifier = Modifier
                    .semantics { contentDescription = "Orbitara" }
                    .entrance(0, entrance),
            )

            Spacer(modifier = Modifier.height(56.dp))

            // The thesis. Set in the serif because this is the app speaking, not labelling.
            //
            // It replaces "Your Chart, Clearly Read" plus the three-clause subtitle. One
            // sentence, no adjectives, no claim about the product — a statement about the reader
            // that happens to be literally true, which is the only kind of opening line that
            // does not read as marketing.
            Text(
                text = "The sky was in a particular arrangement the night you were born.",
                style = MaterialTheme.typography.serifDisplayMedium,
                color = LabelPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.entrance(1, entrance),
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Orbitara reads it back to you.",
                style = MaterialTheme.typography.bodyLarge,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.entrance(2, entrance),
            )

            Spacer(modifier = Modifier.weight(1f))

            Box(modifier = Modifier.fillMaxWidth().entrance(3, entrance)) {
                // A button, not a slider. See the KDoc.
                GoldenButton(text = "Begin", onClick = onNext)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "I already have an account",
                style = MaterialTheme.typography.labelLarge,
                color = LabelTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .entrance(4, entrance)
                    // `pressable` rather than a Material TextButton: it gives the same iOS press
                    // scale and haptic as every other control in the app and suppresses the
                    // ripple, which is the strongest platform tell in the toolkit.
                    .pressable(haptic = HapticFeedbackType.Light, onClick = onLoginClick)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}
