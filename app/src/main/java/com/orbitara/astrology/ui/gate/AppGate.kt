package com.orbitara.astrology.ui.gate

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.BuildConfig
import com.orbitara.astrology.data.AccountStatus
import com.orbitara.astrology.data.RemoteAppConfig
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import kotlinx.coroutines.launch

/** Which full-screen state, if any, the Control Center currently puts in front of the app. */
enum class AppGateState { None, Suspended, UpdateRequired, Maintenance }

/** Priority: a suspended account, then a required update, then maintenance. Pure, for tests. */
fun resolveGate(
    blocked: Boolean,
    requiresUpdate: Boolean,
    maintenance: Boolean,
): AppGateState = when {
    blocked -> AppGateState.Suspended
    requiresUpdate -> AppGateState.UpdateRequired
    maintenance -> AppGateState.Maintenance
    else -> AppGateState.None
}

/**
 * Hosts the app and, above it, the screens the Control Center can require: maintenance, a
 * forced update, or a suspended account. With no config (offline, first launch, backend not
 * configured) nothing is shown and the app behaves exactly as before.
 *
 * The app stays composed underneath so a maintenance window that ends returns the reader to
 * exactly where they were. While a gate is up the content below is hidden from accessibility
 * services and receives no touches.
 */
@Composable
fun AppGate(content: @Composable () -> Unit) {
    val config by RemoteAppConfig.state.collectAsState()
    val blocked by AccountStatus.blocked.collectAsState()
    val gate = resolveGate(
        blocked = blocked,
        requiresUpdate = config.requiresUpdate(BuildConfig.VERSION_CODE),
        maintenance = config.maintenanceEnabled,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (gate != AppGateState.None) Modifier.clearAndSetSemantics { } else Modifier),
        ) {
            content()
        }
        when (gate) {
            AppGateState.None -> Unit
            AppGateState.Suspended -> SuspendedScreen(supportEmail = config.supportEmailOrDefault)
            AppGateState.UpdateRequired -> UpdateRequiredScreen()
            AppGateState.Maintenance -> MaintenanceScreen(message = config.maintenanceMessage)
        }
    }
}

@Composable
private fun MaintenanceScreen(message: String?) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    GateScaffold(
        eyebrow = "Orbitara",
        title = "We'll be back shortly",
        body = message ?: "Orbitara is taking a short pause while we make a few improvements. " +
            "Your chart, readings and journal are safe. Please check back in a little while.",
        primaryLabel = if (checking) "Checking…" else "Try again",
        onPrimary = {
            if (!checking) {
                checking = true
                scope.launch {
                    RemoteAppConfig.refresh()
                    checking = false
                }
            }
        },
    )
}

@Composable
private fun UpdateRequiredScreen() {
    val context = LocalContext.current
    GateScaffold(
        eyebrow = "New version",
        title = "Time to update",
        body = "This version of Orbitara is no longer supported. Update from Google Play to keep " +
            "reading your sky. Everything you've saved comes with you.",
        primaryLabel = "Update Orbitara",
        onPrimary = { openPlayStore(context) },
    )
}

@Composable
private fun SuspendedScreen(supportEmail: String) {
    val context = LocalContext.current
    GateScaffold(
        eyebrow = "Account",
        title = "Your account is suspended",
        body = "You can't use Orbitara with this account right now. If you think this is a " +
            "mistake, write to us and we'll look into it.",
        primaryLabel = "Contact support",
        onPrimary = { openSupportEmail(context, supportEmail) },
        footnote = supportEmail,
    )
}

/** The shared calm layout: eyebrow, serif headline, one paragraph, one action. Both themes. */
@Composable
private fun GateScaffold(
    eyebrow: String,
    title: String,
    body: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    footnote: String? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    // Back leaves the app rather than reaching the screen underneath.
    BackHandler { context.findActivity()?.moveTaskToBack(true) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
            // Swallow every touch so nothing underneath can be operated.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent()
                }
            }
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            TodayEyebrow(eyebrow)
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                ),
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = body,
                style = TodayBody,
                color = c.inkSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            TodayHairline(Modifier.widthIn(max = 72.dp))
            Spacer(Modifier.height(28.dp))
            TodayPrimaryPill(text = primaryLabel, onClick = onPrimary)
            if (secondaryLabel != null && onSecondary != null) {
                Spacer(Modifier.height(10.dp))
                TodaySecondaryPill(text = secondaryLabel, onClick = onSecondary)
            }
            if (footnote != null) {
                Spacer(Modifier.height(14.dp))
                Text(text = footnote, style = TodayCaption, color = c.inkMuted, textAlign = TextAlign.Center)
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** Play Store listing for this app: the Play app when present, the website otherwise. */
private fun openPlayStore(context: Context) {
    val id = context.packageName
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(market) }
        .recoverCatching { context.startActivity(web) }
}

private fun openSupportEmail(context: Context, email: String) {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))
        .putExtra(Intent.EXTRA_SUBJECT, "Orbitara account")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

/**
 * Shown inside a tab whose feature the Control Center has switched off, in place of the
 * feature. Used for the Journal tab: removing a tab would shift the pager and bottom-bar
 * indices, so the tab stays and says plainly that the feature is paused.
 */
@Composable
fun FeaturePausedState(
    featureName: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
            .windowInsetsPadding(WindowInsets.systemBars)
            // Clearance for the floating tab bar.
            .padding(start = 32.dp, end = 32.dp, bottom = 120.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TodayEyebrow(featureName)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Coming back soon",
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                ),
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(12.dp))
            Text(text = body, style = TodayBody, color = c.inkSecondary, textAlign = TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(26.dp))
                TodaySecondaryPill(text = actionLabel, onClick = onAction)
            }
        }
    }
}
