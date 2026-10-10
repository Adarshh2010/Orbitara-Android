package com.orbitara.astrology.ui.premium

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.TodayColors
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

private val ProBody = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 14.sp, lineHeight = 20.sp)
private val ProSmall = ProBody.copy(fontSize = 12.sp, lineHeight = 17.sp)
private val ProLabel = ProBody.copy(fontWeight = FontWeight.SemiBold)

/** One scrollable value/plan column and a measured footer. No overlay spacers or fixed text heights. */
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
    onRestore: () -> Unit,
    onTerms: () -> Unit,
    onClose: () -> Unit,
    closeEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = rememberTodayColors()
    val selectedOption = options.first { it.plan == selected }
    val haptic = rememberHapticFeedback()
    var details by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        // At large font sizes / landscape, let the footer join the scroll instead of
        // consuming the viewport and making the plan controls unreachable.
        val inlineFooter = maxHeight < 560.dp || LocalDensity.current.fontScale > 1.35f
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 560.dp).fillMaxWidth().padding(start = 24.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (LocalDensity.current.fontScale > 1.35f) {
                    Text("Orbitara Pro", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 22.sp), color = colors.ink, modifier = Modifier.weight(1f))
                } else Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("Orbitara", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 28.sp), color = colors.ink)
                    Spacer(Modifier.width(9.dp))
                    Text("PRO", style = ProSmall.copy(fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                        color = colors.gold, modifier = Modifier.border(1.dp, colors.gold.copy(alpha = 0.45f), RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
                }
                TextButton(onClick = onClose, enabled = closeEnabled, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text("Continue free", style = ProSmall, color = colors.inkSecondary)
                }
            }
            val footer: @Composable () -> Unit = {
                ProPurchaseFooter(selectedOption, busy, processingLabel, entitled, message, isError, loaded,
                    colors, onPurchase, onRestore, onTerms, onClose)
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        buildAnnotatedString {
                            val lines = headline.split('\n', limit = 2)
                            append(lines[0])
                            if (lines.size == 2) {
                                append('\n')
                                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(lines[1]) }
                            }
                        },
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 35.sp, lineHeight = 39.sp, letterSpacing = (-0.5).sp),
                        color = colors.ink, modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(subtitle, style = ProBody, color = colors.inkSecondary)
                    Spacer(Modifier.height(16.dp))
                    benefits.forEachIndexed { index, benefit ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.gold, modifier = Modifier.padding(top = 2.dp).size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(benefit.title, style = ProLabel, color = colors.ink)
                                Text(benefit.detail, style = ProSmall, color = colors.inkSecondary, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        if (index < benefits.lastIndex) HorizontalDivider(color = colors.hairline, modifier = Modifier.padding(start = 30.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("YOUR MEMBERSHIP", style = ProSmall.copy(fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.SemiBold), color = colors.inkSecondary)
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { option ->
                            ProPlanCard(option, option.plan == selected, loaded, !busy && !entitled && option.price != null, colors) {
                                haptic.play(HapticFeedbackType.Selection)
                                onSelect(option.plan)
                            }
                        }
                    }
                    if (loaded && options.none { it.price != null }) {
                        Text("We couldn’t load the store prices.", style = ProSmall, color = colors.inkSecondary, modifier = Modifier.padding(top = 12.dp))
                        TextButton(onClick = onRetry, enabled = !busy) { Text("Reload prices", color = colors.gold) }
                    }
                    TextButton(
                        onClick = { details = !details },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { stateDescription = if (details) "Expanded" else "Collapsed" },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.inkSecondary),
                    ) {
                        Text("Everything included in Pro", style = ProSmall)
                        Spacer(Modifier.width(5.dp))
                        Icon(if (details) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(18.dp))
                    }
                    // Use no endless animation or visual pressure. This disclosure is user-controlled.
                    if (details) {
                        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            proIncludedDetails.forEach { benefit ->
                                Column {
                                    Text(benefit.title, style = ProLabel, color = colors.ink)
                                    Text(benefit.detail, style = ProSmall, color = colors.inkSecondary)
                                }
                            }
                        }
                    }
                    Text("Downloadable natal, compatibility and year-ahead reports are sold separately.",
                        style = ProSmall, color = colors.inkSecondary, modifier = Modifier.padding(top = 2.dp, bottom = 18.dp))
                }
                if (inlineFooter) footer()
            }
            if (!inlineFooter) footer()
        }
    }
}

