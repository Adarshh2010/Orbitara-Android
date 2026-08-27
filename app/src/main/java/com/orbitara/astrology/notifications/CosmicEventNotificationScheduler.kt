package com.orbitara.astrology.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.orbitara.astrology.data.CosmicEventsRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object CosmicEventNotificationScheduler {
    const val ACTION_CELESTIAL_EVENT = "com.orbitara.astrology.action.CELESTIAL_EVENT"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_TIMING = "extra_timing"
    
    const val TIMING_24H = "timing_24h"
    const val TIMING_1H = "timing_1h"
    const val TIMING_NOW = "timing_now"

    fun scheduleAllEventNotifications(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        
        val now = LocalDateTime.now()
        val events = CosmicEventsRepository.allEvents
        
        for (event in events) {
            // Treat the event as starting at 10:00 AM on the day of the event (or midnight depending on event, but 10am is a good daytime hour)
            val eventStart = event.date.atTime(10, 0)
            
            // 24 hours before
            val t24 = eventStart.minusHours(24)
            if (t24.isAfter(now)) {
                scheduleAlarm(context, alarmManager, event.id, TIMING_24H, t24)
            }
            
            // 1 hour before
            val t1 = eventStart.minusHours(1)
            if (t1.isAfter(now)) {
                scheduleAlarm(context, alarmManager, event.id, TIMING_1H, t1)
            }
            
            // Exact time
            if (eventStart.isAfter(now)) {
                scheduleAlarm(context, alarmManager, event.id, TIMING_NOW, eventStart)
            }
        }
    }

    private fun scheduleAlarm(
        context: Context, 
        alarmManager: AlarmManager, 
        eventId: String, 
        timing: String, 
        time: LocalDateTime
    ) {
        val intent = Intent(context, CosmicEventReceiver::class.java).apply {
            action = ACTION_CELESTIAL_EVENT
            putExtra(EXTRA_EVENT_ID, eventId)
            putExtra(EXTRA_TIMING, timing)
        }
        
        val requestCodeCodeOffset = when (timing) {
            TIMING_24H -> 1000
            TIMING_1H -> 2000
            TIMING_NOW -> 3000
            else -> 0
        }
        val requestCode = eventId.hashCode() + requestCodeCodeOffset
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val triggerTimeMs = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        
        try {
            // Standard set is inexact in modern Android, which is perfect for these notifications.
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                triggerTimeMs,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.e("CosmicEventScheduler", "Failed to schedule alarm for $eventId", e)
        }
    }
}
