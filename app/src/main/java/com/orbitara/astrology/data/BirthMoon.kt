package com.orbitara.astrology.data

/** The Moon as it looked when the reader was born, from the Sun and Moon of their own chart. */
data class BirthMoon(val angle: Float, val phase: String, val percent: Int) {
    companion object {
        fun of(chart: NatalChartData?): BirthMoon? {
            val sun = chart?.getPlanet("Sun")?.longitude?.takeIf { it != 0.0 && it.isFinite() } ?: return null
            val moon = chart.getPlanet("Moon")?.longitude?.takeIf { it != 0.0 && it.isFinite() } ?: return null
            return at((moon - sun).mod(360.0))
        }

        /** From the date alone, at noon: right to within a few hours of the Moon's slow change. */
        fun on(date: java.time.LocalDate): BirthMoon = at(
            LocalMoon.elongationDeg(
                PlanetaryTransitEngine.julianDay(date.atTime(12, 0).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()),
            ),
        )

        private fun at(angle: Double) = BirthMoon(
            angle.toFloat(),
            LocalMoon.phaseNameFor(angle).lowercase().replaceFirstChar { it.uppercase() },
            Math.round((1.0 - Math.cos(Math.toRadians(angle))) / 2.0 * 100).toInt(),
        )
    }
}
