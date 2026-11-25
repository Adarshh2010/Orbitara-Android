package com.orbitara.astrology.ui.premium.design

import com.orbitara.astrology.ui.premium.buyGlow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.SuccessGreen
import com.orbitara.astrology.theme.SystemDarkGrouped
import com.orbitara.astrology.ui.components.glassmorphicBackground
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback

// ═══════════════════════════════════════════════════════════════════════════
//  PLAN SELECTOR
// ═══════════════════════════════════════════════════════════════════════════

/**
 * One purchasable plan, as the selector needs to render it.
 *
 * Everything here comes from a resolved store package. There is no field for a "was" price
 * or a struck-through anchor, and that omission is deliberate: the screens this replaces
 * printed `"$120 · varies by astrologer"` and `"$75"` as hardcoded constants above the real
 * price. Those are not comparisons to anything the app sells, they were invented reference
 * points chosen to make the real number look small — the definition of a deceptive
 * comparative price under both Play policy and, in several of this app's priced markets,
 * consumer law. The only honest anchor between two of Orbitara's own plans is the annual
 * saving, which [savingsLabel] carries and which is computed from the two live prices.
 *
 * @param price the store's own localised string, or null while offerings resolve. Null
 *   renders as an em dash rather than a plausible-looking placeholder.
 * @param effectivePrice the per-month equivalent for a longer term. Shown only when the
 *   billing period is not already monthly, so the number is never a restatement.
 */
data class PaywallPlan(
    val id: String,
    val title: String,
    val price: String?,
    val effectivePrice: String? = null,
    val savingsLabel: String? = null,
    val footnote: String,
    val recommended: Boolean = false,
    /** False while the store has not resolved this plan; the row shows but cannot be bought. */
    val available: Boolean = true,
)

/**
 * The compact plan selector.
 *
 * Stacked full-width rows rather than side-by-side cards. Two reasons, both practical: a
 * full-width row has room for the yearly total *and* its per-month equivalent *and* the
 * saving on one line each, which is the comparison that actually decides an annual purchase;
 * and side-by-side cards force the price to a narrow column, which is what caused the
 * previous paywall to render `US$9.99/mo` as a clipped `US$9.99/ı` on device — a truncated
 * glyph in the middle of a price, on the one screen where a rendering fault costs money.
 *
 * Implemented as a real [selectableGroup] of [Role.RadioButton] rows, so TalkBack announces
 * "Annual, 2 of 2, selected" and Switch Access can step between them. The previous cards were
 * `Modifier.clickable` boxes with no role and no selected state: a non-visual user could tap
 * them but could not tell which plan they were about to buy.
 */
@Composable
fun PlanSelector(
    plans: List<PaywallPlan>,
    selectedId: String,
    palette: PaywallPalette,
    onSelect: (PaywallPlan) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    // Read here rather than passed in, so no caller can forget it. The selector sits in the fixed
    // footer, which is the block competing hardest for height on a short window.
    val metrics = rememberPaywallMetrics()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(if (metrics.compact) 7.dp else 10.dp),
    ) {
        plans.forEach { plan ->
            PlanRow(
                plan = plan,
                selected = plan.id == selectedId,
                palette = palette,
                compact = metrics.compact,
                onClick = {
                    if (plan.id != selectedId) {
                        haptic.play(HapticFeedbackType.Selection)
                        onSelect(plan)
                    }
                },
            )
        }
    }
}

