package com.orbitara.astrology.ui.premium

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.CinzelFamily
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayColors
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback

private val ProBody = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 14.sp, lineHeight = 20.sp)
private val ProSmall = ProBody.copy(fontSize = 12.sp, lineHeight = 17.sp)
private val ProLabel = ProBody.copy(fontWeight = FontWeight.SemiBold)

/**
 * Everything Pro opens, as it is sold. Each line is enforced by a gate in the app — see
 * PAYWALL_COMPARISON_FEATURES for where. If a gate is removed, remove its line.
 */
internal val proInventory: List<ProBenefit>
    get() = listOf(
        ProBenefit("Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day", "Love, work, timing. Answered from your own chart, with no pause between them."),
        ProBenefit("Your whole birth chart", "Every planet and all twelve houses, read in full."),
        ProBenefit("Deep Readings", "Longer, more careful answers when a question deserves it."),
        ProBenefit("Full palm reading", "All four areas of your palm and your overall palm signature."),
        ProBenefit("Three-card tarot", "Past, present and future, each card read in its place."),
        ProBenefit("Numerology", "Your life path and the numbers in your birth date."),
        ProBenefit("Today, in full", "The whole daily reading, with the career and money guides."),
        ProBenefit("Intimacy questions", "The private questions about how you love and what you want."),
        ProBenefit("Every planet story, every sound tone", "All chapters of each planet, all Sound Sanctuary tones."),
        ProBenefit("Streak repair, free", "Bring a broken streak back at no cost."),
    )

/** The inventory in three plain chapters, so a reader can take it in at a glance. */
private val proChapters: List<Pair<String, List<ProBenefit>>>
    get() {
        val all = proInventory.associateBy { it.title }
        fun pick(vararg titles: String) = titles.mapNotNull { t -> all.entries.firstOrNull { it.key.startsWith(t) }?.value }
        return listOf(
            "Ask without counting" to pick("Up to", "Deep Readings", "Intimacy questions"),
            "Know your whole chart" to pick("Your whole birth chart", "Full palm reading", "Three-card tarot", "Numerology"),
            "Every day, in full" to pick("Today, in full", "Every planet story", "Streak repair"),
        )
    }

/** One included thing: a filled gold check, the name, and one line on what it means. */
@Composable
private fun ProIncludedRow(item: ProBenefit, colors: TodayColors) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.padding(top = 2.dp).size(20.dp).clip(CircleShape).background(colors.gold),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                com.orbitara.astrology.ui.components.OrbitaraIcons.Check, contentDescription = null,
                tint = if (colors.isDark) Color(0xFF14120F) else Color(0xFFFFFCF5), modifier = Modifier.size(12.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = ProLabel.copy(fontSize = 16.sp, lineHeight = 21.sp), color = colors.ink)
            Text(item.detail, style = ProSmall.copy(fontSize = 13.sp, lineHeight = 18.sp), color = colors.inkSecondary)
        }
    }
}

/**
 * Orbitara Pro, in the app's own editorial voice: a serif promise over the person's own
 * constellation, the plans straight after it so the price is never a scroll away, then the
 * full inventory in three short chapters. No icon tiles, countdowns, invented reviews or user
 * counts; every figure is a live store price or an enforced limit.
 */
