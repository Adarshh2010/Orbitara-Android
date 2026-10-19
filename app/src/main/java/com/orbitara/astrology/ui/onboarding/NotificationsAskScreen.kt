package com.orbitara.astrology.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.notifications.NotificationPermissionManager
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton

/** Whether onboarding needs to ask: only Android 13+ without notification permission yet. */
internal fun needsNotificationAsk(context: android.content.Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !NotificationPermissionManager.hasNotificationPermission(context)

/**
 * The last step: one reason to allow notifications, and a switch.
 *
 * The Twins draw themselves in, two figures side by side, as the picture of the app keeping in
 * touch. The switch is the reader's own choice and asks Android's permission when turned on;
 * Continue always moves on, switched or not. No time to pick: the reading time is learned from
 * when the reader opens the app.
 */
@Composable
fun NotificationsAskScreen(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    var on by remember { mutableStateOf(NotificationPermissionManager.hasNotificationPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        on = granted
        AnalyticsManager.logCustomEvent("onboarding_notification_permission", mapOf("granted" to granted.toString()))
    }
    fun turnOn() {
        if (on) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            NotificationPermissionManager.markPermissionRequested(context)
            runCatching { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        } else {
            on = true
        }
    }

    OnboardingQuestion(
        headline = "Don't miss the day your sky turns",
        modifier = modifier,
        button = {
            CinematicContinueButton(text = "Continue", onClick = onDone, modifier = Modifier.fillMaxWidth())
        },
    ) {
        Box(Modifier.fillMaxWidth().height(330.dp).clipToBounds()) {
            EngravedSky(plate = SkyPlate.GEMINI, placement = SkyPlacement.Feature, intensity = 1f, grain = false)
        }
        androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
        val shape = RoundedCornerShape(24.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .heightIn(min = 76.dp)
                .clip(shape)
                .background(OrbitaraTheme.colors.card)
                .border(1.dp, c.hairline, shape)
                .pressable(scaleTo = 0.99f) { turnOn() }
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Turn on notifications", style = TodayBody.copy(fontSize = 17.sp), color = c.ink, modifier = Modifier.weight(1f))
            Switch(
                checked = on,
                onCheckedChange = { checked -> if (checked) turnOn() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.primaryInk,
                    checkedTrackColor = c.primaryFill,
                    uncheckedThumbColor = c.inkMuted,
                    uncheckedTrackColor = OrbitaraTheme.colors.canvas,
                    uncheckedBorderColor = c.hairline,
                ),
            )
        }
    }
}
