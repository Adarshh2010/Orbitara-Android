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
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.DeepLinkTab
import com.orbitara.astrology.data.DailyHoroscopeRepository
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.R
import java.time.LocalDate

class DailyHoroscopeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyHoroscopeWidget()
}

class DailyHoroscopeWidget : GlanceAppWidget() {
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
        val state = dailyWidgetState(sign, reading?.text)
        val title = when (state) {
            DailyWidgetState.Setup -> context.getString(R.string.widget_setup_title)
            is DailyWidgetState.Unavailable -> context.getString(R.string.widget_daily_title, state.sign)
            is DailyWidgetState.Cached -> context.getString(R.string.widget_daily_title, state.sign)
        }
        val body = when (state) {
            DailyWidgetState.Setup -> context.getString(R.string.widget_setup_body)
            is DailyWidgetState.Unavailable -> context.getString(R.string.widget_open_for_reading)
            is DailyWidgetState.Cached -> state.text
        }
        val questions = listOf(
            context.getString(R.string.widget_question_day),
            context.getString(R.string.widget_question_relationships),
            context.getString(R.string.widget_question_focus),
        )
        
        provideContent {
            WidgetContent(
                title = title,
                body = body,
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
fun WidgetContent(title: String, body: String, questionLabel: String, questions: List<String>) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFF0C0E17))
            .padding(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = title,
            style = TextStyle(color = androidx.glance.unit.ColorProvider(Color(0xFFE5C07B)), fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = GlanceModifier.height(8.dp))
        Text(
            text = body,
            style = TextStyle(color = androidx.glance.unit.ColorProvider(Color(0xFFE2E4EE)))
        )
        Spacer(modifier = GlanceModifier.height(14.dp))
        
        Text(
            text = questionLabel,
            style = TextStyle(color = androidx.glance.unit.ColorProvider(Color(0xFFE5C07B)), fontWeight = FontWeight.Medium)
        )
        Spacer(modifier = GlanceModifier.height(8.dp))
        
        questions.forEach { q ->
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .background(Color(0xFF161926))
                    .clickable(actionRunCallback<LaunchAskAction>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = q,
                    modifier = GlanceModifier.padding(8.dp),
                    style = TextStyle(color = androidx.glance.unit.ColorProvider(Color(0xFFCCCCCC)))
                )
            }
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