@Composable
private fun ProPlanCard(option: ProPlanOption, selected: Boolean, loaded: Boolean, enabled: Boolean, colors: TodayColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val border = if (selected) colors.gold else colors.hairline
    val fill = if (selected) colors.gold.copy(alpha = if (colors.isDark) 0.10f else 0.065f) else colors.cardTop
    val stacked = LocalDensity.current.fontScale > 1.2f
    Column(
        Modifier.fillMaxWidth().clip(shape).background(fill).border(if (selected) 1.5.dp else 1.dp, border, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(18.dp).border(1.dp, if (selected) colors.gold else colors.inkSecondary, CircleShape), contentAlignment = Alignment.Center) {
                if (selected) Box(Modifier.size(8.dp).background(colors.gold, CircleShape))
            }
            Spacer(Modifier.width(10.dp))
            Text(option.plan.title, style = ProLabel, color = colors.ink, modifier = Modifier.weight(1f))
            if (!stacked) PlanPrice(option, loaded, colors)
        }
        if (stacked) Box(Modifier.padding(start = 28.dp, top = 6.dp)) { PlanPrice(option, loaded, colors) }
        Text(if (option.usdReference != null) "Google Play: ${option.price}" else option.detail, style = ProSmall, color = colors.inkSecondary, modifier = Modifier.padding(start = 28.dp, top = 3.dp))
        if (option.saving != null) {
            Text("Save ${option.saving}% vs monthly", style = ProSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.gold, modifier = Modifier.padding(start = 28.dp, top = 3.dp))
        }
    }
}

@Composable
private fun PlanPrice(option: ProPlanOption, loaded: Boolean, colors: TodayColors) {
    Column(horizontalAlignment = Alignment.End) {
    Text(option.usdReference ?: option.price ?: if (loaded) "Unavailable" else "Loading…",
        style = ProLabel.copy(fontSize = 15.sp, fontFeatureSettings = "tnum"), color = colors.ink,
        modifier = Modifier.widthIn(max = 190.dp))
    if (option.usdReference != null) Text("US reference price", style = ProSmall, color = colors.inkSecondary)
    }
}

@Composable
private fun ProPurchaseFooter(
    option: ProPlanOption, busy: Boolean, processingLabel: String, entitled: Boolean,
    message: String?, isError: Boolean, loaded: Boolean, colors: TodayColors,
    onPurchase: () -> Unit, onRestore: () -> Unit, onTerms: () -> Unit, onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(OrbitaraTheme.colors.canvas).windowInsetsPadding(WindowInsets.navigationBars), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(color = colors.hairline)
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!message.isNullOrBlank()) Text(message, style = ProSmall,
                color = if (isError) MaterialTheme.colorScheme.error else colors.inkSecondary, textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
            Text(if (entitled) "Orbitara Pro is active on your account." else proRenewalDisclosure(option),
                style = ProSmall, color = colors.inkSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 10.dp))
            Button(
                onClick = if (entitled) onClose else onPurchase,
                enabled = !busy && (entitled || option.price != null),
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                shape = RoundedCornerShape(14.dp),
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
                    option.price == null -> if (loaded) "Prices unavailable" else "Loading prices…"
                    option.trial != null -> "Start ${option.trial}"
                    else -> "Continue with ${option.plan.title.lowercase()}"
                }, style = ProLabel.copy(fontSize = 15.sp), textAlign = TextAlign.Center)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                FooterLink("Restore", !busy, colors, onRestore)
                FooterLink("Terms", !busy, colors, onTerms)
                FooterLink("Privacy", !busy, colors, onTerms)
            }
        }
    }
}

@Composable
private fun FooterLink(label: String, enabled: Boolean, colors: TodayColors, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 14.dp)) {
        Text(label, style = ProSmall, color = colors.inkSecondary)
    }
}

internal val proIncludedDetails = listOf(
    ProBenefit("Ask & Deep Reading", "Up to ${com.orbitara.astrology.data.SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day, deeper answers and intimacy topics."),
    ProBenefit("Your chart, interpreted", "In-app interpretations for every planet and all 12 houses."),
    ProBenefit("Daily perspective", "Full daily readings, career and money guides, and planet stories."),
    ProBenefit("Personal discovery", "Three-card tarot, palm reading and numerology."),
    ProBenefit("Time to reset", "All Sound Sanctuary tones and Pro streak repair."),
)
