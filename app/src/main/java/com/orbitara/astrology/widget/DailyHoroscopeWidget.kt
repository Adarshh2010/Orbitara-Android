package com.orbitara.astrology.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.text.Text
import com.orbitara.astrology.data.DailyHoroscopeRepository
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.ReadingRecord
import com.orbitara.astrology.ui.components.sky.SkyPlate
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Kept under its original name so widgets already on home screens update instead of breaking. */
class DailyHoroscopeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyHoroscopeWidget()
}

/**
 * Today: the same morning reading the app shows, headline and opening lines. It used to add
 * love, mind and career percentages that fell back to fixed numbers (78, 82, 75) whenever no
 * reading had loaded, which is decoration posing as data. Those are gone.
 */
class DailyHoroscopeWidget : GlanceAppWidget() {
    companion object {
        /** Kept for existing callers; refreshes every Orbitara widget. */
        suspend fun updateAllWidgets(context: Context) = OrbitaraWidgets.refreshAll(context)
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val profile = runCatching { UserManager.loadProfile(context) }.getOrNull()
        val sign = profile?.zodiacSign?.name
        val today = LocalDate.now()
        val dateKey = DailyHoroscopeRepository.dateKeyOf(today)
        // No network here: a widget that waits on a request sits on "Loading" or times out.
        // The words come from what the app already showed today, or from its cache; the app
        // refreshes every widget the moment today's reading reaches the screen.
        val recorded = runCatching { ReadingRecord.days(context).firstOrNull { it.dateKey == dateKey } }.getOrNull()
        val cached = if (recorded == null && sign != null) {
            runCatching { DailyHoroscopeRepository.cached(context, sign, dateKey) }.getOrNull()
                ?.takeIf { !it.isGeneralGuidance }
        } else null
        val text = (recorded?.text ?: cached?.text)
            ?.takeIf { it.isNotBlank() && !DailyHoroscopeRepository.isCorruptedOrPromptLeak(it) }
            ?.let(DailyHoroscopeRepository::sanitizeText)
        val headline = (recorded?.headline ?: cached?.headline)
            ?.takeIf { it.isNotBlank() && !DailyHoroscopeRepository.isCorruptedOrPromptLeak(it) }
        val state = dailyWidgetState(sign, text)
        val plate = sign?.let(SkyPlate::forSign)
        val dateLine = today.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))

        provideContent {
            WidgetCard(openApp(context, "orbitara://today"), plate) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (state) {
                                is DailyWidgetState.Setup -> "ORBITARA"
                                is DailyWidgetState.Unavailable -> state.sign.uppercase(Locale.getDefault())
                                is DailyWidgetState.Cached -> state.sign.uppercase(Locale.getDefault())
                            },
                            style = WidgetTheme.eyebrow(), modifier = GlanceModifier.defaultWeight(), maxLines = 1,
                        )
                        Text(dateLine, style = WidgetTheme.body(11), maxLines = 1)
                    }
                    Spacer(GlanceModifier.height(8.dp))
                    when (state) {
                        is DailyWidgetState.Setup -> {
                            Text("Your day, read from your chart", style = WidgetTheme.serif(20), maxLines = 2)
                            Spacer(GlanceModifier.defaultWeight())
                            Text("Open Orbitara to add your birth details", style = WidgetTheme.body(12), maxLines = 2)
                        }
                        is DailyWidgetState.Unavailable -> {
                            Text("Today's reading is waiting", style = WidgetTheme.serif(20), maxLines = 2)
                            Spacer(GlanceModifier.defaultWeight())
                            Text("Tap to open it", style = TextStyle(color = WidgetTheme.gold, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                        }
                        is DailyWidgetState.Cached -> {
                            Text(headline ?: "Today, for ${state.sign}", style = WidgetTheme.serif(20), maxLines = 2)
                            Spacer(GlanceModifier.height(4.dp))
                            Text(state.text, style = WidgetTheme.body(13), maxLines = 3, modifier = GlanceModifier.defaultWeight())
                            Text("Read today \u2192", style = TextStyle(color = WidgetTheme.gold, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                        }
                    }
                }
            }
        }
    }
}

internal sealed interface DailyWidgetState {
    data object Setup : DailyWidgetState
    data class Unavailable(val sign: String) : DailyWidgetState
    data class Cached(val sign: String, val text: String) : DailyWidgetState
}

/** Keeps the widget's trust boundary testable without Glance or Android resources. */
internal fun dailyWidgetState(sign: String?, cachedText: String?): DailyWidgetState {
    if (sign.isNullOrBlank()) return DailyWidgetState.Setup
    if (cachedText.isNullOrBlank()) return DailyWidgetState.Unavailable(sign)
    return DailyWidgetState.Cached(sign, cachedText)
}
