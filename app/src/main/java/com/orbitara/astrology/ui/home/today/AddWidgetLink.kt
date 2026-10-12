package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.widget.OrbitaraWidgets

/**
 * A quiet line under a card that puts the matching widget on the home screen in one tap. Shown
 * only where the launcher can pin widgets and that widget is not already placed.
 */
@Composable
fun AddWidgetLink(kind: OrbitaraWidgets.Kind, label: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(kind) {
        val manager = runCatching { android.appwidget.AppWidgetManager.getInstance(context) }.getOrNull()
        val placed = runCatching {
            manager?.getAppWidgetIds(android.content.ComponentName(context, kind.receiver))?.isNotEmpty() == true
        }.getOrDefault(false)
        visible = OrbitaraWidgets.canPin(context) && !placed
    }
    if (!visible) return
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .pressable(haptic = HapticFeedbackType.Light) {
                if (OrbitaraWidgets.requestPin(context, kind)) visible = false
            }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(OrbitaraIcons.Plus, contentDescription = null, tint = c.gold, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = TodayCaption.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium), color = c.gold)
    }
}
