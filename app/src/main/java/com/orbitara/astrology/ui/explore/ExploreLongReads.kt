package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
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
import java.time.LocalDate

/** One of today's long reads, with the reason it was picked. */
internal data class TodaysRead(val why: String, val id: String)

/** Three rotating reads with no invented personal placements. */
internal fun todaysReads(date: LocalDate, sign: String?): List<TodaysRead> =
    com.orbitara.astrology.data.readables.LibraryCatalog.daily(
        date.toEpochDay(), placements = sign?.let { mapOf("Sun" to it) }.orEmpty(),
    ).map { TodaysRead(it.reason, it.id) }

@Composable
internal fun LongReadsSection(
    sign: String?,
    modifier: Modifier = Modifier,
    userProfile: com.orbitara.astrology.data.UserProfile? = null,
    onAsk: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val today = com.orbitara.astrology.ui.components.rememberLibraryDay()
    val edition by com.orbitara.astrology.data.PublishedLibrary.revision.collectAsState()
    androidx.compose.runtime.LaunchedEffect(today) { com.orbitara.astrology.data.PublishedLibrary.refreshAsync() }
    val (_, progress) = com.orbitara.astrology.ui.components.rememberLibraryProgress()
    val placements = remember(userProfile, progress) {
        userProfile?.let { com.orbitara.astrology.data.LibraryPersonalization.placements(context, it) }
            ?: sign?.let { mapOf("Sun" to it) }.orEmpty()
    }
    val moment = userProfile?.let { com.orbitara.astrology.ui.components.rememberMomentContext(it) }
    val reads = remember(today, userProfile, placements, progress, edition, moment) {
        val choices = if (moment == null) com.orbitara.astrology.data.readables.LibraryCatalog.daily(
            today.toEpochDay(), userProfile?.coreFocus.orEmpty(), placements,
            progress.recent(today.toEpochDay()), progress.completed,
        ) else com.orbitara.astrology.data.readables.LibraryCatalog.contextual(moment, placements, progress.recent(today.toEpochDay()), progress.completed)
        choices.map { TodaysRead(it.reason, it.id) }
    }
    var open by remember { mutableStateOf<String?>(null) }
    Column(modifier) {
        ExploreLabel("A little more to discover")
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
                "Explore the library",
                style = TodayCaption.copy(fontSize = 15.sp),
                color = c.gold,
                modifier = Modifier.heightIn(min = 48.dp).pressable { open = READABLE_INDEX }.padding(vertical = 14.dp),
            )
        }
    }
    open?.let { ReadableDialog(startId = it, onDismiss = { open = null }, onAsk = onAsk) }
}