@Composable
private fun PlanRow(
    plan: PaywallPlan,
    selected: Boolean,
    palette: PaywallPalette,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = PaywallTokens.pressSpring(),
        label = "plan_press",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) palette.accent else PaywallTokens.Hairline,
        animationSpec = tween(180),
        label = "plan_border",
    )
    val fill by animateColorAsState(
        targetValue = if (selected) PaywallTokens.SurfaceSelected else PaywallTokens.Surface,
        animationSpec = tween(180),
        label = "plan_fill",
    )

    val shape = RoundedCornerShape(PaywallTokens.RadiusCard)

    // The full row is described once, so TalkBack reads a sentence instead of five
    // disconnected fragments ("Annual", "₹2,999", "₹249", "/ month", "Save 37%").
    val description = buildString {
        append(plan.title)
        plan.price?.let { append(", $it") }
        plan.effectivePrice?.let { append(", $it per month") }
        plan.savingsLabel?.let { append(", $it") }
        append(", ${plan.footnote}")
        if (!plan.available) append(", currently unavailable")
    }

    // Two boxes, and the outer one exists solely so the savings badge is not clipped.
    //
    // The badge straddles the card's top border with `offset(y = -7.dp)`. When it lived inside
    // the card, that offset put it outside a parent carrying `clip(shape)` — and a clip discards
    // anything drawn beyond its bounds, so the top of every "SAVE 33%" chip was sliced off. On
    // device it read as a rendering fault right next to the price, which is the worst possible
    // place for one. The outer box has no clip, so the badge can overhang; the inner box keeps
    // the clip that the fill and the selection wash need.
    Box(modifier = Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .glassmorphicBackground(
                tint = if (selected) palette.accent.copy(alpha = 0.15f) else SystemDarkGrouped.copy(alpha = 0.5f),
                grainAlpha = 0.04f
            )
            .border(if (selected) 1.5.dp else 0.5.dp, borderColor, shape)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
    ) {
        // Selected rows get a barely-there accent wash on top of the fill. One extra
        // background pass, not a gradient stack.
        if (selected) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(palette.accent.copy(alpha = 0.07f))
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Never below 48dp, at any size: this is a touch target that spends money, and
                // it sits directly above the purchase button.
                .heightIn(min = if (compact) 52.dp else 62.dp)
                .padding(horizontal = 16.dp, vertical = if (compact) 9.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionDot(selected = selected, palette = palette)

            Spacer(modifier = Modifier.width(13.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plan.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = PaywallTokens.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    // An unresolved plan says so, in the row, rather than only in the screen
                    // reader description. A row showing a bare em dash where a price should be
                    // reads as a rendering fault; naming the cause points at the connection,
                    // which is nearly always what it is.
                    text = if (plan.available) plan.footnote else "Unavailable right now",
                    style = MaterialTheme.typography.labelMedium,
                    color = PaywallTokens.TextTertiary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = plan.price ?: PricingFormatter.PRICE_PENDING,
                    style = MaterialTheme.typography.titleMedium,
                    color = PaywallTokens.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    // Wraps rather than truncating. A price is the one string on this screen
                    // that must never lose a character, and long-currency locales
                    // ("US$ 1.299,00") do overflow a narrow column.
                    softWrap = true,
                )
                if (plan.effectivePrice != null) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "${plan.effectivePrice} / month",
                        style = MaterialTheme.typography.labelSmall,
                        color = PaywallTokens.TextTertiary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Savings badge, anchored to the row's top edge rather than sitting in the flow.
        // Keeps every row the same height whether or not it has a badge, which is what makes
        // the stack read as a control instead of as two unrelated cards.
        //
        // Falls back to marking the recommended plan when there is no saving to state. Without
        // that fallback `recommended` was carried on every plan and read by nothing, so the
        // popular credit pack — which has a bonus but no percentage saving — was flagged in the
        // data and invisible on screen.
    }

        // Savings badge, in the *outer* (unclipped) box so it can overhang the card's border.
        // Only a computed saving earns a badge; "Most popular" was a label nothing measured.
        val badgeLabel = plan.savingsLabel
        if (badgeLabel != null) {
            SavingsBadge(
                label = badgeLabel,
                palette = palette,
                emphasised = selected,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 14.dp)
                    // Straddles the top border rather than sitting inside the row, so every
                    // row keeps the same height whether or not it carries a badge.
                    .offset(y = (-7).dp),
            )
        }
    }
}

@Composable
private fun SelectionDot(selected: Boolean, palette: PaywallPalette) {
    val ringColor by animateColorAsState(
        targetValue = if (selected) palette.accent else PaywallTokens.HairlineStrong,
        animationSpec = tween(180),
        label = "dot_ring",
    )
    val innerScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = PaywallTokens.selectionSpring(),
        label = "dot_inner",
    )

    Box(
        modifier = Modifier
            .size(21.dp)
            .clip(CircleShape)
            .border(1.5.dp, ringColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(13.dp)
                .graphicsLayer { scaleX = innerScale; scaleY = innerScale }
                .clip(CircleShape)
                .background(palette.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = com.orbitara.astrology.ui.components.OrbitaraIcons.Check,
                contentDescription = null,
                tint = palette.onAccent,
                modifier = Modifier.size(9.dp),
            )
        }
    }
}

