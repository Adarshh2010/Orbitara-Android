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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import kotlinx.coroutines.delay

@Composable
fun CosmicFocusScreen(
    onNext: () -> Unit,
    onFocusSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTitle by remember { mutableStateOf(false) }
    // Selectable immediately. Same reason as ProfessionalStatusScreen: a list that is on
    // screen but not yet composed swallows the first tap.
    var showList by remember { mutableStateOf(true) }
    var selectedOptions by remember { mutableStateOf(setOf("Love & that one person")) }

    LaunchedEffect(Unit) {
        delay(200)
        showTitle = true
        delay(300)
        showList = true
    }

    val options = listOf(
        "Love & that one person",
        "Money, wealth & security",
        "Figuring out my life path",
        "Calming my overactive mind",
        "Work, ambition & next steps"
    )

    Box(modifier = modifier.fillMaxSize()) {
        StarfieldBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(72.dp))

            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(600)) + slideInVertically(
                    initialOffsetY = { -it / 4 },
                    animationSpec = tween(600, easing = FastOutSlowInEasing),
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "What's on your mind lately?",
                        style = MaterialTheme.typography.displaySmall,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Be honest — where does your brain drift when you should be sleeping?",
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
                            tween(400, delayMillis = index * 80)
                        ) + slideInVertically(
                            initialOffsetY = { it / 4 },
                            animationSpec = tween(400, delayMillis = index * 80)
                        )
                    ) {
                        val cardScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.025f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "scale_$index",
                        )
                        val shape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                }
                                .clip(shape)
                                .background(if (isSelected) AccentGold.copy(alpha = 0.12f) else CardBackgroundSubtle)
                                .border(
                                    1.dp,
                                    if (isSelected) AccentGold else SeparatorColor.copy(alpha = 0.35f),
                                    shape
                                )
                                .iosPressable(hapticType = HapticFeedbackType.Selection) {
                                    selectedOptions = if (isSelected) {
                                        selectedOptions - option
                                    } else {
                                        selectedOptions + option
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isSelected) LabelPrimary else LabelSecondary,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 16.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = AccentGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            AnimatedVisibility(
                visible = selectedOptions.isNotEmpty(),
                enter = fadeIn(tween(300)) + slideInVertically(initialOffsetY = { it / 2 }),
                exit = fadeOut(tween(300)) + slideOutVertically(targetOffsetY = { it / 2 })
            ) {
                Column {
                    CinematicContinueButton(
                        text = "Read my mind",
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
