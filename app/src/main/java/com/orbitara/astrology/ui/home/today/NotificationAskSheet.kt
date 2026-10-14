package com.orbitara.astrology.ui.home.today

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.orbitara.astrology.notifications.NotificationPermissionManager
import com.orbitara.astrology.notifications.PermissionState
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable

/**
 * Whether the notification ask has been shown during this visit to the app. Reset when the app
 * goes to the background (MainActivity.onStop), so it returns on the next open, and only then.
 */
object NotificationAsk {
    @Volatile var shownThisVisit: Boolean = false
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Asks for notifications on Today each time the app is opened, until they are on; never again
 * after. "Turn on" asks Android; when Android will no longer show its dialog (refused before,
 * or switched off in system settings), it opens Orbitara's notification settings instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationAskHost(onGranted: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by remember { mutableStateOf(false) }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (NotificationPermissionManager.hasNotificationPermission(context)) {
                    visible = false
                } else if (!NotificationAsk.shownThisVisit) {
                    NotificationAsk.shownThisVisit = true
                    visible = true
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        visible = false
        if (granted) onGranted()
    }

    if (!visible) return
    val c = rememberTodayColors()
    ModalBottomSheet(
        onDismissRequest = { visible = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OrbitaraTheme.colors.canvas,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(c.hairline),
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 14.dp, bottom = 16.dp).navigationBarsPadding(),
        ) {
            TodayEyebrow("Notifications")
            Spacer(Modifier.height(10.dp))
            Text("Let Orbitara reach you", style = OrbitaraRitual.copy(fontSize = 30.sp, lineHeight = 36.sp), color = c.ink)
            Spacer(Modifier.height(10.dp))
            Text(
                "Your reading at 7 in the morning, a question worth asking during the day, and a quiet journal prompt at night. Change it any time in Profile.",
                style = TodayBody.copy(fontSize = 16.sp, lineHeight = 24.sp),
                color = c.inkSecondary,
            )
            Spacer(Modifier.height(24.dp))
            TodayPrimaryPill(
                text = "Turn on notifications",
                onClick = {
                    val activity = context.findActivity()
                    val rationale = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null &&
                        activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                    val state = NotificationPermissionManager.getPermissionState(context, rationale)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        (state == PermissionState.NOT_YET_REQUESTED || state == PermissionState.DENIED)
                    ) {
                        NotificationPermissionManager.markPermissionRequested(context)
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        // Android will not show its dialog again: send them to the switch.
                        visible = false
                        runCatching { context.startActivity(NotificationPermissionManager.createNotificationSettingsIntent(context)) }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = 48.dp)
                    .pressable { visible = false }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Not now", style = TodayCaption.copy(fontSize = 14.sp), color = c.inkMuted)
            }
        }
    }
}
