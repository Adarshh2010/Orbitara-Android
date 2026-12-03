package com.orbitara.astrology.ui.explore

import com.orbitara.astrology.ui.components.sheetMaxHeight

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CosmicEventsRepository
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayReading
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.components.OrbitaraIcons
import java.time.ZoneId
import java.util.Date
import java.util.TimeZone

/**
 * Full-screen bottom sheet showing details of a celestial event.
 *
 * Engraved sky behind a plain, editorial page: what the event is, when, what is happening
 * astronomically, and what astrology makes of it. The one action routes to Ask with a
 * pre-filled question. Event data comes from [CosmicEventsRepository] unchanged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CelestialEventDetailSheet(
    event: CosmicEventsRepository.CelestialEvent,
    onDismiss: () -> Unit,
    onAskAboutImpact: (String) -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val guide = remember(event) { com.orbitara.astrology.data.RetrogradeGuide.forEvent(event) }
    val forYou by produceState<String?>(null, event) {
        if (guide == null) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val profile = com.orbitara.astrology.data.UserManager.loadProfile(context) ?: return@runCatching null
                val signs = com.orbitara.astrology.data.WesternBigThree.of(context, profile)
                com.orbitara.astrology.data.RetrogradeGuide.forYou(
                    guide, event, signs?.sun ?: profile.zodiacSign?.name, signs?.rising,
                )
            }.getOrNull()
        }
    }

    ModalBottomSheet(
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OrbitaraTheme.colors.canvas,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        Box(modifier = Modifier.sheetMaxHeight().fillMaxSize()) {
            val body = remember(event) { bodyOf(event, guide?.planet) }
            if (body == null) EngravedSky(
                plate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("sky_event"),
                placement = SkyPlacement.HeaderEnd,
                intensity = 0.6f,
                scrollPx = { scrollState.value },
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(top = 10.dp, bottom = 44.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(c.inkMuted.copy(alpha = 0.35f))
                    )
                    IconButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            onDismiss()
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(40.dp)
                    ) {
                        Icon(
                            imageVector = OrbitaraIcons.Close,
                            contentDescription = "Close",
                            tint = c.inkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (body == null) 20.dp else 0.dp))
                if (body != null) {
                    com.orbitara.astrology.ui.components.SkyBody(body, moonAngle = 180f.takeIf { body == "moon" })
                    Spacer(modifier = Modifier.height(16.dp))
                }

                val eventDates = event.displayDate
                val status = when {
                    event.isUpcoming -> eventWhen(event, java.time.LocalDate.now(zone), zone)
                    else -> "Past event"
                }
                TodayEyebrow(text = if (status == eventDates) event.type.label else "${event.type.label} · $status")
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = c.ink,
                )
                if (event.subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = event.subtitle,
                        style = TodayBody,
                        color = c.inkSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = eventDates,
                    style = TodayCaption,
                    color = c.inkMuted,
                )
                preciseEventTime(event)?.let { time ->
                    val formatted = android.text.format.DateFormat.getTimeFormat(context).apply {
                        timeZone = TimeZone.getTimeZone(zone.id)
                    }.format(Date(time.toEpochMilli()))
                    val label = if (event.type == CosmicEventsRepository.EventType.EQUINOX) "Occurs at" else "Peak at"
                    Text("$label $formatted", style = TodayCaption, color = c.inkSecondary)
                }

                Spacer(modifier = Modifier.height(24.dp))
                TodayHairline()
                Spacer(modifier = Modifier.height(20.dp))

                TodayEyebrow(text = "What's happening", color = c.inkMuted)
                Spacer(modifier = Modifier.height(8.dp))
                // Paragraphs are set in the reading face, like every other reading.
                Text(
                    text = event.description,
                    style = TodayReading,
                    color = c.ink,
                )

                if (event.impact.isNotBlank()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    TodayEyebrow(text = "In astrology", color = c.inkMuted)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = event.impact,
                        style = TodayReading,
                        color = c.ink,
                    )
                }

                if (guide != null) RetrogradeGuideSection(guide, forYou)

                Spacer(modifier = Modifier.height(32.dp))

                TodayPrimaryPill(
                    text = "Ask how it affects you",
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        val question = "${event.title} (${event.displayDate}). " +
                            "How might this event relate to my birth chart, and what should I keep in mind?"
                        onAskAboutImpact(question)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** The body an event is about, when there is one picture that tells it: a Full Moon, the Sun, a planet. */
internal fun bodyOf(event: CosmicEventsRepository.CelestialEvent, retrograde: String?): String? = when (event.type) {
    CosmicEventsRepository.EventType.FULL_MOON, CosmicEventsRepository.EventType.SUPERMOON -> "moon"
    CosmicEventsRepository.EventType.EQUINOX -> "sun"
    CosmicEventsRepository.EventType.RETROGRADE -> retrograde?.lowercase()
    else -> null
}?.takeIf { com.orbitara.astrology.ui.components.hasSkyBody(it) }

/**
 * The rest of a retrograde page: where it lands for this reader, what the planet looks after,
 * what the weeks are good for and what to hold off on, as plain ruled lines.
 */
@Composable
internal fun RetrogradeGuideSection(guide: com.orbitara.astrology.data.RetrogradeGuide.Guide, forYou: String?) {
    val c = rememberTodayColors()
    val note = androidx.compose.ui.text.TextStyle(
        fontFamily = OrbitaraNoteFamily, fontSize = 16.sp, lineHeight = 25.sp,
    )
    if (forYou != null) {
        Spacer(modifier = Modifier.height(28.dp))
        TodayEyebrow(text = "For you")
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = forYou, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 28.sp), color = c.ink)
    }
    Spacer(modifier = Modifier.height(28.dp))
    TodayEyebrow(text = "What ${guide.planet} looks after", color = c.inkMuted)
    Spacer(modifier = Modifier.height(8.dp))
    Text(text = guide.rules, style = note, color = c.ink)

    @Composable
    fun Ledger(title: String, lines: List<String>) {
        Spacer(modifier = Modifier.height(28.dp))
        TodayEyebrow(text = title, color = c.inkMuted)
        Spacer(modifier = Modifier.height(10.dp))
        TodayHairline()
        lines.forEach { line ->
            Text(
                text = line,
                style = TodayBody.copy(fontSize = 15.sp, lineHeight = 24.sp),
                color = c.ink,
                modifier = Modifier.padding(vertical = 13.dp),
            )
            TodayHairline()
        }
    }
    Ledger("Good for", guide.goodFor)
    Ledger("Hold off on", guide.waitOn)
    Ledger("In real life", guide.inLife)

    Spacer(modifier = Modifier.height(28.dp))
    TodayEyebrow(text = "How often", color = c.inkMuted)
    Spacer(modifier = Modifier.height(8.dp))
    Text(text = guide.rhythm, style = note, color = c.inkSecondary)
    Spacer(modifier = Modifier.height(8.dp))
    com.orbitara.astrology.ui.components.ReadableLink(com.orbitara.astrology.data.readables.Readables.RETROGRADE)
    com.orbitara.astrology.ui.components.ReadableLink(com.orbitara.astrology.data.readables.Readables.planetId(guide.planet))
}
