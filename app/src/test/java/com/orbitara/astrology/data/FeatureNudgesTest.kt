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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeatureNudgesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun eachKindOfQuestionPointsToItsFeature() {
        assertEquals(FeatureNudges.Feature.COMPATIBILITY, FeatureNudges.featureFor("Does Rahul really love me?"))
        assertEquals(FeatureNudges.Feature.ORBA, FeatureNudges.featureFor("Why do I overthink everything at night?"))
        assertEquals(FeatureNudges.Feature.TAROT, FeatureNudges.featureFor("Should I take the Pune offer or stay?"))
        assertEquals(FeatureNudges.Feature.YEAR_2027, FeatureNudges.featureFor("What will next year bring for me?"))
        assertEquals(FeatureNudges.Feature.PALM, FeatureNudges.featureFor("Will I get a promotion this year?"))
        assertNull("small talk gets nothing", FeatureNudges.featureFor("hi there"))
    }

    @Test
    fun atMostEveryThirdAnswerAndNeverTheSameTwiceInARow() {
        context.getSharedPreferences("orbitara_feature_nudges", Context.MODE_PRIVATE).edit().clear().commit()
        val first = FeatureNudges.after(context, "Does Rahul really love me?", "Rahul", false)
        assertNotNull("the first eligible answer may get one", first)
        assertTrue(first!!.line.contains("Rahul"))
        assertNull(FeatureNudges.after(context, "Will I get a promotion this year?", null, false))
        assertNull(FeatureNudges.after(context, "Will I get a promotion this year?", null, false))
        assertNull("same feature as last time", FeatureNudges.after(context, "Will Rahul propose to me?", "Rahul", false))
        val next = FeatureNudges.after(context, "Why do I overthink everything at night?", null, false)
        assertEquals(FeatureNudges.Feature.ORBA, next?.feature)
    }
}
