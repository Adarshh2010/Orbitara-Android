package com.orbitara.astrology.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeatureNudgesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 10, 20)

    private fun reset() = context.getSharedPreferences("orbitara_feature_nudges", Context.MODE_PRIVATE).edit().clear().commit()

    /** Answers that never suggest anything, to move past the quiet start. */
    private fun plainAnswers(n: Int, on: LocalDate = day) = repeat(n) {
        assertNull(FeatureNudges.after(context, "Will I get a promotion this year?", null, false, on))
    }

    @Test
    fun onlyAClearMatchPointsAnywhere() {
        assertEquals(FeatureNudges.Feature.COMPATIBILITY, FeatureNudges.featureFor("Does he really love me?"))
        assertEquals(FeatureNudges.Feature.ORBA, FeatureNudges.featureFor("Why do I overthink everything at night?"))
        assertEquals(FeatureNudges.Feature.TAROT, FeatureNudges.featureFor("Should I take the Pune offer or stay?"))
        assertEquals(FeatureNudges.Feature.YEAR_2027, FeatureNudges.featureFor("What will next year bring for me?"))
        assertEquals(FeatureNudges.Feature.PALM, FeatureNudges.featureFor("What does my life line say?"))
        // Ordinary questions get nothing: no catch-all suggestion.
        assertNull(FeatureNudges.featureFor("Will I get a promotion this year?"))
        assertNull(FeatureNudges.featureFor("What does my future look like?"))
        assertNull(FeatureNudges.featureFor("hi there"))
    }

    @Test
    fun rareQuietAndNeverAfterBeingClosed() {
        reset()
        // The first answers are only answers, even a perfect match.
        repeat(4) { assertNull(FeatureNudges.after(context, "Does he really love me?", "Rahul", false, day)) }
        val first = FeatureNudges.after(context, "Does he really love me?", "Rahul", false, day)
        assertNotNull("after the quiet start, a clear match may get one", first)
        assertTrue(first!!.line.contains("Rahul"))

        // Not again today, however many matching questions follow.
        repeat(8) { assertNull(FeatureNudges.after(context, "Why do I overthink everything?", null, false, day)) }

        // Next day: a different feature can appear after enough answers in between.
        val tomorrow = day.plusDays(1)
        val orba = FeatureNudges.after(context, "Why do I overthink everything?", null, false, tomorrow)
        assertEquals(FeatureNudges.Feature.ORBA, orba?.feature)

        // Compatibility rests five days after being shown.
        plainAnswers(6, day.plusDays(3))
        assertNull(FeatureNudges.after(context, "Does he really love me?", "Rahul", false, day.plusDays(3)))

        // Closed: that feature rests three weeks.
        FeatureNudges.closed(context, FeatureNudges.Feature.ORBA, day.plusDays(4))
        plainAnswers(6, day.plusDays(10))
        assertNull(FeatureNudges.after(context, "I feel so anxious today", null, false, day.plusDays(10)))
    }

    @Test
    fun threeClosesPauseEverythingForAMonth() {
        reset()
        plainAnswers(6)
        FeatureNudges.closed(context, FeatureNudges.Feature.TAROT, day)
        FeatureNudges.closed(context, FeatureNudges.Feature.PALM, day)
        FeatureNudges.closed(context, FeatureNudges.Feature.NUMEROLOGY, day)
        assertNull(FeatureNudges.after(context, "Does he really love me?", "Rahul", false, day.plusDays(10)))
        plainAnswers(6, day.plusDays(31))
        assertNotNull(FeatureNudges.after(context, "Does he really love me?", "Rahul", false, day.plusDays(31)))
    }
}
