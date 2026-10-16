package com.orbitara.astrology.ui.components.sky

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SkyRotationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun firstOpenShowsTheSignThenEveryLaunchDrawsAFreshPlate() {
        context.getSharedPreferences("orbitara_sky_rotation", Context.MODE_PRIVATE).edit().clear().commit()
        SkyRotation.newLaunchForTest()

        // Before the profile loads: a quiet plate, not kept.
        assertEquals(SkyPlate.ORION, SkyRotation.today(context, null))
        assertEquals(SkyPlate.LIBRA, SkyRotation.today(context, SkyPlate.LIBRA))
        assertEquals("held for the launch", SkyPlate.LIBRA, SkyRotation.today(context, SkyPlate.LIBRA))

        val seen = mutableListOf(SkyPlate.LIBRA)
        repeat(12) {
            SkyRotation.newLaunchForTest()
            val plate = SkyRotation.today(context, SkyPlate.LIBRA)
            assertTrue("no repeat of the last three: $plate in ${seen.takeLast(3)}", plate !in seen.takeLast(3))
            seen += plate
        }
        assertTrue("the sky varies", seen.toSet().size >= 8)
    }

    @Test
    fun pagesInOneLaunchShowDifferentPlatesAndHoldThem() {
        SkyRotation.newLaunchForTest()
        val journal = SkyRotation.forSlot(context, "journal_top")
        val explore = SkyRotation.forSlot(context, "explore_top")
        val tarot = SkyRotation.forSlot(context, "tarot")
        assertEquals(3, setOf(journal, explore, tarot).size)
        assertEquals(journal, SkyRotation.forSlot(context, "journal_top"))
        val foot = SkyRotation.forSlot(context, "today_foot", SkyRotation.COMPANIONS)
        assertTrue(foot in SkyRotation.COMPANIONS)
        assertNotEquals(foot, journal)
    }

    @Test
    fun signingOutShowsTheNextAccountItsOwnSignFirst() {
        context.getSharedPreferences("orbitara_sky_rotation", Context.MODE_PRIVATE).edit().clear().commit()
        SkyRotation.newLaunchForTest()
        SkyRotation.today(context, SkyPlate.ARIES)
        SkyRotation.onSignedOut(context)
        SkyRotation.newLaunchForTest()
        assertEquals(SkyPlate.ARIES, SkyRotation.today(context, SkyPlate.ARIES))
    }
}
