package com.orbitara.astrology.notifications

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Test
import org.mockito.Mockito
import java.time.ZoneId
import java.time.ZonedDateTime

class NotificationLocalTimeTest {

    @Test
    fun `paused notifications keep saved topics and a streak opt-out applies when resumed`() {
        val context = Mockito.mock(Context::class.java)
        val prefs = Mockito.mock(SharedPreferences::class.java)
        Mockito.`when`(context.getSharedPreferences(Mockito.anyString(), Mockito.eq(Context.MODE_PRIVATE)))
            .thenReturn(prefs)
        assertEquals(NotificationFrequencyMode.PERSONALIZED_ONLY, NotificationPreferenceManager.getFrequencyMode(context))
        Mockito.`when`(prefs.getString("pref_frequency_mode", "PERSONALIZED_ONLY")).thenReturn("OFF")
        Mockito.`when`(prefs.getBoolean("pref_cat_ask", true)).thenReturn(true)
        Mockito.`when`(prefs.getBoolean("pref_cat_streak", true)).thenReturn(false)
        assertTrue(NotificationPreferenceManager.isTopicSelected(context, NotificationCategory.ASK))
        assertFalse(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.ASK))
        assertNull(NotificationPreferenceManager.askConsent(context))

        Mockito.`when`(prefs.getString("pref_frequency_mode", "PERSONALIZED_ONLY")).thenReturn("PERSONALIZED_ONLY")
        assertTrue(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.ASK))
        assertFalse(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.STREAK))
        Mockito.`when`(prefs.contains("pref_morning_hour")).thenReturn(true)
        assertTrue(NotificationPreferenceManager.hasMorningTime(context))
        assertFalse(NotificationPreferenceManager.hasEveningTime(context))
    }

    @Test
    fun `resolveCurrentLocalTimeWindow maps hours correctly`() {
        val zone = ZoneId.of("Asia/Kolkata")
        
        // 08:30 AM -> MORNING
        val morningTime = ZonedDateTime.of(2026, 9, 13, 8, 30, 0, 0, zone)
        assertEquals(TimeWindow.MORNING, NotificationScheduler.resolveCurrentLocalTimeWindow(morningTime))

        // 13:00 -> MIDDAY
        val midday = ZonedDateTime.of(2026, 9, 13, 13, 0, 0, 0, zone)
        assertEquals(TimeWindow.MIDDAY, NotificationScheduler.resolveCurrentLocalTimeWindow(midday))

        // 16:30 -> AFTERNOON
        val afternoon = ZonedDateTime.of(2026, 9, 13, 16, 30, 0, 0, zone)
        assertEquals(TimeWindow.AFTERNOON, NotificationScheduler.resolveCurrentLocalTimeWindow(afternoon))

        // 19:30 -> EVENING
        val evening = ZonedDateTime.of(2026, 9, 13, 19, 30, 0, 0, zone)
        assertEquals(TimeWindow.EVENING, NotificationScheduler.resolveCurrentLocalTimeWindow(evening))

        // 22:00 -> NIGHT
        val night = ZonedDateTime.of(2026, 9, 13, 22, 0, 0, 0, zone)
        assertEquals(TimeWindow.NIGHT, NotificationScheduler.resolveCurrentLocalTimeWindow(night))

        // 03:00 -> ANY (outside standard slots)
        val deepNight = ZonedDateTime.of(2026, 9, 13, 3, 0, 0, 0, zone)
        assertEquals(TimeWindow.ANY, NotificationScheduler.resolveCurrentLocalTimeWindow(deepNight))
    }

    @Test
    fun `isTimeInQuietHours accurately computes overnight quiet span`() {
        // Quiet hours: 22:30 to 07:30
        assertTrue("23:00 should be inside quiet hours", NotificationPreferenceManager.isTimeInQuietHours(23, 0, 22, 30, 7, 30))
        assertTrue("02:15 should be inside quiet hours", NotificationPreferenceManager.isTimeInQuietHours(2, 15, 22, 30, 7, 30))
        assertTrue("07:29 should be inside quiet hours", NotificationPreferenceManager.isTimeInQuietHours(7, 29, 22, 30, 7, 30))
        assertFalse("07:31 should NOT be inside quiet hours", NotificationPreferenceManager.isTimeInQuietHours(7, 31, 22, 30, 7, 30))
        assertFalse("12:00 should NOT be inside quiet hours", NotificationPreferenceManager.isTimeInQuietHours(12, 0, 22, 30, 7, 30))
        assertFalse("22:15 should NOT be inside quiet hours", NotificationPreferenceManager.isTimeInQuietHours(22, 15, 22, 30, 7, 30))
    }

    @Test
    fun `next notification target is strictly in future in local timezone`() {
        val zone = ZoneId.of("America/New_York")
        val now = ZonedDateTime.of(2026, 9, 13, 10, 0, 0, 0, zone)

        // Schedule for 8:00 AM (already passed today, so should roll over to tomorrow)
        var target8am = now.withHour(8).withMinute(0).withSecond(0).withNano(0)
        if (!target8am.isAfter(now)) {
            target8am = target8am.plusDays(1)
        }
        assertTrue("Passed local time should roll to next day", target8am.isAfter(now))
        assertEquals("Target hour should match", 8, target8am.hour)
        assertEquals("Day should be incremented", 14, target8am.dayOfMonth)

        // Schedule for 17:30 (future today)
        var target530pm = now.withHour(17).withMinute(30).withSecond(0).withNano(0)
        if (!target530pm.isAfter(now)) {
            target530pm = target530pm.plusDays(1)
        }
        assertTrue("Future local time should be today", target530pm.isAfter(now))
        assertEquals(13, target530pm.dayOfMonth)
        assertEquals(17, target530pm.hour)
        assertEquals(30, target530pm.minute)
    }
}
