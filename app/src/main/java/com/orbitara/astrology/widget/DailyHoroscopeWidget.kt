package com.orbitara.astrology.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.appwidget.updateAll
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.DeepLinkTab
import com.orbitara.astrology.data.DailyHoroscopeRepository
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class DailyHoroscopeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyHoroscopeWidget()
}

class DailyHoroscopeWidget : GlanceAppWidget() {
    companion object {
        suspend fun updateAllWidgets(context: Context) {
            runCatching {
                DailyHoroscopeWidget().updateAll(context)
            }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val profile = UserManager.loadProfile(context)
        val sign = profile?.zodiacSign?.name
        val reading = if (profile != null && sign != null) {
            DailyHoroscopeRepository.cached(
                context = context,
                signName = sign,
                dateKey = DailyHoroscopeRepository.dateKeyOf(LocalDate.now()),
            ) ?: runCatching {
                DailyHoroscopeRepository.reading(context, profile)
            }.getOrNull()
        } else null

        val headline = reading?.headline?.takeIf { it.isNotBlank() && !DailyHoroscopeRepository.isCorruptedOrPromptLeak(it) }
            ?: (if (sign != null) "$sign Transit in Sky" else context.getString(R.string.widget_setup_title))

        val cleanBody = if (reading != null && reading.text.isNotBlank() && !DailyHoroscopeRepository.isCorruptedOrPromptLeak(reading.text)) {
            val sanitized = DailyHoroscopeRepository.sanitizeText(reading.text)
            if (sanitized.length > 150) sanitized.take(150).trimEnd() + "..." else sanitized
        } else if (sign != null) {
            context.getString(R.string.widget_open_for_reading)
        } else {
            context.getString(R.string.widget_setup_body)
        }

        val lovePercent = ((reading?.loveScore ?: 0.78f) * 100).toInt().coerceIn(40, 99)
        val mindPercent = ((reading?.mindScore ?: 0.82f) * 100).toInt().coerceIn(40, 99)
        val careerPercent = ((reading?.careerScore ?: 0.75f) * 100).toInt().coerceIn(40, 99)

        val questions = listOf(
            context.getString(R.string.widget_question_day),
            context.getString(R.string.widget_question_relationships),
            context.getString(R.string.widget_question_focus),
        )

        val todayFormatted = LocalDate.now().format(DateTimeFormatter.ofPattern("MMM d"))

        provideContent {
            WidgetContent(
                signName = sign ?: "Orbitara",
                todayDate = todayFormatted,
                headline = headline,
                body = cleanBody,
                lovePercent = lovePercent,
                mindPercent = mindPercent,
                careerPercent = careerPercent,
                questionLabel = context.getString(R.string.widget_ask_label),
                questions = questions,
            )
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

@Composable
fun WidgetContent(
    signName: String,
    todayDate: String,
    headline: String,
    body: String,
    lovePercent: Int,
    mindPercent: Int,
    careerPercent: Int,
    questionLabel: String,
    questions: List<String>
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFF0A0C14))
            .padding(14.dp)
            .clickable(actionRunCallback<LaunchAppAction>()),
        horizontalAlignment = Alignment.Start
    ) {
        // ── Top Bar: Moon Illustration + Eyebrow + Sign ──
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.real_moon_hd),
                contentDescription = "Celestial Moon",
                modifier = GlanceModifier.size(30.dp)
            )
            Spacer(modifier = GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "O R B I T A R A",
                    style = TextStyle(
                        color = androidx.glance.unit.ColorProvider(Color(0xFFD4AF37)),
                        fontWeight = FontWeight.Bold,
                    )
                )
                Text(
                    text = "$signName • $todayDate",
                    style = TextStyle(
                        color = androidx.glance.unit.ColorProvider(Color(0xFFA89EBA)),
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // ── Headline ──
        Text(
            text = headline,
            style = TextStyle(
                color = androidx.glance.unit.ColorProvider(Color(0xFFFFFFFF)),
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1
        )

        Spacer(modifier = GlanceModifier.height(4.dp))

        // ── Horoscope Body Narrative ──
        Text(
            text = body,
            style = TextStyle(
                color = androidx.glance.unit.ColorProvider(Color(0xFFC5BFD4)),
            ),
            maxLines = 3
        )

        Spacer(modifier = GlanceModifier.height(8.dp))

        // ── Real Energy Alignment Scores Pill ──
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(Color(0xFF141724))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Love $lovePercent%",
                style = TextStyle(
                    color = androidx.glance.unit.ColorProvider(Color(0xFFE5C07B)),
                    fontWeight = FontWeight.Medium,
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "Mind $mindPercent%",
                style = TextStyle(
                    color = androidx.glance.unit.ColorProvider(Color(0xFF70D6FF)),
                    fontWeight = FontWeight.Medium,
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "Career $careerPercent%",
                style = TextStyle(
                    color = androidx.glance.unit.ColorProvider(Color(0xFF38B000)),
                    fontWeight = FontWeight.Medium,
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // ── Quick Inquiry / Prompt ──
        Text(
            text = questionLabel,
            style = TextStyle(
                color = androidx.glance.unit.ColorProvider(Color(0xFFD4AF37)),
                fontWeight = FontWeight.Medium,
            )
        )
        Spacer(modifier = GlanceModifier.height(4.dp))

        questions.take(2).forEach { q ->
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .background(Color(0xFF161926))
                    .clickable(actionRunCallback<LaunchAskAction>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$q",
                    modifier = GlanceModifier.padding(6.dp),
                    style = TextStyle(color = androidx.glance.unit.ColorProvider(Color(0xFFCCCCCC))),
                    maxLines = 1
                )
            }
        }
    }
}

class LaunchAppAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        intent?.let {
            it.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
            context.startActivity(it)
        }
    }
}

class LaunchAskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        // Deep link to Ask tab
        DeepLinkRouter.pendingTab.value = DeepLinkTab.Ask
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        intent?.let {
            it.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
            context.startActivity(it)
        }
    }
}
