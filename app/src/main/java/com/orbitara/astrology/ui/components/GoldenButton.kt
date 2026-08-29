package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * iOS Prominent Primary Filled Button
 */
@Composable
fun GoldenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_button_scale",
    )

    val shape = androidx.compose.foundation.shape.CircleShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .scale(scale)
            .clip(shape)
            .background(
                color = if (enabled) AccentIvory else AccentIvory.copy(alpha = 0.25f),
            )
            // Announced as a button, not as a clickable label.
            //
            // `Modifier.clickable` contributes a click action, so TalkBack will offer to
            // activate this — but without a role it reads the text and says nothing about
            // what the element is, so a non-visual user cannot tell a tappable CTA from a
            // paragraph. Role.Button is what makes it announce "Continue, button", and it is
            // also what tells Switch Access and voice control to treat it as an activation
            // target.
            //
            // Set on the shared component rather than at the call sites: this is the app's
            // primary CTA and appears on the welcome screen, every onboarding step, the
            // paywalls and the auth screens. One line here is worth ~30 individual fixes,
            // and it cannot be forgotten by the next screen that uses it.
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = SystemBlack,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
        )
    }
}

/**
 * iOS Tinted / Secondary Button
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_sec_button_scale",
    )

    val shape = androidx.compose.foundation.shape.CircleShape
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .scale(scale)
            .clip(shape)
            .background(
                if (enabled) CardBackgroundElevated else CardBackgroundElevated.copy(alpha = 0.3f)
            )
            .border(
                width = 0.5.dp,
                color = SeparatorOpaque.copy(alpha = 0.5f),
                shape = shape
            )
            // See GoldenButton above for why the role is set here.
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = LabelPrimary,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
        )
    }
}

/**
 * iOS Plain Text Action Button
 */
@Composable
fun PlainIosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = AccentBlue,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.4f else 1f,
        animationSpec = tween(100),
        label = "plain_btn_alpha",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            // 48dp minimum, which this was under.
            //
            // 8dp vertical padding around a 16sp line comes out around 36dp tall. That is
            // below the 48dp minimum touch target in both the Material and WCAG 2.5.5
            // guidance, and this component is used for the low-emphasis text actions that sit
            // *next to* other controls — "Maybe Later" beside a purchase CTA, "Skip" beside
            // Continue. A target that is too small next to a target you did not want is how a
            // mis-tap becomes a purchase.
            //
            // sizeIn rather than height, so a caller can still make it bigger.
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = color.copy(alpha = alpha),
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
        )
    }
}

@Composable
fun GoogleSignInButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_button_scale",
    )

    val shape = androidx.compose.foundation.shape.CircleShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .scale(scale)
            .clip(shape)
            .background(Color.White)
            // Merged, because the label is assembled from two Text nodes — a styled "G" and
            // the wording beside it. Unmerged, TalkBack reads them as separate elements and
            // the first one announces as the single letter "G".
            .semantics(mergeDescendants = true) { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Using a simple styled text for the Google G instead of a heavy drawable
            Text(
                text = "G",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4285F4),
                fontSize = 20.sp,
                modifier = Modifier.padding(end = 12.dp)
            )
            Text(
                text = "Continue with Google",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1F1F1F),
                fontSize = 17.sp,
            )
        }
    }
}