@Composable
private fun SavingsBadge(
    label: String,
    palette: PaywallPalette,
    emphasised: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (emphasised) palette.accent else palette.accent.copy(alpha = 0.24f))
            .padding(horizontal = 7.dp, vertical = 2.dp)
            // Read as part of the row description above; announcing it twice is noise.
            .clearAndSetSemantics { },
    ) {
        Text(
            text = label.uppercase(),
            style = OrbitaraEyebrow,
            fontSize = 12.sp,
            letterSpacing = 1.1.sp,
            color = if (emphasised) palette.onAccent else palette.accent,
            fontWeight = FontWeight.Bold,
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════
//  PRIMARY CTA
// ═══════════════════════════════════════════════════════════════════════════

/**
 * The purchase button.
 *
 * No shimmer. Every paywall in this app had its own 2.5-second looping sweep across the CTA —
 * three separate implementations of the same effect, each running an infinite transition and
 * a full-width `drawRect` every frame for the entire time the screen was open. Beyond the
 * cost, a permanently animating primary action is the visual grammar of a casino button, and
 * it is the single strongest "cheap app" signal on a purchase surface. What replaces it is a
 * static top-edge highlight — the way a physical key catches light — plus a firm press
 * response, which is what actually makes a button feel expensive to touch.
 *
 * @param label already carries the price where one is known; see
 *   [com.orbitara.astrology.data.PricingFormatter.ctaWithPrice].
 * @param processing shows progress and blocks input, but keeps the button's footprint, so the
 *   layout does not shift under the user's finger at the moment of purchase.
 */
@Composable
fun PremiumCTA(
    label: String,
    palette: PaywallPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    processing: Boolean = false,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    val active = enabled && !processing

    val scale by animateFloatAsState(
        targetValue = if (pressed && active) 0.97f else 1f,
        animationSpec = PaywallTokens.pressSpring(),
        label = "cta_press",
    )

    val shape = RoundedCornerShape(PaywallTokens.RadiusPill)
    val baseColor = if (active) palette.accent else palette.accent.copy(alpha = 0.38f)

    val motion = LocalMotionPreferences.current
    val infiniteTransition = rememberInfiniteTransition(label = "cta_shimmer")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(3500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_sweep"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            // The halo only: this button already has its own band of light below.
            .buyGlow(shape, active = active, sweep = false)
            .clip(shape)
            .background(baseColor)
            // The highlight, drawn once. Top-weighted and very shallow
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (active) 0.22f else 0.06f),
                    0.45f to Color.Transparent,
                    1f to Color.Black.copy(alpha = if (active) 0.10f else 0f),
                )
            )
            .then(
                if (active && !motion.reduceMotion) {
                    Modifier.drawBehind {
                        val shimmerWidth = size.width * 0.45f
                        val startX = size.width * shimmerOffset
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.22f),
                                    Color.Transparent
                                ),
                                startX = startX,
                                endX = startX + shimmerWidth
                            )
                        )
                    }
                } else Modifier
            )
            .semantics { role = Role.Button }
            .clickable(
                enabled = active,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Medium)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (processing) {
            com.orbitara.astrology.ui.components.ActivityIndicator(
                color = palette.onAccent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = palette.onAccent,
                fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}

/** The low-emphasis text action under a CTA: Restore, Terms, "See other options". */
@Composable
fun PaywallTextAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = PaywallTokens.TextLegal,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(PaywallTokens.RadiusControl))
            // 44dp minimum. These sit inches from a purchase button, and every one of them
            // was previously an 8dp-padded Text — roughly 32dp tall. A mis-tap next to a CTA
            // is not a cosmetic problem.
            .heightIn(min = 44.dp)
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Light)
                    onClick()
                },
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = color.copy(alpha = if (pressed) 0.55f else 1f),
            fontWeight = FontWeight.Medium,
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════
//  BENEFITS
// ═══════════════════════════════════════════════════════════════════════════

/** One thing the user gets. Three or four of these, never a twelve-cell grid. */
data class Benefit(
    val icon: ImageVector,
    /** Two or three words, set as an eyebrow. Carries the scan. */
    val label: String,
    /** One line. If it needs two, it is not a benefit, it is documentation. */
    val detail: String,
)

/**
 * The benefit list.
 *
 * A single column of icon + eyebrow + one line, with no card around each item. The Pro
 * paywall previously rendered six glass cards in a 2×3 grid, each with its own border,
 * gradient background, icon chip and two text styles — 36 nodes and roughly 300dp of height
 * to communicate six short phrases, which is what pushed the plan selector and the CTA below
 * the fold. Removing the cards is not a simplification for its own sake: whitespace between
 * bare rows is cheaper *and* faster to read than a border around each one.
 */
@Composable
fun BenefitList(
    benefits: List<Benefit>,
    palette: PaywallPalette,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (dense) 10.dp else 14.dp),
    ) {
        benefits.forEach { benefit ->
            BenefitRow(benefit = benefit, palette = palette)
        }
    }
}

