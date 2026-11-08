package com.orbitara.astrology.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DailyLoopBudgetTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun `two or three a day and never two before noon`() {
        DailyLoop.ensurePlanned(context, force = true)
        val plan = DailyLoop.loadPlan(context)!!
        assertTrue(plan.items.isNotEmpty())
        assertTrue("${plan.items.map { it.beat }}", plan.items.size <= DailyLoop.MAX_PER_DAY)
        assertTrue("${plan.items.map { "${it.hour}:${it.minute}" }}", plan.items.count { it.hour < 12 } <= 1)
    }

    @Test fun `the reader's setting lowers the cap`() {
        NotificationPreferenceManager.setFrequencyMode(context, NotificationFrequencyMode.MINIMAL)
        assertEquals(1, DailyLoop.budget(context, LocalDate.of(2026, 11, 8)))
        NotificationPreferenceManager.setFrequencyMode(context, NotificationFrequencyMode.PERSONALIZED_ONLY)
        assertEquals(2, DailyLoop.dailyCap(context))
        NotificationPreferenceManager.setFrequencyMode(context, NotificationFrequencyMode.ALL)
        assertEquals(3, DailyLoop.dailyCap(context))
    }
}
