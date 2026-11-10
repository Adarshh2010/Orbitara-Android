package com.orbitara.astrology.ui.home.today

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.orbitara.astrology.ui.home.today.OfferRotation.Holdings
import com.orbitara.astrology.ui.home.today.OfferRotation.Offer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OfferRotationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val notificationsOff = Holdings(notificationsOn = false, isPro = false, hasBirthChart = false, hasCompatibilityReport = false)
    private val notificationsOn = notificationsOff.copy(notificationsOn = true)
    private val day0 = LocalDate.of(2026, 11, 4)
    private val dayMs = 24L * 60 * 60 * 1000

    @Before
    fun clear() {
        context.getSharedPreferences("orbitara_offers", Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Opens the app [opens] times on each of [days] days and records what went up. */
    private fun simulate(holdings: Holdings, days: Int, opens: Int, random: Random = Random(5)): List<Pair<Int, Offer>> {
        val shown = mutableListOf<Pair<Int, Offer>>()
        for (d in 0 until days) {
            val today = day0.plusDays(d.toLong())
            val now = d * dayMs + 1
            repeat(opens) {
                val due = OfferRotation.onVisit(context, holdings, random, now, today) ?: return@repeat
                OfferRotation.markShown(context, due, random, now, today)
                shown += d to due.offer
            }
        }
        return shown
    }

    @Test
    fun notificationsAreAskedThreeTimesThreeDaysApartThenNeverAgain() {
        assertNull("first open is left alone", OfferRotation.onVisit(context, notificationsOff, today = day0))
        val shown = simulate(notificationsOff, days = 40, opens = 4)
        val asks = shown.filter { it.second == Offer.NOTIFICATIONS }
        assertEquals("three asks in all", 3, asks.size)
        asks.zipWithNext().forEach { (a, b) -> assertTrue("three days apart: ${a.first} -> ${b.first}", b.first - a.first >= 3) }
        val firstOther = shown.indexOfFirst { it.second != Offer.NOTIFICATIONS }
        assertTrue("nothing else while still asking", firstOther == -1 || firstOther >= 3)
        assertTrue("never more than one a day", shown.map { it.first }.distinct().size == shown.size)
    }

    @Test
    fun withNotificationsOnOffersAreRareAndNeverTwiceInARow() {
        val shown = simulate(notificationsOn, days = 30, opens = 3)
        assertTrue("some offers still come", shown.isNotEmpty())
        shown.zipWithNext().forEach { (a, b) ->
            assertTrue("three days apart at least: ${a.first} -> ${b.first}", b.first - a.first >= 3)
            assertTrue("never the same twice in a row", a.second != b.second)
        }
        assertTrue("never more than one a day", shown.map { it.first }.distinct().size == shown.size)
    }

    @Test
    fun theInviteIsTheRarestAndNeverReturnsOnceSent() {
        val shown = simulate(notificationsOn, days = 120, opens = 3, random = Random(11))
        val invites = shown.count { it.second == Offer.INVITE }
        assertTrue("invite is the least shown: $invites of ${shown.size}", shown.groupingBy { it.second }.eachCount().values.all { it >= invites })
        clear()
        OfferRotation.markInvited(context)
        assertTrue(simulate(notificationsOn, days = 120, opens = 3).none { it.second == Offer.INVITE })
    }

    @Test
    fun whatTheReaderAlreadyHasIsNeverOffered() {
        val boughtBoth = Holdings(notificationsOn = true, isPro = false, hasBirthChart = true, hasCompatibilityReport = true)
        OfferRotation.markInvited(context)
        val shown = simulate(boughtBoth, days = 40, opens = 3)
        assertTrue(shown.isNotEmpty())
        assertTrue(shown.all { it.second == Offer.PRO || it.second == Offer.PACKS })
    }

    @Test
    fun aProReaderIsSoldNothing() {
        val pro = Holdings(notificationsOn = true, isPro = true, hasBirthChart = false, hasCompatibilityReport = false)
        OfferRotation.markInvited(context)
        assertTrue(simulate(pro, days = 40, opens = 3).isEmpty())
    }

    @Test
    fun aReaderWhoHasEverythingSeesNothing() {
        val everything = Holdings(notificationsOn = true, isPro = true, hasBirthChart = true, hasCompatibilityReport = true)
        OfferRotation.markInvited(context)
        assertTrue(simulate(everything, days = 20, opens = 3).isEmpty())
    }

    @Test
    fun anOfferThatCouldNotShowWaitsForTheNextOpen() {
        OfferRotation.onVisit(context, notificationsOff, today = day0)
        assertNotNull(OfferRotation.onVisit(context, notificationsOff, today = day0))
        // Not marked shown (something else was open): the next open offers again.
        assertNotNull(OfferRotation.onVisit(context, notificationsOff, today = day0))
    }
}
