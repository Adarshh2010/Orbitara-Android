package com.orbitara.astrology.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.orbitara.astrology.MainActivity
import com.orbitara.astrology.R
import com.orbitara.astrology.data.DailyHoroscopeRepository
import com.orbitara.astrology.data.UserManager
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Native Android Home Screen Glanceable Widget.
 *
 * Drives daily retention by surfacing live celestial weather, the current moon phase,
 * and astrological guidance directly on the user's home screen.
 */
class CosmicGlanceWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, CosmicGlanceWidgetProvider::class.java)
            val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            for (widgetId in allWidgetIds) {
                updateWidget(context, appWidgetManager, widgetId)
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            widgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_cosmic_glance)

            // User Profile
            val profile = UserManager.loadProfile(context)
            val signName = profile?.zodiacSign?.name ?: "Orbitara"
            views.setTextViewText(R.id.widget_user_sign, "$signName")

            // Real horoscope from DailyHoroscopeRepository
            val dateKey = DailyHoroscopeRepository.dateKeyOf(LocalDate.now())
            val cachedHoroscope = if (profile != null && profile.zodiacSign != null) {
                DailyHoroscopeRepository.cached(context, profile.zodiacSign.name, dateKey)
            } else null

            // Astronomical Moon Phase Calculation
            val moonInfo = calculateApproximateMoonPhase()
            views.setImageViewResource(R.id.widget_moon_icon, R.drawable.real_moon_hd)
            views.setTextViewText(R.id.widget_moon_percent, "${moonInfo.percent}%")

            val headlineText = if (cachedHoroscope != null && !cachedHoroscope.headline.isNullOrBlank()) {
                cachedHoroscope.headline
            } else {
                "${moonInfo.phaseName} in Sky"
            }
            views.setTextViewText(R.id.widget_headline, headlineText)

            val guidanceText = if (cachedHoroscope != null && cachedHoroscope.text.isNotBlank()) {
                val clean = DailyHoroscopeRepository.sanitizeText(cachedHoroscope.text)
                if (clean.length > 120) clean.take(120).trimEnd() + "..." else clean
            } else {
                moonInfo.dailyGuidance
            }
            views.setTextViewText(R.id.widget_guidance, guidanceText)

            // Tap Pending Intent to launch Orbitara directly
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(widgetId, views)
        }

        private data class MoonPhaseData(
            val percent: Int,
            val phaseName: String,
            val dailyGuidance: String
        )

        private fun calculateApproximateMoonPhase(): MoonPhaseData {
            val knownNewMoon = LocalDate.of(2024, 1, 11)
            val today = LocalDate.now()
            val daysSince = ChronoUnit.DAYS.between(knownNewMoon, today).toDouble()
            val synodicMonth = 29.53058867
            val phaseCycle = (daysSince % synodicMonth) / synodicMonth

            val illumination = when {
                phaseCycle <= 0.5 -> (phaseCycle * 2 * 100).toInt()
                else -> ((1.0 - phaseCycle) * 2 * 100).toInt()
            }.coerceIn(0, 100)

            return when {
                phaseCycle < 0.03 || phaseCycle > 0.97 -> MoonPhaseData(
                    percent = illumination,
                    phaseName = "New Moon",
                    dailyGuidance = "A blank cosmic slate. Plant silent intentions in the fertile dark."
                )
                phaseCycle < 0.22 -> MoonPhaseData(
                    percent = illumination,
                    phaseName = "Waxing Crescent",
                    dailyGuidance = "Momentum builds. Take the first deliberate action toward your vision."
                )
                phaseCycle < 0.28 -> MoonPhaseData(
                    percent = illumination,
                    phaseName = "First Quarter",
                    dailyGuidance = "Break through hesitations. Overcome obstacles with unwavering conviction."
                )
                phaseCycle < 0.47 -> MoonPhaseData(
                    percent = illumination,
                    phaseName = "Waxing Gibbous",
                    dailyGuidance = "Refine and cultivate. Your craft is sharpening toward its pinnacle."
                )
                phaseCycle < 0.53 -> MoonPhaseData(
                    percent = illumination,
                    phaseName = "Full Moon",
                    dailyGuidance = "Radiant illumination. Celebrate completion and harvest divine truth."
                )
                phaseCycle < 0.72 -> MoonPhaseData(
                    percent = illumination,
                    phaseName = "Waning Gibbous",
                    dailyGuidance = "Share your wisdom. Gratitude expands what is already abundant."
                )
                phaseCycle < 0.78 -> MoonPhaseData(
                    percent = illumination,
                    phaseName = "Last Quarter",
                    dailyGuidance = "Release and forgive. Clear emotional clutter before the next cycle."
                )
                else -> MoonPhaseData(
                    percent = illumination,
                    phaseName = "Waning Crescent",
                    dailyGuidance = "Quiet restoration. Surrender control and allow the body to rest."
                )
            }
        }
    }
}
