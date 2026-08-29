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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*

// ═══════════════════════════════════════════════════════════
//  Apple HIG / Liquid Glass Components
// ═══════════════════════════════════════════════════════════

/**
 * Liquid Glass Card - The core component for the new aesthetic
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
    
    val cardModifier = modifier
        .scale(scale)
        .fillMaxWidth()
        .clip(shape)
        .glassmorphicBackground(
            tint = SystemDarkGrouped.copy(alpha = 0.5f),
            grainAlpha = 0.04f
        )
        .border(
            width = 0.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = borderAlpha * 2),
                    Color.White.copy(alpha = 0f),
                    Color.White.copy(alpha = borderAlpha)
                )
            ),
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .iosShadow(
                color = Color.Black.copy(alpha = 0.3f),
                borderRadius = cornerRadius,
                blurRadius = 16.dp,
                offsetY = 8.dp
            )
            .clip(shape)
            .background(SystemDarkGrouped),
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
    onClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    /** Overridden only by destructive rows, which must not read as ordinary settings. */
    titleColor: Color = LabelPrimary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val backgroundAlpha by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.15f else 0f,
        label = "ios_row_pressed"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(SystemBlack.copy(alpha = backgroundAlpha))
            .then(
                if (onClick != null) {
                    // One accessibility node per row, announced as a button.
                    //
                    // A row is up to four separate Text nodes: title, subtitle, detailText and
                    // whatever the caller passes as trailingContent. Unmerged, TalkBack stops
                    // on each of them, so "Birth details" and "12/5/1990 · Delhi" are two
                    // separate swipes and neither announces that the row opens anything.
                    // Merging makes it a single stop that reads the whole row, and Role.Button
                    // says what tapping it does.
                    //
                    // Applied to the shared component because this row is the entire Profile
                    // settings list and most of Explore's feature list — roughly twenty rows,
                    // every one of which would otherwise need the same three lines.
                    //
                    // Only when onClick != null: a purely informational row is not a button,
                    // and labelling it one would have TalkBack offer an action that does
                    // nothing.
                    Modifier
                        .semantics(mergeDescendants = true) { role = Role.Button }
                        .heightIn(min = 48.dp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                } else Modifier
            )
            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = titleColor
                )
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
                    imageVector = Icons.Rounded.ChevronRight,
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
