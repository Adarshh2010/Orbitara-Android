package com.orbitara.astrology.ui.onboarding

import com.orbitara.astrology.data.*
import kotlin.math.*

/** The film illustrates supplied coordinates. Its questions are astrological reflection, not calculated personality facts. */
internal data class FilmChapter(
    val label: String,
    val title: String,
    val equations: List<String>,
    val result: String?,
    val detail: String,
    val question: String?,
    val questionLabel: String = "A QUESTION TO TAKE WITH YOU",
)

internal object CalculationFilmStory {
    private fun n(value: Double, places: Int = 2) = CalculationStory.number(value, places)
    private fun angle(value: Double) = ((value % 360.0) + 360.0) % 360.0
    private fun coordinate(value: Double, latitude: Boolean) =
        "${n(abs(value))}° ${if (latitude) { if (value < 0) "S" else "N" } else { if (value < 0) "W" else "E" }}"

    fun chapter(scene: Int, profile: UserProfile, metadata: ChartCalculation?, chart: NatalChartData?): FilmChapter {
        val knownTime = !profile.hasUnknownBirthTime()
        val sun = chart?.getPlanet("Sun")?.takeIf { it.longitude.isFinite() }
        val moon = chart?.getPlanet("Moon")?.takeIf { it.longitude.isFinite() }
        val rising = chart?.getPlanet("Ascendant")?.takeIf { knownTime && it.longitude.isFinite() }
        return when (scene) {
            0 -> {
                val lat = metadata?.birthLatitude?.takeIf { it.isFinite() }
                val lon = metadata?.birthLongitude?.takeIf { it.isFinite() }
                val coordinates = if (lat != null && lon != null) "φ = ${n(lat, 4)}°\nλ = ${n(lon, 4)}°" else null
                FilmChapter("YOUR COORDINATES", "It starts\nwith you.",
                    listOf("φ = latitude\nλ = longitude", coordinates ?: "Your place, on the globe",
                        if (coordinates != null) "(φ, λ) → your birthplace" else "Resolving your coordinates"),
                    profile.birthPlace.takeIf { it.isNotBlank() },
                    if (lat != null && lon != null) coordinate(lat, true) + "   /   " + coordinate(lon, false) else "Finding the place your story began",
                    "One place. One beginning.", "THE STARTING POINT")
            }
            1 -> {
                val jd = metadata?.birthJulianDay?.takeIf { it.isFinite() }
                val epoch = jd?.let { ((it - 2_440_587.5) * 86_400_000.0).roundToLong() }
                FilmChapter("YOUR BIRTH MOMENT", "Time becomes\na number.",
                    listOf("UTC = local time − ΔUTC",
                        "JD = tUTC ÷ 86,400,000\n+ 2,440,587.5",
                        if (jd != null) "tUTC = $epoch ms\nJD = ${n(jd, 5)}" else "Aligning the birth moment"),
                    jd?.let { n(it, 5) },
                    if (!knownTime) "JULIAN DATE / NOON REFERENCE" else metadata?.birthUtcOffset?.let { "JULIAN DATE / UTC $it" } ?: "JULIAN DATE",
                    "The sky keeps its own kind of time.", "YOUR MOMENT IN THE SKY")
            }
            2 -> {
                val projection = sun?.let { CalculationStory.projection(it.longitude) }
                FilmChapter("YOUR SUN", "What pulls\nyou forward?",
                    listOf("x = cos λ     y = sin λ",
                        projection?.let { "x ≈ ${n(it.x, 4)}\ny ≈ ${n(it.y, 4)}" } ?: "Mapping the solar coordinates",
                        sun?.let { "λ = atan2(y, x) mod 360°\nλ ≈ ${n(angle(it.longitude))}°" } ?: "Waiting for the Sun’s position"),
                    sun?.rasiName?.takeIf { it.isNotBlank() }, placementDetail(sun),
                    sun?.rasiName?.let { sunQuestions[it] }, "A QUESTION FROM YOUR SUN")
            }
            3 -> {
                val separation = if (sun != null && moon != null) CalculationStory.separation(sun.longitude, moon.longitude) else null
                val d = if (sun != null && moon != null) abs(angle(moon.longitude) - angle(sun.longitude)) else null
                val equations = if (separation != null && d != null) listOf(
                    "d = |λMoon − λSun|\nψ = min(d, 360° − d)",
                    "d = |${n(angle(moon!!.longitude))}° − ${n(angle(sun!!.longitude))}°|\nψ = min(${n(d)}°, ${n(360 - d)}°)",
                    "ψ = ${n(separation)}°\nλMoon = ${n(angle(moon.longitude))}°"
                ) else listOf("sign = ⌊λ ÷ 30°⌋", "degree = λ mod 30°",
                    moon?.let { CalculationStory.signEquation(it.longitude).orEmpty() } ?: "Waiting for the Moon’s position")
                FilmChapter("YOUR MOON", "What stays\nunspoken?", equations,
                    moon?.rasiName?.takeIf { it.isNotBlank() },
                    if (knownTime) placementDetail(moon) else "NOON REFERENCE / BIRTH TIME CAN CHANGE THIS",
                    moon?.rasiName?.let { moonQuestions[it] }, "A QUESTION FROM YOUR MOON")
            }
            4 -> {
                val longitude = rising?.longitude?.let(::angle)
                val index = longitude?.let { floor(it / 30).toInt() }
                val sign = chart?.ascendant?.takeIf { knownTime && it.isNotBlank() }
                FilmChapter(if (knownTime) "YOUR RISING" else "THE EASTERN HORIZON",
                    if (knownTime) "Before you\nsay a word." else "One detail\nstays open.",
                    if (!knownTime) listOf("1 rotation = 360°", "24 hours → a turning horizon", "Birth time → Rising sign")
                    else listOf("n = ⌊λASC ÷ 30°⌋\nr = λASC − 30° × n",
                        if (longitude != null && index != null) "n = ⌊${n(longitude)}° ÷ 30°⌋ = $index\nr = ${n(longitude)}° − 30° × $index" else "Locating the eastern horizon",
                        longitude?.let { CalculationStory.signEquation(it).orEmpty() } ?: "Mapping the horizon to your chart"),
                    if (knownTime) sign?.let { "$it Rising" } else "Rising stays open",
                    if (knownTime) placementDetail(rising) else "YOUR BIRTH TIME COMPLETES THIS PART",
                    if (knownTime) sign?.let { risingQuestions[it] } else "There’s a whole chapter in your birth time.",
                    if (knownTime) "A QUESTION FROM YOUR RISING" else "ADD IT WHEN YOU KNOW")
            }
            else -> FilmChapter("YOUR BIRTH CHART", "There’s more\nto you.", emptyList(), null,
                "Your first three placements. A whole chart underneath.", null)
        }
    }

