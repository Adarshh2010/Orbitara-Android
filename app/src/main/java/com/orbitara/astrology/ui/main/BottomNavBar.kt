package com.orbitara.astrology.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ExploreNews
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.explore.NewDot
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.rememberTodayKey

/**
 * Orbitara's floating dock, drawn the same on Android and iPhone (iOS: OrbitaraDock).
 *
 * A glass capsule with a fine metallic rim: gold catching the light along the top, fading into
 * the hairline. Every tab keeps its place and its name, so the thumb learns where each one
 * lives. The chosen tab sits on a small jewel, espresso by day and gold by night, which glides
 * between the icons with a soft spring. While a reading scrolls down the dock slims to its
 * icons; scrolling back up, or tapping the open tab, brings the names back.
 */
@Composable
fun BottomNavBar(
    selectedDestination: MainDestination,
    onItemSelected: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
    onItemReselected: (MainDestination) -> Unit = {},
    collapsed: Boolean = false,
) {
    val haptic = rememberHapticFeedback()
    val entries = remember { MainDestination.entries }
    val isDark = OrbitaraTheme.colors.isDark
    val gold = OrbitaraTheme.colors.accentGold
    val hairline = if (isDark) Color(0x24FFFFFF) else Color(0xFFD3C9B6)
    val shape = RoundedCornerShape(32.dp)
    val jewel = if (isDark) gold else DockPalette.espresso
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val fontScale = LocalDensity.current.fontScale

    val barHeight by animateDpAsState(
        targetValue = if (collapsed) MainDockLayout.CollapsedHeight else MainDockLayout.barHeight(fontScale),
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "dock_height",
    )
    val topInset by animateDpAsState(
        targetValue = if (collapsed) (MainDockLayout.CollapsedHeight - JewelHeight) / 2 else 8.dp,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "dock_inset",
    )
    val labelAlpha by animateFloatAsState(
        targetValue = if (collapsed) 0f else 1f,
        animationSpec = tween(if (collapsed) 120 else 220),
        label = "dock_labels",
    )
    val position by animateFloatAsState(
        targetValue = selectedDestination.ordinal.toFloat(),
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "dock_jewel",
    )

    val canvas = OrbitaraTheme.colors.canvas
    Box(
        modifier = modifier
            .fillMaxWidth()
            // A soft fade of the page under the dock, so content scrolling beneath it never
            // shows as clutter (the same on the iPhone).
            .background(Brush.verticalGradient(listOf(canvas.copy(alpha = 0f), canvas.copy(alpha = 0.92f), canvas)))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = MainDockLayout.VerticalPadding),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .height(barHeight)
                .shadow(
                    elevation = 24.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.10f),
                )
                .clip(shape)
                .background(if (isDark) DockPalette.obsidian.copy(alpha = 0.94f) else DockPalette.ivory.copy(alpha = 0.96f))
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        listOf(gold.copy(alpha = if (isDark) 0.55f else 0.45f), hairline),
                    ),
                    shape = shape,
                )
                .padding(horizontal = 6.dp),
        ) {
            val slot = maxWidth / entries.size
            // Never negative, however narrow a window the app is squeezed into.
            val jewelWidth = minOf(56.dp, slot - 8.dp).coerceAtLeast(0.dp)
            // The jewel glides beneath the icons; the icons themselves never move.
            Box(
                Modifier
                    .offset { IntOffset((slot * position + (slot - jewelWidth) / 2).roundToPx(), topInset.roundToPx()) }
                    .size(jewelWidth, JewelHeight)
                    .shadow(8.dp, CircleShape, ambientColor = jewel.copy(alpha = 0.35f), spotColor = jewel.copy(alpha = 0.35f))
                    .clip(CircleShape)
                    .background(jewel)
                    .border(0.7.dp, if (isDark) Color.Transparent else gold.copy(alpha = 0.6f), CircleShape),
            )
            // Explore's dot: today's card or a feature not yet opened is waiting there.
            val context = LocalContext.current
            val newsVersion = ExploreNews.version.intValue
            val newsDay = rememberTodayKey()
            val exploreNews = remember(newsVersion, newsDay) { ExploreNews.anyNew(context) }
            Row(Modifier.fillMaxSize()) {
                entries.forEach { item ->
                    val isSelected = selectedDestination == item
                    DockItem(
                        item = item,
                        isSelected = isSelected,
                        isDark = isDark,
                        gold = gold,
                        jewel = jewel,
                        topInset = topInset,
                        labelAlpha = { labelAlpha },
                        dot = exploreNews && item == MainDestination.Explore && !isSelected,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            if (isSelected) onItemReselected(item) else onItemSelected(item)
                        },
                    )
                }
            }
        }
    }
}

