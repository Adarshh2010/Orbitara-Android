package com.orbitara.astrology.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * ═══════════════════════════════════════════════════════════
 *  Orbitara Canonical Component System
 *  Celestial Intelligence & Dual-Aura Architecture
 * ═══════════════════════════════════════════════════════════
 */

/**
 * High-contrast primary action button in Stardust Champagne Gold.
 * Features subtle physics-based spring compression on press.
 */
@Composable
fun OrbitaraPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = Icons.AutoMirrored.Rounded.ArrowForward,
    height: Dp = 54.dp,
    containerColor: Color = OrbitaraTheme.colors.accentGold,
    contentColor: Color = if (OrbitaraTheme.colors.isDark) Color(0xFF0B0B10) else Color(0xFFFFFFFF),
) {
    val haptic = rememberHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.97f else 1f,
        animationSpec = tween(120),
        label = "primary_button_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .height(height)
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
            .background(if (enabled) containerColor else containerColor.copy(alpha = 0.35f))
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.play(HapticFeedbackType.Medium)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = contentColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    letterSpacing = 0.2.sp
                )
                if (trailingIcon != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Secondary subtle button with a hairline border and theme-adaptive glass surface.
 */
@Composable
fun OrbitaraSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    height: Dp = 50.dp,
    borderColor: Color = OrbitaraTheme.colors.separator,
    contentColor: Color = OrbitaraTheme.colors.textPrimary,
) {
    val haptic = rememberHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = tween(120),
        label = "secondary_button_scale"
    )

    val surfaceColor = if (OrbitaraTheme.colors.isDark) {
        OrbitaraTheme.colors.cardElevated.copy(alpha = 0.6f)
    } else {
        OrbitaraTheme.colors.cardElevated
    }

    Box(
        modifier = modifier
            .scale(scale)
            .height(height)
            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
            .background(surfaceColor)
            .border(
                width = 0.8.dp,
                color = if (isPressed) OrbitaraTheme.colors.accentGold.copy(alpha = 0.6f) else borderColor,
                shape = RoundedCornerShape(CosmicRadius.Full.dp)
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.play(HapticFeedbackType.Selection)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                fontFamily = OrbitaraSansFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = contentColor
            )
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Editorial section header with uppercase tracking and subtle gold anchor dot.
 */
@Composable
fun OrbitaraSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val palette = OrbitaraTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(palette.accentGold)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                style = OrbitaraEyebrow,
                color = palette.textSecondary,
                letterSpacing = 1.4.sp,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        trailingContent?.invoke()
    }
}

/**
 * Core Quiet Luxury Container Card with hairline border and soft ambient depth.
 */
@Composable
fun OrbitaraInsightCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = OrbitaraTheme.colors.card,
    borderColor: Color = OrbitaraTheme.colors.separatorOpaque,
    cornerRadius: Dp = CosmicRadius.Large.dp,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor)
            .border(
                width = 0.6.dp,
                color = borderColor,
                shape = RoundedCornerShape(cornerRadius)
            )
            .clickable(onClick = onClick)
    } else {
        modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor)
            .border(
                width = 0.6.dp,
                color = borderColor,
                shape = RoundedCornerShape(cornerRadius)
            )
    }

    Column(
        modifier = cardModifier.padding(contentPadding),
        content = content
    )
}

/**
 * Editorial Card for profound insights, affirmations, and transit statements.
 * Features a pull quote in Cormorant Garamond with provenance caption.
 */
@Composable
fun OrbitaraEditorialCard(
    headline: String,
    bodyText: String,
    provenanceTag: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val palette = OrbitaraTheme.colors
    OrbitaraInsightCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(22.dp)
    ) {
        if (provenanceTag != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(palette.accentGold)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = provenanceTag.uppercase(),
                    style = OrbitaraEyebrow,
                    color = palette.accentGold,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Text(
            text = headline,
            fontFamily = OrbitaraSerifFamily,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            lineHeight = 29.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = bodyText,
            fontFamily = OrbitaraSansFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            color = palette.textSecondary,
            lineHeight = 21.sp
        )
    }
}

/**
 * Compact, contextual follow-up chip.
 * Directly derived from the astrologer's previous answer or current transit.
 */
@Composable
fun OrbitaraQuestionChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val haptic = rememberHapticFeedback()
    val palette = OrbitaraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = tween(100),
        label = "chip_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
            .background(palette.cardElevated)
            .border(
                width = 0.6.dp,
                color = if (isPressed) palette.accentGold else palette.separator,
                shape = RoundedCornerShape(CosmicRadius.Full.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.play(HapticFeedbackType.Selection)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = palette.accentGold,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                fontFamily = OrbitaraSansFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary
            )
        }
    }
}

/**
 * Signature Astronomical Reading Receipt.
 * Explicitly displays Swiss Ephemeris mathematical placements behind an insight.
 */
@Composable
fun OrbitaraReadingReceipt(
    placements: List<String>,
    calculationSource: String = "Calculated by Orbitara",
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val palette = OrbitaraTheme.colors
    val haptic = rememberHapticFeedback()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardInset)
            .border(0.5.dp, palette.separator, RoundedCornerShape(14.dp))
            .clickable {
                haptic.play(HapticFeedbackType.Light)
                expanded = !expanded
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = palette.accentGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "READING PROVENANCE",
                        style = OrbitaraEyebrow,
                        color = palette.accentGold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (expanded) "Hide" else "Show coordinates",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    placements.forEach { placement ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(3.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentGold)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = placement,
                                style = OrbitaraTechnical,
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Calculated via $calculationSource. Sub-arcsecond precision.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

/**
 * Editorial Empty State.
 * Explains what lives here with reassurance and a single clear action.
 */
@Composable
fun OrbitaraEmptyState(
    title: String,
    description: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    illustration: (@Composable () -> Unit)? = null
) {
    val palette = OrbitaraTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (illustration != null) {
            illustration()
            Spacer(modifier = Modifier.height(20.dp))
        }

        Text(
            text = title,
            fontFamily = OrbitaraSerifFamily,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            textAlign = TextAlign.Center,
            lineHeight = 28.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = description,
            fontFamily = OrbitaraSansFamily,
            fontSize = 14.sp,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )

        if (actionText != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(24.dp))
            OrbitaraSecondaryButton(
                text = actionText,
                onClick = onActionClick
            )
        }
    }
}

/**
 * Reassuring error state with a single retry action and zero scary jargon.
 */
@Composable
fun OrbitaraErrorState(
    message: String = "Couldn't load this. Check your connection and try again.",
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = OrbitaraTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "A quiet moment in the sky",
            fontFamily = OrbitaraSerifFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        OrbitaraSecondaryButton(
            text = "Try Again",
            leadingIcon = Icons.Rounded.Refresh,
            onClick = onRetry,
            height = 42.dp
        )
    }
}
