package com.orbitara.astrology.data

import kotlin.math.floor

/**
 * Builds the [YearForecast2027Data] the "Your 2027" screens pass around.
 *
 * ## What this no longer does
 *
 * It used to write about a thousand lines of year-ahead prose from templates: a "Saturn
 * ingress into Aries on April 18", a "Total Lunar Eclipse (Blood Moon)" on February 20,
 * Jupiter "entering Leo on June 27", a solar-return time of "14:32:08 UTC" for every reader,
 * and "Dawn Cast", "Earth", "Aries", "Taurus" and "Rohini" substituted whenever a birth detail
 * was missing. None of those events happens on those dates, and none of those defaults
 * belonged to the reader.
 *
 * None of it reached the reader either: the preview and the PDF are written by
 * [YearForecast2027DocumentBuilder] from the sky [Transit2027Engine] computes, and read only
 * the reader's name and birth date from here. It did, however, trigger a paid model call
 * (`/year-forecast-2027`) on every open of the paywall whose result was then discarded.
 *
 * So this now carries only what is true: who the reader is, their birth details exactly as
 * entered (blank when not entered), and the placements from their own chart. Everything
 * written about 2027 comes from the document builder.
 */
object YearForecast2027Engine {

    fun generate(userProfile: UserProfile, chart: NatalChartData): YearForecast2027Data {
        val name = normalizeDisplayName(userProfile.name).ifBlank { "You" }
        val birthDate = birthDateLabel(userProfile)

        val sun = chart.getPlanet("Sun")
        val moon = chart.getPlanet("Moon")
        val asc = chart.planets.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }

        // Blank, never a stand-in sign: an empty field reads as "not known", a default reads as fact.
        val sunSign = chart.sunSign.ifBlank { sun?.rasiName.orEmpty() }
        val moonSign = chart.moonSign.ifBlank { moon?.rasiName.orEmpty() }
        // The ascendant depends on the birth time; without one it is a guess.
        val hasTime = userProfile.birthTime.isNotBlank()
        val ascSign = if (hasTime) chart.ascendant.ifBlank { asc?.rasiName.orEmpty() } else ""

        val coords = chart.planets
            .filter { it.name.isNotBlank() && it.rasiName.isNotBlank() }
            .filter { hasTime || !it.name.equals("Ascendant", ignoreCase = true) }
            .map { p ->
                CoordinateRecord(
                    celestialBody = p.name,
                    sign = p.rasiName,
                    degreeDisplay = formatDeg(p.longitude),
                    house = if (hasTime && p.house > 0) "House ${p.house}" else "",
                )
            }

        return YearForecast2027Data(
            userName = name,
            birthDate = birthDate,
            birthTime = userProfile.birthTime.trim(),
            birthPlace = userProfile.birthPlace.trim(),
            sunSign = sunSign,
            sunDegree = sun?.longitude ?: 0.0,
            moonSign = moonSign,
            moonDegree = moon?.longitude ?: 0.0,
            ascendantSign = ascSign,
            ascendantDegree = if (hasTime) asc?.longitude ?: 0.0 else 0.0,
            nakshatra = moon?.nakshatraName.orEmpty(),
            personalYearNumber = 0,
            personalYearTheme = "",
            personalYearEssence = "",
            macroParadigmTitle = "",
            macroParadigmText = "",
            macroKeyTransits = emptyList(),
            dharmaTitle = "",
            dharmaHouseFocus = "",
            dharmaProse = "",
            dharmaAdvice = "",
            synastryTitle = "",
            synastryHouseFocus = "",
            synastryProse = "",
            synastryAdvice = "",
            abundanceTitle = "",
            abundanceHouseFocus = "",
            abundanceProse = "",
            abundanceAdvice = "",
            vitalityTitle = "",
            vitalityHouseFocus = "",
            vitalityProse = "",
            vitalityAdvice = "",
            monthlyForecasts = emptyList(),
            chronosCalendar = emptyList(),
            yearSynthesis = YearSynthesis2027(
                triumphsToAchieve = emptyList(),
                pitfallsToAvoid = emptyList(),
                goldenRule = "",
                archivalSealNumber = "",
                solarReturnIngressTime = "",
            ),
            personalAffirmation = "",
            blessingProse = "",
            coordinatesProvenance = coords,
        )
    }

    /** "15 July 1998", or blank when any part is missing. Read back by the PDF's date parser. */
    private fun birthDateLabel(p: UserProfile): String {
        val year = p.birthYear.trim().toIntOrNull() ?: return ""
        if (p.birthDay !in 1..31 || p.birthMonth !in 1..12) return ""
        return "${p.birthDay} ${MONTHS[p.birthMonth - 1]} $year"
    }

    private val MONTHS = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    private fun formatDeg(deg: Double): String {
        if (!deg.isFinite()) return ""
        val norm = ((deg % 30.0) + 30.0) % 30.0
        val d = floor(norm).toInt()
        val m = floor((norm - d) * 60.0).toInt().coerceIn(0, 59)
        return "$d° ${m.toString().padStart(2, '0')}'"
    }
}
