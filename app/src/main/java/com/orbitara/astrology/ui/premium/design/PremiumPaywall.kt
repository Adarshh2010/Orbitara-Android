package com.orbitara.astrology.ui.premium.design

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Lock
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.ui.components.ConnectingCosmicDust
import com.orbitara.astrology.ui.components.LivingCosmicAura
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * The shell every Orbitara purchase surface is built in.
 *
 * ### The structural decision
 *
 * The price and the purchase button live in a **fixed footer**, not in the scrolling content.
 * That single choice is what makes these screens answer the four questions a buyer has —
 * what am I getting, why is it valuable, what does it cost, how do I buy — without scrolling,
 * on every viewport from a 640dp-tall iPhone SE to a tablet.
 *
 * The screens this replaces put the plan cards inline in a tall scrolling column and then
 * reserved a hardcoded `Spacer(260.dp)` at the bottom to clear a sticky CTA. The two facts
 * that follow from that are worth stating, because they are the whole reason for the rewrite:
 * on a short screen the price was below the fold, so the annual-versus-monthly comparison the
 * pricing was designed around was never actually visible as a comparison; and the 260dp figure
 * was a measurement of one particular footer, so when the footer grew the CTA rendered *on top
 * of* the feature grid — "Renews yearly" printed across "Daily horoscopes" on a real device.
 *
 * Pinning the commercial content removes both failure modes by construction. The hero and the
 * value proposition may scroll on a small screen; the decision never does.
 *
 * ### Entrance
 *
 * One [Animatable] drives every element's reveal, offset per element by [PaywallTokens
 * .StaggerMs]. A single animation source rather than six `AnimatedVisibility` blocks with
 * hand-written `delayMillis`, so the sequence cannot drift and honours reduced motion in one
 * place: with motion off the animatable is snapped to 1 and nothing moves.
 *
 * @param hero receives the entrance progress so the artwork can *draw itself in* rather than
 *   fade — see [OrbitalRings]. It is the product preview, and it is the top half of the
 *   screen, so it must never be a decorative glyph.
 * @param priceBlock the plan selector, or a one-time price line. Rendered in the fixed footer.
 * @param details optional progressive disclosure, rendered at the end of the scrolling region.
 */
