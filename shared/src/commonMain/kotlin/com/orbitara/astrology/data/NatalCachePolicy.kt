package com.orbitara.astrology.data

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable private data class NatalCacheInput(val name: String, val year: String, val month: Int, val day: Int,
    val time: String, val zone: String?, val latitude: Double?, val longitude: Double?)
@Serializable private data class NatalCacheIdentity(val revision: String, val name: String, val year: Int, val month: Int, val day: Int,
    val time: String?, val zone: String?, val latitude: Double?, val longitude: Double?)

/** Versioned explorer-cache identity and reusable-position checks; never grants paid report access. */
object NatalCachePolicy {
    // Swift omits optional nil fields when encoding its Codable snapshot.
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true; explicitNulls = false }
    fun identityJson(input: String, revision: String): String? = runCatching {
        require(revision.isNotBlank())
        val value = json.decodeFromString<NatalCacheInput>(input)
        val year = value.year.toIntOrNull() ?: return null
        require(year in 1..9999)
        LocalDate(year, value.month, value.day)
        json.encodeToString(NatalCacheIdentity(revision, value.name, year, value.month, value.day,
            BirthClock.normalize(value.time), value.zone, value.latitude, value.longitude))
    }.getOrNull()
    fun reusable(input: String, snapshot: String): Boolean = runCatching {
        val value = json.decodeFromString<NatalCacheInput>(input)
        require(value.year.toInt() in 1..9999)
        LocalDate(value.year.toInt(), value.month, value.day)
        val chart = json.decodeFromString<NatalExplorerSnapshot>(snapshot)
        chart.calculation?.let {
            require(it.origin == "local" && it.referenceFrame == "tropical" &&
                it.isReusable() && it.calculatedAtMs in 1..253_402_300_799_999)
        }
        val bodies = chart.planets
        val required = setOf("Sun", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Rahu", "Ketu")
        val names = bodies.map { it.name }.toSet()
        require(names.containsAll(required) && names.all { it in required || it == "Moon" } && names.size == bodies.size)
        require(bodies.all { it.longitude.isFinite() && it.longitude >= 0.0 && it.longitude < 360.0 && it.sign == zodiacSigns[(it.longitude / 30).toInt()].name })
        require(bodies.any { it.longitude != 0.0 })
        require(chart.sun == bodies.first { it.name == "Sun" }.sign && chart.moon == bodies.firstOrNull { it.name == "Moon" }?.sign)
        val timeKnown = BirthClock.normalize(value.time) != null
        val zoneKnown = value.zone?.let { runCatching { TimeZone.of(it) }.isSuccess } == true
        val placesKnown = value.latitude?.let { it.isFinite() && it in -90.0..90.0 } == true && value.longitude?.let { it.isFinite() && it in -180.0..180.0 } == true
        require(chart.timeUnknown == !timeKnown && chart.hasHouses == (timeKnown && zoneKnown && placesKnown))
        if (!zoneKnown) require(chart.moon == null)
        if (zoneKnown && timeKnown) require(chart.moon != null)
        if (chart.hasHouses) {
            val asc = chart.ascendant ?: error("missing ascendant")
            require(asc.isFinite() && asc >= 0.0 && asc < 360.0 && chart.rising == zodiacSigns[(asc / 30).toInt()].name)
            require(chart.houses.map { it.number } == (1..12).toList() && bodies.all { it.house in 1..12 })
        } else require(chart.ascendant == null && chart.rising == null && chart.houses.isEmpty() && bodies.all { it.house == null })
        val points = listOfNotNull("Sun" to chart.sun, chart.moon?.let { "Moon" to it }, chart.rising?.let { "Rising" to it })
        require(chart.introduction.map { it.point to it.sign } == points && chart.introduction.all { it.body.isNotBlank() })
        val story = chart.story ?: error("missing story")
        require(story.sun == chart.sun && story.moon == chart.moon && story.chapters.isNotEmpty())
        require(story.name == com.orbitara.astrology.data.match.MatchStory.firstName(value.name))
        true
    }.getOrDefault(false)
}