private val JewelHeight = 32.dp

/** Shared with fixed page actions so they sit above the actual tab bar footprint. */
internal object MainDockLayout {
    val BarHeight = 64.dp
    val CollapsedHeight = 52.dp
    val VerticalPadding = 6.dp
    val OccupiedHeight = BarHeight + VerticalPadding * 2
    fun barHeight(fontScale: Float) = when {
        fontScale > 1.8f -> 80.dp
        fontScale > 1.35f -> 72.dp
        else -> BarHeight
    }
    fun occupiedHeight(fontScale: Float) = barHeight(fontScale) + VerticalPadding * 2
}

/** Extra space needed when system text is larger; normal-size layouts keep their rhythm. */
@Composable
internal fun mainDockExtraHeight() = MainDockLayout.barHeight(LocalDensity.current.fontScale) - MainDockLayout.BarHeight

/** The palette both phones share for the dock. */
private object DockPalette {
    val espresso = Color(0xFF2A2118)
    val champagne = Color(0xFFF2E0B3)
    val obsidian = Color(0xFF101015)
    val ivory = Color(0xFFFAF7F0)
}

@Composable
private fun DockItem(
    item: MainDestination,
    isSelected: Boolean,
    isDark: Boolean,
    gold: Color,
    jewel: Color,
    topInset: Dp,
    labelAlpha: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dot: Boolean = false,
) {
    val label = stringResource(item.labelRes)
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "dock_press",
    )
    val muted = OrbitaraTheme.colors.textMuted
    val iconTint by animateColorAsState(
        targetValue = when {
            !isSelected -> muted
            isDark -> DockPalette.obsidian
            else -> DockPalette.champagne
        },
        animationSpec = tween(220),
        label = "dock_icon",
    )
    // The chosen name takes the jewel's colour, so the two read as one mark.
    val labelColor by animateColorAsState(if (isSelected) jewel else muted, tween(220), label = "dock_label")
    // Names grow with system text up to a point, then shrink to fit their slot rather than clip.
    val fontScale = LocalDensity.current.fontScale
    val maxLabel = (11f * minOf(fontScale, 1.6f) / fontScale).sp
    val minLabel = (9f / fontScale).sp
    var lastClickTime by remember { mutableLongStateOf(0L) }

    Column(
        modifier = modifier
            .fillMaxHeight()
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
            .padding(top = topInset),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .height(JewelHeight)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            contentAlignment = Alignment.Center,
        ) {
            Box {
                Icon(
                    imageVector = if (isSelected) item.iconFilled else item.iconOutlined,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp),
                )
                NewDot(
                    visible = dot, color = gold,
                    ring = if (isDark) DockPalette.obsidian else DockPalette.ivory,
                    size = 8.dp,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp),
                )
            }
        }
        BasicText(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = maxLabel,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.1.sp,
                textAlign = TextAlign.Center,
            ),
            color = { labelColor },
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = minLabel, maxFontSize = maxLabel, stepSize = 0.25.sp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 3.dp, start = 2.dp, end = 2.dp)
                .graphicsLayer { alpha = labelAlpha() },
        )
    }
}
