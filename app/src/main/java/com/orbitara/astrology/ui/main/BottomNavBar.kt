package com.orbitara.astrology.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback

/** Shared with fixed page actions so they sit above the actual tab bar footprint. */
internal object MainDockLayout {
    val BarHeight = 64.dp
    val VerticalPadding = 6.dp
    val OccupiedHeight = BarHeight + VerticalPadding * 2
    fun barHeight(fontScale: Float) = when {
        fontScale > 1.8f -> 104.dp
        fontScale > 1.35f -> 88.dp
        else -> BarHeight
    }
    fun occupiedHeight(fontScale: Float) = barHeight(fontScale) + VerticalPadding * 2
}

@Composable
internal fun mainDockExtraHeight() = MainDockLayout.barHeight(LocalDensity.current.fontScale) - MainDockLayout.BarHeight

/** A quiet solid surface, consistent line icons, and one travelling engraved selection mark. */
@Composable
fun BottomNavBar(
    selectedDestination: MainDestination,
    onItemSelected: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
    currentFractionProvider: (() -> Float)? = null,
) {
    val c = OrbitaraTheme.colors
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptic = rememberHapticFeedback()
    val entries = remember { MainDestination.entries }
    val selectedIndex = selectedDestination.ordinal.toFloat()
    val animatedIndex = animateFloatAsState(selectedIndex,
        animationSpec = if (reduceMotion) snap() else tween(360, easing = FastOutSlowInEasing), label = "dock_selection")
    val shape = RoundedCornerShape(25.dp)
    Box(modifier.fillMaxWidth()
        .background(Brush.verticalGradient(listOf(c.canvas.copy(alpha = 0f), c.canvas.copy(alpha = .94f), c.canvas)))
        .navigationBarsPadding().padding(horizontal = 16.dp, vertical = MainDockLayout.VerticalPadding),
        contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 560.dp).fillMaxWidth()
            .height(MainDockLayout.barHeight(LocalDensity.current.fontScale))
            .shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = if (c.isDark) .20f else .06f),
                spotColor = Color.Black.copy(alpha = if (c.isDark) .20f else .06f))
            .clip(shape).background(if (c.isDark) c.card else c.cardElevated)
            .border(.6.dp, c.separatorOpaque.copy(alpha = .75f), shape)) {
            Row(Modifier.fillMaxSize().padding(horizontal = 4.dp).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically) {
                entries.forEach { item ->
                    val selected = selectedDestination == item
                    DockItem(item, selected, Modifier.weight(1f)) {
                        if (!selected) {
                            haptic.play(HapticFeedbackType.Selection)
                            onItemSelected(item)
                        }
                    }
                }
            }
            Canvas(Modifier.matchParentSize()) {
                val logical = if (reduceMotion) selectedIndex else
                    (currentFractionProvider?.invoke() ?: animatedIndex.value).takeIf { it.isFinite() } ?: selectedIndex
                val fraction = logical.coerceIn(0f, entries.lastIndex.toFloat())
                val visual = if (rtl) entries.lastIndex - fraction else fraction
                val inset = 4.dp.toPx()
                val cellWidth = (size.width - inset * 2) / entries.size
                val x = inset + cellWidth * (visual + .5f)
                val y = size.height - 6.dp.toPx()
                drawLine(c.accentGold, Offset(x - 6.dp.toPx(), y), Offset(x + 6.dp.toPx(), y),
                    strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun DockItem(item: MainDestination, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = OrbitaraTheme.colors
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val label = stringResource(item.labelRes)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(if (pressed) 90 else 240, easing = FastOutSlowInEasing), label = "dock_press")
    val selectedAmount by animateFloatAsState(if (selected) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(280), label = "dock_icon_settle")
    val tint by animateColorAsState(if (selected) c.accentGold else c.textMuted,
        animationSpec = if (reduceMotion) snap() else tween(240), label = "dock_ink")
    var lastClickTime by remember { mutableLongStateOf(-200L) }
    Box(modifier.fillMaxHeight().selectable(selected, interactionSource = interaction, indication = null, role = Role.Tab,
        onClick = {
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastClickTime >= 200L) { lastClickTime = now; onClick() }
        }), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 9.dp).graphicsLayer {
            // The touch target stays still; only its contents respond to pressure.
            scaleX = 1f - press * .035f
            scaleY = 1f - press * .035f
            alpha = 1f - press * .16f
        }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(item.iconOutlined, contentDescription = null, tint = tint,
                modifier = Modifier.size(21.dp).graphicsLayer {
                    translationY = if (reduceMotion) 0f else -selectedAmount * 1.dp.toPx()
                })
            Spacer(Modifier.height(4.dp))
            Text(label, modifier = Modifier.fillMaxWidth(), fontFamily = OrbitaraSansFamily,
                fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp, color = if (selected) c.textPrimary else c.textMuted,
                textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}
