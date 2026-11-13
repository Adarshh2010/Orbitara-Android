package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.readings.NumberStories
import com.orbitara.astrology.data.readings.SoulNumbers
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import java.text.Normalizer
import java.time.LocalDate
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * Numerology: Life Path, Soul Urge and Destiny numbers.
 *
 * Each number comes from the user's birth date or name. The page explains which details are missing.
 */
@Composable
fun SoulMetricsScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskQuestion: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Back, including the predictive back gesture, is handled by the PredictiveBackPage around
    // this screen in ExploreScreen.

    val c = rememberTodayColors()
    val palette = OrbitaraTheme.colors
    val isPro by SubscriptionManager.isPremiumUser

    val currentYear = LocalDate.now().year
    val reading = remember(userProfile, currentYear) {
        SoulNumbers.read(
            Normalizer.normalize(userProfile.name, Normalizer.Form.NFD),
            userProfile.birthDay, userProfile.birthMonth, userProfile.birthYear, currentYear,
        )
    }
    val results = reading.results

    val missing: List<String> = buildList {
        if (results.none { it.kind == NumberStories.Kind.LIFE_PATH }) add("Add your birth date in Profile to see your Life Path number.")
        if (userProfile.name.isBlank()) {
            add("Add your full name in Profile to see your Soul Urge and Destiny numbers.")
        } else if (results.none { it.kind == NumberStories.Kind.DESTINY }) {
            add("Soul Urge and Destiny are worked out from the letters A to Z, so they need your name written in the Latin alphabet.")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            // This page sits over Explore; swallow taps so they do not reach the page underneath.
            // A bare gesture detector, not clickable: clickable would merge the whole page into one
            // node for screen readers.
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("soul_metrics"),
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.55f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                    Icon(
                        imageVector = OrbitaraIcons.Close,
                        contentDescription = "Close",
                        tint = c.inkSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "READINGS", style = OrbitaraEyebrow, color = c.gold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Numerology",
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 40.sp,
                    lineHeight = 46.sp,
                ),
                color = c.ink,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "The way you move through life. What you want when nobody is asking. What you bring to the people around you. Three numbers, three sides of you.",
                style = TodayBody,
                color = c.inkSecondary,
            )

            Spacer(modifier = Modifier.height(28.dp))

            results.forEach { result ->
                TodayHairline()
                NumberSection(result = result, isPro = isPro)
            }

            if (isPro) {
                val together = reading.together(userProfile.name)
                if (together != null) {
                    TodayHairline()
                    Text("How the three fit together", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 39.sp), color = c.ink, modifier = Modifier.padding(top = 28.dp, bottom = 14.dp))
                    Text(together, style = TodayBody.copy(fontSize = 18.sp, lineHeight = 29.sp), color = c.ink)
                    Spacer(Modifier.height(28.dp))
                }
            } else if (results.isNotEmpty()) {
                TodayHairline()
                Spacer(Modifier.height(24.dp))
                Text("There’s another side to each number", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 39.sp), color = c.ink)
                Spacer(Modifier.height(12.dp))
                Text("Read the turning point in each chapter, a small idea to try, and how your three numbers fit together.", style = TodayBody, color = c.inkSecondary)
                Spacer(Modifier.height(18.dp))
                TodayPrimaryPill("Continue with Pro", onClick = {
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Numerology"))
                }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(28.dp))
            }

            if (missing.isNotEmpty()) {
                TodayHairline()
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = if (results.isEmpty()) "Nothing to calculate yet" else "Still missing",
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                    ),
                    color = c.ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                missing.forEach { line ->
                    Text(
                        text = line,
                        style = TodayBody,
                        color = c.inkSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            TodayHairline()

            if (results.isNotEmpty()) {
                Spacer(modifier = Modifier.height(28.dp))
                TodayPrimaryPill(
                    text = "Ask about my numbers",
                    onClick = {
                        SubscriptionManager.autoCategory.value = "Numerology"
                        onAskQuestion(reading.question())
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(20.dp))

                results.forEach { result ->
                    AskRow(
                        text = "Ask about my ${result.label} number",
                        onClick = {
                            SubscriptionManager.autoCategory.value =
                                if (result.kind == NumberStories.Kind.SOUL_URGE) "Soul Urge" else "Numerology"
                            onAskQuestion(result.question())
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            // Generous clearance so all texts and action buttons scroll completely clear of the floating navigation dock
            Spacer(modifier = Modifier.height(140.dp))
        }
    }
}

@Composable
private fun NumberSection(result: SoulNumbers.Result, isPro: Boolean) {
    val chapter = remember(result) { NumberStories.chapter(result.number, result.kind) } ?: return
    val c = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 22.dp)
    ) {
        Text(text = result.label.uppercase(), style = OrbitaraEyebrow, color = c.gold)
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = result.number.toString(),
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 56.sp,
                    lineHeight = 60.sp,
                ),
                color = c.ink,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = chapter.title,
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 21.sp,
                    lineHeight = 27.sp,
                ),
                color = c.inkSecondary,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(bottom = 8.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = chapter.opening, style = TodayBody.copy(fontSize = 18.sp, lineHeight = 29.sp), color = c.ink)
        NumberStories.lore(result.number)?.let { fact ->
            Spacer(Modifier.height(20.dp))
            TodayHairline()
            Spacer(Modifier.height(14.dp))
            Text("Worth knowing", style = OrbitaraEyebrow, color = c.gold)
            Spacer(Modifier.height(8.dp))
            Text(fact, style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 26.sp), color = c.inkSecondary)
            Spacer(Modifier.height(14.dp))
            TodayHairline()
        }
        if (isPro) {
            Spacer(Modifier.height(22.dp))
            Text("The part that takes practice", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 32.sp), color = c.ink)
            Spacer(Modifier.height(12.dp))
            Text(chapter.turningPoint, style = TodayBody.copy(fontSize = 18.sp, lineHeight = 29.sp), color = c.ink)
            Spacer(Modifier.height(20.dp))
            Text("Take this into your day", style = OrbitaraEyebrow, color = c.gold)
            Spacer(Modifier.height(10.dp))
            Text(chapter.practice, style = TodayBody, color = c.ink)
        }
    }
}

@Composable
private fun AskRow(text: String, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = TodayBody,
            color = c.ink,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = OrbitaraIcons.ChevronRight,
            contentDescription = null,
            tint = c.inkMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