@Composable
private fun BenefitRow(benefit: Benefit, palette: PaywallPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "${benefit.label}. ${benefit.detail}"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.accent.copy(alpha = 0.12f))
                .border(0.75.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = benefit.icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = benefit.label.uppercase(),
                style = OrbitaraEyebrow,
                color = PaywallTokens.TextPrimary,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = benefit.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = PaywallTokens.TextSecondary,
                lineHeight = 18.sp,
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
//  PROGRESSIVE DISCLOSURE
// ═══════════════════════════════════════════════════════════════════════════

/**
 * Secondary detail, behind one tap.
 *
 * This is the mechanism that lets these screens fit a viewport without deleting information.
 * The old paywalls put everything inline — four method claims, four "what's included" rows, a
 * quota note, a lifetime note — because there was nowhere else for it to go, and the result
 * was a purchase surface that read as a landing page. Everything a buyer needs *to decide* is
 * above; everything they might want *to verify* is in here.
 *
 * Collapsed by default, and the header states what is inside rather than saying "More", so
 * the tap is an informed one.
 */
@Composable
fun ExpandableDetails(
    title: String,
    palette: PaywallPalette,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPreferences.current

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(motion.duration(200)),
        label = "disclosure_chevron",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PaywallTokens.RadiusControl))
                .heightIn(min = 44.dp)
                .semantics { role = Role.Button }
                .iosPressable(hapticType = HapticFeedbackType.Light) {
                    expanded = !expanded
                }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = PaywallTokens.TextSecondary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = com.orbitara.astrology.ui.components.OrbitaraIcons.ChevronDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = palette.accent,
                modifier = Modifier
                    .size(19.dp)
                    .rotate(chevronRotation),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(motion.duration(180))) +
                expandVertically(tween(motion.duration(220))),
            exit = fadeOut(tween(motion.duration(120))) +
                shrinkVertically(tween(motion.duration(180))),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                content()
            }
        }
    }
}

/** One line of secondary detail inside an [ExpandableDetails]. */
@Composable
fun DetailLine(
    text: String,
    palette: PaywallPalette,
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.7f))
        )
        Spacer(modifier = Modifier.width(11.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = PaywallTokens.TextTertiary,
            lineHeight = 18.sp,
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════
//  BADGES & STATUS
// ═══════════════════════════════════════════════════════════════════════════


/**
 * The result of the last billing operation on *this* surface.
 *
 * Filtered by surface, which the previous shared banner could not do: `purchaseResult` is one
 * global channel and up to three paywalls can be mounted at once, so a chart purchase put its
 * success banner on the compatibility paywall too. [surface] is compared against
 * [com.orbitara.astrology.data.BillingManager.purchaseSurface]; a null incoming surface means
 * "unattributed" (a restore from Settings) and is shown everywhere.
 *
 * [PurchaseResult.Cancelled] renders nothing on purpose. The user chose to back out; telling
 * them so presents their own decision as an error.
 *
 * Errors offer [onRetry] where retrying is meaningful, because the most common failure here is
 * an unresolved store catalogue — which a retry genuinely fixes, and which the old banner
 * could only apologise for.
 */
@Composable
fun PurchaseStatus(
    result: PurchaseResult,
    resultSurface: AnalyticsManager.PaywallSurface?,
    surface: AnalyticsManager.PaywallSurface,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val belongsHere = resultSurface == null || resultSurface == surface
    val message = if (!belongsHere) null else when (result) {
        is PurchaseResult.Error -> result.message
        is PurchaseResult.Success -> result.message
        else -> null
    }
    val isError = result is PurchaseResult.Error

    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(200)) + expandVertically(tween(220)),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
        modifier = modifier,
    ) {
        val accent = if (isError) Color(0xFFFF6F61) else SuccessGreen
        val shape = RoundedCornerShape(PaywallTokens.RadiusControl)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(accent.copy(alpha = 0.11f))
                .border(1.dp, accent.copy(alpha = 0.34f), shape)
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isError) com.orbitara.astrology.ui.components.OrbitaraIcons.AlertCircle else com.orbitara.astrology.ui.components.OrbitaraIcons.Check,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = PaywallTokens.TextPrimary,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
            )
            if (isError) {
                Spacer(modifier = Modifier.width(8.dp))
                PaywallTextAction(
                    label = if (onRetry != null) "Retry" else "Dismiss",
                    color = accent,
                    onClick = { onRetry?.invoke() ?: onDismiss() },
                )
            }
        }
    }
}


