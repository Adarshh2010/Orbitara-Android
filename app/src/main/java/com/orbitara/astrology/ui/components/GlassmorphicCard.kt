package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*

// ═══════════════════════════════════════════════════════════
//  Apple HIG / Liquid Glass Components
// ═══════════════════════════════════════════════════════════

/**
 * The shared card: one flat fill one step above the page and a flat hairline edge. The name
 * is historical; there is no glass, gradient rim or blur any more, which read as generated.
 */
import com.orbitara.astrology.ui.components.glassmorphicBackground

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = CosmicRadius.Large.dp,
    borderAlpha: Float = 0.1f,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.98f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glass_card_scale",
    )

    val shape = RoundedCornerShape(cornerRadius)
    
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark
    val edge = if (isDark) Color.White.copy(alpha = (borderAlpha * 1.4f).coerceAtMost(0.2f)) else Color(0xFFD3C9B6)

    val cardModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .fillMaxWidth()
        .clip(shape)
        .background(palette.card)
        .border(
            width = 0.8.dp,
            color = edge,
            shape = shape
        )
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
            } else Modifier
        )

    Column(
        modifier = cardModifier.padding(CosmicSpacing.Medium.dp),
        content = content,
    )
}

/**
 * Large Navigation Title (iOS Style)
 */
@Composable
fun AppleLargeTitle(
    title: String,
    subtitle: String? = null,
    serifTitle: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        if (subtitle != null) {
            Text(
                text = subtitle.uppercase(),
                style = OrbitaraEyebrow,
                color = LabelSecondary,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Text(
            text = title,
            style = if (serifTitle) {
                MaterialTheme.typography.displayLarge.copy(
                    fontFamily = com.orbitara.astrology.theme.OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.sp
                )
            } else {
                MaterialTheme.typography.displayLarge
            },
            color = LabelPrimary
        )
    }
}

/**
 * iOS Grouped Card Container
 */
@Composable
fun IosGroupedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = CosmicRadius.Medium.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val isDark = OrbitaraTheme.colors.isDark
    val borderColor = if (isDark) OrbitaraTheme.colors.separator else Color(0xFFD6CEBF)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OrbitaraTheme.colors.cardElevated)
            .border(0.8.dp, borderColor, shape),
        content = content,
    )
}

/**
 * iOS Row Divider for Grouped Card Lists
 */
@Composable
fun IosRowDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = CosmicSpacing.Medium.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(0.5.dp)
            .background(SeparatorColor)
    )
}

/**
 * iOS Grouped List Row with Chevron and optional subtitle/detail
 */
@Composable
fun IosListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    detailText: String? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    /** Overridden only by destructive rows, which must not read as ordinary settings. */
    titleColor: Color = LabelPrimary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val palette = OrbitaraTheme.colors
    val pressAlpha by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.06f else 0f,
        label = "ios_row_pressed"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.textPrimary.copy(alpha = pressAlpha))
            .then(
                if (onClick != null) {
                    Modifier
                        .semantics(mergeDescendants = true) { role = Role.Button }
                        .heightIn(min = 52.dp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                } else Modifier
            )
            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor
                    )
                    if (onInfoClick != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(OrbitaraTheme.colors.cardElevated)
                                .border(0.6.dp, OrbitaraTheme.colors.accentGold.copy(alpha = 0.4f), androidx.compose.foundation.shape.CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onInfoClick
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "?",
                                style = MaterialTheme.typography.labelSmall,
                                color = OrbitaraTheme.colors.accentGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary
                    )
                }
            }

            if (detailText != null) {
                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = LabelSecondary,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }

            if (trailingContent != null) {
                trailingContent()
            } else if (onClick != null) {
                Icon(
                    imageVector = OrbitaraIcons.ChevronRight,
                    contentDescription = null,
                    tint = LabelTertiary,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(20.dp)
                )
            }
        }
    }
}
