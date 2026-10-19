package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.readables.Readables
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.READABLE_INDEX
import com.orbitara.astrology.ui.components.ReadableDialog
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import java.time.DayOfWeek
import java.time.LocalDate

/** One of today's long reads, with the reason it was picked. */
internal data class TodaysRead(val why: String, val id: String)

/**
 * Three long reads that change every day: the planet that rules the weekday (as in the old
 * Indian and Roman week, Thursday is Jupiter's), the reader's own sign, and a house that turns
 * with the date. In India the weekday carries its Sanskrit name too.
 */
internal fun todaysReads(date: LocalDate, sign: String?, inIndia: Boolean): List<TodaysRead> {
    val (planet, day, vaar) = when (date.dayOfWeek) {
        DayOfWeek.SUNDAY -> Triple("sun", "Sunday", "Ravivar")
        DayOfWeek.MONDAY -> Triple("moon", "Monday", "Somvar")
        DayOfWeek.TUESDAY -> Triple("mars", "Tuesday", "Mangalvar")
        DayOfWeek.WEDNESDAY -> Triple("mercury", "Wednesday", "Budhvar")
        DayOfWeek.THURSDAY -> Triple("jupiter", "Thursday", "Guruvar")
        DayOfWeek.FRIDAY -> Triple("venus", "Friday", "Shukravar")
        DayOfWeek.SATURDAY -> Triple("saturn", "Saturday", "Shanivar")
    }
    val planetPage = Readables.get("planet_$planet")
    val house = date.dayOfYear % 12 + 1
    return listOfNotNull(
        planetPage?.let { TodaysRead(if (inIndia) "$day, $vaar: ${it.shortName}'s day" else "$day is ${it.shortName}'s day", it.id) },
        Readables.signId(sign)?.let { TodaysRead("Your sign", it) },
        Readables.houseId(house)?.let { TodaysRead("House of the day", it) },
    )
}

@Composable
internal fun LongReadsSection(sign: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val reads = remember(sign) {
        val india = runCatching { com.orbitara.astrology.data.UserManager.isInIndia(context) }.getOrDefault(false)
        todaysReads(LocalDate.now(), sign, india)
    }
    var open by remember { mutableStateOf<String?>(null) }
    Column(modifier) {
        ExploreLabel("Long reads")
        Spacer(Modifier.height(14.dp))
        Column(Modifier.padding(horizontal = 20.dp)) {
            TodayHairline()
            reads.forEach { read ->
                val page = Readables.get(read.id) ?: return@forEach
                Row(
                    Modifier.fillMaxWidth().pressable(scaleTo = 0.99f) { open = read.id }.padding(vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        TodayEyebrow(read.why, color = c.inkMuted)
                        Spacer(Modifier.height(5.dp))
                        Text(page.title, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 26.sp, fontStyle = FontStyle.Normal), color = c.ink)
                    }
                    Text("${page.minutes} min", style = TodayCaption, color = c.inkMuted)
                }
                TodayHairline()
            }
            Text(
                "Every long read",
                style = TodayCaption.copy(fontSize = 14.sp),
                color = c.gold,
                modifier = Modifier.heightIn(min = 48.dp).pressable { open = READABLE_INDEX }.padding(vertical = 14.dp),
            )
        }
    }
    open?.let { ReadableDialog(startId = it, onDismiss = { open = null }) }
}
