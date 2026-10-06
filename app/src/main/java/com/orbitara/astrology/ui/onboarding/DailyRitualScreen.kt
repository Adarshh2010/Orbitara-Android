package com.orbitara.astrology.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import com.orbitara.astrology.ui.components.OrbitaraIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.notifications.NotificationPermissionManager
import com.orbitara.astrology.notifications.NotificationPreferenceManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay

/**
 * The last onboarding step: "When should your reading arrive?"
 *
 * Choosing a moment of the day is an implementation intention — people who decide *when* they
 * will do something are measurably more likely to do it (Headspace saw +7.5% opens from exactly
 * this question). It is also the honest moment to ask for notification permission: the user has
 * already seen their chart and has just told us they want the reading, so the system prompt
 * answers a request rather than interrupting one. Skipping is always one neutral tap.
 */
private data class RitualSlot(val title: String, val detail: String, val hour: Int, val minute: Int)

private val RITUAL_SLOTS = listOf(
    RitualSlot("When I wake up", "7:00 · start the day knowing the mood", 7, 0),
    RitualSlot("With my morning coffee", "8:30 · a calm minute before work", 8, 30),
    RitualSlot("On my lunch break", "12:30 · a reset in the middle of the day", 12, 30),
)

@Composable
fun DailyRitualScreen(
    firstName: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    var selected by remember { mutableIntStateOf(1) }
    var showContent by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(150)
        showContent = true
    }

    val finish: () -> Unit = {
        if (!finishing) {
            finishing = true
            onDone()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        AnalyticsManager.logCustomEvent(
            "onboarding_ritual_permission",
            mapOf("granted" to granted.toString()),
        )
        finish()
    }

    val confirm: () -> Unit = confirm@{
        if (finishing) return@confirm
        val slot = RITUAL_SLOTS[selected]
        haptic.play(HapticFeedbackType.Selection)
        runCatching { NotificationPreferenceManager.setMorningTime(context, slot.hour, slot.minute) }
        AnalyticsManager.logCustomEvent(
            "onboarding_ritual_time",
            mapOf("hour" to slot.hour.toString(), "minute" to slot.minute.toString()),
        )
        val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationPermissionManager.hasNotificationPermission(context)
        if (needsRuntimePermission) {
            NotificationPermissionManager.markPermissionRequested(context)
            runCatching { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                .onFailure { finish() }
        } else {
            finish()
        }
    }

    val name = firstName.trim().split(" ").firstOrNull().orEmpty()

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(72.dp))

            AnimatedVisibility(
                visible = showContent,
                enter = fadeIn(tween(500)) + slideInVertically(tween(500, easing = FastOutSlowInEasing)) { -it / 5 },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (name.isNotBlank()) "One last thing, $name" else "One last thing",
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "When should your daily reading arrive?",
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "One short note a day, written from today's sky and your chart. Nothing else unless you ask.",
                        fontFamily = OrbitaraSansFamily,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            RITUAL_SLOTS.forEachIndexed { index, slot ->
                AnimatedVisibility(
                    visible = showContent,
                    enter = fadeIn(tween(420, delayMillis = 120 + index * 90)) +
                        slideInVertically(tween(420, delayMillis = 120 + index * 90)) { it / 3 },
                ) {
                    RitualSlotCard(
                        slot = slot,
                        isSelected = selected == index,
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            selected = index
                        },
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            OrbitaraTheme.colors.canvas.copy(alpha = 0.9f),
                            OrbitaraTheme.colors.canvas,
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CinematicContinueButton(
                text = "Send my daily reading",
                onClick = confirm,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Not now",
                fontFamily = OrbitaraSansFamily,
                fontSize = 15.sp,
                color = LabelSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        AnalyticsManager.logCustomEvent("onboarding_ritual_skipped", emptyMap())
                        finish()
                    }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun RitualSlotCard(
    slot: RitualSlot,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val palette = OrbitaraTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val bg by animateColorAsState(
        if (isSelected) AccentGold.copy(alpha = if (palette.isDark) 0.14f else 0.16f) else palette.card,
        tween(180),
        label = "ritual_bg",
    )
    val border by animateColorAsState(
        if (isSelected) AccentGold else SeparatorColor.copy(alpha = if (palette.isDark) 0.4f else 1f),
        tween(180),
        label = "ritual_border",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = slot.title,
                fontFamily = OrbitaraSansFamily,
                fontSize = 16.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = LabelPrimary,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = slot.detail,
                fontFamily = OrbitaraSansFamily,
                fontSize = 13.sp,
                color = LabelSecondary,
            )
        }
        if (isSelected) {
            Icon(
                imageVector = OrbitaraIcons.Check,
                contentDescription = "Selected",
                tint = AccentGold,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
