package com.orbitara.astrology.ui.home.today

import android.content.Context
import androidx.test.core.app.ApplicationProvider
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
    private val day0 = LocalDate.of(2026, 11, 4)
    private val dayMs = 24L * 60 * 60 * 1000

    @Before
    fun clear() {
        context.getSharedPreferences("orbitara_offers", Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Opens the app [opens] times on each of [days] days and records what went up. */
    private fun simulate(notificationsOn: Boolean, days: Int, opens: Int, random: Random = Random(5)): List<Pair<Int, Offer>> {
        val shown = mutableListOf<Pair<Int, Offer>>()
        for (d in 0 until days) {
            val today = day0.plusDays(d.toLong())
            val now = d * dayMs + 1
            repeat(opens) {
                val due = OfferRotation.onVisit(context, notificationsOn, now, today) ?: return@repeat
                OfferRotation.markShown(context, due, random, now, today)
                shown += d to due.offer
            }
        }
        return shown
    }

    @Test
    fun notificationsAreAskedThreeTimesThreeDaysApartThenNeverAgain() {
        assertNull("first open is left alone", OfferRotation.onVisit(context, notificationsOn = false, today = day0))
        val shown = simulate(notificationsOn = false, days = 40, opens = 4)
        val asks = shown.filter { it.second == Offer.NOTIFICATIONS }
        assertEquals("three asks in all", 3, asks.size)
        asks.zipWithNext().forEach { (a, b) -> assertTrue("three days apart: ${a.first} -> ${b.first}", b.first - a.first >= 3) }
        val firstOther = shown.indexOfFirst { it.second != Offer.NOTIFICATIONS }
        assertTrue("nothing else while still asking", firstOther == -1 || firstOther >= 3)
        assertTrue("never more than one a day", shown.map { it.first }.distinct().size == shown.size)
    }

    @Test
    fun todayNeverPromotesAPurchase() {
        val shown = simulate(notificationsOn = false, days = 120, opens = 3)
        assertTrue(shown.isNotEmpty())
        assertTrue(shown.all { it.second == Offer.NOTIFICATIONS || it.second == Offer.INVITE })
    }

    @Test
    fun theInviteIsShownOnceAndNeverReturnsOnceSent() {
        val shown = simulate(notificationsOn = true, days = 120, opens = 3)
        assertEquals(listOf(Offer.INVITE), shown.map { it.second })
        clear()
        OfferRotation.markInvited(context)
        assertTrue(simulate(notificationsOn = true, days = 120, opens = 3).isEmpty())
    }

    @Test
    fun anInviteCannotAppearBeforeTheEighthOpen() {
        repeat(7) { assertNull(OfferRotation.onVisit(context, notificationsOn = true, today = day0)) }
        assertEquals(Offer.INVITE, OfferRotation.onVisit(context, notificationsOn = true, today = day0)?.offer)
    }

    @Test
    fun anOfferThatCouldNotShowWaitsForTheNextOpen() {
        OfferRotation.onVisit(context, notificationsOn = false, today = day0)
        assertNotNull(OfferRotation.onVisit(context, notificationsOn = false, today = day0))
        // Not marked shown (something else was open): the next open offers again.
        assertNotNull(OfferRotation.onVisit(context, notificationsOn = false, today = day0))
    }
}
