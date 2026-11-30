package com.orbitara.astrology.ios

import com.orbitara.astrology.data.AspectEngine
import com.orbitara.astrology.data.KundaliChartLayout
import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.VimshottariDasha
import com.orbitara.astrology.data.formatOneDecimal
import com.orbitara.astrology.data.plottableBodies
import com.orbitara.astrology.data.reports.NatalSigns
import com.orbitara.astrology.data.westernView
import com.orbitara.astrology.data.withinSignDegreeLabel
import kotlinx.datetime.LocalDate

/**
 * The chart facts Ask reads, written exactly as Android's askNatalChartFacts writes them for a
 * chart cast at a known birth minute: Vedic placements with degrees, nakshatras and their lords,
 * the sign and traditional ruler of all 12 houses, Western placements and houses, and the five
 * calculated aspects with their orbs. Only calculated values appear.
 */
object AskChartFacts {
    fun facts(chart: NatalChartData, year: Int, month: Int, day: Int): String {
        val bodies = chart.plottableBodies()
        val housesKnown = chart.ascendant.isNotBlank() &&
            chart.getPlanet("Ascendant")?.longitude?.let { it.isFinite() && it != 0.0 } == true
        val rising = if (housesKnown) KundaliChartLayout.ascendantRashi(chart) else null
        val western = chart.westernView(runCatching { LocalDate(year, month, day) }.getOrNull())
        val westernHouses = rising != null && western.ascendant.isNotBlank() &&
            western.getPlanet("Ascendant")?.longitude?.let { it.isFinite() && it != 0.0 } == true

        return buildString {
            appendLine("Verified Natal Chart: Vedic (sidereal, Lahiri):")
            if (rising != null) {
                val degree = chart.getPlanet("Ascendant")?.withinSignDegreeLabel?.let { " $it" }.orEmpty()
                appendLine("Ascendant: ${KundaliChartLayout.signLabel(rising)}$degree")
            }
            for (body in bodies) {
                val sign = NatalSigns.signOf(body) ?: continue
                append("${body.name}: $sign")
                body.withinSignDegreeLabel?.let { append(" $it") }
                if (body.longitude.isFinite() && body.longitude != 0.0) {
                    val nakshatra = body.nakshatraName.ifBlank { VimshottariDasha.nakshatraName(body.longitude) }
                    val lord = body.nakshatraLord.ifBlank { VimshottariDasha.nakshatraLord(body.longitude) }
                    append(", $nakshatra (lord $lord)")
                }
                if (rising != null && body.house in 1..12) append(", house ${body.house}")
                if (body.isRetrograde) append(", retrograde")
                appendLine()
            }
            if (rising != null) {
                appendLine("Vedic whole-sign house signs and traditional rulers:")
                appendLine((1..12).joinToString("; ") { house ->
                    val sign = KundaliChartLayout.signInHouse(rising, house)
                    "$house ${KundaliChartLayout.signLabel(sign)} — ${LocalNatalChart.signRuler(sign)}"
                })
            }
            val westernBodies = bodies.mapNotNull { body ->
                val placement = western.getPlanet(body.name) ?: return@mapNotNull null
                if (placement.longitude == 0.0 || !placement.longitude.isFinite()) return@mapNotNull null
                val degree = placement.withinSignDegreeLabel?.let { " $it" }.orEmpty()
                val house = if (westernHouses && placement.house in 1..12) " (house ${placement.house})" else ""
                "${placement.name} ${placement.rasiName}$degree$house"
            }
            if (westernBodies.isNotEmpty()) {
                append("Western natal placements (tropical): ")
                append(westernBodies.joinToString("; "))
                if (westernHouses) {
                    append("; Rising ${western.ascendant}")
                    western.getPlanet("Ascendant")?.withinSignDegreeLabel?.let { append(" $it") }
                }
                appendLine()
            }
            val positioned = bodies.filter { it.longitude.isFinite() && it.longitude in 0.0..<360.0 && it.longitude != 0.0 }
            val aspects = AspectEngine.calculateAspects(positioned).filterNot {
                setOf(it.planet1.name.lowercase(), it.planet2.name.lowercase()) == setOf("rahu", "ketu")
            }
            if (aspects.isNotEmpty()) {
                appendLine("Calculated natal angular aspects (conjunction, sextile, square, trine or opposition):")
                appendLine(aspects.joinToString("; ") {
                    "${it.planet1.name} ${it.type.label.lowercase()} ${it.planet2.name} (${formatOneDecimal(it.orb)}° orb)"
                })
            }
        }.trimEnd()
    }
}
