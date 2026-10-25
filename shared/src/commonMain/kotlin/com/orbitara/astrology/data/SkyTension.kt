package com.orbitara.astrology.data

/**
 * Whether today's sky is a tense one, and why, in plain words: the Moon squaring or opposing
 * Mars or Saturn, or Mars and Saturn squaring or opposing each other, within a few degrees.
 * Real positions from the app's own engine; null on an ordinary day.
 */
object SkyTension {

    fun today(jd: Double = PlanetaryTransitEngine.julianDay(kotlin.time.Clock.System.now().toEpochMilliseconds())): String? {
        val lon = runCatching { PlanetaryTransitEngine.tropicalLongitudes(jd) }.getOrNull() ?: return null
        fun hard(a: String, b: String, orb: Double): String? {
            val la = lon[a] ?: return null
            val lb = lon[b] ?: return null
            val sep = PlanetaryTransitEngine.angularSeparation(la, lb)
            return when {
                kotlin.math.abs(sep - 90.0) <= orb -> "squares"
                kotlin.math.abs(sep - 180.0) <= orb -> "opposes"
                else -> null
            }
        }
        hard("Moon", "Saturn", 6.0)?.let { return "The Moon $it Saturn today: things can feel heavier than they are." }
        hard("Moon", "Mars", 6.0)?.let { return "The Moon $it Mars today: tempers run quicker than usual." }
        hard("Mars", "Saturn", 3.0)?.let { return "Mars $it Saturn this week: push and resistance at once." }
        return null
    }
}
