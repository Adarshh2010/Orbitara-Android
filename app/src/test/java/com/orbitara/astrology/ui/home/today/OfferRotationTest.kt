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
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OfferRotationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val nothing = Holdings(notificationsOn = false, isPro = false, hasBirthChart = false, hasCompatibilityReport = false)

    @Before
    fun clear() {
        context.getSharedPreferences("orbitara_offers", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun neverOnTheFirstOpenThenEverySecondToFourthOpenNeverTheSameTwice() {
        val random = Random(7)
        assertNull("first open is left alone", OfferRotation.onVisit(context, nothing, random))
        val shownAt = mutableListOf<Int>()
        var last: Offer? = null
        for (visit in 2..60) {
            val due = OfferRotation.onVisit(context, nothing, random) ?: continue
            assertTrue("never the same offer twice in a row", due.offer != last)
            OfferRotation.markShown(context, due, random)
            shownAt += visit
            last = due.offer
        }
        assertEquals("the first offer comes on the second open", 2, shownAt.first())
        shownAt.zipWithNext().forEach { (a, b) -> assertTrue("gap ${b - a}", b - a in 2..4) }
    }

    @Test
    fun whatTheReaderAlreadyHasIsNeverOffered() {
        val random = Random(3)
        val holdsAll = Holdings(notificationsOn = true, isPro = true, hasBirthChart = true, hasCompatibilityReport = false)
        OfferRotation.markInvited(context)
        OfferRotation.onVisit(context, holdsAll, random)
        repeat(40) {
            val due = OfferRotation.onVisit(context, holdsAll, random)
            if (due != null) {
                assertEquals(Offer.COMPATIBILITY, due.offer)
                OfferRotation.markShown(context, due, random)
            }
        }
    }

    @Test
    fun aReaderWhoHasEverythingSeesNothing() {
        val everything = Holdings(notificationsOn = true, isPro = true, hasBirthChart = true, hasCompatibilityReport = true)
        OfferRotation.markInvited(context)
        repeat(10) { assertNull(OfferRotation.onVisit(context, everything)) }
    }

    @Test
    fun anOfferThatCouldNotShowWaitsForTheNextOpen() {
        OfferRotation.onVisit(context, nothing)
        val due = OfferRotation.onVisit(context, nothing)
        assertNotNull(due)
        // Not marked shown (something else was open): the next open offers again.
        assertNotNull(OfferRotation.onVisit(context, nothing))
    }
}
