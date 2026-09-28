package com.orbitara.astrology.data.reports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * "Your 2027" facts against the published tropical sky for 2027.
 *
 * Every assertion is a fact a reader can check in any Western almanac, allowed a day either
 * way because the on-phone series is a simplified Keplerian model. toJson is not tested here:
 * org.json is stubbed in local unit tests (unitTests.isReturnDefaultValues = true).
 */
class Year2027FactsTest {

    companion object {
        private val chart: WesternChart by lazy { WesternCharts.castDate("Test", LocalDate.of(1990, 8, 15)) }
        private val facts: YearFacts by lazy { Year2027Facts.build(chart, "en-US") }
    }

    private fun assertNear(label: String, expected: String, actual: LocalDate?, days: Long = 1) {
        assertNotNull("$label: no date", actual)
        val diff = abs(ChronoUnit.DAYS.between(LocalDate.parse(expected), actual!!))
        assertTrue("$label: expected about $expected, got $actual", diff <= days)
    }

    @Test
    fun `date-only chart has no rising sign and a Leo Sun`() {
        assertNull(chart.rising)
        assertFalse(chart.hasBirthTime)
        assertEquals("Leo", chart.sun.sign)
        assertEquals(7, chart.placements.size)
        assertEquals("sun", facts.houseBasis)
    }

    @Test
    fun `whole-sign houses count from the base sign`() {
        assertEquals(1, WesternCharts.houseFrom("Leo", "Leo"))
        assertEquals(12, WesternCharts.houseFrom("Leo", "Cancer"))
        assertEquals(9, WesternCharts.houseFrom("Leo", "Aries"))
        assertEquals("Water", WesternCharts.elementOf("Pisces"))
        assertEquals("Fixed", WesternCharts.modalityOf("Scorpio"))
        assertEquals("Aries", WesternCharts.signOf(359.9 + 0.2))
    }

    @Test
    fun `Saturn is in Aries all year`() {
        assertEquals(1, facts.saturn.size)
        val stay = facts.saturn.single()
        assertEquals("Aries", stay.sign)
        assertTrue(stay.from == null || stay.from!!.isBefore(LocalDate.of(2027, 1, 1)))
        assertTrue(stay.to == null || stay.to!!.isAfter(LocalDate.of(2027, 12, 31)))
    }

    @Test
    fun `Jupiter leaves Leo for Virgo in late July`() {
        val leo = facts.jupiter.firstOrNull { it.sign == "Leo" }
        val virgo = facts.jupiter.firstOrNull { it.sign == "Virgo" }
        assertNotNull(leo)
        assertNotNull(virgo)
        assertNear("Jupiter leaves Leo", "2027-07-26", leo!!.to)
        assertNear("Jupiter enters Virgo", "2027-07-26", virgo!!.from)
        assertEquals(2, facts.jupiter.size)
    }

    @Test
    fun `Mars is retrograde from January to April`() {
        val mars = facts.retrogrades.filter { it.planet == "Mars" }
        assertEquals(1, mars.size)
        assertNear("Mars turns retrograde", "2027-01-10", mars[0].from)
        assertNear("Mars turns direct", "2027-04-01", mars[0].to)
        assertEquals("Virgo", mars[0].sign)
    }

    @Test
    fun `Mercury is retrograde three times`() {
        val mercury = facts.retrogrades.filter { it.planet == "Mercury" }.sortedBy { it.from }
        assertEquals(3, mercury.size)
        assertNear("Mercury R 1", "2027-02-10", mercury[0].from)
        assertNear("Mercury D 1", "2027-03-03", mercury[0].to)
        assertNear("Mercury R 2", "2027-06-11", mercury[1].from)
        assertNear("Mercury D 2", "2027-07-05", mercury[1].to)
        assertNear("Mercury R 3", "2027-10-07", mercury[2].from)
        assertNear("Mercury D 3", "2027-10-28", mercury[2].to)
        assertEquals("Pisces", mercury[0].sign)
    }

    @Test
    fun `solar eclipses are annular in Aquarius and total in Leo`() {
        val annular = facts.eclipses.firstOrNull { abs(ChronoUnit.DAYS.between(LocalDate.of(2027, 2, 6), it.date)) <= 1 }
        assertNotNull(annular)
        assertEquals("annular solar eclipse", annular!!.type)
        assertEquals("Aquarius", annular.sign)

        val total = facts.eclipses.firstOrNull { abs(ChronoUnit.DAYS.between(LocalDate.of(2027, 8, 2), it.date)) <= 1 }
        assertNotNull(total)
        assertEquals("total solar eclipse", total!!.type)
        assertEquals("Leo", total.sign)
    }

    @Test
    fun `twelve months with houses in range and at most three best and care days`() {
        assertEquals(12, facts.months.size)
        assertEquals((1..12).toList(), facts.months.map { it.month })

        val houses = facts.jupiter.map { it.house } + facts.saturn.map { it.house } +
            facts.eclipses.map { it.house } +
            facts.months.flatMap { listOfNotNull(it.newMoon?.house, it.fullMoon?.house) }
        assertTrue(houses.isNotEmpty())
        assertTrue("houses out of range: $houses", houses.all { it in 1..12 })

        for (m in facts.months) {
            assertTrue(m.sunSigns.isNotEmpty())
            assertTrue(m.bestDays.size <= 3)
            assertTrue(m.careDays.size <= 3)
            assertTrue(m.bestDays.all { it.tone == Tone.GOOD })
            assertTrue(m.careDays.all { it.tone == Tone.CARE })
            for (i in m.bestDays.indices) for (j in i + 1 until m.bestDays.size) {
                assertTrue(abs(ChronoUnit.DAYS.between(m.bestDays[i].date, m.bestDays[j].date)) > 3)
            }
            val all = m.events.map { it.date } + m.personal.map { it.date } +
                listOfNotNull(m.newMoon?.date, m.fullMoon?.date)
            assertTrue(all.all { it.year == 2027 && it.monthValue == m.month })
        }
        assertEquals(12, facts.months.count { it.newMoon != null })
    }

    @Test
    fun `compatibility facts stay bounded`() {
        val other = WesternCharts.castDate("Partner", LocalDate.of(1994, 7, 15))
        val compat = CompatibilityFactsBuilder.build(chart, other, "en-GB")
        assertTrue(compat.aspects.size <= 12)
        val expected = (if (chart.moonCertain) 7 else 6) + (if (other.moonCertain) 7 else 6)
        assertEquals(expected, compat.elements.values.sum())
        assertTrue(compat.score in 0..100)
        assertTrue(compat.aspects.all { it.orb >= 0.0 && it.orb <= 8.0 })
    }
}
