package com.orbitara.astrology.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NotificationDismissalReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val templateId = intent?.getStringExtra("notification_template_id") ?: "unknown"
        val category = intent?.getStringExtra("notification_category") ?: "unknown"

        NotificationFrequencyController.recordNotificationDismissed(context)
        NotificationAnalytics.logDismissed(templateId, category)
    }
}
