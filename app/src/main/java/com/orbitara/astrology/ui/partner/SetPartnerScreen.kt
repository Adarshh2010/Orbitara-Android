package com.orbitara.astrology.ui.partner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PartnerManager
import com.orbitara.astrology.data.PartnerProfile
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

@Composable
fun SetPartnerScreen(
    onNavigateBack: () -> Unit,
    onPartnerLockedIn: () -> Unit
) {
    androidx.activity.compose.BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val isDark = OrbitaraTheme.colors.isDark

    val existingPartner = remember { PartnerManager.getPartner(context) }
    var name by rememberSaveable { mutableStateOf(existingPartner?.name ?: "") }
    var dayText by rememberSaveable { mutableStateOf(existingPartner?.birthDay?.takeIf { it > 0 }?.toString() ?: "") }
    var monthText by rememberSaveable { mutableStateOf(existingPartner?.birthMonth?.takeIf { it > 0 }?.toString() ?: "") }
    var yearText by rememberSaveable { mutableStateOf(existingPartner?.birthYear ?: "") }
    var errorMessage by remember { mutableStateOf("") }

    val day = dayText.toIntOrNull() ?: 0
    val month = monthText.toIntOrNull() ?: 0

    val heartPink = Color(0xFFFF2D55)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Native iOS Navigation Bar
            IosNavigationBar(
                title = if (existingPartner != null) "Your Person" else "Add Your Person",
                onBack = onNavigateBack,
                backText = "Back"
            )

            // Scrollable Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(20.dp))

                // Hero Heart Icon Badge
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(heartPink.copy(alpha = if (isDark) 0.16f else 0.10f))
                        .border(1.dp, heartPink.copy(alpha = if (isDark) 0.35f else 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = heartPink,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Who holds your heart?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (existingPartner != null)
                        "Together with ${existingPartner.name}. Update their details or change your person anytime."
                    else
                        "Add their birth details to unlock synastry aspects, planetary harmony, and ask questions about your bond.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 28.dp),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(28.dp))

                // iOS Inset Grouped Section for Form
                IosGroupedSection(
                    headerText = "PARTNER DETAILS",
                    footerText = "An accurate birth date is essential to compute true mutual placements, Moon signs, and relationship timing."
                ) {
                    // Row 1: Name Field
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Name",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            modifier = Modifier.width(90.dp)
                        )

                        BasicTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                errorMessage = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = LabelPrimary,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(heartPink),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                keyboardType = KeyboardType.Text
                            ),
                            decorationBox = { innerTextField ->
                                if (name.isEmpty()) {
                                    Text(
                                        text = "Their name",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LabelTertiary,
                                        fontSize = 15.sp
                                    )
                                }
                                innerTextField()
                            }
                        )
                    }

                    IosRowDivider(startIndent = 16.dp)

                    // Row 2: Birth Date (DD / MM / YYYY)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Birth Date",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            modifier = Modifier.width(90.dp)
                        )

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // DD
                            BasicTextField(
                                value = dayText,
                                onValueChange = {
                                    if (it.length <= 2 && it.all { c -> c.isDigit() }) dayText = it
                                    errorMessage = ""
                                },
                                modifier = Modifier.width(36.dp),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = LabelPrimary,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(heartPink),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                decorationBox = { innerTextField ->
                                    if (dayText.isEmpty()) {
                                        Text(
                                            text = "DD",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = LabelTertiary,
                                            fontSize = 15.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    innerTextField()
                                }
                            )

                            Text(
                                text = " / ",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelTertiary,
                                fontSize = 15.sp
                            )

                            // MM
                            BasicTextField(
                                value = monthText,
                                onValueChange = {
                                    if (it.length <= 2 && it.all { c -> c.isDigit() }) monthText = it
                                    errorMessage = ""
                                },
                                modifier = Modifier.width(36.dp),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = LabelPrimary,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(heartPink),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                decorationBox = { innerTextField ->
                                    if (monthText.isEmpty()) {
                                        Text(
                                            text = "MM",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = LabelTertiary,
                                            fontSize = 15.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    innerTextField()
                                }
                            )

                            Text(
                                text = " / ",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelTertiary,
                                fontSize = 15.sp
                            )

                            // YYYY
                            BasicTextField(
                                value = yearText,
                                onValueChange = {
                                    if (it.length <= 4 && it.all { c -> c.isDigit() }) yearText = it
                                    errorMessage = ""
                                },
                                modifier = Modifier.width(52.dp),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = LabelPrimary,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(heartPink),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                decorationBox = { innerTextField ->
                                    if (yearText.isEmpty()) {
                                        Text(
                                            text = "YYYY",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = LabelTertiary,
                                            fontSize = 15.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                        }
                    }
                }

                // Error Notice
                AnimatedVisibility(
                    visible = errorMessage.isNotBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFF453A).copy(alpha = 0.12f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = Color(0xFFFF453A),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF453A),
                            fontSize = 12.5.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Primary Action Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CosmicSpacing.Medium.dp)
                ) {
                    GoldenButton(
                        text = if (existingPartner != null) "Update My Person" else "Lock In My Person",
                        onClick = {
                            if (name.isBlank()) {
                                errorMessage = "Please enter their name"
                                return@GoldenButton
                            }
                            if (day !in 1..31 || month !in 1..12 || yearText.length != 4) {
                                errorMessage = "Please enter a valid birthday (DD / MM / YYYY)"
                                return@GoldenButton
                            }
                            val profile = PartnerProfile(
                                name = name.trim(),
                                birthDay = day,
                                birthMonth = month,
                                birthYear = yearText.trim()
                            )
                            PartnerManager.savePartner(context, profile)
                            com.orbitara.astrology.utils.SoundEffectEngine.playChime()
                            haptic.play(HapticFeedbackType.CelestialResonance)
                            com.orbitara.astrology.notifications.NotificationScheduler.dispatchLoveNotification(
                                context = context,
                                partnerName = profile.name
                            )
                            onPartnerLockedIn()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Remove Partner Option (if one exists)
                if (existingPartner != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp)
                    ) {
                        IosGroupedCard {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        PartnerManager.clearPartner(context)
                                        haptic.play(HapticFeedbackType.Medium)
                                        onPartnerLockedIn()
                                    }
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Remove ${existingPartner.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFFF453A),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
