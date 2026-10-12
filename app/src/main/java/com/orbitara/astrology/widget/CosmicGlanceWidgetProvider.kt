package com.orbitara.astrology.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * The Moon widget. Kept under its original class name, which is what home screens store, so a
 * widget placed from an older version becomes the new Moon widget instead of an error tile.
 */
class CosmicGlanceWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MoonWidget()

    companion object {
        /** Kept for existing callers; refreshes every Orbitara widget. */
        suspend fun updateAllWidgets(context: Context) = OrbitaraWidgets.refreshAll(context)
    }
}
