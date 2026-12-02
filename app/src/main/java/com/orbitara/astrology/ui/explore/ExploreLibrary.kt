package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.PublishedLibrary
import com.orbitara.astrology.data.readables.Readable
import com.orbitara.astrology.data.readables.Readables
import com.orbitara.astrology.data.readables.LibraryCatalog
import androidx.compose.foundation.layout.heightIn
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox
import com.orbitara.astrology.ui.components.ReadableDialog
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch

/** Every article, a route through it, and the reader's own place in the library. */
@Composable
internal fun LibraryDialog(onDismiss: () -> Unit, userProfile: UserProfile? = null, onAsk: ((String) -> Unit)? = null) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) { LibraryPage(onClose = onDismiss, userProfile = userProfile, onAsk = onAsk) }
}

@Composable
internal fun LibraryPage(
    onClose: () -> Unit,
    userProfile: UserProfile? = null,
    embedded: Boolean = false,
    onAsk: ((String) -> Unit)? = null,
) {
    val c = rememberTodayColors()
    val context = androidx.compose.ui.platform.LocalContext.current
    val profile = userProfile ?: remember { runCatching { com.orbitara.astrology.data.UserManager.loadProfile(context) }.getOrNull() }
    val (store, progress) = com.orbitara.astrology.ui.components.rememberLibraryProgress()
    val today = com.orbitara.astrology.ui.components.rememberLibraryDay()
    val edition by PublishedLibrary.revision.collectAsState()
    androidx.compose.runtime.LaunchedEffect(today) { PublishedLibrary.refreshAsync() }
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val placements = remember(profile, progress) { profile?.let { com.orbitara.astrology.data.LibraryPersonalization.placements(context, it) }.orEmpty() }
    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var subject by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var shelf by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LibraryCatalog.Shelf.ALL) }
    var kind by remember { mutableStateOf<Readable.Kind?>(null) }
    var refine by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var pathId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val path = LibraryCatalog.paths.firstOrNull { it.id == pathId }
    val matches = remember(query, subject, shelf, kind, path, progress, edition) {
        val found = LibraryCatalog.browse(query, subject, kind, shelf, progress.saved, progress.completed)
        if (path == null) found else path.ids.mapNotNull { id -> found.firstOrNull { it.id == id } }
    }
    val moment = profile?.let { com.orbitara.astrology.ui.components.rememberMomentContext(it) }
    val picks = remember(today, profile, placements, progress, edition, moment) {
        if (moment == null) LibraryCatalog.daily(today.toEpochDay(), profile?.coreFocus.orEmpty(), placements, progress.recent(today.toEpochDay()), progress.completed)
        else LibraryCatalog.contextual(moment, placements, progress.recent(today.toEpochDay()), progress.completed)
    }
    val discovery = query.isBlank() && subject.isBlank() && kind == null && shelf == LibraryCatalog.Shelf.ALL && path == null
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(query, subject, shelf, kind, pathId) { listState.scrollToItem(0) }
    OrbitaraPullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            if (!refreshing) {
                refreshing = true
                scope.launch {
                    try { PublishedLibrary.refresh(force = true) }
                    finally { refreshing = false }
                }
            }
        },
        modifier = Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas),
    ) {
        Column(Modifier.fillMaxSize().then(if (embedded) Modifier else Modifier.systemBarsPadding())) {
            if (!embedded) Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("THE LIBRARY", style = OrbitaraEyebrow, color = c.gold, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(OrbitaraIcons.Close, contentDescription = "Close the library", tint = c.inkMuted, modifier = Modifier.size(20.dp)) }
            }
            androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.testTag("library_list"), contentPadding = PaddingValues(bottom = 40.dp)) {
                item(key = "intro") {
                    Text("A little more to discover.", fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 36.sp, color = c.ink, modifier = Modifier.padding(horizontal = 24.dp))
                    Text("${Readables.ids().size} reads. Your chart, real-life questions, and a place to begin.", style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 23.sp), color = c.inkSecondary, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        shape = androidx.compose.foundation.shape.CircleShape,
                        label = { Text("Search the library") }, placeholder = { Text("Try Venus, boundaries, or career") },
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedBorderColor = c.gold, unfocusedBorderColor = c.hairline, focusedTextColor = c.ink, unfocusedTextColor = c.ink, focusedLabelColor = c.gold, unfocusedLabelColor = c.inkMuted, cursorColor = c.gold),
                        modifier = Modifier.fillMaxWidth().testTag("library_search").padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
                item(key = "shelves") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        items(LibraryCatalog.Shelf.entries) { item -> LibraryChip(item.label, shelf == item) { shelf = item } }
                    }
                    // Subject and kind fold away behind one quiet link, so the page opens on
                    // reading rather than on three rows of chips. They stay open while in use.
                    val filtering = subject.isNotBlank() || kind != null
                    val showRefine = refine || filtering
                    Row(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .heightIn(min = 48.dp)
                            .pressable(role = androidx.compose.ui.semantics.Role.Button) { if (!filtering) refine = !refine }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (showRefine) "Subject and kind" else "Refine by subject or kind",
                            style = OrbitaraRitual.copy(fontSize = 15.sp, lineHeight = 20.sp),
                            color = c.gold,
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            if (showRefine) OrbitaraIcons.ChevronUp else OrbitaraIcons.ChevronDown,
                            contentDescription = null, tint = c.gold, modifier = Modifier.size(14.dp),
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(visible = showRefine) {
                        Column {
                            LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                                items(LibraryCatalog.subjects.toList()) { (key, label) -> LibraryChip(label, subject == key) { subject = key } }
                            }
                            Spacer(Modifier.height(8.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                                item { LibraryChip("Every kind", kind == null) { kind = null } }
                                items(Readable.Kind.entries) { item -> LibraryChip(item.label, kind == item) { kind = item } }
                            }
                        }
                    }
                }
                if (discovery) {
                    progress.resumeId?.let { id ->
                        Readables.get(id)?.let { page -> item(key = "continue") {
                            LibraryHeading("Continue reading")
                            LibraryRow(page, page.eyebrow, page.id in progress.saved, false, { open = page.id }, { store.toggleSaved(page.id) })
                        } }
                    }
                    if (Readables.editorialIds().isNotEmpty()) {
                        item(key = "latest_title") { LibraryHeading("Latest additions") }
                        items(Readables.editorialIds().take(3), key = { "latest:$it" }) { id ->
                            Readables.get(id)?.let { page -> LibraryRow(page, page.eyebrow, id in progress.saved, id in progress.completed, { open = id }, { store.toggleSaved(id) }) }
                        }
                    }
                    item(key = "daily_title") { LibraryHeading("For today") }
                    items(picks, key = { "pick:" + it.id }) { pick ->
                        Readables.get(pick.id)?.let { page -> LibraryRow(page, pick.reason, page.id in progress.saved, page.id in progress.completed, { open = page.id }, { store.toggleSaved(page.id) }) }
                    }
                    if (placements.isNotEmpty()) {
                        item(key = "chart_title") { LibraryHeading("From your chart") }
                        item(key = "chart") {
                            LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(LibraryCatalog.personal(placements), key = { it.id }) { pick -> Readables.get(pick.id)?.let { page -> SpineCard(page) { open = page.id } } }
                            }
                        }
                    }
                    item(key = "paths_title") { LibraryHeading("Follow a thread") }
                    item(key = "paths") {
                        LazyRow(modifier = Modifier.testTag("library_paths"), contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(LibraryCatalog.paths, key = { it.id }) { route ->
                                val done = route.ids.count { it in progress.completed }
                                Column(Modifier.width(260.dp).testTag("library_path:${route.id}").border(1.dp, c.hairline, RoundedCornerShape(8.dp)).pressable { pathId = route.id }.padding(18.dp)) {
                                    Text(route.title, fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 29.sp, color = c.ink)
                                    Spacer(Modifier.height(8.dp))
                                    Text(route.description, style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 22.sp), color = c.inkSecondary)
                                    Spacer(Modifier.height(14.dp))
                                    Text("$done of ${route.ids.size} read", style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 12.sp), color = c.gold)
                                }
                            }
                        }
                    }
                }
                item(key = "results_title") {
                    LibraryHeading(path?.title ?: if (query.isNotBlank()) "Search results" else shelf.label)
                    path?.let { route ->
                        Text(route.description, style = OrbitaraRitual, color = c.inkSecondary, modifier = Modifier.padding(horizontal = 24.dp))
                        androidx.compose.material3.TextButton(onClick = { pathId = null }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Back to every read", color = c.gold) }
                    }
                    Text("${matches.size} ${if (matches.size == 1) "read" else "reads"}", style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                }
                if (matches.isEmpty()) item(key = "empty") {
                    Text(if (shelf == LibraryCatalog.Shelf.SAVED) "Nothing saved yet. Save a read and it waits here." else "No reads match these filters. Try another subject or a shorter search.", style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 26.sp), color = c.inkSecondary, modifier = Modifier.padding(24.dp))
                    androidx.compose.material3.TextButton(onClick = { query = ""; subject = ""; kind = null; shelf = LibraryCatalog.Shelf.ALL; pathId = null }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Show every read", color = c.gold) }
                }
                items(matches, key = { "read:" + it.id }) { page ->
                    LibraryRow(page, page.eyebrow, page.id in progress.saved, page.id in progress.completed, { open = page.id }, { store.toggleSaved(page.id) })
                }
            }
        }
    }
    open?.let { ReadableDialog(startId = it, onDismiss = { open = null }, onAsk = onAsk) }
}

