package com.orbitara.astrology.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Words that switch like Today's topics: serif, the chosen one underlined in gold. */
@Composable
internal fun ShareWordChoice(options: List<String>, selected: Int, onSelect: (Int) -> Unit, enabled: Boolean = true) {
    val c = rememberTodayColors()
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        options.forEachIndexed { i, label ->
            Column(
                Modifier
                    .heightIn(min = 44.dp)
                    .pressable(enabled = enabled) { onSelect(i) },
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(label, style = OrbitaraRitual.copy(fontSize = 18.sp), color = if (i == selected) c.ink else c.inkMuted)
                Spacer(Modifier.height(3.dp))
                Box(Modifier.width(22.dp).height(1.5.dp).background(if (i == selected) c.gold else androidx.compose.ui.graphics.Color.Transparent))
            }
        }
    }
}

/**
 * The share sheet every card goes through. The preview is the exact image that will be sent;
 * the card follows the app's theme unless the reader picks the other one. The first button is
 * where this card does best (a story for a reading, WhatsApp for an invitation).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareStudio(
    title: String,
    subtitle: String,
    cardType: String,
    caption: String,
    renderKey: Any,
    onDismiss: () -> Unit,
    render: (includeNames: Boolean) -> Bitmap,
    allowNames: Boolean = false,
    canRender: Boolean = true,
    primary: ShareExport.Destination = ShareExport.Destination.INSTAGRAM,
    editor: @Composable () -> Unit = {},
    wallpaper: Boolean = false,
) {
    // Saved sheet state and revoked entitlements must not expose a paid chart preview.
    if (cardType == "natal_chart" && !com.orbitara.astrology.data.SubscriptionManager.hasNatalChartAccess) {
        LaunchedEffect(Unit) { com.orbitara.astrology.data.SubscriptionManager.requireNatalChartExportAccess() }
        return
    }
    val context = LocalContext.current
    val c = rememberTodayColors()
    val scope = rememberCoroutineScope()
    val appDark = OrbitaraTheme.colors.isDark
    LaunchedEffect(cardType) { com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("share_preview_$cardType") }
    var format by rememberSaveable { mutableStateOf(ShareFormat.STORY) }
    var night by rememberSaveable { mutableStateOf(appDark) }
    var includeNames by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable(caption) { mutableStateOf(caption) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val currentRender by rememberUpdatedState(render)
    val key = listOf(renderKey, format, includeNames, retry, canRender, night)
    val rendered by produceState<Pair<List<Any>, Bitmap>?>(null, key) {
        value = null
        error = null
        if (!canRender) return@produceState
        delay(120)
        try {
            val image = withContext(Dispatchers.Default) {
                ShareCardKit.dark = night
                val source = currentRender(includeNames)
                try { format.apply(source) } finally { if (format != ShareFormat.STORY) source.recycle() }
            }
            value = key to image
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = "Couldn't draw your card. Try again."
        }
    }
    val bitmap = rendered?.takeIf { it.first == key }?.second
    // Persist a cache path, not a bitmap, while the system document picker can recreate us.
    var saveSourcePath by rememberSaveable { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val sourcePath = saveSourcePath
        if (uri != null && sourcePath != null) scope.launch {
            if (cardType == "natal_chart" && !com.orbitara.astrology.data.SubscriptionManager.requireNatalChartExportAccess()) {
                saveSourcePath = null
                busy = false
                return@launch
            }
            busy = true
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        java.io.File(sourcePath).inputStream().use { it.copyTo(output) }
                    } ?: kotlin.error("No output stream")
                }
                com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("share_saved_$cardType")
                com.orbitara.astrology.ui.components.OrbitaraToastController.showSuccess("Card saved", "Ready for your story.")
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { error = "Couldn't save the card. Please try again."
            } finally { busy = false; saveSourcePath = null }
        } else { saveSourcePath = null; busy = false }
    }
    fun saveImage() {
        if (cardType == "natal_chart" && !com.orbitara.astrology.data.SubscriptionManager.requireNatalChartExportAccess()) return
        val selected = bitmap
        if (selected != null) scope.launch {
            busy = true
            try {
                saveSourcePath = withContext(Dispatchers.IO) { ShareExport.write(context, selected).absolutePath }
                save.launch("Orbitara-${cardType}-${System.currentTimeMillis()}.png")
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { busy = false; error = "Couldn't prepare the download. Please try again." }
        }
    }
    fun setWallpaper() {
        val image = bitmap ?: return
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                if (!ShareExport.setAsWallpaper(context, image)) error = "Couldn't open your wallpaper settings. Save the image instead."
            } finally { busy = false }
        }
    }
    fun share(destination: ShareExport.Destination) {
        if (cardType == "natal_chart" && !com.orbitara.astrology.data.SubscriptionManager.requireNatalChartExportAccess()) return
        val image = bitmap ?: return
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                if (!ShareExport.share(context, image, cardType, message, destination)) {
                    error = "Couldn't open sharing. Your card is still here; try again or save it."
                }
            } finally { busy = false }
        }
    }
    val secondary = if (primary == ShareExport.Destination.WHATSAPP) ShareExport.Destination.INSTAGRAM else ShareExport.Destination.WHATSAPP
    fun labelFor(d: ShareExport.Destination) = when (d) {
        ShareExport.Destination.INSTAGRAM -> "Share to your story"
        ShareExport.Destination.WHATSAPP -> "Send on WhatsApp"
        ShareExport.Destination.MORE -> "More apps"
    }

    ModalBottomSheet(
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OrbitaraTheme.colors.canvas,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle() },
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(.95f).navigationBarsPadding().imePadding().padding(horizontal = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    TodayEyebrow(subtitle)
                    Spacer(Modifier.height(6.dp))
                    Text(title, style = OrbitaraRitual.copy(fontSize = 30.sp, lineHeight = 36.sp), color = c.ink)
                }
                Box(
                    Modifier.heightIn(min = 44.dp).pressable(enabled = !busy, onClick = onDismiss).padding(start = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { androidx.compose.material3.Icon(OrbitaraIcons.Close, contentDescription = "Close", tint = c.ink, modifier = Modifier.size(20.dp)) }
            }
            Column(Modifier.weight(1f).sheetMaxHeight().verticalScroll(rememberScrollState())) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp).height(400.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap.asImageBitmap(), "The image that will be shared",
                            Modifier.fillMaxHeight().aspectRatio(format.ratio)
                                .clip(RoundedCornerShape(10.dp))
                                .border(0.8.dp, c.hairline, RoundedCornerShape(10.dp)),
                        )
                    } else if (!canRender) {
                        Text("Add words to make your card", style = TodayCaption, color = c.inkSecondary)
                    } else if (error == null) {
                        com.orbitara.astrology.ui.components.ActivityIndicator(Modifier.size(24.dp), color = c.gold, strokeWidth = 1.5.dp)
                    } else {
                        Text("Draw it again", style = OrbitaraRitual.copy(fontSize = 18.sp), color = c.gold,
                            modifier = Modifier.pressable { retry++ })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (wallpaper) Arrangement.Center else Arrangement.SpaceBetween) {
                    // A wallpaper is always the phone's own shape.
                    if (!wallpaper) ShareWordChoice(ShareFormat.entries.map { it.label }, ShareFormat.entries.indexOf(format), { format = ShareFormat.entries[it] }, !busy)
                    ShareWordChoice(listOf("Night", "Day"), if (night) 0 else 1, { night = it == 0 }, !busy)
                }
                editor()
                if (allowNames) {
                    Text(
                        if (includeNames) "Names are on the card. Take them off" else "Put names on the card",
                        style = TodayCaption.copy(fontSize = 15.sp), color = c.gold,
                        modifier = Modifier.heightIn(min = 44.dp).pressable(enabled = !busy) { includeNames = !includeNames }
                            .padding(vertical = 12.dp),
                    )
                }
                if (!wallpaper) {
                Spacer(Modifier.height(6.dp))
                TodayEyebrow("Your message")
                Spacer(Modifier.height(6.dp))
                BasicTextField(
                    value = message,
                    onValueChange = { message = it.take(1000) },
                    enabled = !busy,
                    textStyle = TodayBody.copy(color = c.ink, fontSize = 16.sp, lineHeight = 23.sp),
                    cursorBrush = SolidColor(c.gold),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                TodayHairline()
                }
                Spacer(Modifier.height(14.dp))
            }
            if (wallpaper) {
                TodayPrimaryPill("Set as wallpaper", onClick = { setWallpaper() }, modifier = Modifier.fillMaxWidth(), enabled = bitmap != null && !busy)
                Spacer(Modifier.height(10.dp))
                TodaySecondaryPill("Save to photos", onClick = { if (bitmap != null && !busy) saveImage() }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ShareLink("Share to your story", bitmap != null && !busy) { share(ShareExport.Destination.INSTAGRAM) }
                    ShareLink("More apps", bitmap != null && !busy) { share(ShareExport.Destination.MORE) }
                }
            } else {
            TodayPrimaryPill(labelFor(primary), onClick = { share(primary) }, modifier = Modifier.fillMaxWidth(), enabled = bitmap != null && !busy)
            Spacer(Modifier.height(10.dp))
            TodaySecondaryPill(labelFor(secondary), onClick = { if (bitmap != null && !busy) share(secondary) }, modifier = Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ShareLink("More apps", bitmap != null && !busy) { share(ShareExport.Destination.MORE) }
                ShareLink("Save image", bitmap != null && !busy) { saveImage() }
                ShareLink("Copy link", true) {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("share_link_copied_$cardType")
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Orbitara", ShareExport.link(context, cardType)))
                    com.orbitara.astrology.ui.components.OrbitaraToastController.showSuccess("Link copied", "Paste it as a link sticker on your story.")
                }
            }
            }
            error?.let { Text(it, style = TodayCaption, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 6.dp)) }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ShareLink(text: String, enabled: Boolean, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Box(Modifier.heightIn(min = 48.dp).pressable(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, style = TodayCaption.copy(fontSize = 15.sp), color = if (enabled) c.gold else c.inkMuted)
    }
}

/** Who the invitation is for. Each opens the share sheet with the card made for it. */
enum class InviteAudience { FRIEND, PARTNER, STORY }

