package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.OrbitaraWordmark
import com.orbitara.astrology.theme.SystemBlack
import com.orbitara.astrology.theme.SystemDarkBackground
import com.orbitara.astrology.utils.EntranceMotion
import com.orbitara.astrology.utils.LocalDeviceTier
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.DeviceCapabilityTier

/**
 * Has the launch reveal already played in this process?
 *
 * Process-scoped on purpose, and deliberately not `rememberSaveable`. The reveal is a
 * *launch* moment: it should play when the app opens and never again, including after the
 * Activity is recreated by a rotation or by the system reclaiming it behind the camera. Saved
 * state would restore `false` and replay it, so returning from a photo picker would look like
 * a cold start — which is precisely the bug the tab-state work elsewhere in this app went to
 * some trouble to avoid.
 *
 * Mutable top-level state is a cost. It is paid here because "once per process" is genuinely
 * process state, and modelling it as anything narrower gets the behaviour wrong.
 */
private var launchRevealPlayed = false

/**
 * The bridge between the system splash and the first real screen.
 *
 * ## What it is for
 *
 * The window opens on `Theme.CosmicPath.Splash`, whose background is the Orbitara mark on
 * near-black. When Compose takes over, that mark is replaced by the first screen in a single
 * frame — a hard cut from a centred logo to a full dashboard. On a fast device it reads as a
 * flicker; on a slow one the mark sits still for a beat and then snaps.
 *
 * This closes the gap: the content fades and settles up from the same near-black the splash
 * was drawn on, so the mark appears to dissolve into the app rather than being swapped out.
 * The whole thing is one 520ms pass on the shared entrance curve, which is why it feels like
 * part of the app rather than an intro.
 *
 * ## Why it wraps rather than precedes
 *
 * An intermediate splash *composable* would add time to launch — the thing every launch
 * animation is really trading against. This draws the real content from frame one and only
 * animates its opacity and position, so time-to-interactive is unchanged. The user can tap
 * through it.
 *
 * @param enabled false skips the reveal entirely, for callers that are already showing
 *   something (a restore spinner) and must not fade it in twice.
 */
@Composable
fun LaunchReveal(
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val motion = LocalMotionPreferences.current
    val tier = LocalDeviceTier.current

    // Snapped rather than shortened, for the reason given throughout the motion system: a
    // two-frame fade is a glitch, not a reduced animation. A Low-tier device skips it too —
    // the first frames after launch are the most contended ones on weak hardware, and an
    // opacity animation over the whole content tree is exactly what should not be competing
    // with the first layout pass there.
    val instant = !enabled ||
        motion.reduceMotion ||
        tier == DeviceCapabilityTier.Low ||
        launchRevealPlayed

    val reveal = remember { Animatable(if (instant) 1f else 0f) }

    LaunchedEffect(instant) {
        if (instant) {
            reveal.snapTo(1f)
        } else {
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = EntranceMotion.DurationMs,
                    easing = EntranceMotion.Easing,
                ),
            )
            launchRevealPlayed = true
        }
    }

    val progress = reveal.value

    Box(modifier = Modifier.fillMaxSize()) {
        // The colour the splash window was, so there is never a frame where the screen is a
        // different black than the one the user was already looking at. Dropped from the tree
        // entirely once the reveal finishes rather than left at zero alpha — a full-screen
        // node that is permanently invisible is still a node the compositor blends every
        // frame for the rest of the session.
        if (progress < 1f) {
            Box(modifier = Modifier.fillMaxSize().background(SystemBlack))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = progress
                    // A very slight settle — 6dp, less than half the standard element drift.
                    // The whole screen moving as far as a single card would read as the app
                    // sliding in, which is a different and cheaper-looking effect.
                    translationY = (1f - progress) * 6.dp.toPx()
                }
        ) {
            content()
        }
    }
}

/**
 * The cold-start screen shown while a signed-in device reads its cloud backup.
 *
 * ## What this replaces
 *
 * A bare `CircularProgressIndicator` on a flat `SystemDarkBackground` fill, centred, with no
 * text. That state can last up to fifteen seconds — `MainNavigation` gives the Firestore read
 * a deliberate 15s timeout, because on a slow connection the backup is the only copy of the
 * user's chart and cutting the read short used to destroy it. So this is not a flash: it is
 * potentially the longest single screen in the product, and it was the least finished one.
 *
 * Fifteen seconds of an unlabelled Material spinner reads as a hang. Worse, it is the *first*
 * thing a returning user sees after reinstalling, which is the moment they are deciding whether
 * their data survived.
 *
 * ## What it says instead
 *
 * The mark, a breathing pulse, and one line naming what is actually happening. The line matters
 * more than the animation: "Restoring your chart" tells the user their data is being recovered
 * rather than that the app is stuck, and it is true — see `CloudBackupManager
 * .restoreFromCloudIfAvailable`.
 *
 * The ground treatment is the app's own [orbitaraGround], so this reads as an Orbitara screen
 * rather than as a system dialog.
 */
@Composable
fun OrbitaraRestoreScreen(
    modifier: Modifier = Modifier,
    message: String = "Restoring your chart",
    detail: String = "This only happens once on a new device.",
) {
    // Nothing appears for the first fraction of a second, so a fast restore does not flash a
    // loading screen at all. Below roughly 400ms the user perceives the app as having opened
    // directly, and a spinner that appears for 200ms and vanishes is strictly worse than
    // never having shown one — it reads as a stutter.
    val fade = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(SUPPRESS_FLASH_MS)
        fade.animateTo(1f, tween(EntranceMotion.DurationMs, easing = EntranceMotion.Easing))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground),
        contentAlignment = Alignment.Center,
    ) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 40.dp)
                .graphicsLayer { alpha = fade.value },
        ) {
            Text(
                text = "ORBITARA",
                style = OrbitaraWordmark,
                color = AccentIvory,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(36.dp))

            CosmicPulse(size = 44.dp, color = AccentIvory, label = message)

            Spacer(Modifier.height(36.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = com.orbitara.astrology.theme.LabelPrimary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** How long to wait before admitting we are loading. See [OrbitaraRestoreScreen]. */
private const val SUPPRESS_FLASH_MS = 400L
