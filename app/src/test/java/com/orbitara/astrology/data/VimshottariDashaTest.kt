package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/**
 * Tests for [VimshottariDasha].
 *
 * These pin the parts of the technique that are *defined* rather than approximated — the
 * period lengths, the lord order, the nakshatra mapping, the balance-of-dasha anchoring and
 * the antardasha starting lord. Each of those has a single correct answer published in any
 * standard text, so a wrong implementation is provably wrong rather than merely different.
 *
 * The starting-lord and balance assertions matter most: they are the two places a hand-rolled
 * dasha silently disagrees with a published table, and the disagreement is invisible on
 * screen because the output looks equally plausible either way.
 */
class VimshottariDashaTest {

    // ── The fixed system ──────────────────────────────────────────────────────

    /** The nine periods must sum to the 120-year cycle. */
    @Test
    fun periodLengthsSumToTheFullCycle() {
        assertEquals(
            VimshottariDasha.CYCLE_YEARS,
            VimshottariDasha.LORDS.sumOf { it.second }
        )
    }

    /**
     * Lord order is part of the technique, not an arbitrary list.
     *
     * Pinned explicitly so a well-meaning alphabetical sort or a "tidy-up" cannot rotate
     * everyone's timeline without anything failing.
     */
    @Test
    fun lordOrderIsTheVimshottariSequence() {
        assertEquals(
            listOf("Ketu", "Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn", "Mercury"),
            VimshottariDasha.LORDS.map { it.first }
        )
        assertEquals(
            listOf(7, 20, 6, 10, 7, 18, 16, 19, 17),
            VimshottariDasha.LORDS.map { it.second }
        )
    }

    /** There are exactly 27 nakshatras. */
    @Test
    fun thereAreTwentySevenNakshatras() {
        assertEquals(27, VimshottariDasha.NAKSHATRAS.size)
    }

    // ── Nakshatra mapping ─────────────────────────────────────────────────────

    /**
     * 0° sidereal is the very start of Ashwini, whose lord is Ketu.
     *
     * This is the anchor the entire 27-fold division hangs off; if it is wrong, every
     * nakshatra and therefore every dasha is wrong by a fixed rotation.
     */
    @Test
    fun zeroDegreesIsAshwiniRuledByKetu() {
        assertEquals(0, VimshottariDasha.nakshatraIndex(0.0))
        assertEquals("Ashwini", VimshottariDasha.nakshatraName(0.0))
        assertEquals("Ketu", VimshottariDasha.nakshatraLord(0.0))
    }

    /** A nakshatra spans 13°20', so 13.34° is already the second one, Bharani (Venus). */
    @Test
    fun nakshatraBoundaryIsThirteenDegreesTwentyMinutes() {
        assertEquals("Ashwini", VimshottariDasha.nakshatraName(13.32))
        assertEquals("Bharani", VimshottariDasha.nakshatraName(13.34))
        assertEquals("Venus", VimshottariDasha.nakshatraLord(13.34))
    }

    /** The last nakshatra, Revati, runs to 360° and is ruled by Mercury. */
    @Test
    fun finalNakshatraIsRevatiRuledByMercury() {
        assertEquals(26, VimshottariDasha.nakshatraIndex(359.99))
        assertEquals("Revati", VimshottariDasha.nakshatraName(359.99))
        assertEquals("Mercury", VimshottariDasha.nakshatraLord(359.99))
    }

    /** Lordship repeats every nine nakshatras — the property that makes the scheme work. */
    @Test
    fun lordshipRepeatsEveryNineNakshatras() {
        for (index in 0 until 18) {
            val first = VimshottariDasha.nakshatraLord(index * (360.0 / 27.0) + 1.0)
            val ninthLater = VimshottariDasha.nakshatraLord((index + 9) * (360.0 / 27.0) + 1.0)
            assertEquals("Nakshatra $index and ${index + 9} must share a lord", first, ninthLater)
        }
    }

    /** Longitudes outside 0..360 are normalised rather than throwing or clamping wrongly. */
    @Test
    fun outOfRangeLongitudesNormalise() {
        assertEquals(
            VimshottariDasha.nakshatraIndex(10.0),
            VimshottariDasha.nakshatraIndex(370.0)
        )
        assertEquals(
            VimshottariDasha.nakshatraIndex(350.0),
            VimshottariDasha.nakshatraIndex(-10.0)
        )
    }

