package com.orbitara.astrology.data

import com.orbitara.astrology.data.readables.ReadableAngles
import com.orbitara.astrology.data.readables.Readables
import com.orbitara.astrology.data.readings.ChartStory
import com.orbitara.astrology.data.match.MatchStory
import com.orbitara.astrology.data.reports.ReportFacts
import kotlinx.datetime.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.floor

@Serializable data class NatalHouseSummary(val sanskrit: String, val title: String, val summary: String, val themes: List<String>)
@Serializable data class NatalInsight(val prediction: String, val strengths: String, val work: String, val caution: String, val advice: String)
@Serializable data class NatalPlanetDetail(
    val name: String, val sign: String, val longitude: Double, val retrograde: Boolean,
    val house: Int?, val degree: String?, val dignity: String?, val motion: String?, val nakshatra: String?, val nakshatraLord: String?,
    val insight: NatalInsight?, val question: String, val planetRead: String?, val houseRead: String?,
)
@Serializable data class NatalHouseDetail(val number: Int, val overview: NatalHouseSummary, val planets: List<String>, val question: String, val readable: String?)
@Serializable data class NatalAngleDetail(val first: String, val second: String, val label: String, val angle: Int, val orb: Double, val orbLabel: String, val readable: String?, val lead: String)
@Serializable data class NatalIntroPage(val point: String, val meaning: String, val sign: String, val line: String, val body: String, val moments: List<String>, val readable: String?)
@Serializable data class NatalStoryRow(val label: String, val text: String)
@Serializable data class NatalStoryBlock(val type: String, val text: String? = null, val title: String? = null, val rows: List<NatalStoryRow> = emptyList(), val items: List<String> = emptyList(), val score: Int? = null)
@Serializable data class NatalStoryChapter(val title: String, val blocks: List<NatalStoryBlock>, val next: String?)
@Serializable data class NatalStorySnapshot(val name: String?, val sun: String, val moon: String?, val title: String, val eyebrow: String, val lead: String, val minutes: Int, val chapters: List<NatalStoryChapter>, val closing: String)
@Serializable data class NatalExplorerSnapshot(
    val sun: String, val moon: String?, val rising: String?, val ascendant: Double?,
    val timeUnknown: Boolean, val hasHouses: Boolean, val note: String?,
    val planets: List<NatalPlanetDetail>, val houses: List<NatalHouseDetail>, val angles: List<NatalAngleDetail>,
    val introduction: List<NatalIntroPage>, val story: NatalStorySnapshot?,
    val calculation: ChartCalculation? = null,
    val wheelAspects: List<WheelAspectFact> = emptyList(),
)

/** Android's native chart content, with explicit missing-input rules at the platform boundary. */
object NatalExplorer {
    private val json = Json { encodeDefaults = true }

    fun chartJson(name: String, year: Int, month: Int, day: Int, time24: String?, zoneId: String?, latitude: Double?, longitude: Double?): String? =
        chart(name, year, month, day, time24, zoneId, latitude, longitude)?.let { json.encodeToString(it) }

    fun chart(name: String, year: Int, month: Int, day: Int, time24: String?, zoneId: String?, latitude: Double?, longitude: Double?, referenceForReport: Boolean = false): NatalExplorerSnapshot? {
        val date = runCatching { LocalDate(year, month, day) }.getOrNull() ?: return null
        if (year !in 1..9999) return null
        val time = BirthClock.normalize(time24)?.let { LocalTime.parse(it) }
        val zone = zoneId?.let { runCatching { TimeZone.of(it) }.getOrNull() }
        val reportBasis = if (referenceForReport) ReportFacts.chart(name, date.toString(), time24, zoneId, latitude, longitude) ?: return null else null
        val reportReference = referenceForReport && reportBasis?.hasBirthTime != true
        val placeKnown = latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0
        val housesKnown = placeKnown && time != null && zone != null && !reportReference
        val castTime = if (zone != null && !reportReference) time ?: LocalTime(12, 0) else LocalTime(12, 0)
        val castZone = if (reportReference) TimeZone.UTC else zone ?: TimeZone.UTC
        val offset = castZone.offsetAt(LocalDateTime(date, castTime).toInstant(castZone))
        val western = LocalNatalChart.cast(date, castTime.toString(), offset,
            if (placeKnown) latitude!! else 0.0, if (placeKnown) longitude!! else 0.0)?.westernView(date) ?: return null
        val moonCertain = if (reportBasis != null) reportBasis.moonCertain else if (zone == null) false else if (time != null) true else {
            fun moonSignAt(t: LocalTime): Int? {
                val instant = LocalDateTime(date, t).toInstant(zone)
                val jd = PlanetaryTransitEngine.julianDay(instant.toEpochMilliseconds())
                val lon = PlanetaryTransitEngine.tropicalLongitudeOf("Moon", jd) ?: return null
                return floor(((lon % 360.0) + 360.0) % 360.0 / 30.0).toInt()
            }
            val first = moonSignAt(LocalTime(0, 0))
            first != null && first == moonSignAt(LocalTime(23, 59, 59))
        }
        val bodies = western.plottableBodies().filter { it.longitude.isFinite() && (moonCertain || it.name != "Moon") }
            .map { it.copy(house = if (housesKnown) it.house else 0) }
        val sun = bodies.firstOrNull { it.name == "Sun" }?.rasiName ?: return null
        val moon = bodies.firstOrNull { it.name == "Moon" }?.rasiName
        val ascendant = if (housesKnown) western.planets.firstOrNull { it.name == "Ascendant" }?.longitude?.takeIf { it.isFinite() } else null
        val rising = western.ascendant.takeIf { housesKnown && ascendant != null && it.isNotBlank() }
        val basisNote = when {
            reportReference -> "Noon UTC reference. Your birth time, birth-place time zone or coordinates are incomplete. Rising and houses aren't established."
            zone == null -> "Your birth-place time zone is missing. Positions are shown for 12:00 UTC. Add your birth details in Profile to calculate your rising sign and houses."
            time == null -> "Cast for 12:00 in your birth place's time zone. Add your birth time in Profile to calculate your rising sign and houses."
            !placeKnown -> "Add your birth place in Profile to calculate your rising sign and houses."
            else -> null
        }
        val note = listOfNotNull(basisNote,
            if (!moonCertain) "Your Moon sign is not confirmed until the missing birth details are added." else null).joinToString(" ").takeIf { it.isNotEmpty() }
        val planets = bodies.map(::planet)
        val houses = if (rising != null) (1..12).map { house(it, planets) } else emptyList()
        val aspects = AspectEngine.calculateAspects(bodies).filter {
            setOf(it.planet1.name.lowercase(), it.planet2.name.lowercase()) != setOf("rahu", "ketu") &&
                it.planet1.withinSignDegreeLabel != null && it.planet2.withinSignDegreeLabel != null
        }
        val angles = aspects.take(6).map {
            val tenths = floor(it.orb * 10.0 + 0.5).toInt()
            NatalAngleDetail(it.planet1.name, it.planet2.name, it.type.label, it.type.angle.toInt(), it.orb,
                "${tenths / 10}.${tenths % 10}° off", Readables.angleId(it.type.label),
                ReadableAngles.pairLead(it.type.label, it.planet1.name, it.planet2.name, it.orb))
        }
        val pages = listOf(SignReadings.Point.SUN to sun, SignReadings.Point.MOON to moon, SignReadings.Point.RISING to rising).mapNotNull { (point, sign) ->
            val reading = SignReadings.of(point, sign) ?: return@mapNotNull null
            NatalIntroPage(point.label, point.meaning, sign!!, reading.line, reading.body, reading.inLife, Readables.signId(sign))
        }
        return NatalExplorerSnapshot(sun, moon, rising, ascendant, time == null || reportReference, houses.isNotEmpty(), note,
            planets, houses, angles, pages, story(name, sun, moon, rising),
            western.calculation?.copy(referenceFrame = "tropical"), WheelAspects.facts(aspects))
    }

