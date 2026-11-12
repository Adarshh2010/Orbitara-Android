package com.orbitara.astrology.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*

import com.orbitara.astrology.ui.components.glassmorphicBackground

/**
 * Orbitara top bar for pushed pages.
 *
 * Sits on the page's own canvas (no glass, no fill), with an ink back chevron and label on the
 * left, a serif title in the middle, an optional gold text action on the right, and a hairline
 * under it when there is a title. Theme colours only, so it is correct in light and dark.
 */
@Composable
fun IosNavigationBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backText: String = "Back",
    trailingActionText: String? = null,
    onTrailingAction: (() -> Unit)? = null,
) {
    val colors = OrbitaraTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Back button on left
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBack)
                    .padding(start = 4.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = OrbitaraIcons.ChevronLeft,
                        contentDescription = if (backText.isBlank()) "Back" else null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                    if (backText.isNotBlank()) {
                        Text(
                            text = backText,
                            color = colors.textPrimary,
                            fontFamily = OrbitaraSansFamily,
                            fontSize = 15.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Center title
        if (title.isNotBlank()) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 84.dp),
            )
        }

        // Optional trailing text action on right
        if (trailingActionText != null && onTrailingAction != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onTrailingAction)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Text(
                    text = trailingActionText,
                    color = colors.accentGold,
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Hairline under the bar, only when it carries a title.
        if (title.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(colors.separator)
            )
        }
    }
}

/**
 * Native iOS Style Text Input Field
 */
@Composable
fun IosTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(CardBackground)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelTertiary,
                fontSize = 15.sp,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = LabelPrimary,
                fontSize = 15.sp,
            ),
            cursorBrush = SolidColor(AccentBlue),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            singleLine = singleLine,
        )
    }
}

/**
 * Native iOS Segmented Control
 */
@Composable
fun IosSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(9.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SystemDarkGrouped)
            .padding(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val scale by animateFloatAsState(
                    targetValue = if (isPressed) 0.97f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "seg_scale",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            if (isSelected) SystemDarkElevated else Color.Transparent
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onOptionSelected(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) LabelPrimary else LabelSecondary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

/**
 * Authentic Apple iOS 17/18 Style Toggle Switch
 * 51dp x 31dp track, 27dp circular sliding thumb with spring physics and haptics.
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeTrackColor: Color = Color(0xFF34C759), // Apple System Green
    inactiveTrackColor: Color = Color(0xFF39393D),
    thumbColor: Color = Color.White,
) {
    val haptic = com.orbitara.astrology.utils.rememberHapticFeedback()
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = 500f
        ),
        label = "ios_switch_thumb"
    )

    val trackColor by animateColorAsState(
        targetValue = if (checked) activeTrackColor else inactiveTrackColor,
        animationSpec = tween(durationMillis = 200),
        label = "ios_switch_track"
    )

    Box(
        modifier = modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) trackColor else trackColor.copy(alpha = 0.5f))
            .then(
                if (onCheckedChange != null && enabled) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Selection)
                            onCheckedChange(!checked)
                        }
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(27.dp)
                .iosShadow(
                    color = Color.Black.copy(alpha = 0.3f),
                    borderRadius = 14.dp,
                    blurRadius = 4.dp,
                    offsetY = 1.dp
                )
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

/**
 * Iconic Apple Settings Style Squircle Icon Badge
 */
@Composable
fun IosIconBadge(
    backgroundColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    iconTint: Color = Color.White,
    size: androidx.compose.ui.unit.Dp = 30.dp,
    iconSize: androidx.compose.ui.unit.Dp = 18.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(7.dp))
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * iOS Inset Grouped Section with Eyebrow Header, Card, and Optional Footer
 */
@Composable
fun IosGroupedSection(
    modifier: Modifier = Modifier,
    headerText: String? = null,
    footerText: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (headerText != null) {
            Text(
                text = headerText.uppercase(),
                style = OrbitaraEyebrow,
                color = LabelSecondary,
                modifier = Modifier
                    .padding(horizontal = CosmicSpacing.Medium.dp)
                    .padding(bottom = 6.dp)
            )
        }

        Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
            IosGroupedCard(content = content)
        }

        if (footerText != null) {
            Text(
                text = footerText,
                style = MaterialTheme.typography.bodySmall,
                color = LabelTertiary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier
                    .padding(horizontal = CosmicSpacing.Medium.dp)
                    .padding(top = 6.dp)
            )
        }
    }
}