    // ── Timeline construction ─────────────────────────────────────────────────

    /**
     * A Moon at the exact start of its nakshatra has a full first mahadasha.
     *
     * With nothing elapsed, the first period starts at birth and runs its whole length. Here
     * the Moon sits at 0° Ashwini, so the chart opens on a full seven-year Ketu mahadasha.
     */
    @Test
    fun moonAtNakshatraStartGivesAFullFirstPeriod() {
        val birth = LocalDate(1990, 5, 15)
        val timeline = VimshottariDasha.forMoon(0.0, birth)

        assertEquals("Ashwini", timeline.nakshatra)
        assertEquals("Ketu", timeline.nakshatraLord)
        assertEquals(0.0, timeline.elapsedFractionAtBirth, 1e-9)

        val first = timeline.mahadashas.first()
        assertEquals("Ketu", first.lord)
        assertEquals(birth, first.start)
        assertEquals(7.0, first.lengthYears, 0.02)
    }

    /**
     * The balance of dasha must shorten the first period, not shift the timeline.
     *
     * A Moon halfway through Ashwini has spent half of Ketu's seven years before birth, so
     * only ~3.5 years remain. Anchoring the first period *at* birth instead — the common
     * implementation error — would leave a full seven years here and push every later period
     * years late, which is precisely the kind of wrong that still looks right.
     */
    @Test
    fun balanceOfDashaShortensTheFirstPeriod() {
        val birth = LocalDate(1990, 5, 15)
        val halfwayThroughAshwini = (360.0 / 27.0) / 2.0
        val timeline = VimshottariDasha.forMoon(halfwayThroughAshwini, birth)

        assertEquals(0.5, timeline.elapsedFractionAtBirth, 1e-9)

        val running = timeline.mahadashaOn(birth)
        assertNotNull("A mahadasha must be running at birth", running)
        assertEquals("Ketu", running!!.lord)

        val remainingYears =
            birth.daysUntil(running.end) / 365.25
        assertEquals(
            "Half of Ketu's 7 years should remain at birth",
            3.5, remainingYears, 0.05
        )
    }

    /** Mahadashas follow the Vimshottari order from the birth lord, with no gaps. */
    @Test
    fun mahadashasRunInOrderAndAreContiguous() {
        val timeline = VimshottariDasha.forMoon(0.0, LocalDate(1990, 5, 15))

        assertEquals(
            listOf("Ketu", "Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn", "Mercury"),
            timeline.mahadashas.take(9).map { it.lord }
        )

        timeline.mahadashas.zipWithNext().forEach { (earlier, later) ->
            assertEquals(
                "${earlier.lord} must end exactly where ${later.lord} begins",
                earlier.end, later.start
            )
        }
    }

    /**
     * An antardasha sequence opens with its own mahadasha lord.
     *
     * A Saturn mahadasha begins Saturn/Saturn. Starting the sub-sequence anywhere else
     * rotates every sub-period by one and is the single most common way a computed dasha
     * table disagrees with a published one.
     */
    @Test
    fun antardashaSequenceStartsWithTheMahadashaLord() {
        val timeline = VimshottariDasha.forMoon(0.0, LocalDate(1990, 5, 15))

        timeline.mahadashas.take(9).forEach { maha ->
            assertEquals(
                "${maha.lord} mahadasha must open with its own antardasha",
                maha.lord,
                maha.subPeriods.first().lord
            )
            assertEquals("Nine antardashas per mahadasha", 9, maha.subPeriods.size)
        }
    }

    /** Antardashas fill their mahadasha exactly, within rounding. */
    @Test
    fun antardashasSpanTheirMahadasha() {
        val timeline = VimshottariDasha.forMoon(0.0, LocalDate(1990, 5, 15))
        val maha = timeline.mahadashas.first { it.lord == "Saturn" }

        assertEquals(maha.start, maha.subPeriods.first().start)
        val drift = maha.subPeriods.last().end.daysUntil(maha.end)
        assertTrue("Antardashas should fill the period, drift was $drift days", kotlin.math.abs(drift) <= 9)
    }

