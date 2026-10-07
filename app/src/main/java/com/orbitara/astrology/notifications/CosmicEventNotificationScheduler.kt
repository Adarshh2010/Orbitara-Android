package com.orbitara.astrology.notifications

import android.content.Context


object CosmicEventNotificationScheduler {
    const val ACTION_CELESTIAL_EVENT = "com.orbitara.astrology.action.CELESTIAL_EVENT"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_TIMING = "extra_timing"
    
    const val TIMING_24H = "timing_24h"
    const val TIMING_1H = "timing_1h"
    const val TIMING_NOW = "timing_now"

    /**
     * Retired. Each event used to get three alarms (a day before, an hour before, at the time),
     * outside every cap and quiet hour, all saying a version of "don't miss this". Events now
     * reach the reader as DailyLoop's Sky beat: once, on the day, inside the daily budget.
     * Kept as the entry point the screens already call; it only clears what older builds set.
     */
    fun scheduleAllEventNotifications(context: Context) {
        DailyLoop.cancelLegacy(context)
    }
}