/**
 * "Share Orbitara": three clear choices instead of a small button. A friend gets the reader's
 * own constellation with "Ask the sky anything", sent on WhatsApp; a partner gets the Twins with
 * "Two charts. One conversation."; a story gets the same invitation as a story card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteShareSheet(onDecline: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val decline = onDecline ?: onDismiss
    val context = LocalContext.current
    val c = rememberTodayColors()
    var chosen by rememberSaveable { mutableStateOf<InviteAudience?>(null) }
    val sign = remember { runCatching { com.orbitara.astrology.data.UserManager.loadProfile(context)?.zodiacSign?.name }.getOrNull() }
    val reward = com.orbitara.astrology.data.ReferralManager.rewardQuestions
    val audience = chosen
    if (audience != null) {
        val partner = audience == InviteAudience.PARTNER
        ShareStudio(
            title = when (audience) {
                InviteAudience.FRIEND -> "For a friend"
                InviteAudience.PARTNER -> "For your partner"
                InviteAudience.STORY -> "For your story"
            },
            subtitle = "Invite",
            cardType = "friend_invite_card",
            caption = if (partner) "Let's compare our charts on Orbitara. Install with my link and we both get $reward free questions."
            else "I've been asking Orbitara about love, work and what's next. Install with my link and we both get $reward free questions.",
            renderKey = audience,
            onDismiss = onDismiss,
            render = { ShareCards.invitation(context, partner, sign) },
            primary = if (audience == InviteAudience.STORY) ShareExport.Destination.INSTAGRAM else ShareExport.Destination.WHATSAPP,
        )
        return
    }
    ModalBottomSheet(
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        onDismissRequest = decline,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OrbitaraTheme.colors.canvas,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle() },
    ) {
        InviteChoices(sign = sign, reward = reward, onChoose = { chosen = it }, onDismiss = decline)
    }
}

/** The choice sheet's content, separate so it can be rendered for review without a device. */
@Composable
internal fun InviteChoices(sign: String?, reward: Int, onChoose: (InviteAudience) -> Unit, onDismiss: () -> Unit) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(170.dp).clipToBounds()) {
            EngravedSky(
                plate = sign?.let { SkyPlate.forSign(it) } ?: SkyPlate.CYGNUS,
                modifier = Modifier.fillMaxWidth().height(170.dp),
                placement = SkyPlacement.Vignette,
                intensity = 1.1f,
                grain = false,
            )
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TodayEyebrow("Share Orbitara")
            Spacer(Modifier.height(8.dp))
            Text(
                "Who should ask the sky with you?",
                style = OrbitaraRitual.copy(fontSize = 30.sp, lineHeight = 36.sp, lineBreak = androidx.compose.ui.text.style.LineBreak.Heading),
                color = c.ink, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text("You both get $reward free questions", style = TodayCaption, color = c.inkMuted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            TodayHairline()
            listOf(
                Triple(InviteAudience.FRIEND, "A friend", "On WhatsApp, with your constellation"),
                Triple(InviteAudience.PARTNER, "Your partner", "Compare your two charts"),
                Triple(InviteAudience.STORY, "Your story", "A card for Instagram"),
            ).forEach { (audience, title, detail) ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).pressable { onChoose(audience) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 26.sp), color = c.ink)
                        Text(detail, style = TodayCaption, color = c.inkMuted)
                    }
                    Text("Make it", style = TodayCaption.copy(fontSize = 15.sp), color = c.gold)
                }
                TodayHairline()
            }
            Box(
                Modifier.heightIn(min = 48.dp).pressable(onClick = onDismiss).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Not now", style = TodayCaption.copy(fontSize = 15.sp), color = c.inkMuted) }
        }
    }
}
