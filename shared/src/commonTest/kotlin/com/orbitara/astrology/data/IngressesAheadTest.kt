package com.orbitara.astrology.data

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/** The Android app's IngressesAheadTest, run against the shared engine on every target. */
class IngressesAheadTest {

    @Test
    fun ingressesAreOrderedInsideTenYearsAndPlausibleInNumber() {
        val list = PlanetaryTransitEngine.ingressesAhead(years = 10)
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        assertTrue(list.zipWithNext().all { (a, b) -> b.on >= a.on })
        assertTrue(list.all { it.on >= today.minus(1, DateTimeUnit.DAY) && it.on < today.plus(DatePeriod(years = 10, days = 2)) })
        val saturn = list.count { it.planet == "Saturn" }
        val jupiter = list.count { it.planet == "Jupiter" }
        assertTrue(saturn in 3..9, "Saturn $saturn")
        assertTrue(jupiter in 7..28, "Jupiter $jupiter")
    }

    @Test
    fun theFirstSignChangeAgreesWithTheVerifiedSignStays() {
        val stays = PlanetaryTransitEngine.signStays()
        val ingresses = PlanetaryTransitEngine.ingressesAhead(years = 10)
        for (name in listOf("Jupiter", "Saturn")) {
            val leaves = stays.first { it.planet == name }.leavesOn ?: continue
            val first = ingresses.first { it.planet == name }.on
            assertTrue(abs(leaves.daysUntil(first)) <= 4, "$name: $first vs $leaves")
        }
    }

    @Test
    fun eachIngressNamesTheSignItEnters() {
        PlanetaryTransitEngine.ingressesAhead(years = 10).forEach {
            assertTrue(it.rashiIndex in 0..11)
            assertTrue(it.rashiName.isNotBlank())
        }
    }
}
