package com.orbitara.astrology.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.SystemDarkBackground
import com.orbitara.astrology.ui.components.ConnectingCosmicDust
import com.orbitara.astrology.ui.components.OrbitaraComparisonContent
import com.orbitara.astrology.ui.components.StarfieldBackground

/**
 * The dedicated Onboarding step: The Orbitara Standard & Brand Story.
 *
 * Positioned right after chart building so the seeker sees why Orbitara's calculated accuracy
 * and all-in-one super-app sanctuary is their ultimate cosmic destination before signup.
 */
@Composable
fun OrbitaraStoryAndComparisonScreen(
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    ) {
        StarfieldBackground()
        ConnectingCosmicDust(particleCount = 16)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 16.dp)
        ) {
            OrbitaraComparisonContent(
                isEmbeddedInSheet = false,
                onContinue = onNext,
                continueButtonText = "Begin My Cosmic Journey",
            )
        }
    }
}
