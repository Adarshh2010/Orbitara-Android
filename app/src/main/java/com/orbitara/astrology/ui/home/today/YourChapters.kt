package com.orbitara.astrology.ui.home.today

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.SkyAhead
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTitle
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.explore.risingSignOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The chapter you are in: where Saturn and Jupiter stand in the reader's chart today, with the
 * real day each stay began and the day it ends.
 *
 * The daily reading changes every morning; this changes every year or two, and that is the
 * point. It is the thing readers come back to check ("am I still in it?"), and it answers the
 * question every astrology app is really asked: what season of my life is this? Each chapter is
 * its dates, its name and one sentence of what it asks, then "Ask about this". The last row
 * opens Your sky ahead, every date to come, which is Pro past the first two.
 *
 * Computed on the phone from the planets' real positions in the reader's whole-sign houses;
 * without a birth time the chapters are named by sign, and say so.
 */
@Composable
internal fun YourChapters(
    profile: UserProfile,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val context = LocalContext.current
    val chapters by produceState<List<SkyAhead.Chapter>>(emptyList(), profile) {
        value = withContext(Dispatchers.Default) {
            runCatching { SkyAhead.chapters(risingSignOf(profile), System.currentTimeMillis()) }.getOrDefault(emptyList())
        }
    }
    if (chapters.isEmpty()) return
    val month = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    fun d(date: kotlinx.datetime.LocalDate) = LocalDate.of(date.year, date.monthNumber, date.dayOfMonth).format(month)

    Column(modifier.fillMaxWidth()) {
        Text(
            "The chapter you’re in",
            style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = c.ink,
            modifier = Modifier.semantics { heading() },
        )
        chapters.forEach { ch ->
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    TodayEyebrow("${d(ch.since)} – ${d(ch.until)}", color = c.inkMuted)
                    Spacer(Modifier.height(6.dp))
                    Text(ch.title, style = OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 32.sp), color = c.ink)
                }
                val body = ch.planet.lowercase()
                if (com.orbitara.astrology.ui.components.hasSkyBody(body)) {
                    Spacer(Modifier.width(20.dp))
                    com.orbitara.astrology.ui.components.SkyThumb(body, 44.dp)
                    Spacer(Modifier.width(10.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(ch.body, style = TodayBody.copy(fontSize = 16.sp, lineHeight = 26.sp), color = c.inkSecondary)
            Text(
                "Ask about this",
                style = TodayCaption.copy(fontSize = 15.sp),
                color = c.gold,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .pressable(role = Role.Button, onClick = { onAsk("What does ${ch.title.lowercase(Locale.US)} mean for me until ${d(ch.until)}?") })
                    .padding(vertical = 12.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        TodayHairline()
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .pressable(role = Role.Button, onClick = { DeepLinkRouter.handle(context, Uri.parse("orbitara://sky-ahead")) })
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Every date ahead in your chart", style = OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 26.sp), color = c.ink, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
        }
    }
}
