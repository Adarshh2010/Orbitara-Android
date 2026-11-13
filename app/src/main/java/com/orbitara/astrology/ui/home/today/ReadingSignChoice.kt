package com.orbitara.astrology.ui.home.today

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.DailyReadingBasis
import com.orbitara.astrology.utils.LocalMotionPreferences

/**
 * Sun, Moon or Rising, set as three words on the page with one gold rule that slides under the
 * chosen one. Type, not a boxed control: the page reads as print, and each word keeps a
 * full-height touch target.
 */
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
        val segmentWidth = maxWidth / DailyReadingBasis.entries.size
        val ruleOffset by animateDpAsState(
            targetValue = segmentWidth * selected.ordinal,
            animationSpec = if (motion.reduceMotion) snap() else spring(dampingRatio = 0.88f, stiffness = 550f),
            label = "reading_sign_selection",
        )
        TodayHairline(Modifier.align(Alignment.BottomCenter))
        Box(
            Modifier.align(Alignment.BottomStart).offset(x = ruleOffset)
                .width(segmentWidth).height(1.6.dp).background(c.gold),
        )
        Row(Modifier.fillMaxWidth().height(48.dp)) {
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
                        style = com.orbitara.astrology.theme.OrbitaraTitle,
                        color = when {
                            !enabled -> c.inkMuted.copy(alpha = 0.45f)
                            chosen -> c.ink
                            else -> c.inkMuted
                        },
                    )
                }
            }
        }
    }
}
