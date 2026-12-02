package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.size
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.readables.Readable
import com.orbitara.astrology.data.readables.Readables
import com.orbitara.astrology.theme.OrbitaraNoteFamily
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.theme.serifDisplayMedium
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/** Opens the long-read index rather than one page. */
const val READABLE_INDEX = "index"

/**
 * A long read, full screen: the engraving, the title, a line from an old book, the story in
 * sections, then "Keep reading" with the pages that follow from it. Tapping one turns the page in
 * place and Back turns it back, so a reader can wander from Venus to Libra to the 7th house and
 * find their way home.
 *
 * [lead] is a personal opening paragraph for the first page only (a close angle in the reader's
 * own chart, say).
 */
@Composable
fun ReadableDialog(startId: String, onDismiss: () -> Unit, lead: String? = null, onAsk: ((String) -> Unit)? = null) {
    var stack by rememberSaveable(startId) { mutableStateOf(listOf(startId)) }
    val back: () -> Unit = { if (stack.size > 1) stack = stack.dropLast(1) else onDismiss() }
    Dialog(
        onDismissRequest = back,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler(onBack = back)
        FullBleedDialogBars()
        ReadableContent(
            stack = stack,
            lead = lead,
            onOpen = { id -> if (id != stack.last()) stack = stack + id },
            onClose = onDismiss,
            onAsk = { question ->
                onDismiss()
                if (onAsk != null) onAsk(question)
                else com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = question
            },
        )
    }
}

