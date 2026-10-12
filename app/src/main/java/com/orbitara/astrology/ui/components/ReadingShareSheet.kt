package com.orbitara.astrology.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.serifHeadline
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.ShareCards
import com.orbitara.astrology.utils.ShareUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class ReadingShareDraft(val title: String, val body: String, val name: String = "", val provenance: List<String> = emptyList())

/** The exact export is shown before sharing; name is opt-in and text stays editable. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingShareSheet(draft: ReadingShareDraft, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    var text by remember(draft) { mutableStateOf(draft.body) }
    var includeName by remember(draft) { mutableStateOf(false) }
    var renderFailed by remember { mutableStateOf(false) }
    val renderKey = Triple(draft, text, includeName)
    val rendered by produceState<Pair<Triple<ReadingShareDraft, String, Boolean>, Bitmap>?>(null, renderKey) {
        value = null
        renderFailed = false
        if (text.isBlank()) return@produceState
        delay(250)
        try {
            val bitmap = withContext(Dispatchers.Default) {
                ShareCards.reading(context, draft.title, text,
                    forName = if (includeName) draft.name else "", provenance = draft.provenance)
            }
            value = renderKey to bitmap
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            renderFailed = true
        }
    }
    val card = rendered?.takeIf { it.first == renderKey }?.second
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 24.dp)) {
            Text("Share your reading", style = MaterialTheme.typography.serifHeadline, color = c.ink)
            Spacer(Modifier.height(8.dp))
            Text("Review the card and remove anything you want to keep private.", style = TodayCaption, color = c.inkSecondary)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(340.dp).padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    val image = card
                    if (image != null) Image(image.asImageBitmap(), "Preview of the card that will be shared", Modifier.fillMaxHeight().aspectRatio(9f / 16f))
                    else if (renderFailed) Text("Couldn't prepare the preview. Edit the text to try again.", color = c.inkSecondary)
                    else if (text.isNotBlank()) CircularProgressIndicator(color = c.gold, modifier = Modifier.size(24.dp))
                }
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text("Words on your card", color = c.inkSecondary) },
                    textStyle = TodayBody, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = c.ink, unfocusedTextColor = c.ink,
                        focusedBorderColor = c.gold, unfocusedBorderColor = c.hairline, cursorColor = c.gold),
                )
                if (draft.name.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeName, onCheckedChange = { includeName = it },
                            colors = CheckboxDefaults.colors(checkedColor = c.gold))
                        Text("Include my name", style = TodayCaption, color = c.ink)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TodayPrimaryPill(
                text = if (text.isBlank()) "Add words to share" else if (card == null) "Preparing preview…" else "Share this card",
                onClick = { card?.let { ShareUtils.sharePreparedReading(context, it, draft.title); onDismiss() } },
                modifier = Modifier.fillMaxWidth(),
                enabled = card != null,
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}