    /** Some period is always running at any date inside the projection. */
    @Test
    fun aPeriodIsRunningAtEveryReasonableDate() {
        val birth = LocalDate(1990, 5, 15)
        val timeline = VimshottariDasha.forMoon(123.456, birth)

        listOf(0L, 1L, 5L, 20L, 40L, 70L).forEach { yearsOn ->
            val date = birth.plus(yearsOn, DateTimeUnit.YEAR)
            assertNotNull("No mahadasha at $date", timeline.mahadashaOn(date))
            assertNotNull("No antardasha at $date", timeline.antardashaOn(date))
        }
    }

    // ── Chart integration ─────────────────────────────────────────────────────

    /** A chart with a real Moon longitude produces a timeline and a prompt context. */
    @Test
    fun chartWithRealMoonProducesTimeline() {
        val chart = NatalChartData(
            planets = listOf(PlanetPosition(name = "Moon", longitude = 205.3, nakshatraName = "Vishakha"))
        )
        val timeline = VimshottariDasha.fromChart(chart, LocalDate(1990, 5, 15))
        assertNotNull(timeline)
        assertEquals("Vishakha", timeline!!.nakshatra)

        val context = VimshottariDasha.promptContext(chart, LocalDate(1990, 5, 15))
        assertNotNull(context)
        assertTrue(context!!.contains("mahadasha"))
    }

    @Test
    fun chartReadingAndAskChangePeriodsOnTheSameDate() {
        val chart = chartWithMoonAt(20.0)
        val birth = LocalDate(1990, 5, 15)
        val timeline = requireNotNull(VimshottariDasha.fromChart(chart, birth))
        val first = timeline.mahadashas[0]
        val second = timeline.mahadashas[1]
        val dayBefore = first.end.plus(-1, DateTimeUnit.DAY).toString()
        val boundary = second.start.toString()

        val before = requireNotNull(VimshottariDasha.reading(chart, 1990, 5, 15, dayBefore))
        assertTrue(before.main.startsWith(first.lord + " ·"))
        val onBoundary = requireNotNull(VimshottariDasha.reading(chart, 1990, 5, 15, boundary))
        assertTrue(onBoundary.main.startsWith(second.lord + " ·"))
        assertEquals(before.next, onBoundary.main)

        val context = VimshottariDasha.askContext(chart, 1990, 5, 15, boundary)
        assertTrue(context.contains("Current mahadasha: ${second.lord}, ${second.start} to ${second.end}"))
        assertTrue(context.contains("Dasha sub-periods ahead"))
        assertTrue(context.contains("Dasha sub-sub-periods"))
        assertNull(VimshottariDasha.reading(chart, 1990, 2, 30, boundary))
        assertEquals("", VimshottariDasha.askContext(chartWithMoonAt(Double.NaN), 1990, 5, 15, boundary))
    }

    /**
     * A chart with no usable Moon returns null rather than a plausible timeline.
     *
     * 0.0 is treated as absent because it is what an unpopulated field deserialises to, and
     * it is exactly what the debug placeholder chart produces. Accepting it would mean every
     * debug user seeing a confident Ashwini timeline that describes nobody — the same class
     * of defect as the fabricated natal chart this codebase already removed.
     */
    @Test
    fun chartWithoutUsableMoonReturnsNull() {
        assertNull(
            VimshottariDasha.fromChart(NatalChartData(planets = emptyList()), LocalDate(1990, 5, 15))
        )
        assertNull(
            VimshottariDasha.fromChart(
                NatalChartData(planets = listOf(PlanetPosition(name = "Moon", longitude = 0.0))),
                LocalDate(1990, 5, 15)
            )
        )
    }

    // ── The birth-time guard ──────────────────────────────────────────────────
    //
    // The UserProfile overload is the one every real call site uses, and it is the only
    // place that can tell whether the chart it was handed came from a real birth time or
    // from the noon fallback. These pin that distinction, because the failure it prevents
    // is invisible: a noon-cast Moon produces a complete, confident, wrong timeline.

    private fun profileWithBirthTime(birthTime: String) = UserProfile(
        name = "Test",
        birthDay = 15,
        birthMonth = 5,
        birthYear = "1990",
        birthTime = birthTime,
        birthPlace = "Delhi",
    )

