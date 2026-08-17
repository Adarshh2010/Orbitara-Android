package com.orbitara.astrology.notifications

import com.orbitara.astrology.data.StreakData
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.zodiacSigns
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DailyNotificationReceiverTest {

    private val sampleUser = UserProfile(
        name = "Alex",
        zodiacSign = zodiacSigns.first { it.name == "Aquarius" }
    )

    @Test
    fun `fresh installs default to one calm notification moment`() {
        val enabledByDefault = DailyNotificationManager.SLOTS.filter { it.defaultEnabled }

        assertEquals(1, enabledByDefault.size)
        assertEquals(DailyNotificationManager.TYPE_MORNING, enabledByDefault.single().type)
    }

    @Test
    fun `slot descriptions do not claim planetary hours that are not calculated`() {
        val descriptions = DailyNotificationManager.SLOTS.joinToString(" ") { it.description }

        assertFalse(descriptions.contains("Venus-hour", ignoreCase = true))
        assertFalse(descriptions.contains("Mars-hour", ignoreCase = true))
    }

    @Test
    fun `21_00 night slot prioritizing at-risk streak when app not opened today and streak above 3`() = runBlocking {
        val streakAtRisk = StreakData(
            currentStreak = 5,
            isAppOpenedToday = false
        )

        val copy = TransitNotificationCopyEngine.getSlotNotification(
            slotType = DailyNotificationManager.TYPE_NIGHT_JOURNAL,
            user = sampleUser,
            streak = streakAtRisk
        )

        assertTrue("Copy must be marked urgent for heads-up channel", copy.urgent)
        assertTrue("Title must mention streak ending at midnight", copy.title.contains("streak ends at midnight"))
        assertTrue("Body must remind user to keep run alive", copy.body.contains("keeps the run alive"))
        assertNull("Auto ask question should be null for journal notification", copy.autoAskQuestion)
    }

    @Test
    fun `21_00 night slot uses quiet journal copy when app was opened today`() = runBlocking {
        val streakActive = StreakData(
            currentStreak = 5,
            isAppOpenedToday = true
        )

        val copy = TransitNotificationCopyEngine.getSlotNotification(
            slotType = DailyNotificationManager.TYPE_NIGHT_JOURNAL,
            user = sampleUser,
            streak = streakActive
        )

        assertFalse("Copy must NOT be marked urgent when app already opened today", copy.urgent)
        assertTrue("Title should be journal nudge", copy.title.contains("how was the sky treating you today"))
        assertNull("Auto ask question should be null for journal notification", copy.autoAskQuestion)
    }

    /**
     * STREAK_RISK_FLOOR is 3, and the gate is `>=`. Testing only streak = 5 would pass
     * even if the comparison were wrong, so pin both sides of the boundary.
     */
    @Test
    fun `night slot stays quiet for an unkept streak below the risk floor`() = runBlocking {
        val copy = TransitNotificationCopyEngine.getSlotNotification(
            slotType = DailyNotificationManager.TYPE_NIGHT_JOURNAL,
            user = sampleUser,
            streak = StreakData(currentStreak = 2, isAppOpenedToday = false)
        )

        assertFalse("A 2-day streak is not worth interrupting the night for", copy.urgent)
        assertTrue("Should fall back to journal copy", copy.title.contains("how was the sky treating you today"))
    }

    @Test
    fun `night slot is urgent exactly at the risk floor`() = runBlocking {
        val copy = TransitNotificationCopyEngine.getSlotNotification(
            slotType = DailyNotificationManager.TYPE_NIGHT_JOURNAL,
            user = sampleUser,
            streak = StreakData(currentStreak = 3, isAppOpenedToday = false)
        )

        assertTrue("Streak of exactly 3 must trigger the risk copy", copy.urgent)
        assertTrue(copy.title.contains("streak ends at midnight"))
    }

    /**
     * A null streak is the real cold-start case: the receiver passes whatever
     * peekStreak returns, and no profile yet means no streak to protect.
     */
    @Test
    fun `night slot falls back to journal copy when streak is unknown`() = runBlocking {
        val copy = TransitNotificationCopyEngine.getSlotNotification(
            slotType = DailyNotificationManager.TYPE_NIGHT_JOURNAL,
            user = sampleUser,
            streak = null
        )

        assertFalse(copy.urgent)
        assertTrue(copy.title.contains("how was the sky treating you today"))
    }
}
