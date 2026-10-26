package com.orbitara.astrology.data

import com.orbitara.astrology.data.reports.WesternChart
import com.orbitara.astrology.data.reports.WesternCharts
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

/**
 * The reader's own transit of the day: which moving planet is closest to an exact angle with one
 * of their personal points today, and the hand-written line for it from [TransitLines].
 *
 * Everything is computed on the phone from the same ephemeris as the chart, in the Western
 * (tropical) zodiac, at noon UTC. The receipt ("MARS SQUARE YOUR MOON · ORB 1.2°") is the real
 * geometry, so the line can always show why it was chosen.
 *
 * Slow planets hold an angle for weeks, so the same contact could otherwise lead every day; the
 * pick rotates through the strongest three contacts by date, which keeps it true and fresh.
 */
internal object TodayTransit {

    data class Pick(
        val moving: String,
        val aspect: String,
        val point: String,
        val orb: Double,
        val easy: Boolean,
        val line: TransitLines.Line,
    ) {
        val receipt: String
            get() = "${moving.uppercase(Locale.ROOT)} ${aspect.uppercase(Locale.ROOT)} YOUR " +
                "${(if (point == "Rising") "RISING" else point).uppercase(Locale.ROOT)} · ORB ${"%.1f".format(Locale.ROOT, orb)}°"
    }

    private val MOVING = listOf("Sun", "Mercury", "Venus", "Mars", "Jupiter", "Saturn")
    private val POINTS = listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Rising")

    private val ORB = mapOf("Sun" to 1.5, "Mercury" to 2.0, "Venus" to 2.0, "Mars" to 2.0, "Jupiter" to 1.5, "Saturn" to 1.5)
    private val WEIGHT = mapOf("Sun" to 2.0, "Mercury" to 2.0, "Venus" to 3.0, "Mars" to 4.0, "Jupiter" to 5.0, "Saturn" to 6.0)
    private val POINT_WEIGHT = mapOf("Sun" to 1.2, "Moon" to 1.2, "Rising" to 1.2, "Mercury" to 1.0, "Venus" to 1.0, "Mars" to 1.0)

    private val ASPECTS = listOf(0.0 to "conjunct", 60.0 to "sextile", 90.0 to "square", 120.0 to "trine", 180.0 to "opposite")

    /** Angular distance 0..180 between two longitudes. */
    internal fun separation(a: Double, b: Double): Double {
        val d = abs(((a - b) % 360.0 + 360.0) % 360.0)
        return if (d > 180.0) 360.0 - d else d
    }

    /** A conjunction is easy for the benefic and neutral planets and hard for Mars and Saturn. */
    internal fun isEasy(moving: String, aspect: String): Boolean = when (aspect) {
        "sextile", "trine" -> true
        "square", "opposite" -> false
        else -> moving != "Mars" && moving != "Saturn"
    }

    /** Every contact in orb on [date], strongest first. */
    fun contacts(chart: WesternChart, date: LocalDate): List<Pick> {
        val jd = WesternCharts.jdOf(date, 12.0)
        val natal: Map<String, Double> = buildMap {
            for (p in POINTS) {
                val lon = when (p) {
                    "Rising" -> chart.rising?.longitude
                    "Moon" -> chart.moon?.longitude
                    else -> chart.placements[p]?.longitude
                }
                if (lon != null) put(p, lon)
            }
        }
        val scored = mutableListOf<Pair<Double, Pick>>()
        for (m in MOVING) {
            val t = PlanetaryTransitEngine.tropicalLongitudeOf(m, jd) ?: continue
            val limit = ORB.getValue(m)
            for ((point, n) in natal) {
                // The Sun moving over its own birth position is a birthday, not a transit.
                if (m == "Sun" && point == "Sun" && separation(t, n) < 1.0) continue
                val sep = separation(t, n)
                for ((angle, name) in ASPECTS) {
                    val orb = abs(sep - angle)
                    if (orb > limit) continue
                    val easy = isEasy(m, name)
                    val line = TransitLines.of(m, point, easy) ?: continue
                    val score = WEIGHT.getValue(m) * POINT_WEIGHT.getValue(point) * (1.0 - orb / limit + 0.1)
                    scored += score to Pick(m, name, point, orb, easy, line)
                }
            }
        }
        return scored.sortedByDescending { it.first }.map { it.second }
    }

    /** Today's contact, or null on the rare day nothing is in orb. */
    fun pick(chart: WesternChart, date: LocalDate = LocalDate.now()): Pick? {
        val all = contacts(chart, date)
        if (all.isEmpty()) return null
        val top = all.take(3)
        return top[(date.toEpochDay() % top.size).toInt()]
    }
}