@Composable
internal fun ReadableContent(stack: List<String>, lead: String?, onOpen: (String) -> Unit, onClose: () -> Unit, onAsk: (String) -> Unit = { com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = it }) {
    val c = rememberTodayColors()
    Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        AnimatedContent(
            targetState = stack,
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
            label = "readable_page",
        ) { pages ->
            val id = pages.last()
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val kind = Readables.get(id)?.kind?.label ?: "Long reads"
                    TodayEyebrow(kind, Modifier.weight(1f))
                    Box(
                        Modifier.heightIn(min = 48.dp).pressable(onClick = onClose).padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { androidx.compose.material3.Icon(OrbitaraIcons.Close, contentDescription = "Close", tint = c.ink, modifier = Modifier.size(20.dp)) }
                }
                if (id == READABLE_INDEX) {
                    com.orbitara.astrology.ui.explore.LibraryPage(onClose = onClose, embedded = true, onAsk = onAsk)
                } else {
                    Readables.get(id)?.let { readable ->
                        ReadableArticle(readable, lead.takeIf { pages.size == 1 }, onOpen, onAsk)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadableArticle(readable: Readable, lead: String?, onOpen: (String) -> Unit, onAsk: (String) -> Unit) {
    val c = rememberTodayColors()
    val bodyStyle = TextStyle(fontFamily = OrbitaraNoteFamily, fontSize = 18.sp, lineHeight = 30.sp)
    val (library, progress) = rememberLibraryProgress()
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    androidx.compose.runtime.LaunchedEffect(library, readable.id) { library.open(readable.id) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
        val plate = readable.plate?.let { key -> SkyPlate.entries.firstOrNull { it.key == key } }
        // A planet's story opens on the planet itself; everything else on its engraving.
        val body = readable.id.removePrefix("planet_").takeIf { readable.kind == Readable.Kind.PLANET && hasSkyBody(it) }
        if (body != null) {
            SkyBody(body)
        } else if (plate != null) {
            Box(Modifier.fillMaxWidth().height(190.dp).clipToBounds()) {
                EngravedSky(plate = plate, placement = SkyPlacement.Vignette, intensity = 0.9f)
            }
        } else {
            Spacer(Modifier.height(28.dp))
        }
        Spacer(Modifier.height(8.dp))
        TodayEyebrow(readable.eyebrow)
        Spacer(Modifier.height(8.dp))
        Text(readable.title, style = MaterialTheme.typography.serifDisplayMedium, color = c.ink)
        Spacer(Modifier.height(6.dp))
        Text("${readable.minutes} min read", style = TodayCaption, color = c.inkMuted)

        androidx.compose.material3.TextButton(
            onClick = { library.toggleSaved(readable.id) },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
            Text(if (readable.id in progress.saved) "Saved for later" else "Save for later", color = c.gold)
        }

        if (lead != null) {
            Spacer(Modifier.height(22.dp))
            Text(lead, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 28.sp), color = c.ink)
        }

        readable.quote?.let { quote ->
            Spacer(Modifier.height(24.dp))
            TodayHairline()
            Spacer(Modifier.height(18.dp))
            Text(quote.text, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 28.sp), color = c.ink)
            Spacer(Modifier.height(8.dp))
            Text(quote.source, style = TodayCaption, color = c.inkMuted)
            Spacer(Modifier.height(18.dp))
            TodayHairline()
        }

        readable.sections.forEach { section ->
            Spacer(Modifier.height(26.dp))
            section.heading?.let {
                TodayEyebrow(it, color = c.inkMuted)
                Spacer(Modifier.height(8.dp))
            }
            com.orbitara.astrology.theme.readingParagraphs(section.body).forEachIndexed { index, paragraph ->
                if (index > 0) Spacer(Modifier.height(16.dp))
                Text(paragraph, style = bodyStyle, color = c.ink)
            }
        }

        readable.reflectionPrompt.takeIf { it.isNotBlank() }?.let { prompt ->
            Spacer(Modifier.height(30.dp))
            TodayEyebrow("A question to keep")
            Spacer(Modifier.height(10.dp))
            Text(prompt, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 29.sp), color = c.ink)
        }
        if (readable.sources.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            TodayEyebrow("Sources and scope")
            readable.sources.forEach { source ->
                androidx.compose.material3.TextButton(onClick = { runCatching { uri.openUri(source.url) } }) {
                    Text(source.title, color = c.gold)
                }
                Text(source.scope, style = TodayCaption, color = c.inkSecondary)
            }
        }
        Spacer(Modifier.height(24.dp))
        com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
            text = if (readable.id in progress.completed) "Read · mark unread" else "Mark as read",
            onClick = { library.toggleCompleted(readable.id) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (readable.kind == Readable.Kind.PLANET || readable.kind == Readable.Kind.HOUSE) {
            Spacer(Modifier.height(18.dp))
            com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
                text = "See how this affects you",
                onClick = { onAsk("How does ${readable.shortName} in my birth chart affect my everyday life? Give me a fuller reading and something useful to reflect on.") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val next = readable.related.mapNotNull { Readables.get(it) }
        if (next.isNotEmpty()) {
            Spacer(Modifier.height(36.dp))
            TodayEyebrow("Keep reading")
            Spacer(Modifier.height(10.dp))
            TodayHairline()
            next.forEach { ReadableRow(it, onOpen) }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "Every long read",
            style = TodayCaption.copy(fontSize = 15.sp),
            color = c.gold,
            modifier = Modifier.heightIn(min = 48.dp).pressable { onOpen(READABLE_INDEX) }.padding(vertical = 14.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ReadableRow(readable: Readable, onOpen: (String) -> Unit) {
    val c = rememberTodayColors()
    Row(
        Modifier.fillMaxWidth().pressable(scaleTo = 0.99f) { onOpen(readable.id) }.padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            readable.title,
            style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 23.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Normal),
            color = c.ink,
            modifier = Modifier.weight(1f),
        )
        Text("${readable.minutes} min", style = TodayCaption, color = c.inkMuted)
    }
    TodayHairline()
}

/** A quiet gold line that opens a long read: "The story of Venus · 3 min". */
@Composable
fun ReadableLink(id: String?, modifier: Modifier = Modifier, lead: String? = null, label: String? = null, onAsk: ((String) -> Unit)? = null) {
    val readable = id?.let { Readables.get(it) } ?: return
    val c = rememberTodayColors()
    var open by remember(id) { mutableStateOf(false) }
    Text(
        text = "${label ?: "The story of ${readable.shortName}"} · ${readable.minutes} min read",
        style = TodayCaption.copy(fontSize = 15.sp),
        color = c.gold,
        modifier = modifier.heightIn(min = 44.dp).pressable { open = true }.padding(vertical = 12.dp),
    )
    if (open) ReadableDialog(startId = id, onDismiss = { open = false }, lead = lead, onAsk = onAsk)
}

/**
 * Status and navigation bar icons for a full-screen dialog drawn edge to edge: dark icons on
 * the day page, light on the night page, so the clock never disappears into the paper.
 */
@Composable
fun FullBleedDialogBars() {
    val view = androidx.compose.ui.platform.LocalView.current
    val dark = OrbitaraTheme.colors.isDark
    androidx.compose.runtime.SideEffect {
        val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@SideEffect
        androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
