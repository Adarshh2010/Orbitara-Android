package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ZodiacSign
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors

@Composable
fun ZodiacDetailSheet(
    sign: ZodiacSign,
    isUserSign: Boolean = false,
    onDismiss: () -> Unit,
    onAskAboutSign: (String) -> Unit = {},
) {
    val c = rememberTodayColors()
    val scrollState = rememberScrollState()
    val key = sign.name.trim().lowercase()

    // Traditional ruler first, then the modern co-ruler Western astrology adds for three signs.
    val ruler = when (key) {
        "aries" -> "Mars"
        "taurus" -> "Venus"
        "gemini" -> "Mercury"
        "cancer" -> "Moon"
        "leo" -> "Sun"
        "virgo" -> "Mercury"
        "libra" -> "Venus"
        "scorpio" -> "Mars, Pluto"
        "sagittarius" -> "Jupiter"
        "capricorn" -> "Saturn"
        "aquarius" -> "Saturn, Uranus"
        "pisces" -> "Jupiter, Neptune"
        else -> null
    }
    val modality = when (key) {
        "aries", "cancer", "libra", "capricorn" -> "Cardinal"
        "taurus", "leo", "scorpio", "aquarius" -> "Fixed"
        "gemini", "virgo", "sagittarius", "pisces" -> "Mutable"
        else -> null
    }

    // Full-screen scrim; tapping outside the sheet closes it.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (c.isDark) 0.6f else 0.3f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(OrbitaraTheme.colors.canvas)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {} // taps on the sheet itself do not close it
                ),
        ) {
            EngravedSky(
                plate = SkyPlate.forSign(sign.name),
                placement = SkyPlacement.HeaderEnd,
                intensity = 0.7f,
                scrollPx = { scrollState.value },
            )

            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp)
                    .padding(top = 10.dp, bottom = navBarBottom + 148.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.inkMuted.copy(alpha = 0.35f)),
                )

                Spacer(modifier = Modifier.height(28.dp))

                TodayEyebrow(text = if (isUserSign) "Your Western sign" else "Western sign")
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = sign.name,
                        style = MaterialTheme.typography.serifDisplayLarge,
                        color = c.ink,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    ZodiacVectorGlyph(
                        signName = sign.name,
                        size = 26.dp,
                        tint = c.gold,
                        strokeWidth = 1.5.dp,
                        showGlow = false,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = sign.dateRange,
                    style = TodayCaption,
                    color = c.inkSecondary,
                )

                Spacer(modifier = Modifier.height(24.dp))
                TodayHairline()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SignFact(label = "Element", value = sign.element, modifier = Modifier.weight(1f))
                    if (modality != null) SignFact(label = "Mode", value = modality, modifier = Modifier.weight(1f))
                    if (ruler != null) SignFact(label = "Ruler", value = ruler, modifier = Modifier.weight(1f))
                }
                TodayHairline()

                Spacer(modifier = Modifier.height(24.dp))
                DetailSection("Personality")
                Text(text = sign.personality, style = TodayBody, color = c.ink)

                Spacer(modifier = Modifier.height(24.dp))
                DetailSection("Life theme")
                Text(text = sign.lifeTheme, style = TodayBody, color = c.ink)

                if (sign.careers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    DetailSection("Often drawn to")
                    Text(
                        text = sign.careers.joinToString(" · "),
                        style = TodayBody,
                        color = c.ink,
                    )
                }

                if (sign.famousPeople.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    DetailSection("Born under ${sign.name}")
                    Text(
                        text = sign.famousPeople.joinToString(" · "),
                        style = TodayBody,
                        color = c.ink,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Western signs follow the seasons (the tropical zodiac). Your Vedic chart uses the sidereal zodiac, so it can show the sign before this one.",
                    style = TodayCaption,
                    color = c.inkMuted,
                )
            }

            // Fixed floating action button docked perfectly above the BottomNavBar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                OrbitaraTheme.colors.canvas.copy(alpha = 0.92f),
                                OrbitaraTheme.colors.canvas,
                            )
                        )
                    )
                    .padding(horizontal = 24.dp)
                    .padding(top = 14.dp, bottom = navBarBottom + 86.dp)
            ) {
                TodayPrimaryPill(
                    text = "Ask about ${sign.name}",
                    onClick = {
                        onAskAboutSign("What is ${sign.name} like as a Sun sign, and how might it show up in my life?")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SignFact(label: String, value: String, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Column(modifier = modifier) {
        Text(
            text = label,
            style = TodayCaption.copy(fontSize = 12.sp),
            color = c.inkMuted,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = c.ink,
        )
    }
}

@Composable
private fun DetailSection(title: String) {
    TodayEyebrow(text = title)
    Spacer(modifier = Modifier.height(8.dp))
}