@Composable
internal fun ProPaywallContent(
    headline: String,
    subtitle: String,
    benefits: List<ProBenefit>,
    options: List<ProPlanOption>,
    selected: ProPlan,
    loaded: Boolean,
    busy: Boolean,
    processingLabel: String,
    entitled: Boolean,
    message: String?,
    isError: Boolean,
    onSelect: (ProPlan) -> Unit,
    onPurchase: () -> Unit,
    onRetry: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onRestore: () -> Unit,
    onTerms: () -> Unit,
    onClose: () -> Unit,
    closeEnabled: Boolean,
    modifier: Modifier = Modifier,
    firstName: String? = null,
    signName: String? = null,
) {
    val colors = rememberTodayColors()
    val selectedOption = options.first { it.plan == selected }
    val haptic = rememberHapticFeedback()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val entrance = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduceMotion) entrance.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    val plate = remember(signName) { signName?.let { s -> SkyPlate.entries.firstOrNull { it.key.equals(s, ignoreCase = true) } } ?: SkyPlate.ORION }

    BoxWithConstraints(modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        EngravedSky(plate = plate, placement = SkyPlacement.HeaderEnd, intensity = 0.9f)
        val inlineFooter = maxHeight < 560.dp || LocalDensity.current.fontScale > 1.35f
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 560.dp).fillMaxWidth().padding(start = 24.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("Orbitara", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 26.sp), color = colors.ink)
                    Spacer(Modifier.width(9.dp))
                    Text("PRO", style = ProSmall.copy(fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                        color = colors.gold, modifier = Modifier.border(1.dp, colors.gold.copy(alpha = 0.45f), RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
                }
                TextButton(onClick = onClose, enabled = closeEnabled, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text("Not now", style = ProSmall, color = colors.inkSecondary)
                }
            }
            val footer: @Composable () -> Unit = {
                ProPurchaseFooter(
                    options, selectedOption, busy, processingLabel, entitled, message, isError, loaded, colors,
                    onSelect = { plan -> haptic.play(HapticFeedbackType.Selection); onSelect(plan) },
                    onRetry, onPurchase, onTerms, onClose,
                )
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp)) {
                    Column(Modifier.graphicsLayer { alpha = entrance.value; translationY = (1f - entrance.value) * 14.dp.toPx() }) {
                        Spacer(Modifier.height(26.dp))
                        if (!firstName.isNullOrBlank()) {
                            com.orbitara.astrology.ui.home.today.TodayEyebrow("For $firstName")
                            Spacer(Modifier.height(10.dp))
                        }
                        Text(
                            buildAnnotatedString {
                                val lines = headline.split('\n', limit = 2)
                                append(lines[0])
                                if (lines.size == 2) {
                                    append('\n')
                                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = colors.gold)) { append(lines[1]) }
                                }
                            },
                            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 38.sp, lineHeight = 41.sp, letterSpacing = (-0.6).sp),
                            color = colors.ink, modifier = Modifier.semantics { heading() },
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(subtitle, style = ProBody.copy(fontSize = 15.sp, lineHeight = 21.sp), color = colors.inkSecondary)
                    }
                    Spacer(Modifier.height(24.dp))

                    Spacer(Modifier.height(30.dp))
                    com.orbitara.astrology.ui.home.today.TodayEyebrow("What Pro opens")
                    proChapters.forEachIndexed { chapterIndex, (chapter, items) ->
                        Spacer(Modifier.height(if (chapterIndex == 0) 10.dp else 22.dp))
                        Text(chapter, style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 22.sp, lineHeight = 27.sp), color = colors.ink)
                        Spacer(Modifier.height(4.dp))
                        items.forEach { item -> ProIncludedRow(item, colors) }
                    }
                    Text("Downloadable birth chart, compatibility and 2027 reports are separate.",
                        style = ProSmall, color = colors.inkMuted, modifier = Modifier.padding(top = 18.dp, bottom = 24.dp))
                }
                if (inlineFooter) footer()
            }
            if (!inlineFooter) footer()
        }
    }
}