@Composable
private fun LibraryHeading(text: String) {
    val c = rememberTodayColors()
    Text(text, fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 30.sp, color = c.ink, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp))
}

@Composable
private fun LibraryChip(label: String, chosen: Boolean, onClick: () -> Unit) {
    val c = rememberTodayColors()
    // A word with a short gold rule under the chosen one, as in Journal; not a stock chip.
    Column(
        Modifier.heightIn(min = 48.dp).testTag("library_filter:$label")
            .selectable(selected = chosen, role = Role.Tab, onClick = onClick),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            label,
            style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 15.sp),
            color = if (chosen) c.ink else c.inkSecondary,
        )
        Spacer(Modifier.height(7.dp))
        Box(Modifier.width(24.dp).height(1.dp).background(if (chosen) c.gold else Color.Transparent))
    }
}

@Composable
private fun LibraryRow(page: Readable, reason: String, saved: Boolean, completed: Boolean, onOpen: () -> Unit, onSave: () -> Unit) {
    val c = rememberTodayColors()
    Column(Modifier.padding(horizontal = 24.dp)) {
        TodayHairline()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).testTag("library_read:${page.id}").pressable(role = Role.Button, onClick = onOpen).padding(vertical = 16.dp)) {
                Text(reason, style = com.orbitara.astrology.ui.home.today.TodayCaption, color = c.inkMuted)
                Spacer(Modifier.height(5.dp))
                Text(page.title, fontFamily = OrbitaraSerifFamily, fontSize = 21.sp, lineHeight = 27.sp, color = c.ink)
                Spacer(Modifier.height(5.dp))
                Text("${page.minutes} min read${if (completed) " · Read" else ""}", style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
            }
            androidx.compose.material3.TextButton(onClick = onSave, modifier = Modifier.semantics { contentDescription = "${if (saved) "Remove saved read" else "Save read"}: ${page.title}" }) {
                Text(if (saved) "Saved" else "Save", color = c.gold)
            }
        }
    }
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

/** A smaller book on a subject shelf. */
@Composable
private fun SpineCard(page: Readable, onOpen: () -> Unit) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(4.dp)
    Column(
        Modifier
            .width(136.dp)
            .heightIn(min = 204.dp)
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
            fontSize = 18.sp,
            lineHeight = 22.sp,
            color = c.ink,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Text("${page.minutes} MIN", style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.sp), color = c.inkMuted)
    }
}
