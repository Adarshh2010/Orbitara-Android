package com.orbitara.astrology.ui.natal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.ReadingTypography
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/** A fixed reading area, placed outside the page's scroll container by each host. */
@Composable
internal fun ChartReadingActions(
    ownsChart: Boolean,
    minutes: Int,
    onReadMore: () -> Unit,
    onFullChart: () -> Unit,
    modifier: Modifier = Modifier,
    working: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    /** The fade from the page behind it, for when it floats over content. */
    backdrop: Boolean = true,
) {
    val c = rememberTodayColors()
    val page = OrbitaraTheme.colors.canvas
    Column(modifier.fillMaxWidth()
        .then(if (backdrop) Modifier.background(Brush.verticalGradient(listOf(page.copy(alpha = 0f), page, page))) else Modifier)
        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 52.dp)
                .semantics { role = Role.Button }
                .pressable(onClick = onReadMore).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Read more about you", style = ReadingTypography.Heading.copy(fontSize = 21.sp, lineHeight = 26.sp), color = c.ink)
                    Text("Free reading, $minutes min", style = TodayCaption.copy(fontSize = 12.sp), color = c.gold)
                }
                Icon(OrbitaraIcons.ChevronRight, null, Modifier.padding(start = 8.dp).size(18.dp), tint = c.gold)
            }
            onDismiss?.let { dismiss ->
                IconButton(onClick = dismiss, modifier = Modifier.size(48.dp)) {
                    Icon(OrbitaraIcons.Close, "Hide reading shortcut", Modifier.size(18.dp), tint = c.inkMuted)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        TodayPrimaryPill(
            text = if (working) "Preparing your chart" else if (ownsChart) "Open your full chart" else "Unlock your full chart",
            onClick = onFullChart, enabled = !working,
            modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
        )
    }
}