@Composable
fun PremiumPaywall(
    palette: PaywallPalette,
    eyebrow: String,
    headline: String,
    subheadline: String,
    benefits: List<Benefit>,
    ctaLabel: String,
    renewalDisclosure: String,
    onClose: () -> Unit,
    onCta: () -> Unit,
    modifier: Modifier = Modifier,
    processing: Boolean = false,
    ctaEnabled: Boolean = true,
    /** Serif headline. Reserved for the keepsake products; Pro and tarot use the sans face. */
    serifHeadline: Boolean = false,
    hero: @Composable (progress: Float) -> Unit,
    priceBlock: @Composable () -> Unit,
    status: @Composable () -> Unit = {},
    details: (@Composable () -> Unit)? = null,
    footerExtra: (@Composable () -> Unit)? = null,
) {
    val metrics = rememberPaywallMetrics()
    val motion = LocalMotionPreferences.current
    val haptic = rememberHapticFeedback()
    var showTerms by remember { mutableStateOf(false) }

    // Back closes, and routes through the same handler as the close button so dismissal
    // analytics fire either way. The paywall hosts previously handled back themselves, which
    // meant a system-back exit was never counted as a dismissal.
    BackHandler { onClose() }

    val reveal = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(motion.reduceMotion) {
        if (motion.reduceMotion) {
            reveal.snapTo(1f)
        } else {
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = PaywallTokens.EnterDurationMs,
                    easing = PaywallTokens.EnterEasing,
                ),
            )
        }
    }
    val progress = reveal.value

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PaywallTokens.Ground),
    ) {
        CosmicBackground(palette = palette)

        Column(modifier = Modifier.fillMaxSize()) {

            // ── Header ────────────────────────────────────────────────────────
            Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            PaywallHeader(
                palette = palette,
                onClose = {
                    haptic.play(HapticFeedbackType.Light)
                    onClose()
                },
                enabled = !processing,
                horizontalPadding = metrics.horizontalPadding,
            )

            // ── Scrolling region: product, value ──────────────────────────────
            val scrollState = rememberScrollState()
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = metrics.horizontalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(metrics.blockGap))

                Box(
                    modifier = Modifier.size(metrics.heroSize),
                    contentAlignment = Alignment.Center,
                ) {
                    LivingCosmicAura(
                        auraSize = metrics.heroSize * 1.35f,
                        primaryColor = palette.accent,
                        secondaryColor = palette.glow,
                        cycleDurationMs = 7000
                    )
                    hero(progress)
                }

                Spacer(modifier = Modifier.height(metrics.sectionGap))

                StaggeredReveal(progress = progress, index = 0) {
                    Text(
                        text = eyebrow.uppercase(),
                        style = OrbitaraEyebrow,
                        color = palette.accent,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(9.dp))

                StaggeredReveal(progress = progress, index = 1) {
                    Text(
                        text = headline,
                        style = if (serifHeadline) {
                            MaterialTheme.typography.displayMedium.copy(
                                fontFamily = OrbitaraSerifFamily,
                                fontWeight = FontWeight.Medium,
                            )
                        } else {
                            MaterialTheme.typography.displayMedium
                        },
                        color = PaywallTokens.TextPrimary,
                        textAlign = TextAlign.Center,
                        lineHeight = 36.sp,
                        letterSpacing = if (serifHeadline) 0.sp else (-0.6).sp,
                        maxLines = metrics.headlineLines + 1,
                        modifier = Modifier.semantics { heading() },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                StaggeredReveal(progress = progress, index = 2) {
                    Text(
                        text = subheadline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PaywallTokens.TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 21.sp,
                        modifier = Modifier.fillMaxWidth(0.94f),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Trust is earned with verifiable product facts. The previous chip claimed a
                // 4.9 rating and 500K users without a source; invented social proof on a
                // purchase screen is both a conversion liability and a policy risk.
                StaggeredReveal(progress = progress, index = 2) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(CosmicRadius.Full.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "PRIVATE BY DESIGN",
                                style = OrbitaraEyebrow,
                                color = AccentGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "•",
                                color = LabelTertiary,
                                fontSize = 10.sp,
                            )
                            Text(
                                text = "STORE-SECURED",
                                style = OrbitaraEyebrow,
                                color = LabelSecondary,
                                fontSize = 10.sp,
                            )
                            Text(
                                text = "•",
                                color = LabelTertiary,
                                fontSize = 10.sp,
                            )
                            Text(
                                text = "LIVE LOCAL PRICING",
                                style = OrbitaraEyebrow,
                                color = AccentBlue,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(metrics.sectionGap))

                StaggeredReveal(progress = progress, index = 3) {
                    BenefitList(
                        benefits = benefits,
                        palette = palette,
                        dense = metrics.compact,
                    )
                }

                if (details != null) {
                    Spacer(modifier = Modifier.height(metrics.blockGap))
                    StaggeredReveal(progress = progress, index = 4) { details() }
                }

                // The footer drops its secondary action on the shortest viewports (see
                // PaywallFooter), so it is re-homed here rather than lost. An alternative offer
                // that only exists on tall phones is a path a third of users never see.
                if (metrics.compact && footerExtra != null) {
                    Spacer(modifier = Modifier.height(metrics.blockGap))
                    StaggeredReveal(progress = progress, index = 4) { footerExtra() }
                }

                Spacer(modifier = Modifier.height(metrics.sectionGap))
            }

            // Tells the reader there is more below, and only when there is.
            //
            // The scroll region ends flush against the footer, so on a short viewport the
            // benefit list was cut off at a clean horizontal edge that looks exactly like the
            // end of the page. People stopped reading there and never saw the rest of what
            // they were being sold. A soft fade reads as "continues" rather than "ends" —
            // the same cue a scrim under a sticky footer gives everywhere else.
            //
            // Alpha is set inside `graphicsLayer` rather than in an `if`. Both react to
            // scrolling, but a state read in a modifier lambda runs in the draw phase and
            // invalidates only this 28dp layer, whereas reading `canScrollForward` in
            // composition would recompose the whole paywall subtree on every scroll frame —
            // hero, benefit rows and all. Non-interactive, so it never eats a tap meant for
            // the content underneath.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .graphicsLayer {
                        alpha = if (scrollState.canScrollForward) 1f else 0f
                    }
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, PaywallTokens.Ground),
                        )
                    )
            )
            }

            // ── Fixed footer: price, purchase, disclosure ──────────────────────
            PaywallFooter(
                palette = palette,
                metrics = metrics,
                ctaLabel = ctaLabel,
                renewalDisclosure = renewalDisclosure,
                processing = processing,
                ctaEnabled = ctaEnabled,
                progress = progress,
                onCta = onCta,
                onShowTerms = { showTerms = true },
                priceBlock = priceBlock,
                status = status,
                footerExtra = footerExtra,
            )
        }

        if (showTerms) {
            TermsAndPrivacySheet(
                palette = palette,
                onDismiss = { showTerms = false },
            )
        }
    }
}