    fun planet(p: PlanetPosition): NatalPlanetDetail {
        val house = p.house.takeIf { it in 1..12 }
        val insight = house?.let { PlanetHouseInterpretations.getInsight(p.name, it) }?.takeUnless { isGenericInsight(it, house!!) }
        val written = insight?.let { NatalInsight(it.prediction, it.superpower, it.wealthAndCareer, it.watchOut, it.karmicAdvice) }
        val sign = p.rasiName
        val question = "Tell me about my ${p.name}" + (if (sign.isNotBlank()) " in $sign" else "") +
            (house?.let { " in house $it" } ?: "") + " in my birth chart. How does it shape my personality, work and relationships?"
        val node = p.name.equals("Rahu", true) || p.name.equals("Ketu", true)
        return NatalPlanetDetail(p.name, sign, p.longitude, p.isRetrograde, house, p.withinSignDegreeLabel,
            classicalDignity(p), if (p.isRetrograde && !node) "retrograde" else null,
            p.nakshatraName.takeIf { it.isNotBlank() }, p.nakshatraLord.takeIf { it.isNotBlank() }, written, question,
            Readables.planetId(p.name), house?.let(Readables::houseId))
    }

    fun house(number: Int, planets: List<NatalPlanetDetail>): NatalHouseDetail {
        require(number in 1..12)
        val overview = PlanetHouseInterpretations.getHouseOverview(number)
        val names = planets.filter { it.house == number }.map { it.name }
        val question = if (names.isNotEmpty()) "What does having ${names.joinToString(", ")} in house $number (${overview.sanskrit}, ${overview.title}) of my birth chart mean for me?"
            else "My house $number (${overview.sanskrit}, ${overview.title}) has no planets in my birth chart. How should I read it?"
        return NatalHouseDetail(number, NatalHouseSummary(overview.sanskrit, overview.title, overview.summary, overview.keyThemes), names, question, Readables.houseId(number))
    }

    fun storyJson(name: String, sun: String?, moon: String?, rising: String?): String? = story(name, sun, moon, rising)?.let { json.encodeToString(it) }
    fun story(name: String, sun: String?, moon: String?, rising: String?): NatalStorySnapshot? {
        val s = ChartStory.build(name, sun, moon, rising) ?: return null
        return NatalStorySnapshot(s.name, s.sun, s.moon, s.title, s.eyebrow, s.lead, s.minutes,
            s.chapters.map { ch -> NatalStoryChapter(ch.title, ch.blocks.map { block -> when (block) {
                is MatchStory.Block.Lead -> NatalStoryBlock("lead", block.text)
                is MatchStory.Block.Para -> NatalStoryBlock("paragraph", block.text)
                is MatchStory.Block.Heading -> NatalStoryBlock("heading", block.text)
                is MatchStory.Block.Pull -> NatalStoryBlock("pull", block.text)
                is MatchStory.Block.Facts -> NatalStoryBlock("facts", rows = block.rows.map { NatalStoryRow(it.first, it.second) })
                is MatchStory.Block.Recognise -> NatalStoryBlock("recognise", title = block.title, items = block.items)
                is MatchStory.Block.Sky -> NatalStoryBlock("sky", block.text, block.title)
                is MatchStory.Block.Score -> NatalStoryBlock("score", block.text, block.label, score = block.score)
            } }, ch.next) }, s.closing)
    }
}
