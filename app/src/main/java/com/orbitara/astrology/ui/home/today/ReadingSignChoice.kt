package com.orbitara.astrology.ui.home.today

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.DailyReadingBasis
import com.orbitara.astrology.utils.LocalMotionPreferences

/** A compact sliding control with full-height touch targets for all three choices. */
@Composable
fun ReadingSignChoice(
    selected: DailyReadingBasis,
    available: Set<DailyReadingBasis>,
    onSelect: (DailyReadingBasis) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    BoxWithConstraints(modifier.fillMaxWidth().height(48.dp).selectableGroup()) {
        val segmentWidth = (maxWidth - 4.dp) / DailyReadingBasis.entries.size
        val thumbOffset by animateDpAsState(
            targetValue = segmentWidth * selected.ordinal,
            animationSpec = if (motion.reduceMotion) snap() else spring(dampingRatio = 0.88f, stiffness = 550f),
            label = "reading_sign_selection",
        )
        Box(
            Modifier.fillMaxWidth().height(34.dp).align(Alignment.Center)
                .background(c.ink.copy(alpha = if (c.isDark) 0.10f else 0.07f), RoundedCornerShape(9.dp)),
        ) {
            Box(
                Modifier.offset(x = 2.dp + thumbOffset, y = 2.dp)
                    .width(segmentWidth).height(30.dp)
                    .shadow(2.dp, RoundedCornerShape(7.dp), ambientColor = c.night.copy(alpha = 0.16f), spotColor = c.night.copy(alpha = 0.12f))
                    .background(if (c.isDark) c.inkMuted.copy(alpha = 0.32f) else c.primaryInk, RoundedCornerShape(7.dp)),
            )
        }
        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 2.dp)) {
            DailyReadingBasis.entries.forEach { basis ->
                val enabled = basis in available
                val chosen = basis == selected
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .semantics {
                            contentDescription = if (enabled) "Read for your ${basis.label}" else "${basis.label} reading unavailable without birth chart details"
                        }
                        .selectable(
                            selected = chosen,
                            enabled = enabled,
                            role = Role.RadioButton,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (!chosen) onSelect(basis) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        basis.label,
                        style = TodayBody.copy(fontSize = 15.sp, lineHeight = 20.sp,
                            fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (enabled) c.ink else c.inkMuted.copy(alpha = 0.45f),
                    )
                }
            }
        }
    }
}
