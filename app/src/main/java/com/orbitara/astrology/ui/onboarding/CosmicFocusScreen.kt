package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground

@Composable
fun CosmicFocusScreen(
    onNext: () -> Unit,
    onFocusSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showTitle = true
    // Selectable immediately. Same reason as ProfessionalStatusScreen: a list that is on
    // screen but not yet composed swallows the first tap.
    val showList = true
    var selectedOptions by remember { mutableStateOf(emptySet<String>()) }

    val options = listOf(
        "Wealth & Money",
        "Romantic Relationships",
        "Career Path",
        "Mental Peace",
        "Academic Success"
    )

    Box(modifier = modifier.fillMaxSize()) {
        StarfieldBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(72.dp))

            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(CosmicMotion.Deliberate)) + slideInVertically(
                    initialOffsetY = { -it / 4 },
                    animationSpec = tween(CosmicMotion.Deliberate, easing = CosmicMotion.Easing),
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Cosmic Focus",
                        style = MaterialTheme.typography.displaySmall,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "What area of your life needs the most clarity right now?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                options.forEachIndexed { index, option ->
                    val isSelected = selectedOptions.contains(option)
                    AnimatedVisibility(
                        visible = showList,
                        enter = fadeIn(
                            tween(CosmicMotion.Standard, delayMillis = index * 40)
                        ) + slideInVertically(
                            initialOffsetY = { it / 4 },
                            animationSpec = tween(CosmicMotion.Standard, delayMillis = index * 40)
                        )
                    ) {
                        val shape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(if (isSelected) AccentBlue.copy(alpha = 0.15f) else CardBackgroundSubtle)
                                .border(
                                    1.dp,
                                    if (isSelected) AccentIvory else SeparatorColor.copy(alpha = 0.2f),
                                    shape
                                )
                                .pressable(scaleTo = 0.985f) {
                                    selectedOptions = if (isSelected) {
                                        selectedOptions - option
                                    } else {
                                        selectedOptions + option
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) LabelPrimary else LabelSecondary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            AnimatedVisibility(
                visible = selectedOptions.isNotEmpty(),
                enter = fadeIn(tween(CosmicMotion.Quick)) + slideInVertically(initialOffsetY = { it / 2 }),
                exit = fadeOut(tween(CosmicMotion.Quick)) + slideOutVertically(targetOffsetY = { it / 2 })
            ) {
                Column {
                    GoldenButton(
                        text = "Continue",
                        onClick = {
                            onFocusSelected(selectedOptions.joinToString(", "))
                            onNext()
                        }
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}
