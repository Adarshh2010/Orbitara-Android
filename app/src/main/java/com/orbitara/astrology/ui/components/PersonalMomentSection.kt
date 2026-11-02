package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.data.moments.MomentEngine
import com.orbitara.astrology.ui.home.today.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

@Composable
internal fun rememberMomentClock(): ZonedDateTime {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(ZonedDateTime.now(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { value = ZonedDateTime.now(); delay(30_000) }
        }
    }
    return now
}

@Composable
internal fun rememberMomentContext(profile: UserProfile, minutes: Int = 5): MomentEngine.Context? {
    val context = LocalContext.current
    val now = rememberMomentClock()
    val identity = LibraryProgress.identity(context)
    val epoch = AccountScopedData.epoch.intValue
    return key(profile, identity, epoch, now.toEpochSecond() / 600, now.toLocalDate(), now.hour, now.zone.id, minutes) {
        val result by produceState<MomentEngine.Context?>(null) {
            value = withContext(Dispatchers.Default) { MomentPersonalization.build(context, profile, identity, now, minutes) }
        }
        result
    }
}

/** A single editorial note in Today's existing rhythm. Matching stays behind the page. */
@Composable
internal fun PersonalMomentSection(profile: UserProfile, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val identity = LibraryProgress.identity(context)
    val epoch = AccountScopedData.epoch.intValue
    val store = remember(context, identity, epoch) { MomentStore(context, identity) }
    val match = rememberMomentContext(profile) ?: return
    var picks by remember(match.slot) { mutableStateOf<List<MomentEngine.Pick>>(emptyList()) }
    LaunchedEffect(store, match.slot) { picks = withContext(Dispatchers.IO) { store.plan(match) } }
    if (picks.isEmpty()) return
    val seed = "$identity|${match.dayNumber}|${match.part}".hashCode().toLong()
    val index = ((seed % picks.size + picks.size) % picks.size).toInt()
    val pick = picks[index]
    LaunchedEffect(store, pick.note.id, match.dayNumber) { store.shown(pick.note.id, match.dayNumber) }
    PersonalMomentContent(pick, match.part, modifier, line = com.orbitara.astrology.data.moments.MomentLines.pick(identity, match.dayNumber, match.part))
}

@Composable
internal fun PersonalMomentContent(
    pick: MomentEngine.Pick,
    part: MomentEngine.Part,
    modifier: Modifier = Modifier,
    line: String? = null,
) {
    val c = rememberTodayColors()
    Column(modifier.fillMaxWidth().testTag("personal_moment")) {
        TodayHairline()
        Spacer(Modifier.height(com.orbitara.astrology.theme.ReadingLayout.ParagraphGap))
        TodayEyebrow(when (part) {
            MomentEngine.Part.MORNING -> "This morning"
            MomentEngine.Part.AFTERNOON -> "This afternoon"
            MomentEngine.Part.EVENING -> "This evening"
            MomentEngine.Part.NIGHT -> "Tonight"
        })
        Spacer(Modifier.height(8.dp))
        Text(pick.note.title, style = com.orbitara.astrology.theme.OrbitaraTitle, color = c.ink)
        Spacer(Modifier.height(8.dp))
        Text(pick.note.body, style = TodayReading, color = c.inkSecondary)
        pick.evidence?.let { evidence ->
            Spacer(Modifier.height(12.dp))
            Text(evidence, style = TodayCaption, color = c.inkMuted)
        }
        Spacer(Modifier.height(4.dp))
        ReadableLink(id = pick.note.related, label = "Read more")
        // One small thing to do about it, marked done into the journal like the reading's own.
        Spacer(Modifier.height(18.dp))
        TodayEyebrow("One thing to do")
        Spacer(Modifier.height(8.dp))
        DoTodayItem(text = pick.note.action, key = "moment_${pick.note.id}")
        line?.let {
            Spacer(Modifier.height(18.dp))
            Text(it, style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 28.sp), color = c.ink)
        }
    }
}
