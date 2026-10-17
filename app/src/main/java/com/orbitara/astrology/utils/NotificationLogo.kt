package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.orbitara.astrology.R

/**
 * The Play Store icon, shown as each notification's large image. The small status-bar icon has
 * to be a one-colour silhouette (Android tints it), so this is the only place a notification
 * can show the real logo as people know it from the store: the navy planet on its cream tile.
 */
object NotificationLogo {
    @Volatile
    private var cached: Bitmap? = null

    fun bitmap(context: Context): Bitmap? = cached ?: runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.notification_logo)
    }.getOrNull()?.also { cached = it }
}
