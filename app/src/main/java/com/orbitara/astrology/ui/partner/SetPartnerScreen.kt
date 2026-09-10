package com.orbitara.astrology.ui.partner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetPartnerScreen(
    onNavigateBack: () -> Unit,
    onPartnerLockedIn: () -> Unit
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

    val existingPartner = remember { PartnerManager.getPartner(context) }
    var name by rememberSaveable { mutableStateOf(existingPartner?.name ?: "") }
    var dayText by rememberSaveable { mutableStateOf(existingPartner?.birthDay?.takeIf { it > 0 }?.toString() ?: "") }
    var monthText by rememberSaveable { mutableStateOf(existingPartner?.birthMonth?.takeIf { it > 0 }?.toString() ?: "") }
    var yearText by rememberSaveable { mutableStateOf(existingPartner?.birthYear ?: "") }
    var errorMessage by remember { mutableStateOf("") }

    val day = dayText.toIntOrNull() ?: 0
    val month = monthText.toIntOrNull() ?: 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    ) {
        // Local atmospheric field: instant, private and reliable offline.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.6f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF252039), Color(0xFF171424), Color(0xFF0D0C14))
                    )
                )
        )

        // Gradient overlay for seamless fade into the dark background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.7f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF0D0C14).copy(alpha = 0.8f),
                            Color(0xFF0D0C14)
                        )
                    )
                )
        )

        // Top Bar
        IconButton(
            onClick = onNavigateBack,
            modifier = Modifier
                .padding(top = 48.dp, start = 16.dp)
                .align(Alignment.TopStart)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
        }

        // Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.fillMaxHeight(0.35f))
            Spacer(modifier = Modifier.height(60.dp)) // Extra push down

            Text(
                text = "WHO HOLDS YOUR HEART?",
                style = OrbitaraEyebrow,
                color = Color(0xFFFF2D55),
                fontSize = 12.sp,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (existingPartner != null)
                    "Update details for ${existingPartner.name} to see how your two souls connect."
                else
                    "Add their details to see how your two souls connect, where you click effortlessly, and what your bond is meant to teach you.",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp),
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(40.dp))

            // Form Fields
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                // Name Field
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = ""
                    },
                    label = { Text("Their name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFFF2D55),
                        unfocusedBorderColor = SeparatorColor,
                        focusedTextColor = AccentIvory,
                        unfocusedTextColor = AccentIvory,
                        focusedContainerColor = Color(0xFF181628).copy(alpha = 0.6f),
                        unfocusedContainerColor = Color(0xFF181628).copy(alpha = 0.6f)
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Date of Birth Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = dayText,
                        onValueChange = {
                            if (it.length <= 2 && it.all { c -> c.isDigit() }) dayText = it
                            errorMessage = ""
                        },
                        label = { Text("DD") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF2D55),
                            unfocusedBorderColor = SeparatorColor,
                            focusedTextColor = AccentIvory,
                            unfocusedTextColor = AccentIvory,
                            focusedContainerColor = Color(0xFF181628).copy(alpha = 0.6f),
                            unfocusedContainerColor = Color(0xFF181628).copy(alpha = 0.6f)
                        )
                    )

                    OutlinedTextField(
                        value = monthText,
                        onValueChange = {
                            if (it.length <= 2 && it.all { c -> c.isDigit() }) monthText = it
                            errorMessage = ""
                        },
                        label = { Text("MM") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF2D55),
                            unfocusedBorderColor = SeparatorColor,
                            focusedTextColor = AccentIvory,
                            unfocusedTextColor = AccentIvory,
                            focusedContainerColor = Color(0xFF181628).copy(alpha = 0.6f),
                            unfocusedContainerColor = Color(0xFF181628).copy(alpha = 0.6f)
                        )
                    )

                    OutlinedTextField(
                        value = yearText,
                        onValueChange = {
                            if (it.length <= 4 && it.all { c -> c.isDigit() }) yearText = it
                            errorMessage = ""
                        },
                        label = { Text("YYYY") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF2D55),
                            unfocusedBorderColor = SeparatorColor,
                            focusedTextColor = AccentIvory,
                            unfocusedTextColor = AccentIvory,
                            focusedContainerColor = Color(0xFF181628).copy(alpha = 0.6f),
                            unfocusedContainerColor = Color(0xFF181628).copy(alpha = 0.6f)
                        )
                    )
                }

                AnimatedVisibility(
                    visible = errorMessage.isNotBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFF453A),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                GoldenButton(
                    text = "Lock In My Person",
                    onClick = {
                        if (name.isBlank()) {
                            errorMessage = "Tell us their name first :)"
                            return@GoldenButton
                        }
                        if (day !in 1..31 || month !in 1..12 || yearText.length != 4) {
                            errorMessage = "Double-check their birthday so the stars get it right"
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
                        onPartnerLockedIn()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = "Where you two align, what you teach each other, and why your hearts chose this path.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
            
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}
