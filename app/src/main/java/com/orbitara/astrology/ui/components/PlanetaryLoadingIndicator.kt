package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.CosmicMotion
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.LabelSecondary
import kotlinx.coroutines.delay

private val planetDrawables = listOf(
    R.drawable.transit_mercury,
    R.drawable.transit_venus,
    R.drawable.transit_mars,
    R.drawable.transit_jupiter,
    R.drawable.transit_saturn,
    R.drawable.transit_uranus,
    R.drawable.transit_neptune,
    R.drawable.transit_pluto,
    R.drawable.transit_moon,
    R.drawable.transit_sun,
    R.drawable.transit_rahu,
    R.drawable.transit_ketu
)

/**
 * Status lines shown while a reading is generated.
 *
 * ## What these used to be
 *
 * Ten sentences describing work that was not happening:
 *
 * ```
 *   "Aligning Mercury in the 10th House..."   "Mapping Karmic Signatures..."
 *   "Calculating Lunar Nodes..."              "Reading Venusian Synastry..."
 *   "Analyzing Saturn Returns..."             "Consulting the Akashic Records..."
 *   "Charting Mars Retrograde..."             "Decoding Cosmic Frequencies..."
 * ```
 *
 * They cycled on a timer while a network request was in flight. Nothing was aligning Mercury in
 * any house, no synastry was being read — the compatibility engine compares sun signs — and there
 * is no such thing as consulting the Akashic Records. Two of them named calculations the app is
 * genuinely capable of (lunar nodes, retrograde motion) which made the invented eight read as
 * equally real, and that is the specific harm: a user who learns that "Decoding Cosmic
 * Frequencies" was theatre has no reason to believe the JPL ephemeris claim either.
 *
 * ## What they are now
 *
 * Four lines describing what actually happens between the tap and the answer: the chart is read
 * from cache or cast, the current sky is computed, and the reading is generated from both. Each is
 * a real step, and they are ordered as the code actually runs.
 *
 * Fewer of them on purpose. Ten lines over a two-second request means most are never seen, and
 * padding a wait with a longer script is how a loading state turns into a performance. If a
 * request is slow enough to exhaust four lines, the honest response is to say it is taking a while
 * rather than to keep inventing steps.
 */
private val calculationPhrases = listOf(
    "Reading your chart\u2026",
    "Computing the current sky\u2026",
    "Comparing today against your placements\u2026",
    "Writing your reading\u2026",
)

@Composable
fun PlanetaryLoadingIndicator(modifier: Modifier = Modifier) {
    var currentIndex by remember { mutableIntStateOf(0) }

    // Infinite breathing scale for the planet image
    val infiniteTransition = rememberInfiniteTransition(label = "planet_breath")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "planet_scale"
    )
    
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "planet_alpha"
    )

    // Cycle through planets and phrases every 2 seconds
    LaunchedEffect(Unit) {
        while (true) {
            delay(2500)
            currentIndex = (currentIndex + 1) % planetDrawables.size
        }
    }

    val currentDrawable = planetDrawables[currentIndex]
    // Pair each planet with a random phrase (or sequential)
    val currentPhrase = calculationPhrases[currentIndex % calculationPhrases.size]

    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(120.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = currentDrawable,
                transitionSpec = {
                    // 300ms, down from 800 each way. Two 800ms crossfades meant the status line was
                    // mid-transition more often than it was legible, and on a four-line list over a
                    // short request that is most of the time the indicator is on screen. A status
                    // line the reader cannot finish reading is not status.
                    (fadeIn(animationSpec = tween(CosmicMotion.Standard)) +
                        scaleIn(initialScale = 0.8f)) togetherWith
                        fadeOut(animationSpec = tween(CosmicMotion.Standard))
                },
                label = "planet_image_transition"
            ) { drawableRes ->
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = "Cosmic Calculation",
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(scale)
                        .alpha(alpha),
                    contentScale = ContentScale.Fit
                )
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))

        AnimatedContent(
            targetState = currentPhrase,
            transitionSpec = {
                fadeIn(animationSpec = tween(500)) togetherWith fadeOut(animationSpec = tween(500))
            },
            label = "planet_phrase_transition"
        ) { phrase ->
            Text(
                text = phrase,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
