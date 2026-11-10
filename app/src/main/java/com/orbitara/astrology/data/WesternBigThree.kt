package com.orbitara.astrology.data

import android.content.Context

/**
 * The reader's Western (tropical) Sun, Moon and Rising, from the cached chart, no network.
 *
 * The chart is cast sidereal (Lahiri); adding the ayanamsa back to each longitude gives the
 * tropical sign, which is how Explore's big three is labelled. Rising only with a known birth
 * time; the Moon only when the chart has a real longitude. Anything missing is null, never guessed.
 */
object WesternBigThree {

    data class Signs(val sun: String?, val moon: String?, val rising: String?)

    /**
     * The real Sun sign from the cached chart, or null before the chart exists. The date table
     * behind [UserProfile.zodiacSign] is a day off for people born as the Sun changes sign; the
     * chart is not, and Profile's chart reads by it, so the whole app follows it once known.
     */
    fun sunFromChart(context: Context, profile: UserProfile): ZodiacSign? =
        of(context, profile, sunFallback = false)?.sun?.let { name -> zodiacSigns.firstOrNull { it.name.equals(name, ignoreCase = true) } }

    fun of(context: Context, profile: UserProfile): Signs? = of(context, profile, sunFallback = true)

    private fun of(context: Context, profile: UserProfile, sunFallback: Boolean): Signs? {
        val chart = runCatching { ChartCacheManager.getChart(context, profile) }.getOrNull() ?: return null
        val year = profile.birthYear.trim().toIntOrNull() ?: return null
        val birthDate = runCatching { java.time.LocalDate.of(year, profile.birthMonth, profile.birthDay) }.getOrNull()
            ?: return null
        val ayanamsa = runCatching {
            PlanetaryTransitEngine.ayanamsaAt(com.orbitara.astrology.data.reports.WesternCharts.jdOf(birthDate, 12.0))
        }.getOrNull() ?: return null

        fun tropicalSign(name: String): String? = chart.getPlanet(name)
            ?.longitude
            ?.takeIf { it != 0.0 && it.isFinite() }
            ?.let { com.orbitara.astrology.data.reports.WesternCharts.signOf(it + ayanamsa) }

        return Signs(
            sun = tropicalSign("Sun") ?: profile.zodiacSign?.name?.takeIf { sunFallback },
            moon = tropicalSign("Moon"),
            rising = if (profile.hasUnknownBirthTime()) null else tropicalSign("Ascendant"),
        )
    }
}
