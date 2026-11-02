package com.orbitara.astrology.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Orbitara's floating dock, drawn the same on Android and iPhone (iOS: OrbitaraDock).
 *
 * A glass capsule with a fine metallic rim: gold catching the light along the top, fading into
 * the hairline. The chosen tab becomes a small jewel, espresso by day and gold by night, holding
 * its icon and name; the other tabs show their icons alone. Choosing another tab moves the jewel
 * with a soft spring.
 */
@Composable
fun BottomNavBar(
    selectedDestination: MainDestination,
    onItemSelected: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") currentFractionProvider: (() -> Float)? = null,
) {
    val haptic = rememberHapticFeedback()
    val entries = remember { MainDestination.entries }
    val isDark = OrbitaraTheme.colors.isDark
    val gold = OrbitaraTheme.colors.accentGold
    val hairline = if (isDark) Color(0x24FFFFFF) else Color(0xFFD3C9B6)
    val shape = RoundedCornerShape(32.dp)

    val canvas = OrbitaraTheme.colors.canvas
    Box(
        modifier = modifier
            .fillMaxWidth()
            // A soft fade of the page under the dock, so content scrolling beneath it never
            // shows as clutter (the same on the iPhone).
            .background(Brush.verticalGradient(listOf(canvas.copy(alpha = 0f), canvas.copy(alpha = 0.92f), canvas)))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = MainDockLayout.VerticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .height(MainDockLayout.barHeight(androidx.compose.ui.platform.LocalDensity.current.fontScale))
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
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Explore's dot: today's card or a feature not yet opened is waiting there.
            val context = androidx.compose.ui.platform.LocalContext.current
            val newsVersion = com.orbitara.astrology.data.ExploreNews.version.intValue
            val newsDay = com.orbitara.astrology.utils.rememberTodayKey()
            val exploreNews = remember(newsVersion, newsDay) { com.orbitara.astrology.data.ExploreNews.anyNew(context) }
            entries.forEach { item ->
                val isSelected = selectedDestination == item
                DockItem(
                    item = item,
                    isSelected = isSelected,
                    isDark = isDark,
                    gold = gold,
                    dot = exploreNews && item == MainDestination.Explore && !isSelected,
                    modifier = if (isSelected) Modifier else Modifier.weight(1f),
                    onClick = {
                        if (!isSelected) {
                            haptic.play(HapticFeedbackType.Selection)
                            onItemSelected(item)
                        }
                    },
                )
            }
        }
    }
}

/** Shared with fixed page actions so they sit above the actual tab bar footprint. */
internal object MainDockLayout {
    val BarHeight = 64.dp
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
internal fun mainDockExtraHeight() = MainDockLayout.barHeight(androidx.compose.ui.platform.LocalDensity.current.fontScale) - MainDockLayout.BarHeight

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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dot: Boolean = false,
) {
    val label = stringResource(item.labelRes)
    val reduceMotion = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "dock_press",
    )
    val jewel by animateColorAsState(
        targetValue = if (isSelected) (if (isDark) gold else DockPalette.espresso) else Color.Transparent,
        animationSpec = tween(260),
        label = "dock_jewel",
    )
    val tint by animateColorAsState(
        targetValue = when {
            !isSelected -> OrbitaraTheme.colors.textMuted
            isDark -> DockPalette.obsidian
            else -> DockPalette.champagne
        },
        animationSpec = tween(220),
        label = "dock_tint",
    )
    var lastClickTime by remember { mutableLongStateOf(0L) }

    Box(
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
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                .then(
                    if (isSelected) {
                        Modifier
                            .shadow(8.dp, CircleShape, ambientColor = jewel.copy(alpha = 0.35f), spotColor = jewel.copy(alpha = 0.35f))
                            .clip(CircleShape)
                            .background(jewel)
                            .border(0.7.dp, if (isDark) Color.Transparent else gold.copy(alpha = 0.6f), CircleShape)
                    } else {
                        Modifier
                    },
                )
                .animateContentSize(if (reduceMotion) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
                .padding(horizontal = if (isSelected) 18.dp else 0.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Icon(
                    imageVector = if (isSelected) item.iconFilled else item.iconOutlined,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(if (isSelected) 17.dp else 22.dp),
                )
                com.orbitara.astrology.ui.explore.NewDot(
                    visible = dot, color = gold,
                    ring = if (isDark) DockPalette.obsidian else DockPalette.ivory,
                    size = 8.dp,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp),
                )
            }
            AnimatedVisibility(
                visible = isSelected,
                enter = fadeIn(tween(200)) + expandHorizontally(expandFrom = Alignment.Start),
                exit = fadeOut(tween(120)) + shrinkHorizontally(shrinkTowards = Alignment.Start),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp,
                        ),
                        color = tint,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
