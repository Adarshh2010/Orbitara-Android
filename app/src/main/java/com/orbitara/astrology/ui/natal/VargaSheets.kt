package com.orbitara.astrology.ui.natal

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PlanetHouseInterpretations
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.SkyAhead
import com.orbitara.astrology.data.VargaCharts
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.ui.components.sheetMaxHeight
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodayReading
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/** What one house of the Navamsa or Dashamsa means, the planets in it, and a way to ask. */
@Composable
internal fun VargaHouseSheet(
    kind: VargaCharts.Kind,
    house: Int,
    planets: List<PlanetPosition>,
    onPlanet: (PlanetPosition) -> Unit,
    onAsk: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = rememberTodayColors()
    val overview = PlanetHouseInterpretations.getHouseOverview(house)
    Column(Modifier.fillMaxWidth().sheetMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding()
        .padding(top = 12.dp, bottom = 32.dp).padding(horizontal = 24.dp)) {
        SheetTopBar(onClose = onDismiss)
        TodayEyebrow("${kind.label} · House $house")
        Spacer(Modifier.height(6.dp))
        Text(overview.title, style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 35.sp), color = c.ink)
        Spacer(Modifier.height(12.dp))
        Text(houseFocus(kind, house), style = TodayReading, color = c.ink)
        Spacer(Modifier.height(20.dp))
        TodayHairline()
        if (planets.isEmpty()) {
            Text("No planets sit here. It is read through its sign and that sign's ruler.", style = TodayBody, color = c.inkSecondary,
                modifier = Modifier.padding(vertical = 16.dp))
        } else planets.forEach { p ->
            Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                Text("${p.name} in ${p.rasiName}", style = TodayBody.copy(fontSize = 18.sp), color = c.ink)
                classicalDignity(p)?.let { Text(it, style = TodayCaption, color = c.gold) }
                androidx.compose.material3.TextButton(onClick = { onPlanet(p) }) { Text("What it means", color = c.gold) }
            }
            TodayHairline()
        }
        Spacer(Modifier.height(20.dp))
        TodayPrimaryPill("Ask about this house", onClick = { onAsk(VargaCharts.question(kind, house, planets.map { it.name })) },
            modifier = Modifier.fillMaxWidth())
    }
}

/** One planet of the Navamsa or Dashamsa: its sign, its strength there, and what that tells. */
@Composable
internal fun VargaPlanetSheet(
    kind: VargaCharts.Kind,
    planet: PlanetPosition,
    birth: PlanetPosition?,
    onAsk: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth().sheetMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding()
        .padding(top = 12.dp, bottom = 32.dp).padding(horizontal = 24.dp)) {
        SheetTopBar(onClose = onDismiss)
        val body = planet.name.lowercase()
        if (com.orbitara.astrology.ui.components.hasSkyBody(body)) {
            com.orbitara.astrology.ui.components.SkyThumb(body, 56.dp, Modifier.padding(bottom = 12.dp), moonAngle = 180f, still = true)
        }
        TodayEyebrow("${kind.label} · House ${planet.house}")
        Spacer(Modifier.height(6.dp))
        Text("${planet.name} in ${planet.rasiName}", style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 35.sp), color = c.ink)
        birth?.let { Text("In your birth chart: ${it.rasiName}", style = TodayCaption, color = c.inkSecondary) }
        Spacer(Modifier.height(12.dp))
        val strength = buildList {
            classicalDignity(planet)?.let(::add)
            if (birth != null && kind == VargaCharts.Kind.NAVAMSA && VargaCharts.vargottama(birth))
                add("Vargottama: the same sign in your birth chart and Navamsa, which tradition counts as a strong, steady planet.")
        }
        strength.forEach { Text(it, style = TodayBody, color = c.gold, modifier = Modifier.padding(bottom = 6.dp)) }
        PLANET_STANDS_FOR[body]?.let { Text(it, style = TodayReading, color = c.ink, modifier = Modifier.padding(top = 6.dp)) }
        Text(houseFocus(kind, planet.house), style = TodayReading, color = c.ink, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(20.dp))
        TodayPrimaryPill("Ask what this means for me", onClick = {
            onAsk("In my ${kind.label} chart, ${planet.name} is in ${planet.rasiName} in the ${SkyAhead.ordinal(planet.house)} house" +
                (birth?.let { ", and in ${it.rasiName} in my birth chart" } ?: "") + ". What does that mean for me?")
        }, modifier = Modifier.fillMaxWidth())
    }
}

/** What each body stands for, in any chart. */
private val PLANET_STANDS_FOR = mapOf(
    "sun" to "The Sun is you at your core: your purpose, your confidence and how you shine.",
    "moon" to "The Moon is your mind and feelings: what comforts you and how you react.",
    "mercury" to "Mercury is how you think, speak, learn and trade.",
    "venus" to "Venus is love, beauty, pleasure and what you value. In the Navamsa it speaks strongly of your partner.",
    "mars" to "Mars is your drive, courage and how you fight for what you want.",
    "jupiter" to "Jupiter is wisdom, growth, teachers and good fortune.",
    "saturn" to "Saturn is duty, patience and the slow work that lasts.",
    "rahu" to "Rahu is hunger for more: what you chase in this life, often new and unfamiliar.",
    "ketu" to "Ketu is what you already know deeply and are learning to let go of.",
)

private fun houseFocus(kind: VargaCharts.Kind, house: Int): String {
    val theme = SkyAhead.HOUSE_THEMES[house - 1]
    return when (kind) {
        VargaCharts.Kind.NAVAMSA -> when (house) {
            1 -> "The 1st house of your Navamsa is your inner self and how you grow into your strengths with age."
            7 -> "The 7th house of your Navamsa is the main place astrologers look for marriage: the kind of partner and the bond you build."
            else -> "In your Navamsa, the ${SkyAhead.ordinal(house)} house speaks of $theme, read for its deeper, later-life side and for your partnership."
        }
        VargaCharts.Kind.DASHAMSA -> when (house) {
            10 -> "The 10th house of your Dashamsa is the heart of your career: what you are known for and the work that lifts you."
            1 -> "The 1st house of your Dashamsa is how you carry yourself at work and the role you naturally take."
            else -> "In your Dashamsa, the ${SkyAhead.ordinal(house)} house shows $theme as it plays out in your work and career."
        }
        VargaCharts.Kind.MOON -> "Counted from your Moon, the ${SkyAhead.ordinal(house)} house is $theme, as you feel it from the inside."
        VargaCharts.Kind.BIRTH -> "The ${SkyAhead.ordinal(house)} house is $theme."
    }
}