    private fun placementDetail(body: PlanetPosition?): String =
        if (body == null) "Waiting for the planetary position"
        else "${n(angle(body.longitude) % 30)}° / ${body.name.uppercase()}"

    // Original sign-specific invitations. They are questions, never a test result or a diagnosis.
    private val sunQuestions = mapOf(
        "Aries" to "Which beginning are you still waiting to give yourself?",
        "Taurus" to "What are you holding onto because it once felt safe?",
        "Gemini" to "Which of your many selves wants more room?",
        "Cancer" to "Who makes you feel as cared for as you make them?",
        "Leo" to "What would you create if nobody was watching?",
        "Virgo" to "What if you didn’t have to earn your place?",
        "Libra" to "What do you want before anyone else weighs in?",
        "Scorpio" to "Which truth keeps asking for your attention?",
        "Sagittarius" to "What are you really looking for beyond the next horizon?",
        "Capricorn" to "What would you build with nothing left to prove?",
        "Aquarius" to "Which part of you refuses to fit the room?",
        "Pisces" to "Where does your imagination feel most like home?",
    )
    private val moonQuestions = mapOf(
        "Aries" to "What sits underneath the first flash of feeling?",
        "Taurus" to "Who feels like somewhere you can finally exhale?",
        "Gemini" to "What becomes clear only when you say it aloud?",
        "Cancer" to "Which feeling remembers what the room has forgotten?",
        "Leo" to "What kind of attention feels like being understood?",
        "Virgo" to "Who gets to see you when you aren’t coping perfectly?",
        "Libra" to "What would you say if keeping the peace wasn’t your job?",
        "Scorpio" to "Who gets to hear what you leave unsaid?",
        "Sagittarius" to "What feeling comes with you when you leave?",
        "Capricorn" to "Who notices what it costs you to be the steady one?",
        "Aquarius" to "What happens when understanding a feeling isn’t enough?",
        "Pisces" to "Which feelings are yours, and which did you pick up?",
    )
    private val risingQuestions = mapOf(
        "Aries" to "What does your first move say before you do?",
        "Taurus" to "What do people mistake your calm for?",
        "Gemini" to "Who notices the quiet behind your quick replies?",
        "Cancer" to "What makes a stranger feel familiar to you?",
        "Leo" to "What changes in the room when you let yourself be seen?",
        "Virgo" to "Who notices how much you notice?",
        "Libra" to "What do people miss when everything looks effortless?",
        "Scorpio" to "What do people sense before they know your story?",
        "Sagittarius" to "What do you make other people feel brave enough to try?",
        "Capricorn" to "Who sees the softness behind the composed first impression?",
        "Aquarius" to "What makes you memorable before you mean to be?",
        "Pisces" to "What do people tell you before they know why?",
    )
}
