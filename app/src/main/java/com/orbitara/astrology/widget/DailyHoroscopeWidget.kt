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
import com.orbitara.astrology.data.UserManager

class DailyHoroscopeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyHoroscopeWidget()
}

class DailyHoroscopeWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val profile = UserManager.loadProfile(context)
        val userSign = profile?.zodiacSign?.name ?: "Aries"
        val questions = listOf(
            "What does my day look like?",
            "Any relationship advice today?",
            "Will I make money today?"
        )
        
        provideContent {
            WidgetContent(userSign, questions)
        }
    }
}

@Composable
fun WidgetContent(sign: String, questions: List<String>) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .padding(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "$sign Daily Horoscope",
            style = TextStyle(color = androidx.glance.unit.ColorProvider(Color.White), fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = GlanceModifier.height(8.dp))
        Text(
            text = "Your cosmic energy is high today. Focus on your goals and stay grounded.",
            style = TextStyle(color = androidx.glance.unit.ColorProvider(Color.LightGray))
        )
        Spacer(modifier = GlanceModifier.height(16.dp))
        
        Text(
            text = "Ask the Cosmos:",
            style = TextStyle(color = androidx.glance.unit.ColorProvider(Color.White), fontWeight = FontWeight.Medium)
        )
        Spacer(modifier = GlanceModifier.height(8.dp))
        
        questions.forEach { q ->
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .background(Color(0xFF1E293B))
                    .clickable(actionRunCallback<LaunchAskAction>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = q,
                    modifier = GlanceModifier.padding(8.dp),
                    style = TextStyle(color = androidx.glance.unit.ColorProvider(Color.White))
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
