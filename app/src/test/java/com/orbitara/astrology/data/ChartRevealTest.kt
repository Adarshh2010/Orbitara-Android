package com.orbitara.astrology.data

import android.app.Application
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ChartRevealTest {

    private val delhi = UserProfile(birthDay = 14, birthMonth = 3, birthYear = "1996", birthTime = "06:42", birthPlace = "Delhi, India")

    /** Sidereal (Lahiri) positions, as the chart service returns them. */
    private fun chart(ascendant: Double = 332.13) = NatalChartData(
        planets = listOf(
            PlanetPosition(name = "Sun", longitude = 329.5, rasiName = "Aquarius"),
            PlanetPosition(name = "Moon", longitude = 100.0, rasiName = "Cancer"),
            PlanetPosition(name = "Ascendant", longitude = ascendant, rasiName = ChartMath.signOf(ascendant)),
        ),
        calculation = ChartCalculation.ephemeris().copy(birthJulianDay = 2_450_156.55, birthUtcOffset = "+05:30",
            birthLatitude = 28.61, birthLongitude = 77.21, usedNoonReference = false),
    )

    private fun facts(profile: UserProfile = delhi, c: NatalChartData? = chart(), frame: ZodiacFrame = ZodiacFrame.Western) =
        ChartReveal.facts(profile, null, null, null, c, frame)

    @Test fun factsCarryTheRealBirthArithmetic() {
        val f = facts()
        assertEquals("14 Mar 1996  ·  06:42  ·  28.61°N 77.21°E", f.inputsLine)
        assertEquals(2_450_156.55, f.jd!!, 1e-6)
        assertEquals(java.time.LocalDateTime.of(1996, 3, 14, 1, 12), f.utc)
        assertEquals(267.1485, f.lst!!, 1e-3)
        assertEquals(355.93, f.ascendantComputed!!, 0.02)
        assertTrue(f.ascendantFormulaAgrees)
        // The chart's own value is the one shown.
        assertEquals(332.13 + f.ayanamsa!!, f.ascendantTropical!!, 1e-9)
        assertEquals("Pisces", f.rising!!.sign)
        assertEquals("Pisces", f.sun!!.westernSign)
        assertEquals("Aquarius", f.sun!!.vedicSign)
        assertEquals(23.80, f.ayanamsa!!, 0.01)
    }

    @Test fun coordinatesArriveBeforePositionsWithoutInventingAny() {
        val f = ChartReveal.facts(delhi, 28.61, 77.21, "+05:30", null)
        assertTrue(f.hasCoordinates)
        assertFalse(f.hasPositions)
        assertEquals(2_450_156.55, f.jd!!, 1e-6)
        assertNull(f.sun); assertNull(f.moon); assertNull(f.rising); assertNull(f.ascendantTropical)
        val nothing = ChartReveal.facts(delhi, null, null, null, null)
        assertFalse(nothing.hasCoordinates)
        assertNull(nothing.jd)
        assertEquals("14 Mar 1996  ·  06:42  ·  Delhi", nothing.inputsLine)
    }

    @Test fun datesAndTimesFollowTheDeviceLocaleAndClock() {
        val us = ChartReveal.facts(delhi, null, null, null, chart(), locale = java.util.Locale.US, use24Hour = false)
        assertEquals("Mar 14, 1996", us.dateLabel)
        assertEquals("6:42 AM", us.timeLabel)
        assertEquals("The sign rising in the east at 6:42 AM over Delhi.", BigThreeReading.from(us).chapters.first().mechanism)
        val uk = facts()
        assertEquals("14 Mar 1996", uk.dateLabel)
        assertEquals("06:42", uk.timeLabel)
        assertEquals("33.87°S 151.21°E", ChartReveal.facts(delhi, -33.8688, 151.2093, "+10:00", null).coordinatesLabel)
    }

    @Test fun aChartThatDisagreesWithTheFormulaIsShownAsTheChartSaysAndTheFormulaIsHidden() {
        val f = facts(c = chart(ascendant = 7.2))
        assertFalse(f.ascendantFormulaAgrees)
        assertEquals("Taurus", f.rising!!.sign)
    }

    @Test fun bigThreeIsRisingMoonSunWithMechanismAndHonestNotes() {
        val reading = BigThreeReading.from(facts())
        assertEquals(listOf(RevealPoint.Rising, RevealPoint.Moon, RevealPoint.Sun), reading.chapters.map { it.point })
        val (rising, moon, sun) = reading.chapters
        assertEquals("How you come across in a room", rising.role)
        assertEquals("The sign rising in the east at 06:42 over Delhi.", rising.mechanism)
        assertEquals("Pisces", rising.sign)
        assertNull(rising.secondaryName)
        // Western leads; the Vedic sign is a secondary line inside the longer read, never a note.
        fun vedic(ch: BigThreeReading.Chapter) = ch.details.single { it.heading == "The Vedic zodiac" }.body
        assertTrue(vedic(sun).startsWith("Western Sun: Pisces · Vedic Sun: Aquarius. "))
        assertTrue(vedic(sun).contains("23.8° apart"))
        assertTrue(vedic(moon).startsWith("Western Moon: Leo · Vedic Moon: Cancer. "))
        assertTrue(vedic(rising).endsWith("Your Rising is Pisces in both."))
        reading.chapters.forEach { ch -> assertTrue(ch.notes.none { it.contains("Vedic") }) }
        assertEquals(SignReadings.of(SignReadings.Point.SUN, "Pisces")!!.line, sun.lead)
        assertEquals(PlacementInterpretations.sun("Pisces").whatHelps, sun.details.last { it.heading == "A practice" }.body)
        assertTrue(rising.details.any { it.heading == "A practice" && it.body.isNotBlank() })
        listOf("Strengths", "Blind spots", "In love", "At work").forEach { h ->
            reading.chapters.forEach { ch -> assertTrue("${ch.point} $h", ch.details.any { it.heading == h }) }
        }
    }

    @Test fun risingNearASignEdgeSaysATenMinuteDifferenceWouldChangeIt() {
        val rising = BigThreeReading.from(facts(c = chart(ascendant = 7.2))).chapters.first()
        assertTrue(rising.notes.contains("Close to a sign edge. A 10-minute birth-time difference would change this."))
        val settled = BigThreeReading.from(facts()).chapters.first()
        assertTrue(settled.notes.none { it.startsWith("Close to a sign edge") })
    }

    @Test fun withoutABirthTimeRisingIsNeverStatedAsFact() {
        val f = facts(profile = delhi.copy(birthTime = ""))
        assertFalse(f.knownTime)
        assertNull(f.rising)
        assertNull(f.ascendantComputed)
        assertTrue(f.inputsLine.contains("time unknown"))
        val (rising, moon) = BigThreeReading.from(f).chapters
        assertNull(rising.sign)
        assertNull(rising.degree)
        assertEquals("Your Rising sign needs a birth time.", rising.lead)
        assertTrue(rising.details.isEmpty())
        assertNull(moon.sign)
        assertTrue(moon.details.isEmpty())
    }

    @Test fun aNoonReferenceOnlyNamesSignsThatLastTheWholeLocalDay() {
        fun atNoon(month: Int, day: Int, time: String = ""): ChartRevealFacts {
            val date = java.time.LocalDate.of(2024, month, day)
            val profile = delhi.copy(birthYear = "2024", birthMonth = month, birthDay = day, birthTime = time)
            val chart = requireNotNull(LocalNatalChart.cast(date, time.ifEmpty { "12:00" },
                java.time.ZoneOffset.UTC, 51.5, -0.12))
            return ChartReveal.facts(profile, 51.5, -0.12, "+00:00", chart, birthZoneId = "UTC")
        }

        val moonChange = atNoon(4, 9)
        assertTrue(moonChange.castComplete)
        assertEquals("Aries", moonChange.sun?.sign)
        assertNull(moonChange.moon)
        assertNull(moonChange.rising)
        assertNull(BigThreeReading.from(moonChange).chapters.last().degree)
        val stableMoon = atNoon(4, 8)
        assertEquals("Aries", stableMoon.moon?.sign)
        assertNull(BigThreeReading.from(stableMoon).chapters[1].degree)
        val sunChange = atNoon(3, 20)
        assertNull(sunChange.sun)
        val confirmedNoon = atNoon(4, 9, "12:00")
        assertTrue(confirmedNoon.exactMoment)
        assertNotNull(confirmedNoon.rising)
        assertNotNull(BigThreeReading.from(confirmedNoon).chapters[1].degree)
    }

    @Test fun vedicFrameShowsSiderealSignsWithSanskritSecond() {
        val f = facts(frame = ZodiacFrame.Vedic)
        assertEquals("Aquarius", f.sun!!.sign)
        val sun = BigThreeReading.from(f).chapters.last()
        assertEquals("Aquarius", sun.sign)
        assertEquals("Kumbha", sun.secondaryName)
    }

    @Test fun everySignHasOriginalDepthForEveryPointInHouseStyle() {
        val banned = listOf("destiny", "unlock", "journey", "ancient secret", "universe", "cosmic", "potential", " ai ", "fate", "doom")
        val all = mutableListOf<String>()
        ChartMath.SIGNS.forEach { sign ->
            RevealPoint.entries.forEach { point ->
                val d = BigThreeDepth.of(point, sign)
                assertNotNull("$point $sign", d)
                all += listOf(d!!.strengths, d.blindSpot, d.inLove, d.atWork)
                if (point == RevealPoint.Rising) all += d.practice!! else assertNull(d.practice)
            }
        }
        assertEquals(all.size, all.distinct().size)
        all.forEach { text ->
            val lower = " ${text.lowercase()} "
            banned.forEach { assertFalse("'$it' in: $text", lower.contains(it)) }
            assertTrue(text, text.endsWith("."))
        }
    }

    // Carried over from the calculation-film suite: the stored birth inputs behave as before.

    @Test fun olderSavedChartsGainRealBirthInputsWithoutChangingPositionsOrSource() = kotlinx.coroutines.runBlocking {
        val profile = UserProfile(birthYear = "2000", birthMonth = 1, birthDay = 1, birthTime = "12:00 PM", birthPlace = "London, UK")
        val original = NatalChartData(planets = listOf(PlanetPosition(name = "Sun", longitude = 280.5)),
            calculation = ChartCalculation.ephemeris(123L))
        val resolved = ChartReveal.withBirthInputs(profile, original)
        assertEquals(2_451_545.0, resolved.calculation!!.birthJulianDay!!, 1e-6)
        assertEquals("ephemeris", resolved.calculation!!.origin)
        assertEquals(123L, resolved.calculation!!.calculatedAtMs)
        assertEquals(original.planets, resolved.planets)
        assertNull(original.calculation!!.birthJulianDay)
    }

    @Test fun resolvedBirthInputsSurviveSerializationAndOldSavedChartsStillLoad() {
        val metadata = ChartCalculation.local().copy(birthJulianDay = 2451545.0, birthUtcOffset = "+05:30",
            birthLatitude = 28.61, birthLongitude = 77.21, usedNoonReference = false)
        assertEquals(metadata, Json.decodeFromString<ChartCalculation>(Json.encodeToString(metadata)))
        val old = Json.decodeFromString<ChartCalculation>("""{"origin":"ephemeris","engineVersion":"ephemeris-service"}""")
        assertNull(old.birthJulianDay)
        assertNull(old.usedNoonReference)
    }
}
