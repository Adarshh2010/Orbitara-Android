package com.orbitara.astrology.ui.profile

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.orbitara.astrology.data.ObserverLocation
import com.orbitara.astrology.notifications.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.IosSwitch
import java.time.ZoneId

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

    val localZoneId = remember { ZoneId.systemDefault().id }
    val localUtcOffset = remember { ObserverLocation.utcOffset() }

    var morningHour by remember {
        mutableStateOf(NotificationPreferenceManager.getMorningHour(context))
    }
    var morningMinute by remember {
        mutableStateOf(NotificationPreferenceManager.getMorningMinute(context))
    }
    var eveningHour by remember {
        mutableStateOf(NotificationPreferenceManager.getEveningHour(context))
    }
    var eveningMinute by remember {
        mutableStateOf(NotificationPreferenceManager.getEveningMinute(context))
    }

    // Per-category states
    var celestialEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.CELESTIAL))
    }
    var dailyCardEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.DAILY_CARD))
    }
    var streakEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.STREAK))
    }
    var relationshipEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.RELATIONSHIP))
    }
    var tarotEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.TAROT))
    }
    var promoEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.PRO))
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
                                text = "Astrological Notifications",
                                style = MaterialTheme.typography.titleLarge,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Quiet, intentional rhythm aligned to the sky",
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
                                imageVector = Icons.Default.Close,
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
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = AccentGold,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Notifications Disabled in System",
                                            color = AccentGold,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "To receive morning astrological guidance and celestial transit alerts, allow notifications in system settings.",
                                        color = LabelSecondary,
                                        fontSize = 13.sp,
                                        lineHeight = 17.sp
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = {
                                            val intent = NotificationPermissionManager.createNotificationSettingsIntent(context)
                                            context.startActivity(intent)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text("Open Device Settings", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        // Section 0: Local Timezone & Delivery Schedule
                        Text(
                            text = "LOCAL TIMEZONE & SCHEDULE",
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
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Device Local Timezone",
                                            color = LabelPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "$localZoneId ($localUtcOffset)",
                                            color = AccentGold,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .background(AccentGold.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Synchronized",
                                            color = AccentGold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "All notifications are strictly synchronized to your local wall clock and timezone.",
                                    color = LabelSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )

                                Spacer(modifier = Modifier.height(14.dp))
                                HorizontalDivider(color = SeparatorColor)
                                Spacer(modifier = Modifier.height(14.dp))

                                // Morning delivery slot
                                Text(
                                    text = "Morning Guidance Time (Local)",
                                    color = LabelPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        Pair(7, 0) to "7:00 AM",
                                        Pair(8, 0) to "8:00 AM",
                                        Pair(9, 0) to "9:00 AM"
                                    ).forEach { (time, label) ->
                                        val isSelected = morningHour == time.first && morningMinute == time.second
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSelected) AccentGold else CardBackgroundSubtle)
                                                .border(0.5.dp, if (isSelected) AccentGold else SeparatorColor, RoundedCornerShape(8.dp))
                                                .clickable {
                                                    morningHour = time.first
                                                    morningMinute = time.second
                                                    NotificationPreferenceManager.setMorningTime(context, time.first, time.second)
                                                    Toast.makeText(context, "Morning guidance set to $label local time", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSelected) Color.Black else LabelSecondary,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Evening delivery slot
                                Text(
                                    text = "Evening Reflection Time (Local)",
                                    color = LabelPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        Pair(18, 0) to "6:00 PM",
                                        Pair(19, 30) to "7:30 PM",
                                        Pair(21, 0) to "9:00 PM"
                                    ).forEach { (time, label) ->
                                        val isSelected = eveningHour == time.first && eveningMinute == time.second
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSelected) AccentGold else CardBackgroundSubtle)
                                                .border(0.5.dp, if (isSelected) AccentGold else SeparatorColor, RoundedCornerShape(8.dp))
                                                .clickable {
                                                    eveningHour = time.first
                                                    eveningMinute = time.second
                                                    NotificationPreferenceManager.setEveningTime(context, time.first, time.second)
                                                    Toast.makeText(context, "Evening reflection set to $label local time", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (isSelected) Color.Black else LabelSecondary,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Section 1: Frequency Mode
                        Text(
                            text = "DELIVERY FREQUENCY",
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
                                    NotificationFrequencyMode.ALL -> "All"
                                    NotificationFrequencyMode.PERSONALIZED_ONLY -> "Optimal"
                                    NotificationFrequencyMode.MINIMAL -> "Minimal"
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
                                NotificationFrequencyMode.ALL -> "Up to 3 timely insights daily, including rare celestial shifts."
                                NotificationFrequencyMode.PERSONALIZED_ONLY -> "Recommended. High-resonance transit alerts and daily rhythm."
                                NotificationFrequencyMode.MINIMAL -> "Strict 1-per-day cap for peaceful focus."
                                NotificationFrequencyMode.OFF -> "Completely silent. No notifications will be delivered."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelTertiary,
                            modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
                        )

                        // Section 2: Categories
                        Text(
                            text = "CELESTIAL THEMES",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        CategoryToggleRow(
                            title = "Planetary Transits & Shifts",
                            desc = "Aspects, retrograde stations, and planetary ingress",
                            checked = celestialEnabled,
                            onCheckedChange = {
                                celestialEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.CELESTIAL, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Daily Card & Solar Forecast",
                            desc = "Morning cosmic climate and tarot card for the day",
                            checked = dailyCardEnabled,
                            onCheckedChange = {
                                dailyCardEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.DAILY_CARD, it)
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.HOROSCOPE, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Habit Streak & Daily Rhythm",
                            desc = "Gentle evening reminder to keep your cosmic chain intact",
                            checked = streakEnabled,
                            onCheckedChange = {
                                streakEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.STREAK, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Relationship & Synastry",
                            desc = "Insights into planetary aspects affecting your bond",
                            checked = relationshipEnabled,
                            onCheckedChange = {
                                relationshipEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.RELATIONSHIP, it)
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.COMPATIBILITY, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Tarot & Introspection",
                            desc = "Deeper spreads and contemplative evening questions",
                            checked = tarotEnabled,
                            onCheckedChange = {
                                tarotEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.TAROT, it)
                            }
                        )

                        CategoryToggleRow(
                            title = "Membership & Rare Celestial Perks",
                            desc = "Occasional seasonal perks and feature reveals",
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
                                NotificationPrivacyMode.FULL -> "Personalized astrological guidance and names visible on lock screen."
                                NotificationPrivacyMode.PRIVATE -> "Hides partner names and private questions from lock screen previews."
                                NotificationPrivacyMode.MINIMAL -> "Only reveals 'A personal insight is ready' until unlocked."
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
                                    NotificationSoundMode.ORBITARA_SOUND -> "Celestial"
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
                                        text = "Respect Sleep Schedule",
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "Silent from 10:00 PM to 07:30 AM local time",
                                        color = LabelSecondary,
                                        fontSize = 12.sp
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

                        Spacer(modifier = Modifier.height(20.dp))

                        // Test Notification Button
                        OutlinedButton(
                            onClick = {
                                val success = NotificationScheduler.evaluateAndDispatchOpportunity(
                                    context = context,
                                    slotType = DailyNotificationManager.TYPE_COSMIC_WEATHER,
                                    targetCategory = NotificationCategory.CELESTIAL
                                )
                                if (success) {
                                    Toast.makeText(context, "Preview sent to notification shade", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Notification permission required in system settings", Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AccentGold.copy(alpha = 0.4f))
                        ) {
                            Text("Preview a Cosmic Notification", color = AccentGold, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Bottom Done Button
                    Button(
                        onClick = onDismissRequest,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Done", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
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
                fontSize = 14.sp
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
