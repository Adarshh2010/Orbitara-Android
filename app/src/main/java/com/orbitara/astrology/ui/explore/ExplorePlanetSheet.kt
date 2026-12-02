package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.orbitara.astrology.data.withinSignDegreeLabel
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.PlanetTransitStory
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * One planet at a time, as a page you can read, in place of the old auto-advancing story.
 * Swipe sideways for the next planet. Each page: the planet, where it is, whether it is up
 * right now, what it means in plain English, what it means for this reader, and a way to
 * open an editable question about it in Ask.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanetSheet(
    stories: List<PlanetTransitStory>,
    planets: List<PlanetPosition>,
    startIndex: Int,
    userSign: String?,
    upNow: Set<String>,
    horizonLabel: String?,
    onAsk: (String) -> Unit,
    onDismiss: () -> Unit,
    /** The reader's rising sign (0 to 11) on the same zodiac as [planets]; null without a birth time. */
    risingSign: Int? = null,
) {
    val c = rememberTodayColors()
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, (stories.size - 1).coerceAtLeast(0))) { stories.size }
    ModalBottomSheet(
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OrbitaraTheme.colors.canvas,
    ) {
        // A fixed height, and each page scrolls inside it: planets have pages of different
        // lengths, and letting the sheet take each page's height resized it on every swipe,
        // which read as a bounce (the same fault On record had).
        HorizontalPager(
            state = pager,
            pageSpacing = 24.dp,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.8f),
        ) { page ->
            val story = stories[page]
            val body = planets.firstOrNull { it.name.equals(story.id, ignoreCase = true) }
            val sign = body?.let { WesternSky.sign(it) } ?: ""
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 44.dp)) {
                Box(Modifier.fillMaxWidth().height(248.dp), contentAlignment = Alignment.Center) {
                    when {
                        story.id == "moon" -> {
                            val angle = androidx.compose.runtime.remember { com.orbitara.astrology.data.LocalMoon.elongationDeg().toFloat() }
                            com.orbitara.astrology.ui.home.today.MoonFilm(elongation = { angle }, size = 220.dp)
                        }
                        com.orbitara.astrology.ui.components.PlanetMaps.has(story.id) ->
                            com.orbitara.astrology.ui.components.PlanetGlobe(story.id, size = if (story.id == "saturn") 380.dp else 220.dp)
                        else -> Image(
                            painter = painterResource(story.backgroundImageRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(200.dp).clip(CircleShape),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (horizonLabel != null && story.id in upNow) {
                        Mark("Up near $horizonLabel", strong = true)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(story.name, style = OrbitaraHeroHeadline.copy(fontSize = 40.sp, lineHeight = 46.sp), color = c.ink)
                    if (body != null && sign.isNotBlank()) {
                        // Degree only when the body has a real longitude; 0° would be invented.
                        val degree = if (body.withinSignDegreeLabel != null) "  ·  ${WesternSky.degree(body)}°" else ""
                        Text(
                            text = "In $sign$degree" + if (body.isRetrograde && story.id != "rahu" && story.id != "ketu") "  ·  retrograde" else "",
                            style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 28.sp, fontFeatureSettings = "lnum"),
                            color = c.inkSecondary,
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(story.slides.firstOrNull()?.description.orEmpty(), style = com.orbitara.astrology.ui.home.today.TodayReading, color = c.ink)
                // The reader's own house first: what this planet is doing in their life now.
                val house = houseFor(body, sign, userSign, risingSign)
                val impact = house?.let { com.orbitara.astrology.data.PlanetHouses.meaning(story.id, it) }
                if (house != null && impact != null) {
                    Spacer(Modifier.height(22.dp))
                    TodayHairline()
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "In your ${ordinal(house)} house",
                        style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 30.sp),
                        color = c.ink,
                    )
                    Text(
                        houseMeaning(house).replaceFirstChar(Char::uppercase),
                        style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 24.sp),
                        color = c.gold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(impact, style = com.orbitara.astrology.ui.home.today.TodayReading, color = c.ink)
                }
                Spacer(Modifier.height(18.dp))
                TodayHairline()
                Spacer(Modifier.height(14.dp))
                Mark("Astronomy")
                Spacer(Modifier.height(6.dp))
                Text(planetAstronomyFact(story.id), style = TodayBody.copy(fontSize = 15.sp, lineHeight = 24.sp), color = c.inkSecondary)
                Spacer(Modifier.height(10.dp))
                com.orbitara.astrology.ui.components.ReadableLink(
                    com.orbitara.astrology.data.readables.Readables.planetId(story.id), onAsk = onAsk,
                )
                Spacer(Modifier.height(24.dp))
                val placement = if (sign.isNotBlank()) "${story.name} in $sign" else story.name
                TodayPrimaryPill(
                    text = "Ask about ${story.name}",
                    onClick = {
                        onAsk(if (house != null) "What does ${story.name} in my ${ordinal(house)} house mean for me right now?" else "What does $placement mean for me right now?")
                    },
                )
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Text(
                        text = "${page + 1} of ${stories.size}",
                        style = TodayCaption.copy(fontSize = 12.sp),
                        color = c.inkMuted,
                    )
                }
            }
        }
    }
}

/** From the rising sign when there is a birth time, as everywhere else; otherwise from the Sun sign. */
private fun houseFor(body: PlanetPosition?, sign: String, userSign: String?, risingSign: Int?): Int? = when {
    body == null -> null
    risingSign != null && body.longitude != 0.0 ->
        com.orbitara.astrology.data.PlanetHouses.house((body.longitude / 30.0).toInt().mod(12), risingSign)
    userSign != null && sign.isNotBlank() -> houseFrom(userSign, sign)
    else -> null
}

private fun planetAstronomyFact(planetId: String): String =
    when (planetId.lowercase()) {
        "sun" -> "The centre of the solar system; anchors daylight and seasonal passage."
        "moon" -> "Earth's natural satellite; moves about 13° through the sky every 24 hours."
        "mercury" -> "Closest planet to the Sun; stays within 28° of it, visible near dawn or dusk."
        "venus" -> "The brightest planet; outshines all stars and appears as the morning or evening star."
        "mars" -> "The red planet; shines with a distinctive steady ochre glow from iron minerals on its surface."
        "jupiter" -> "The solar system's largest planet; outshines the brightest stars and is visible for months."
        "saturn" -> "The most distant naked-eye planet; celebrated for its vast ice-and-rock ring system."
        "uranus" -> "An ice giant planet; faint enough to require very dark skies or binoculars."
        "neptune" -> "The outermost major planet; always requires optical aid to resolve."
        "rahu", "ketu" -> "A point where the Moon's orbit crosses the Sun's apparent path. Eclipses happen near it."
        else -> "Tracked from the real sky, minute by minute."
    }
