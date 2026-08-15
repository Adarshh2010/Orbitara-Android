package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.CosmicSpacing
import com.orbitara.astrology.theme.GlassThin
import com.orbitara.astrology.theme.GlassUltraThin
import com.orbitara.astrology.theme.SystemDarkElevated

/**
 * Shimmer placeholders for content that is still loading.
 *
 * These complement [PlanetaryLoadingIndicator]: that one is the full-screen
 * "we are computing your chart" moment, while these are for in-place content
 * that has a known shape (a card, a list row, a block of text). Showing the
 * eventual layout instead of a spinner avoids the jump when real data lands.
 *
 * All existing loading UI is left untouched — these are additive.
 */

/** Animated shimmer brush that sweeps left-to-right across the placeholder. */
@Composable
private fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = -2f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )

    // 400px sweep window, offset by the animated fraction.
    val sweep = 400f
    return Brush.linearGradient(
        colors = listOf(GlassUltraThin, GlassThin, GlassUltraThin),
        start = Offset(translate * sweep, 0f),
        end = Offset((translate + 1f) * sweep, 0f)
    )
}

/**
 * A single shimmering block. Use for one line of text, an avatar, a thumbnail.
 *
 * @param width null means fill the available width.
 */
@Composable
fun ShimmerBlock(
    modifier: Modifier = Modifier,
    width: Dp? = null,
    height: Dp = 16.dp,
    cornerRadius: Dp = CosmicRadius.Small.dp
) {
    val sized = if (width != null) modifier.width(width) else modifier.fillMaxWidth()
    Spacer(
        modifier = sized
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(rememberShimmerBrush())
    )
}

/** Circular shimmer, for avatars and planet glyphs. */
@Composable
fun ShimmerCircle(
    modifier: Modifier = Modifier,
    diameter: Dp = 40.dp
) {
    Spacer(
        modifier = modifier
            .size(diameter)
            .clip(CircleShape)
            .background(rememberShimmerBrush())
    )
}

/**
 * Multi-line text placeholder. The last line is shortened so it reads like a
 * paragraph rather than a solid rectangle.
 */
@Composable
fun ShimmerTextBlock(
    modifier: Modifier = Modifier,
    lines: Int = 3,
    lineHeight: Dp = 14.dp,
    lastLineFraction: Float = 0.6f
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CosmicSpacing.XSmall.dp)
    ) {
        repeat(lines) { index ->
            val isLast = index == lines - 1
            if (isLast && lines > 1) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    ShimmerBlock(
                        modifier = Modifier.weight(lastLineFraction.coerceIn(0.1f, 1f)),
                        height = lineHeight
                    )
                    Spacer(modifier = Modifier.weight(1f - lastLineFraction.coerceIn(0.1f, 0.9f)))
                }
            } else {
                ShimmerBlock(height = lineHeight)
            }
        }
    }
}

/**
 * Card-shaped skeleton: optional leading circle, a title line, and body lines.
 * Matches the proportions of the app's IosGroupedCard / LiquidGlassCard content
 * so the swap to real data does not shift the layout.
 */
@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    showLeadingCircle: Boolean = true,
    bodyLines: Int = 2
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
            .background(SystemDarkElevated)
            .padding(CosmicSpacing.Medium.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showLeadingCircle) {
                ShimmerCircle(diameter = 40.dp)
                Spacer(modifier = Modifier.width(CosmicSpacing.Small.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                ShimmerBlock(width = 140.dp, height = 16.dp)
                Spacer(modifier = Modifier.height(CosmicSpacing.XSmall.dp))
                ShimmerBlock(width = 90.dp, height = 12.dp)
            }
        }
        if (bodyLines > 0) {
            Spacer(modifier = Modifier.height(CosmicSpacing.Medium.dp))
            ShimmerTextBlock(lines = bodyLines)
        }
    }
}

/** Vertical stack of [SkeletonCard]s, for a list that is still loading. */
@Composable
fun SkeletonList(
    modifier: Modifier = Modifier,
    itemCount: Int = 3,
    showLeadingCircle: Boolean = true,
    bodyLines: Int = 2
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CosmicSpacing.Small.dp)
    ) {
        repeat(itemCount) {
            SkeletonCard(
                showLeadingCircle = showLeadingCircle,
                bodyLines = bodyLines
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  Paid-content redaction
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Stands in for text the reader has not paid for.
 *
 * ## Why this exists instead of `Modifier.blur`
 *
 * Three surfaces hid premium prose behind `Modifier.blur` — the second half of the daily
 * horoscope, the locked planetary stories, and the palm line readings. `Modifier.blur` is
 * a [no-op below API 31](https://developer.android.com/reference/kotlin/androidx/compose/ui/draw/package-summary#blur):
 * the modifier is silently ignored, the text draws normally, and the "Unlock with Premium"
 * button ends up sitting directly beneath content the reader has just finished reading.
 * With minSdk 24 that is every device on Android 7 through 11 — a large share of exactly
 * the market this app's rupee pricing targets.
 *
 * The leak is worse than the visual one suggests. Blurred text is still **text**: it stays
 * in the semantics tree, so TalkBack reads the paid reading aloud in full, and it remains
 * selectable and screenshot-OCR-able on every API level including 31+. A visual filter was
 * never the right tool for an entitlement boundary.
 *
 * ## The rule
 *
 * Content the reader has not bought is **not composed at all**. There is nothing to
 * un-blur, nothing for a screen reader to find, and nothing to recover from a screenshot,
 * because the string never reaches the UI tree. That is the only version of this that
 * cannot be defeated, and it is also less code.
 *
 * The placeholder keeps the shape of the withheld text so the layout does not jump when
 * the reader upgrades, and so the tease still works: they can see how much there is.
 *
 * @param lines How many lines of withheld text to imply. Derive from the real text's
 *   length rather than hardcoding, so a long reading visibly has more behind it.
 * @param label Announced to screen readers in place of the content. Says that something
 *   is withheld and how to get it — a silent gap would leave a non-visual reader unable to
 *   tell there was anything there.
 */
@Composable
fun LockedTextPlaceholder(
    modifier: Modifier = Modifier,
    lines: Int = 4,
    lineHeight: Dp = 14.dp,
    label: String = "Locked reading. Upgrade to read the rest.",
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(CosmicSpacing.XSmall.dp),
    ) {
        // Varied line widths so it reads as withheld prose rather than a loading state.
        // A uniform block is indistinguishable from a skeleton, and a reader who thinks
        // the content is still loading waits for it instead of considering the upgrade.
        val widthFractions = listOf(1f, 0.94f, 0.98f, 0.72f, 0.9f, 0.62f)
        repeat(lines.coerceIn(1, 12)) { index ->
            val fraction = widthFractions[index % widthFractions.size]
            Row(modifier = Modifier.fillMaxWidth()) {
                ShimmerBlock(
                    modifier = Modifier.weight(fraction),
                    height = lineHeight,
                )
                if (fraction < 1f) {
                    Spacer(modifier = Modifier.weight(1f - fraction))
                }
            }
        }
    }
}

/**
 * How many placeholder lines stand in for [text] at the given [charsPerLine].
 *
 * Keeps the tease proportional to what is actually being withheld: a two-sentence
 * remainder should not imply eight lines, and an eight-line remainder should not imply
 * two. Bounded at both ends so a pathological response cannot produce a placeholder that
 * fills the screen.
 */
fun lockedLineCountFor(textLength: Int, charsPerLine: Int = 42): Int =
    ((textLength + charsPerLine - 1) / charsPerLine).coerceIn(2, 10)
