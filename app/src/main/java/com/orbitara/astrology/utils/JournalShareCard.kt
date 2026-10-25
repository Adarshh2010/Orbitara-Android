package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.text.Layout
import com.orbitara.astrology.ui.journal.CosmicMood
import com.orbitara.astrology.ui.journal.journalMoodAccent
import androidx.compose.ui.graphics.toArgb
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The preview and export use this same renderer. No prompt, name or hidden entry text is passed in. */
internal object JournalShareCard {
    fun render(context: Context, selectedWords: String, date: LocalDateTime, mood: CosmicMood, showDate: Boolean): Bitmap {
        val kit = ShareCardKit
        val fonts = kit.fonts(context)
        val stock = kit.Night.copy(accent = journalMoodAccent(mood, kit.dark).toArgb())
        val (bitmap, canvas) = kit.newCard()
        kit.paintStock(canvas, stock, date.toLocalDate().toEpochDay(),
            context = context, plate = com.orbitara.astrology.ui.components.sky.SkyPlate.CYGNUS,
            plateTop = 370f, plateWidth = 460f, plateLeft = 540f, intensity = .5f,
            foot = com.orbitara.astrology.ui.components.sky.SkyPlate.ORION)
        kit.masthead(canvas, fonts, stock, "From my journal")
        val quote = kit.textPaint(fonts.display, 140f, stock.accent)
        canvas.drawText("“", kit.MARGIN - 5f, 702f, quote)
        // Quotes are continuous typesetting; every chosen word appears in the preview.
        val words = selectedWords.trim().replace(Regex("\\s+"), " ")
        val layout = kit.fit(words, fonts.display, stock.ink, kit.CONTENT_W,
            maxHeight = 630f, maxSize = 100f, minSize = 36f, maxLines = 18,
            align = Layout.Alignment.ALIGN_NORMAL, spacing = 1.13f)
        val top = 737f + (600f - layout.height).coerceAtLeast(0f) * .35f
        kit.draw(canvas, layout, kit.MARGIN, top)
        if (showDate) {
            kit.eyebrow(canvas, fonts, date.format(DateTimeFormatter.ofPattern("d MMMM yyyy")), kit.MARGIN, 1405f, stock.muted)
        } else {
            kit.eyebrow(canvas, fonts, "A moment, kept", kit.MARGIN, 1405f, stock.muted)
        }
        kit.footer(canvas, fonts, stock, "A little closer to myself")
        return bitmap
    }
}
