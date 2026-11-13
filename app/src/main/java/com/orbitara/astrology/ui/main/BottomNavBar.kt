package com.orbitara.astrology.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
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
 * Orbitara's tab bar: a quiet, full-width bar resting on the page, the way the apps people
 * trust most do it, not a floating capsule with a glowing pill.
 *
 * The page's own paper under a fine hairline. Five fixed places, each with its icon and name,
 * so the thumb learns where everything lives. The open tab is in full ink with a filled icon,
 * and a slim gold ribbon on the hairline above it glides to the next tab with a soft spring.
 * While a reading scrolls down the names fold away and the bar slims to its icons; scrolling
 * back up, or tapping the open tab (which returns that page to its top), brings them back.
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
    val colors = OrbitaraTheme.colors
    val gold = colors.accentGold
    val hairline = if (colors.isDark) Color(0x1FFFFFFF) else Color(0xFFDCD3C2)
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val fontScale = LocalDensity.current.fontScale

    val barHeight by animateDpAsState(
        targetValue = if (collapsed) MainDockLayout.CollapsedHeight else MainDockLayout.barHeight(fontScale),
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
        label = "tabs_height",
    )
    val position by animateFloatAsState(
        targetValue = selectedDestination.ordinal.toFloat(),
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 480f),
        label = "tabs_ribbon",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.canvas.copy(alpha = 0.97f))
            .drawBehind { drawLine(hairline, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 0.6.dp.toPx()) }
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .height(barHeight)
                .padding(horizontal = 8.dp),
        ) {
            val slot = maxWidth / entries.size
            // The ribbon: a short gold mark on the hairline above the open tab. Only it moves.
            Box(
                Modifier
                    .offset { IntOffset((slot * position + (slot - RibbonWidth) / 2).roundToPx(), 0) }
                    .size(RibbonWidth, 2.dp)
                    .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                    .background(gold),
            )
            // Explore's dot: today's card or a feature not yet opened is waiting there.
            val context = LocalContext.current
            val newsVersion = ExploreNews.version.intValue
            val newsDay = rememberTodayKey()
            val exploreNews = remember(newsVersion, newsDay) { ExploreNews.anyNew(context) }
            Row(Modifier.fillMaxSize()) {
                entries.forEach { item ->
                    val isSelected = selectedDestination == item
                    TabItem(
                        item = item,
                        isSelected = isSelected,
                        showLabel = !collapsed,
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

private val RibbonWidth = 22.dp

/** Shared with fixed page actions so they sit above the actual tab bar footprint. */
internal object MainDockLayout {
    val BarHeight = 58.dp
    val CollapsedHeight = 48.dp
    val VerticalPadding = 0.dp
    val OccupiedHeight = BarHeight + VerticalPadding * 2
    fun barHeight(fontScale: Float) = when {
        fontScale > 1.8f -> 74.dp
        fontScale > 1.35f -> 66.dp
        else -> BarHeight
    }
    fun occupiedHeight(fontScale: Float) = barHeight(fontScale) + VerticalPadding * 2
}

/**
 * Space every tab leaves under its last line so the tab bar never covers it. The bar sits above
 * the system navigation bar, so this is the bar, that inset (small with gestures, tall with three
 * buttons) and one breath of paper. One number for all tabs: each page ends at the same place.
 */
@Composable
internal fun mainDockClearance(): Dp {
    val systemBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return MainDockLayout.barHeight(LocalDensity.current.fontScale) + systemBar + 32.dp
}

/** Extra space needed when system text is larger; normal-size layouts keep their rhythm. */
@Composable
internal fun mainDockExtraHeight() = MainDockLayout.barHeight(LocalDensity.current.fontScale) - MainDockLayout.BarHeight

@Composable
private fun TabItem(
    item: MainDestination,
    isSelected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dot: Boolean = false,
) {
    val label = stringResource(item.labelRes)
    val colors = OrbitaraTheme.colors
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "tab_press",
    )
    val tint by animateColorAsState(if (isSelected) colors.textPrimary else colors.textMuted, tween(200), label = "tab_tint")
    // Names grow with system text up to a point, then shrink to fit their place rather than clip.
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
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) {
            Icon(
                imageVector = if (isSelected) item.iconFilled else item.iconOutlined,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(23.dp),
            )
            NewDot(
                visible = dot, color = colors.accentGold, ring = colors.canvas,
                size = 8.dp,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp),
            )
        }
        AnimatedVisibility(
            visible = showLabel,
            enter = fadeIn(tween(200)) + expandVertically(expandFrom = Alignment.Top),
            exit = fadeOut(tween(120)) + shrinkVertically(shrinkTowards = Alignment.Top),
        ) {
            BasicText(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = maxLabel,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    letterSpacing = 0.1.sp,
                    textAlign = TextAlign.Center,
                ),
                color = { tint },
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = minLabel, maxFontSize = maxLabel, stepSize = 0.25.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 2.dp, end = 2.dp),
            )
        }
    }
}