/**
 * Authentic Apple iOS Style Alert Dialog
 * Centered modal card with hairline action button dividers.
 */
@Composable
fun IosAlertDialog(
    title: String,
    message: String,
    onDismissRequest: () -> Unit,
    confirmText: String = "OK",
    onConfirm: () -> Unit,
    dismissText: String? = "Cancel",
    isDestructive: Boolean = false,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest) {
        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SystemDarkElevated)
                .border(0.5.dp, SeparatorColor, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                }

                // Horizontal hairline
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(SeparatorColor)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissText != null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(onClick = onDismissRequest),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dismissText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AccentBlue,
                                fontWeight = FontWeight.Normal,
                                fontSize = 16.sp
                            )
                        }

                        // Vertical hairline
                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .fillMaxHeight()
                                .background(SeparatorColor)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = confirmText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isDestructive) DestructiveRed else AccentBlue,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Authentic Apple iOS Action Sheet Item
 */
data class IosActionItem(
    val title: String,
    val isDestructive: Boolean = false,
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    val onClick: () -> Unit
)

/**
 * Authentic Apple iOS Action Sheet Modal
 */
@Composable
fun IosActionSheet(
    title: String? = null,
    message: String? = null,
    actions: List<IosActionItem>,
    cancelText: String = "Cancel",
    onDismissRequest: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Actions Group
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SystemDarkElevated)
                        .border(0.5.dp, SeparatorColor, RoundedCornerShape(14.dp))
                ) {
                    if (title != null || message != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (title != null) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LabelSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (message != null) {
                                if (title != null) Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LabelTertiary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(SeparatorColor)
                        )
                    }

                    actions.forEachIndexed { index, action ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(SeparatorColor)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(onClick = {
                                    action.onClick()
                                    onDismissRequest()
                                })
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (action.icon != null) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = null,
                                    tint = if (action.isDestructive) DestructiveRed else AccentBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(
                                text = action.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (action.isDestructive) DestructiveRed else AccentBlue,
                                fontWeight = FontWeight.Normal,
                                fontSize = 18.sp
                            )
                        }
                    }
                }

                // Isolated Cancel Button Pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SystemDarkElevated)
                        .border(0.5.dp, SeparatorColor, RoundedCornerShape(14.dp))
                        .clickable(onClick = onDismissRequest),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cancelText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AccentBlue,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp
                    )
                }
            }
        }
    }
}

/**
 * Authentic Apple iOS 17/18 Large Title Header
 * Features eyebrow label, prominent large title (32-34sp), and optional trailing action buttons.
 */
@Composable
fun IosLargeTitleHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CosmicSpacing.Large.dp)
            .padding(top = 12.dp, bottom = 8.dp)
    ) {
        if (eyebrow != null) {
            Text(
                text = eyebrow.uppercase(),
                style = OrbitaraEyebrow,
                color = AccentGold,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    letterSpacing = (-0.5).sp
                ),
                color = AccentIvory,
                modifier = Modifier.weight(1f, fill = false)
            )

            if (trailingContent != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    content = trailingContent
                )
            }
        }

        if (subtitle != null) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                fontSize = 13.sp,
                lineHeight = 17.sp
            )
        }
    }
}

/**
 * Authentic Apple iOS Frosted Glass Action Pill Button
 */
@Composable
fun IosGlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: Color = AccentBlue,
    isHighlighted: Boolean = false,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (isHighlighted) tint.copy(alpha = 0.18f) else SystemDarkElevated)
            .border(0.5.dp, if (isHighlighted) tint.copy(alpha = 0.4f) else SeparatorColor, RoundedCornerShape(20.dp))
            .cosmicPressable { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (isHighlighted) tint else AccentIvory,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }
    }
}

/**
 * Makes a full-screen overlay a hit target for its whole area, so a tap on empty space inside
 * it lands on the overlay instead of falling through to the screen underneath.
 *
 * Compose only hit-tests siblings below a layer when nothing in that layer claims the pointer.
 * A plain Box with a background claims nothing, so the Explore tiles behind a tool page used to
 * receive taps made on the page's blank areas. This listener claims the gesture and consumes
 * nothing: scrolling, buttons and text fields inside the overlay behave exactly as before.
 * Apply it to the overlay's full-size root, before its content.
 */
fun Modifier.blockTouchesBelow(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent()
        }
    }
}