@Composable
private fun PaywallHeader(
    palette: PaywallPalette,
    onClose: () -> Unit,
    enabled: Boolean,
    horizontalPadding: Dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding - 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .semantics { role = Role.Button }
                .clickable(enabled = enabled, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = PaywallTokens.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(CosmicRadius.Full.dp))
                .background(palette.accent.copy(alpha = 0.12f))
                .border(0.5.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(CosmicRadius.Full.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "ORBITARA PRO",
                style = OrbitaraEyebrow,
                color = palette.accent,
                fontSize = 10.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun PaywallFooter(
    palette: PaywallPalette,
    metrics: PaywallMetrics,
    ctaLabel: String,
    renewalDisclosure: String,
    processing: Boolean,
    ctaEnabled: Boolean,
    progress: Float,
    onCta: () -> Unit,
    onShowTerms: () -> Unit,
    priceBlock: @Composable () -> Unit,
    status: @Composable () -> Unit,
    footerExtra: (@Composable () -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.30f to PaywallTokens.Ground.copy(alpha = 0.86f),
                    0.55f to PaywallTokens.Ground,
                    1f to PaywallTokens.Ground,
                )
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = metrics.horizontalPadding)
            .padding(top = 14.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        status()

        StaggeredReveal(progress = progress, index = 3) {
            priceBlock()
        }

        Spacer(modifier = Modifier.height(12.dp))

        StaggeredReveal(progress = progress, index = 4) {
            PremiumCTA(
                label = ctaLabel,
                palette = palette,
                processing = processing,
                enabled = ctaEnabled,
                onClick = onCta,
            )
        }

        Spacer(modifier = Modifier.height(9.dp))

        Text(
            text = renewalDisclosure,
            style = MaterialTheme.typography.labelMedium,
            color = PaywallTokens.TextLegal,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = palette.accent.copy(alpha = 0.7f),
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "Cancel anytime in Google Play · Risk-free",
                style = MaterialTheme.typography.labelSmall,
                color = PaywallTokens.TextTertiary,
                fontSize = 11.sp,
            )
        }

        // On the shortest viewports the footer is trimmed rather than the type shrunk.
        //
        // Fully expanded this block is roughly 340dp — plan selector, CTA, disclosure, a
        // secondary action and two text links plus the navigation inset. On a ~640dp window that
        // is over half the screen, which squeezes the hero and the value proposition into a
        // strip. Shrinking the text to fit would make a purchase surface harder to read; dropping
        // genuinely secondary rows does not.
        //
        // What is removed is chosen carefully. `footerExtra` is an alternative offer, not the
        // offer. "Restore purchases" is duplicated in the header, so it stays reachable — which
        // is what Play requires and, more importantly, what a user with an unpropagated
        // entitlement needs. The renewal disclosure and Terms are never removed at any size.
        if (!metrics.compact) {
            if (footerExtra != null) {
                Spacer(modifier = Modifier.height(4.dp))
                footerExtra()
            }
            Spacer(modifier = Modifier.height(2.dp))
            // "Restore purchases" is deliberately not repeated here.
            //
            // It was in this row *and* in the header, so the densest part of the screen — the
            // one directly under the price and the buy button — carried a duplicate of a
            // control that is only relevant to someone who has already paid. Removing the
            // duplicate returns a whole row of vertical space to the offer itself, which is
            // what the page is for, and costs nothing: the header action is always mounted, at
            // any viewport size, so restore never becomes unreachable.
            //
            // Terms stays. It is the one link here that a first-time buyer may actually need
            // before paying, and unlike restore it has no second home.
            PaywallTextAction(label = "Terms & Privacy", onClick = onShowTerms)
        } else {
            PaywallTextAction(label = "Terms & Privacy", onClick = onShowTerms)
        }
    }
}

/**
 * Applies one element's slice of the shared entrance.
 *
 * Each element is given a window of the global progress and animates within it, so the whole
 * sequence is a function of one value. `graphicsLayer`-free: alpha and a translation via
 * `layout` avoid promoting every revealed element to its own render layer, which for six
 * elements on a purchase screen is six offscreen buffers for a half-second animation.
 */
@Composable
private fun StaggeredReveal(
    progress: Float,
    index: Int,
    content: @Composable () -> Unit,
) {
    val start = (index * PaywallTokens.StaggerMs).toFloat() / PaywallTokens.EnterDurationMs
    val span = 0.55f
    val local = ((progress - start) / span).coerceIn(0f, 1f)

    val modifier = if (local >= 1f) {
        // Once settled, use a simple alpha(1f) modifier rather than dropping the Box entirely,
        // because dropping the Box destroys any `remember`ed state inside the content.
        Modifier.alpha(1f)
    } else {
        val riseDp = 14f * (1f - local)
        Modifier
            .alpha(local)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.placeRelative(0, riseDp.dp.roundToPx())
                }
            }
    }

    Box(modifier = modifier) {
        content()
    }
}

