package com.orbitara.astrology.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Drawing facts from the chart engine, including its actual orb limit for line emphasis. */
@Serializable data class WheelAspectFact(
    val first: String, val second: String, val kind: String, val orb: Double, val maxOrb: Double,
)

object WheelAspects {
    private val json = Json { encodeDefaults = true }

    fun facts(aspects: List<PlanetAspect>): List<WheelAspectFact> = aspects.filter {
        it.type != AspectType.CONJUNCTION &&
            setOf(it.planet1.name.lowercase(), it.planet2.name.lowercase()) != setOf("rahu", "ketu") &&
            it.planet1.withinSignDegreeLabel != null && it.planet2.withinSignDegreeLabel != null &&
            it.planet1.name.trim().lowercase() !in CHART_ANGLE_NAMES &&
            it.planet2.name.trim().lowercase() !in CHART_ANGLE_NAMES
    }.map { WheelAspectFact(it.planet1.name, it.planet2.name, it.type.name.lowercase(), it.orb, it.type.maxOrb) }

    /** The welcome wheel has current ephemeris positions rather than a birth profile. */
    fun currentJson(names: List<String>, longitudes: List<Double>): String? {
        if (names.size != longitudes.size) return null
        val bodies = names.indices.map { PlanetPosition(name = names[it], longitude = longitudes[it]) }
            .filter { it.longitude.isFinite() && it.longitude != 0.0 && it.name.isNotBlank() &&
                it.name.trim().lowercase() !in CHART_ANGLE_NAMES }
        return json.encodeToString(facts(AspectEngine.calculateAspects(bodies)))
    }
}
