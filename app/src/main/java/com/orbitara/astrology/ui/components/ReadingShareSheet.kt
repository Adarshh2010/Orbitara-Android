package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.ShareCardKit
import com.orbitara.astrology.utils.ShareCards

data class ReadingShareDraft(
    val title: String,
    val body: String,
    val name: String = "",
    val provenance: List<String> = emptyList(),
    val sign: String = "",
    val highlight: String? = null,
    val caption: String = "This one is so me. What does yours say? Ask your chart on Orbitara.",
) : java.io.Serializable

/** A reading as a story card: the highlight or the whole reading, words the reader can edit. */
@Composable
fun ReadingShareSheet(draft: ReadingShareDraft, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val highlight = remember(draft) { draft.highlight?.takeIf { it.isNotBlank() } ?: ShareCardKit.splitLead(draft.body, maxLead = 180).first.removeSuffix("…") }
    var text by androidx.compose.runtime.saveable.rememberSaveable(draft) { mutableStateOf(highlight) }
    ShareStudio(
        title = "Did this sound like you?",
        subtitle = "Your reading",
        cardType = "reading",
        caption = draft.caption,
        renderKey = draft to text,
        onDismiss = onDismiss,
        canRender = text.isNotBlank(),
        allowNames = draft.name.isNotBlank(),
        render = { includeName ->
            require(text.isNotBlank())
            ShareCards.reading(
                context, draft.title, text, forName = if (includeName) draft.name else "",
                provenance = draft.provenance, sign = draft.sign.ifBlank { null },
            )
        },
        editor = {
            Spacer(Modifier.height(4.dp))
            ShareWordChoice(
                listOf("The highlight", "All of it"),
                if (text == highlight) 0 else if (text == draft.body) 1 else -1,
                { text = if (it == 0) highlight else draft.body },
            )
            Spacer(Modifier.height(8.dp))
            TodayEyebrow("Words on your card")
            Spacer(Modifier.height(6.dp))
            BasicTextField(
                value = text,
                onValueChange = { text = it.take(4000) },
                textStyle = TodayBody.copy(color = c.ink, fontSize = 16.sp, lineHeight = 23.sp),
                cursorBrush = SolidColor(c.gold),
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
            TodayHairline()
            Text("Take out anything private before you share.", style = TodayCaption, color = c.inkMuted,
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
        },
    )
}
