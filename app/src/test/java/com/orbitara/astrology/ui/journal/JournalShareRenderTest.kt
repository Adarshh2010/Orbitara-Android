package com.orbitara.astrology.ui.journal

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.orbitara.astrology.utils.JournalShareCard
import com.orbitara.astrology.utils.ShareCardKit
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class JournalShareRenderTest {
    @Test fun renderJournalCards() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val date = LocalDateTime.of(2026, 10, 22, 20, 14)
        for (dark in listOf(true, false)) {
            ShareCardKit.dark = dark
            val bitmap = JournalShareCard.render(context,
                "Today I took the long way home. No headphones, no hurry. Just me, the evening air, and the feeling that maybe I'm doing better than I think.",
                date, CosmicMood.CALM, false)
            if (java.lang.Boolean.getBoolean("roborazzi.test.record")) {
                val dir = File(System.getProperty("roborazzi.output.dir") ?: "design_renders").apply { mkdirs() }
                File(dir, "journal_share_${if (dark) "dark" else "light"}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            bitmap.recycle()
        }
    }
}