/** One plan as a column in the pinned selector: its name, local price and a daily figure. */
@Composable
private fun ProPlanColumn(option: ProPlanOption, selected: Boolean, loaded: Boolean, enabled: Boolean, colors: TodayColors, modifier: Modifier, onClick: () -> Unit) {
    val border by animateColorAsState(if (selected) colors.gold else colors.hairline, label = "plan_border")
    val fill by animateColorAsState(if (selected) colors.gold.copy(alpha = if (colors.isDark) 0.12f else 0.08f) else Color.Transparent, label = "plan_fill")
    val lift by animateFloatAsState(if (selected) 1f else 0.97f, label = "plan_lift")
    Column(
        modifier.graphicsLayer { scaleX = lift; scaleY = lift }.clip(RoundedCornerShape(14.dp)).background(fill)
            .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(14.dp))
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(option.saving?.let { "SAVE $it%" } ?: " ", style = ProSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold), color = colors.gold, maxLines = 1)
        Text(option.plan.title, style = ProLabel.copy(fontSize = 13.sp), color = colors.ink, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(option.price?.substringBefore('/') ?: if (loaded) "—" else "…", style = TextStyle(fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum"),
            color = colors.ink, maxLines = 1, textAlign = TextAlign.Center)
        Text("per ${option.plan.period}", style = ProSmall.copy(fontSize = 10.5.sp), color = colors.inkSecondary, maxLines = 1)
        option.perDay?.let {
            Spacer(Modifier.height(4.dp))
            Text("$it a day", style = ProSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold), color = if (selected) colors.gold else colors.inkSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun ProPurchaseFooter(
    options: List<ProPlanOption>, option: ProPlanOption, busy: Boolean, processingLabel: String, entitled: Boolean,
    message: String?, isError: Boolean, loaded: Boolean, colors: TodayColors,
    onSelect: (ProPlan) -> Unit, onRetry: () -> Unit,
    onPurchase: () -> Unit, onTerms: () -> Unit, onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(OrbitaraTheme.colors.canvas).windowInsetsPadding(WindowInsets.navigationBars), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(color = colors.hairline)
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!entitled) {
                // Pinned with the button, as the large subscription apps do: the price is always
                // in view, but the page leads with what it buys.
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 6.dp, bottom = 12.dp).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { plan ->
                        ProPlanColumn(plan, plan.plan == option.plan, loaded, !busy && plan.price != null, colors, Modifier.weight(1f).fillMaxHeight()) { onSelect(plan.plan) }
                    }
                }
                if (loaded && options.none { it.price != null }) {
                    TextButton(onClick = onRetry, enabled = !busy) { Text("Couldn’t load prices · Try again", style = ProSmall, color = colors.gold) }
                }
                option.trial?.takeIf { option.price != null }?.let { trial ->
                    Text("Your $trial starts today. ${option.price} after it ends, unless you cancel before.",
                        style = ProSmall.copy(fontSize = 11.sp), color = colors.inkSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
            AnimatedVisibility(!message.isNullOrBlank(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Text(message.orEmpty(), style = ProSmall,
                    color = if (isError) MaterialTheme.colorScheme.error else colors.inkSecondary, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
            }
            Button(
                onClick = if (entitled) onClose else onPurchase,
                enabled = !busy && (entitled || option.price != null),
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryFill, contentColor = colors.primaryInk,
                    disabledContainerColor = colors.primaryFill.copy(alpha = 0.20f), disabledContentColor = colors.inkSecondary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.inkSecondary)
                    Spacer(Modifier.width(10.dp))
                }
                Text(when {
                    busy -> processingLabel
                    entitled -> "Back to Orbitara"
                    option.price == null -> if (loaded) "Prices unavailable" else "Loading…"
                    option.trial != null -> "Start my ${option.trial}"
                    else -> "Continue with ${option.plan.title.lowercase()}"
                }, style = ProLabel.copy(fontSize = 16.sp), textAlign = TextAlign.Center)
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(if (entitled) "Orbitara Pro is active on your account." else proRenewalDisclosure(option),
                    style = ProSmall.copy(fontSize = 11.sp), color = colors.inkMuted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                if (!entitled) {
                    Text("  ·  Terms", style = ProSmall.copy(fontSize = 11.sp), color = colors.inkSecondary,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).selectable(false, enabled = !busy, role = Role.Button, onClick = onTerms).padding(vertical = 6.dp))
                }
            }
        }
    }
}