    /** A Moon late in Bharani — far enough from a cusp that the nakshatra is unambiguous. */
    private fun chartWithMoonAt(longitude: Double) = NatalChartData(
        planets = listOf(PlanetPosition(name = "Moon", longitude = longitude, rasiName = "Aries")),
        moonSign = "Aries",
    )

    /**
     * A blank birth time means the chart was cast for noon, and a noon Moon is off by up
     * to ~6.6° — half a nakshatra. That is enough to change the ruling lord and therefore
     * the whole sequence, so no dasha is better than a confident wrong one.
     */
    @Test
    fun blankBirthTimeYieldsNoDasha() {
        assertNull(VimshottariDasha.fromChart(chartWithMoonAt(20.0), profileWithBirthTime("")))
    }

    @Test
    fun dontKnowBirthTimeYieldsNoDasha() {
        assertNull(
            VimshottariDasha.fromChart(chartWithMoonAt(20.0), profileWithBirthTime("Don't know"))
        )
    }

    @Test
    fun unparseableBirthTimeYieldsNoDasha() {
        assertNull(
            VimshottariDasha.fromChart(chartWithMoonAt(20.0), profileWithBirthTime("sometime"))
        )
    }

    @Test
    fun knownBirthTimeYieldsADasha() {
        assertNotNull(
            VimshottariDasha.fromChart(chartWithMoonAt(20.0), profileWithBirthTime("01:16"))
        )
    }

    /**
     * The onboarding picker used to store a twelve-hour display string, and profiles are
     * immutable after onboarding, so already-installed users still carry it. It is a real
     * birth time and must not be mistaken for an absent one.
     */
    @Test
    fun legacyTwelveHourBirthTimeYieldsADasha() {
        assertNotNull(
            VimshottariDasha.fromChart(chartWithMoonAt(20.0), profileWithBirthTime("1:16 AM"))
        )
    }

    /** An impossible calendar date is rejected even with a valid birth time. */
    @Test
    fun impossibleBirthDateYieldsNoDasha() {
        val feb31 = UserProfile(
            name = "Test", birthDay = 31, birthMonth = 2, birthYear = "1990",
            birthTime = "01:16", birthPlace = "Delhi",
        )
        assertNull(VimshottariDasha.fromChart(chartWithMoonAt(20.0), feb31))
    }

    @Test
    fun pratyantarsFollowTheAntardashaLordAndFillItExactly() {
        val antar = VimshottariDasha.Period("Venus", LocalDate(2024, 7, 1), LocalDate(2027, 5, 1))
        val subs = VimshottariDasha.pratyantarsOf(antar)
        assertEquals(listOf("Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn", "Mercury", "Ketu"), subs.map { it.lord })
        assertEquals(antar.start, subs.first().start)
        assertEquals(antar.end, subs.last().end)
        subs.zipWithNext().forEach { (a, b) -> assertEquals(a.end, b.start) }
        // Venus takes 20 of the 120 years: a sixth of the antardasha.
        val total = antar.start.daysUntil(antar.end).toDouble()
        val venus = subs[0].start.daysUntil(subs[0].end).toDouble()
        assertTrue(kotlin.math.abs(venus / total - 20.0 / 120.0) < 0.01)
    }

    @Test
    fun nearTimingListsOnlyTheNextMonthsInMonthWords() {
        val antar = VimshottariDasha.Period("Venus", LocalDate(2024, 7, 1), LocalDate(2027, 5, 1))
        val maha = VimshottariDasha.Period("Mercury", LocalDate(2021, 2, 1), LocalDate(2038, 2, 1), listOf(antar))
        val timeline = VimshottariDasha.Timeline("Anuradha", "Saturn", 0.1, listOf(maha))
        val text = VimshottariDasha.pratyantarAhead(timeline, today = LocalDate(2026, 10, 16), months = 18)
        assertTrue(text, text.startsWith("Dasha sub-sub-periods, next 18 months"))
        assertTrue(text, text.contains("Mercury-Venus-Mercury:"))
        assertTrue(text, text.contains("Mercury-Venus-Ketu:"))
        assertTrue("past sub-periods are left out: $text", !text.contains("Mercury-Venus-Venus:"))
        assertTrue("no calendar days: $text", !Regex("""\b\d{1,2} [A-Z][a-z]{2} \d{4}""").containsMatchIn(text))
        assertEquals("", VimshottariDasha.pratyantarAhead(null))
    }
}
