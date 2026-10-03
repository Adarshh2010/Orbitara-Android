package com.orbitara.astrology.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.glassmorphicBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Classic Docked Navigation Bar.
 *
 * Implements:
 * - Edge-to-edge docked glassmorphic tab bar with navigationBarsPadding.
 * - Soft dissolve gradient edge above the bar so scrolling content fades smoothly.
 * - Hairline top separator rule.
 * - Material tab icons with active state morphing.
 * - Subtle active indicator pill dot below label.
 */
@Composable
fun BottomNavBar(
    selectedDestination: MainDestination,
    onItemSelected: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
    currentFractionProvider: (() -> Float)? = null,
) {
    val haptic = rememberHapticFeedback()
    val isDark = OrbitaraTheme.colors.isDark
    val barBgColor = if (isDark) Color(0xF2101015) else Color(0xF8FAF7F0)
    val separatorColor = OrbitaraTheme.colors.separator

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Dissolve edge. Prevents scrolling content from colliding abruptly with the bottom bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, barBgColor.copy(alpha = 0.75f)),
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassmorphicBackground(tint = barBgColor.copy(alpha = 0.88f), grainAlpha = 0.04f)
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            // iOS hairline top border
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(separatorColor)
                    .align(Alignment.TopCenter),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MainDestination.entries.forEach { item ->
                    BottomNavItemView(
                        item = item,
                        isSelected = selectedDestination == item,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedDestination != item) {
                                haptic.play(HapticFeedbackType.Selection)
                                onItemSelected(item)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavItemView(
    item: MainDestination,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(item.labelRes)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_nav_scale",
    )

    val activeColor = OrbitaraTheme.colors.accentGold
    val inactiveColor = OrbitaraTheme.colors.textMuted
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) activeColor else inactiveColor,
        animationSpec = tween(180),
        label = "nav_icon_tint",
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) activeColor else inactiveColor,
        animationSpec = tween(180),
        label = "nav_label_color",
    )

    Column(
        modifier = modifier
            .scale(scale)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = label
            }
            .sizeIn(minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(26.dp),
        ) {
            Icon(
                imageVector = if (isSelected) item.iconFilled else item.iconOutlined,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                letterSpacing = 0.2.sp,
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Subtle active gold indicator dot
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(width = if (isSelected) 12.dp else 0.dp, height = 2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(if (isSelected) activeColor else Color.Transparent),
        )
    }
}
