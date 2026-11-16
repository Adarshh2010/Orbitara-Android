package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * One planet at a time, as a page you can read, in place of the old auto-advancing story.
 * Swipe sideways for the next planet. Each page: the planet, where it is, whether it is up
 * right now, what it means in plain English, what it means for this reader, and a way to
 * ask about it. The first four planets are free; the rest are Pro, as before.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanetSheet(
    stories: List<PlanetTransitStory>,
    planets: List<PlanetPosition>,
    startIndex: Int,
    isPremium: Boolean,
    userSign: String?,
    upNow: Set<String>,
    knowHorizon: Boolean,
    onAsk: (String) -> Unit,
    onUnlock: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = rememberTodayColors()
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, (stories.size - 1).coerceAtLeast(0))) { stories.size }
    ModalBottomSheet(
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
            val locked = story.isPremium && !isPremium
            val sign = body?.let { WesternSky.sign(it) } ?: ""
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 44.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(story.backgroundImageRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .border(0.8.dp, c.hairline, CircleShape),
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        val status = when {
                            !knowHorizon -> null
                            story.id in upNow -> "Up now"
                            story.id in setOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn") -> "Below the horizon"
                            else -> null
                        }
                        if (status != null) Mark(status, strong = story.id in upNow)
                        Text(story.name, style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 34.sp), color = c.ink)
                        if (body != null && sign.isNotBlank()) {
                            // Degree only when the body has a real longitude; 0° would be invented.
                            val degree = if (body.withinSignDegreeLabel != null) " · ${WesternSky.degree(body)}°" else ""
                            Text(
                                text = "in $sign$degree" + if (body.isRetrograde && story.id != "rahu" && story.id != "ketu") " · retrograde" else "",
                                style = TodayBody.copy(fontSize = 15.sp),
                                color = c.inkSecondary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                // Blur is ignored below Android 12, so locked text is cut short rather than blurred.
                if (locked) {
                    Text(
                        text = story.slides.firstOrNull()?.description.orEmpty(),
                        style = com.orbitara.astrology.ui.home.today.TodayReading,
                        color = c.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Column {
                        Text(
                            text = story.slides.firstOrNull()?.description.orEmpty(),
                            style = com.orbitara.astrology.ui.home.today.TodayReading,
                            color = c.ink,
                        )

                        Spacer(Modifier.height(18.dp))
                        TodayHairline()
                        Spacer(Modifier.height(14.dp))
                        Mark("Astronomy")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = planetAstronomyFact(story.id, story.id in upNow),
                            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 24.sp),
                            color = c.inkSecondary,
                        )

                        forYouLine(story.name, sign, userSign)?.let { line ->
                            Spacer(Modifier.height(18.dp))
                            TodayHairline()
                            Spacer(Modifier.height(14.dp))
                            Mark("Your house")
                            Spacer(Modifier.height(6.dp))
                            Text(line, style = TodayBody.copy(fontSize = 15.sp, lineHeight = 24.sp), color = c.ink)
                        }
                    }
                }
                if (!locked) {
                    Spacer(Modifier.height(10.dp))
                    com.orbitara.astrology.ui.components.ReadableLink(
                        com.orbitara.astrology.data.readables.Readables.planetId(story.id), onAsk = onAsk,
                    )
                }
                Spacer(Modifier.height(24.dp))
                if (locked) {
                    TodayPrimaryPill(text = "Read ${story.name}'s story with Pro", onClick = onUnlock)
                } else {
                    TodayPrimaryPill(
                        text = "See how this affects you",
                        onClick = {
                            onAsk(
                                if (sign.isNotBlank()) "What does ${story.name} in $sign mean for me right now?"
                                else "What does ${story.name} mean for me right now?"
                            )
                        },
                    )
                }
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

private fun planetAstronomyFact(planetId: String, isUpNow: Boolean): String {
    val base = when (planetId.lowercase()) {
        "sun" -> "The centre of the solar system; anchors daylight and seasonal passage."
        "moon" -> "Earth's natural satellite; moves about 13° through the sky every 24 hours."
        "mercury" -> "Closest planet to the Sun; stays within 28° of it, visible near dawn or dusk."
        "venus" -> "The brightest planet; outshines all stars and appears as the morning or evening star."
        "mars" -> "The red planet; shines with a distinctive steady ochre glow from iron minerals on its surface."
        "jupiter" -> "The solar system's largest planet; outshines the brightest stars and is visible for months."
        "saturn" -> "The most distant naked-eye planet; celebrated for its vast ice-and-rock ring system."
        "uranus" -> "An ice giant planet; faint enough to require very dark skies or binoculars."
        "neptune" -> "The outermost major planet; always requires optical aid to resolve."
        "rahu", "ketu" -> return "Not a body but a point: where the Moon's orbit crosses the Sun's yearly path. Eclipses happen near it."
        else -> "Tracked from the real sky, minute by minute."
    }
    val horizon = if (isUpNow) " Visible above your horizon now." else " Currently below your horizon."
    return base + horizon
}
