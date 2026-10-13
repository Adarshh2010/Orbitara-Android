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
    var askEnabled by remember {
        mutableStateOf(NotificationPreferenceManager.isCategoryEnabled(context, NotificationCategory.ASK))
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
                                text = "Notifications",
                                style = MaterialTheme.typography.titleLarge,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "A few a day, timed to when you usually check in",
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
                                    text = "Morning glance",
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
                                                    com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true)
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
                                    text = "Evening note",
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
                                                    com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true)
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
                                    NotificationFrequencyMode.ALL -> "Up to 5"
                                    NotificationFrequencyMode.PERSONALIZED_ONLY -> "3 a day"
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
                                            com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true)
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
                                NotificationFrequencyMode.ALL -> "Usually 3. Up to 5 on days you're using Orbitara a lot. Never more."
                                NotificationFrequencyMode.PERSONALIZED_ONLY -> "Your morning glance, one midday pick, and the evening one."
                                NotificationFrequencyMode.MINIMAL -> "Just the morning glance."
                                NotificationFrequencyMode.OFF -> "Nothing at all."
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
                                com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true)
                            }
                        )

                        CategoryToggleRow(
                            title = "Today glance",
                            desc = "Your reading's headline, just before you usually check in",
                            checked = dailyCardEnabled,
                            onCheckedChange = {
                                dailyCardEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.DAILY_CARD, it)
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.HOROSCOPE, it)
                                com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true)
                            }
                        )

                        CategoryToggleRow(
                            title = "Streak saver",
                            desc = "At 9pm, only on days you haven't opened the app",
                            checked = streakEnabled,
                            onCheckedChange = {
                                streakEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.STREAK, it)
                                com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true)
                            }
                        )

                        CategoryToggleRow(
                            title = "You and your person",
                            desc = "Evening notes about the two of you",
                            checked = relationshipEnabled,
                            onCheckedChange = {
                                relationshipEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.RELATIONSHIP, it)
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.COMPATIBILITY, it)
                                com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true)
                            }
                        )

                        CategoryToggleRow(
                            title = "Daily card",
                            desc = "When today's tarot card is ready to turn over",
                            checked = tarotEnabled,
                            onCheckedChange = {
                                tarotEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.TAROT, it)
                                com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true)
                            }
                        )

                        CategoryToggleRow(
                            title = "Your questions",
                            desc = "A nudge back to something you asked, when today adds to it",
                            checked = askEnabled,
                            onCheckedChange = {
                                askEnabled = it
                                NotificationPreferenceManager.setCategoryEnabled(context, NotificationCategory.ASK, it)
                                com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(context, force = true)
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
