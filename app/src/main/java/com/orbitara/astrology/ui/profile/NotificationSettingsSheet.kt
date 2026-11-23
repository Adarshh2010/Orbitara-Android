package com.orbitara.astrology.ui.profile

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.notifications.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.IosSwitch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import com.orbitara.astrology.ui.components.OrbitaraIcons

@Composable
fun NotificationSettingsSheet(
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(NotificationPermissionManager.hasNotificationPermission(context))
    }

    var frequencyMode by remember {
        mutableStateOf(NotificationPreferenceManager.getFrequencyMode(context))
    }
    var privacyMode by remember {
        mutableStateOf(NotificationPreferenceManager.getPrivacyMode(context))
    }
    var soundMode by remember {
        mutableStateOf(NotificationPreferenceManager.getSoundMode(context))
    }
    var quietHoursEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isQuietHoursEnabled(context))
    }

    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        hasPermission = NotificationPermissionManager.hasNotificationPermission(context)
    }
    val preferences = NotificationPreferenceManager
    var morning by remember {
        mutableStateOf(LocalTime.of(preferences.getMorningHour(context), preferences.getMorningMinute(context))
            .takeIf { preferences.hasMorningTime(context) })
    }
    var evening by remember {
        mutableStateOf(LocalTime.of(preferences.getEveningHour(context), preferences.getEveningMinute(context))
            .takeIf { preferences.hasEveningTime(context) })
    }
    var quietStart by remember {
        mutableStateOf(LocalTime.of(preferences.getQuietStartHour(context), preferences.getQuietStartMinute(context)))
    }
    var quietEnd by remember {
        mutableStateOf(LocalTime.of(preferences.getQuietEndHour(context), preferences.getQuietEndMinute(context)))
    }

    // Per-category states
    var celestialEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isTopicSelected(context, NotificationCategory.CELESTIAL))
    }
    var dailyCardEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isTopicSelected(context, NotificationCategory.DAILY_CARD))
    }
    var streakEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isTopicSelected(context, NotificationCategory.STREAK))
    }
    var relationshipEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isTopicSelected(context, NotificationCategory.RELATIONSHIP))
    }
    var tarotEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isTopicSelected(context, NotificationCategory.TAROT))
    }
    var askEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isTopicSelected(context, NotificationCategory.ASK))
    }
    var promoEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isTopicSelected(context, NotificationCategory.PRO))
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, SeparatorColor, RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = SystemDarkElevated)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Notifications",
                                style = MaterialTheme.typography.titleLarge,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Manage timing, topics and Lock Screen previews.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary
                            )
                        }
                        IconButton(
                            onClick = onDismissRequest,
                            modifier = Modifier
                                .size(36.dp)
                                .background(CardBackgroundSubtle, CircleShape)
                        ) {
                            Icon(
                                imageVector = OrbitaraIcons.Close,
                                contentDescription = "Close",
                                tint = LabelPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Scrollable content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // System Permission Warning
                        if (!hasPermission) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF332005)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = OrbitaraIcons.Alert,
                                            contentDescription = null,
                                            tint = AccentGold,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Notifications Disabled in System",
                                            color = AccentGold,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Turn on notifications in system settings to get your morning reading.",
                                        color = LabelSecondary,
                                        fontSize = 13.sp,
                                        lineHeight = 17.sp
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
                                        text = "Open settings",
                                        onClick = {
                                            val intent = NotificationPermissionManager.createNotificationSettingsIntent(context)
                                            context.startActivity(intent)
                                        },
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        Text("Preferred times", style = MaterialTheme.typography.titleSmall, color = LabelPrimary)
                        ReminderTimeRow("Morning", morning, LocalTime.of(8, 0)) { chosen ->
                            morning = chosen
                            if (chosen == null) preferences.useUsualTime(context, morning = true)
                            else preferences.setMorningTime(context, chosen.hour, chosen.minute)
                        }
                        ReminderTimeRow("Evening", evening, LocalTime.of(18, 0)) { chosen ->
                            evening = chosen
                            if (chosen == null) preferences.useUsualTime(context, morning = false)
                            else preferences.setEveningTime(context, chosen.hour, chosen.minute)
                        }
                        Text("Quiet hours can prevent delivery at a preferred time.", color = LabelSecondary,
                            style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(18.dp))

                        // Section 1: Frequency Mode
                        Text(
                            text = "HOW MANY",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardBackgroundSubtle, RoundedCornerShape(12.dp))
                                .border(0.5.dp, SeparatorColor, RoundedCornerShape(12.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            NotificationFrequencyMode.values().forEach { mode ->
                                val selected = frequencyMode == mode
                                val label = when (mode) {
                                    NotificationFrequencyMode.ALL -> "Up to 3"
                                    NotificationFrequencyMode.PERSONALIZED_ONLY -> "2 a day"
                                    NotificationFrequencyMode.MINIMAL -> "1 a day"
                                    NotificationFrequencyMode.OFF -> "Off"
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) AccentGold else Color.Transparent)
                                        .clickable {
                                            frequencyMode = mode
                                            NotificationPreferenceManager.setFrequencyMode(context, mode)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.Black else LabelSecondary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        Text(
                            text = when (frequencyMode) {
                                NotificationFrequencyMode.ALL -> "Up to three personalized reminders a day."
                                NotificationFrequencyMode.PERSONALIZED_ONLY -> "Up to two personalized reminders a day."
                                NotificationFrequencyMode.MINIMAL -> "Up to one personalized reminder a day."
                                NotificationFrequencyMode.OFF -> "Daily reminders are off. Your topics and times are saved."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelTertiary,
                            modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
                        )

                        // Section 2: Categories
                        Text(
                            text = "WHAT TO SEND",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        CategoryToggleRow(
                            title = "The sky today",
                            desc = "Eclipses, retrogrades and the Moon changing sign, on the day",
                            checked = celestialEnabled,
                            onCheckedChange = {
                                celestialEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.CELESTIAL, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Today glance",
                            desc = "Your reading's headline, just before you usually check in",
                            checked = dailyCardEnabled,
                            onCheckedChange = {
                                dailyCardEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.DAILY_CARD, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Streak saver",
                            desc = "At 9pm, only on days you haven't opened the app",
                            checked = streakEnabled,
                            onCheckedChange = {
                                streakEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.STREAK, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "You and your person",
                            desc = "Evening notes about the two of you",
                            checked = relationshipEnabled,
                            onCheckedChange = {
                                relationshipEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.RELATIONSHIP, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Daily card",
                            desc = "When today's tarot card is ready to turn over",
                            checked = tarotEnabled,
                            onCheckedChange = {
                                tarotEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.TAROT, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Your questions",
                            desc = "Use recent questions for reminders on this phone. Turning this off clears that reminder history.",
                            checked = askEnabled,
                            onCheckedChange = {
                                askEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.ASK, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Offers",
                            desc = "Rarely. Only when something new is worth knowing about",
                            checked = promoEnabled,
                            onCheckedChange = {
                                promoEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.PRO, it)
                            }
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Section 3: Lock Screen Privacy Mode
                        Text(
                            text = "LOCK SCREEN PRIVACY",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardBackgroundSubtle, RoundedCornerShape(12.dp))
                                .border(0.5.dp, SeparatorColor, RoundedCornerShape(12.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            NotificationPrivacyMode.values().forEach { mode ->
                                val selected = privacyMode == mode
                                val label = when (mode) {
                                    NotificationPrivacyMode.FULL -> "Full"
                                    NotificationPrivacyMode.PRIVATE -> "Private"
                                    NotificationPrivacyMode.MINIMAL -> "Minimal"
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) AccentGold else Color.Transparent)
                                        .clickable {
                                            privacyMode = mode
                                            NotificationPreferenceManager.setPrivacyMode(context, mode)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.Black else LabelSecondary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        Text(
                            text = when (privacyMode) {
                                NotificationPrivacyMode.FULL -> "Your readings and names show on the lock screen."
                                NotificationPrivacyMode.PRIVATE -> "Names and private questions stay off the lock screen."
                                NotificationPrivacyMode.MINIMAL -> "The lock screen only says 'Your reading is ready'."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelTertiary,
                            modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
                        )

                        // Section 4: Sound Mode
                        Text(
                            text = "CHIME & HAPTICS",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardBackgroundSubtle, RoundedCornerShape(12.dp))
                                .border(0.5.dp, SeparatorColor, RoundedCornerShape(12.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            NotificationSoundMode.values().forEach { mode ->
                                val selected = soundMode == mode
                                val label = when (mode) {
                                    NotificationSoundMode.ORBITARA_SOUND -> "Orbitara"
                                    NotificationSoundMode.SYSTEM_DEFAULT -> "Default"
                                    NotificationSoundMode.SILENT -> "Silent"
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) AccentGold else Color.Transparent)
                                        .clickable {
                                            soundMode = mode
                                            NotificationPreferenceManager.setSoundMode(context, mode)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.Black else LabelSecondary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Section 5: Quiet Hours
                        Text(
                            text = "QUIET HOURS",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = CardBackgroundElevated),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, SeparatorColor),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Quiet while you sleep",
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 15.sp
                                    )
                                }
                                IosSwitch(
                                    checked = quietHoursEnabled,
                                    onCheckedChange = {
                                        quietHoursEnabled = it
                                        NotificationPreferenceManager.setQuietHoursEnabled(context, it)
                                    }
                                )
                            }
                        }

                        if (quietHoursEnabled) {
                            ReminderTimeRow("From", quietStart) { chosen ->
                                quietStart = chosen ?: return@ReminderTimeRow
                                preferences.setQuietHours(context, chosen.hour, chosen.minute, quietEnd.hour, quietEnd.minute)
                            }
                            ReminderTimeRow("Until", quietEnd) { chosen ->
                                quietEnd = chosen ?: return@ReminderTimeRow
                                preferences.setQuietHours(context, quietStart.hour, quietStart.minute, chosen.hour, chosen.minute)
                            }
                            if (quietStart == quietEnd) {
                                Text("Daily notifications are quiet all day.", color = LabelSecondary,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // The Sunday email (WeeklyEmailPrefs): separate from push, so it sits outside the
                    // permission check.
                    val emailOwner = remember { com.orbitara.astrology.data.AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid }
                    if (emailOwner != null) {
                        val emailScope = rememberCoroutineScope()
                        var weeklyEmail by remember { mutableStateOf(com.orbitara.astrology.data.WeeklyEmailPrefs.isOn(context, emailOwner)) }
                        CategoryToggleRow(
                            title = "Your week, by email",
                            desc = "Every Sunday: what the week brings in your chart, one practice and one question to write about. Every email has an unsubscribe link.",
                            checked = weeklyEmail,
                            onCheckedChange = { on ->
                                weeklyEmail = on
                                emailScope.launch { com.orbitara.astrology.data.WeeklyEmailPrefs.set(context, emailOwner, on, null) }
                            },
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Bottom Done Button
                    com.orbitara.astrology.ui.home.today.TodayPrimaryPill(text = "Done", onClick = onDismissRequest, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun CategoryToggleRow(
    title: String,
    desc: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = LabelPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp
            )
            Text(
                text = desc,
                color = LabelSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun ReminderTimeRow(
    label: String,
    value: LocalTime?,
    suggestedTime: LocalTime? = null,
    onChange: (LocalTime?) -> Unit,
) {
    val context = LocalContext.current
    val use24Hour = DateFormat.is24HourFormat(context)
    val format = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a")
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), color = LabelPrimary)
        if (value != null && suggestedTime != null) {
            TextButton(onClick = { onChange(null) }) { Text("Use usual time") }
        }
        TextButton(onClick = {
            val initial = value ?: suggestedTime ?: LocalTime.NOON
            TimePickerDialog(context, { _, hour, minute -> onChange(LocalTime.of(hour, minute)) },
                initial.hour, initial.minute, use24Hour).show()
        }) {
            Text(value?.format(format) ?: "Usual time")
        }
    }
}
