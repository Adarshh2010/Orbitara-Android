package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.readables.Readable
import com.orbitara.astrology.data.readables.Readables
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraMonoFamily
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.ReadableDialog
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import kotlin.math.absoluteValue

/**
 * The order the Library is shelved in. Drawn once per app launch, so every visit in one session
 * finds the books where they were, and every new launch finds them reshuffled.
 */
internal object LibraryOrder {
    private val seed = kotlin.random.Random.nextLong()
    fun shelve(pages: List<Readable>): List<Readable> = pages.shuffled(kotlin.random.Random(seed))
}

/** Every long read the app has, as a library: full screen, above the tab bar. */
@Composable
internal fun LibraryDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        LibraryPage(onClose = onDismiss)
    }
}

@Composable
internal fun LibraryPage(onClose: () -> Unit) {
    val c = rememberTodayColors()
    val pages = remember { LibraryOrder.shelve(Readables.ids().mapNotNull { Readables.get(it) }) }
    var open by remember { mutableStateOf<String?>(null) }
    val pager = rememberPagerState(pageCount = { pages.size })

    Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState())) {
            // ── Masthead ──
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("READINGS", style = OrbitaraEyebrow, color = c.gold, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) {
                    Icon(OrbitaraIcons.Close, contentDescription = "Close the library", tint = c.inkMuted, modifier = Modifier.size(20.dp))
                }
            }
            Text(
                "The Library",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = OrbitaraSerifFamily, fontSize = 34.sp, lineHeight = 40.sp),
                color = c.ink,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "${pages.size} long reads, shelved in a new order each time you open the app.",
                style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 22.sp),
                color = c.inkSecondary,
                modifier = Modifier.padding(horizontal = 24.dp),
            )

            // ── The shelf: one book at a time, the next one showing at the edge ──
            Spacer(Modifier.height(24.dp))
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(horizontal = 46.dp),
                pageSpacing = 14.dp,
                modifier = Modifier.fillMaxWidth(),
            ) { index ->
                val page = pages[index]
                val turn = Modifier.graphicsLayer {
                    val offset = ((pager.currentPage - index) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    val s = 1f - 0.07f * offset
                    scaleX = s
                    scaleY = s
                    alpha = 1f - 0.45f * offset
                }
                Box(modifier = turn) {
                    BookCover(page, onOpen = { open = page.id })
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "%02d / %02d".format(pager.currentPage + 1, pages.size),
                fontFamily = OrbitaraMonoFamily,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                color = c.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            // ── The shelves, by subject ──
            val shelves = remember(pages) { pages.groupBy { it.kind } }
            listOf(Readable.Kind.SIGN, Readable.Kind.PLANET, Readable.Kind.HOUSE, Readable.Kind.ANGLE, Readable.Kind.MOTION).forEach { kind ->
                val shelf = shelves[kind].orEmpty()
                if (shelf.isEmpty()) return@forEach
                Spacer(Modifier.height(34.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.Bottom) {
                    Text(kind.label, style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 30.sp), color = c.ink, modifier = Modifier.weight(1f))
                    Text("${shelf.size}", fontFamily = OrbitaraMonoFamily, fontSize = 11.sp, color = c.inkMuted)
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.padding(horizontal = 24.dp)) { TodayHairline() }
                Spacer(Modifier.height(14.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(shelf, key = { it.id }) { book -> SpineCard(book, onOpen = { open = book.id }) }
                }
            }
            Spacer(Modifier.height(48.dp))
        }
    }
    open?.let { ReadableDialog(startId = it, onDismiss = { open = null }) }
}

/** A plate for every book: its own when it has one, otherwise a constellation chosen by its id. */
private fun plateFor(page: Readable): SkyPlate {
    page.plate?.let { key -> SkyPlate.entries.firstOrNull { it.key == key }?.let { return it } }
    if (page.kind == Readable.Kind.SIGN) {
        val sign = page.id.removePrefix("sign_")
        SkyPlate.entries.firstOrNull { it.key == sign }?.let { return it }
    }
    val pool = listOf(SkyPlate.CYGNUS, SkyPlate.PEGASUS, SkyPlate.ARGO, SkyPlate.CASSIOPEIA, SkyPlate.DRACO, SkyPlate.ORION)
    return pool[page.id.hashCode().absoluteValue % pool.size]
}

@Composable
private fun Engraving(page: Readable, modifier: Modifier) {
    val c = rememberTodayColors()
    val plate = plateFor(page)
    Image(
        painter = painterResource(if (c.isDark) plate.night else plate.day),
        contentDescription = null,
        colorFilter = ColorFilter.tint(if (c.isDark) Color(0xFFEDE3D0) else Color(0xFF4A3828)),
        contentScale = ContentScale.Fit,
        alpha = 0.88f,
        modifier = modifier,
    )
}

/** A book cover: paper, a gold inner frame, the engraving, the title set like a frontispiece. */
@Composable
private fun BookCover(page: Readable, onOpen: () -> Unit) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(4.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.cardTop, c.cardBottom)))
            .border(0.8.dp, c.hairline, shape)
            .pressable(role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = "${page.title}. ${page.eyebrow}. ${page.minutes} minute read" }
            .padding(10.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .border(0.6.dp, c.gold.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(page.kind.label.uppercase(), style = OrbitaraEyebrow, color = c.gold, letterSpacing = 2.sp, maxLines = 1)
            Spacer(Modifier.height(12.dp))
            Engraving(page, Modifier.fillMaxWidth().weight(1f))
            Spacer(Modifier.height(16.dp))
            Text(
                page.title,
                fontFamily = OrbitaraSerifFamily,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                color = c.ink,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                page.eyebrow,
                style = OrbitaraRitual.copy(fontSize = 15.sp, lineHeight = 20.sp),
                color = c.inkSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            Text("${page.minutes} MIN READ", fontFamily = OrbitaraMonoFamily, fontSize = 10.sp, letterSpacing = 1.2.sp, color = c.inkMuted)
        }
    }
}

/** A smaller book on a subject shelf. */
@Composable
private fun SpineCard(page: Readable, onOpen: () -> Unit) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(4.dp)
    Column(
        Modifier
            .width(136.dp)
            .height(204.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.cardTop, c.cardBottom)))
            .border(0.8.dp, c.hairline, shape)
            .pressable(role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = "${page.title}, ${page.minutes} minute read" }
            .padding(12.dp),
    ) {
        Engraving(page, Modifier.fillMaxWidth().height(86.dp))
        Spacer(Modifier.height(10.dp))
        Text(
            page.title,
            fontFamily = OrbitaraSerifFamily,
            fontSize = 17.sp,
            lineHeight = 21.sp,
            color = c.ink,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text("${page.minutes} MIN", fontFamily = OrbitaraMonoFamily, fontSize = 10.sp, letterSpacing = 1.sp, color = c.inkMuted)
    }
}
