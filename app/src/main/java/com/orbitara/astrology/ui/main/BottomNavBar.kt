package com.orbitara.astrology.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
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
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Luxury Floating Navigation Bar with Spotlight Projection & Smooth Gliding Animation.
 *
 * Implements:
 * - Floating pill capsule dock with dark obsidian glass.
 * - Illuminated glowing indicator line/bar at the top edge of the active tab.
 * - Conical downward spotlight projection (light beam) radiating over the active icon.
 * - Physics-based fluid horizontal gliding animation when switching or swiping tabs.
 */
@Composable
fun BottomNavBar(
    selectedDestination: MainDestination,
    onItemSelected: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
    currentFractionProvider: (() -> Float)? = null,
) {
    val haptic = rememberHapticFeedback()
    val entries = remember { MainDestination.entries }
    val tabCount = entries.size

    val animatedTabPosition by animateFloatAsState(
        targetValue = selectedDestination.ordinal.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_spotlight_position"
    )

    val isDark = OrbitaraTheme.colors.isDark
    val spotlightColor = OrbitaraTheme.colors.accentGold
    val navBg = if (isDark) Color(0xF2101015) else Color(0xF8FAF7F0)
    val rimBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0x35FFFFFF),
                Color(0x10FFFFFF)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFC4B8A2),
                Color(0xFFDCD4C4)
            )
        )
    }

    val cachedBeamPath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        // Floating pill container with subtle luxury rim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(navBg)
                .border(
                    width = 0.8.dp,
                    brush = rimBrush,
                    shape = RoundedCornerShape(32.dp)
                )
        ) {
            // ── 1. The Dynamic Top Spotlight & Downward Conical Light Beam ──
            Canvas(modifier = Modifier.fillMaxSize()) {
                val totalWidth = size.width
                val totalHeight = size.height
                if (totalWidth <= 0f || totalHeight <= 0f) return@Canvas

                val tabWidth = totalWidth / tabCount
                // Read fraction inside draw phase to completely avoid recomposition during swipes
                val currentPos = currentFractionProvider?.invoke() ?: animatedTabPosition
                val clampedPosition = currentPos.coerceIn(0f, (tabCount - 1).toFloat())
                val centerX = (clampedPosition + 0.5f) * tabWidth

                val topBeamWidth = 36.dp.toPx()
                val bottomBeamWidth = 74.dp.toPx()
                val beamHeight = totalHeight

                // Reusable trapezoidal downward spotlight cone path
                cachedBeamPath.reset()
                cachedBeamPath.moveTo(centerX - topBeamWidth / 2f, 0f)
                cachedBeamPath.lineTo(centerX + topBeamWidth / 2f, 0f)
                cachedBeamPath.lineTo(centerX + bottomBeamWidth / 2f, beamHeight)
                cachedBeamPath.lineTo(centerX - bottomBeamWidth / 2f, beamHeight)
                cachedBeamPath.close()

                // Draw the conical downward light beam with smooth luxury vertical fade
                drawPath(
                    path = cachedBeamPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = if (isDark) 0.10f else 0.07f),
                            spotlightColor.copy(alpha = if (isDark) 0.03f else 0.02f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = beamHeight
                    )
                )

                // Soft radiant glow emission at the top indicator root
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                            spotlightColor.copy(alpha = if (isDark) 0.05f else 0.03f),
                            Color.Transparent
                        ),
                        center = Offset(centerX, 0f),
                        radius = 24.dp.toPx()
                    ),
                    radius = 24.dp.toPx(),
                    center = Offset(centerX, 0f)
                )

                // ── 2. The Glowing Top Light Bar (Indicator Line / Pill) ──
                val indicatorWidth = 34.dp.toPx()
                val indicatorHeight = 3.5.dp.toPx()

                // Outer illuminated indicator body
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = 0.40f),
                            Color.White.copy(alpha = 0.95f),
                            spotlightColor.copy(alpha = 0.40f)
                        ),
                        startX = centerX - indicatorWidth / 2f,
                        endX = centerX + indicatorWidth / 2f
                    ),
                    topLeft = Offset(centerX - indicatorWidth / 2f, 0f),
                    size = Size(indicatorWidth, indicatorHeight),
                    cornerRadius = CornerRadius(indicatorHeight / 2f, indicatorHeight / 2f)
                )

                // Intense incandescent white-hot core
                val coreWidth = 16.dp.toPx()
                val coreHeight = 2.0.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.95f),
                    topLeft = Offset(centerX - coreWidth / 2f, 0f),
                    size = Size(coreWidth, coreHeight),
                    cornerRadius = CornerRadius(coreHeight / 2f, coreHeight / 2f)
                )
            }

            // ── 3. Tab Items Row ──
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                entries.forEach { item ->
                    val isSelected = selectedDestination == item
                    BottomNavItemView(
                        item = item,
                        isSelected = isSelected,
                        selectedColor = spotlightColor,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedDestination != item) {
                                haptic.play(HapticFeedbackType.Selection)
                                onItemSelected(item)
                            }
                        }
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
    selectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(item.labelRes)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else if (isSelected) 1.06f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "nav_scale",
    )

    val unselectedColor = OrbitaraTheme.colors.textMuted
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) selectedColor else unselectedColor,
        animationSpec = tween(200),
        label = "nav_icon_tint"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) selectedColor else unselectedColor,
        animationSpec = tween(200),
        label = "nav_label_color"
    )

    var lastClickTime by remember { mutableLongStateOf(0L) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastClickTime >= 200L) {
                        lastClickTime = now
                        onClick()
                    }
                },
            )
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(26.dp),
        ) {
            Icon(
                imageVector = if (isSelected) item.iconFilled else item.iconOutlined,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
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
    }
}
