package com.orbitara.astrology.utils

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.orbitara.astrology.data.SharePromptPolicy
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShareExperienceTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun storyAndPostKeepEveryPixelInTheTextSafeBand() {
        val story = ShareCards.invitation(context)
        assertEquals(1080, story.width)
        assertEquals(1920, story.height)
        assertSame(story, ShareFormat.STORY.apply(story))
        val post = ShareFormat.POST.apply(story)
        assertEquals(1080, post.width)
        assertEquals(1350, post.height)
        val expected = IntArray(1080 * 1330)
        val actual = IntArray(expected.size)
        story.getPixels(expected, 0, 1080, 0, 250, 1080, 1330)
        post.getPixels(actual, 0, 1080, 0, 10, 1080, 1330)
        assertArrayEquals(expected, actual)
        story.recycle(); post.recycle()
    }

    @Test fun imagesHaveReadableUriGrantsCaptionAndAcquisitionLink() {
        val uri = Uri.parse("content://com.orbitara.astrology.fileprovider/shared_images/card.png")
        val link = InviteLink.forShare("reading", "FRIEND42")
        val intent = ShareExport.imageIntent(uri, "Does this sound like me?", link)
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("image/png", intent.type)
        assertEquals(uri, intent.clipData!!.getItemAt(0).uri)
        assertEquals(uri, intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertTrue(intent.getStringExtra(Intent.EXTRA_TEXT)!!.endsWith(link))
        val referrer = Uri.parse(link).getQueryParameter("referrer")!!
        assertTrue(referrer.contains("utm_medium=reading"))
        assertTrue(referrer.contains("ref=FRIEND42"))
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun missingSocialAppsFallBackWithoutLosingTheCard() {
        kotlinx.coroutines.Dispatchers.setMain(kotlinx.coroutines.test.UnconfinedTestDispatcher())
        try {
            val attempts = mutableListOf<Intent>()
            val receiver = object : android.content.ContextWrapper(context) {
                override fun startActivity(intent: Intent) {
                    attempts += intent
                    if (intent.`package` != null) throw android.content.ActivityNotFoundException()
                }
            }
            val image = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            val opened = kotlinx.coroutines.runBlocking {
                ShareExport.share(receiver, image, "reading", "A little perspective", ShareExport.Destination.WHATSAPP)
            }
            assertTrue(opened)
            assertEquals(listOf("com.whatsapp", "com.whatsapp.w4b", null), attempts.map { it.`package` })
            assertEquals(Intent.ACTION_CHOOSER, attempts.last().action)
            image.recycle()
        } finally { kotlinx.coroutines.Dispatchers.resetMain() }
    }

    @Test fun anotherShareDoesNotDeleteAnImageTheReceivingAppStillNeeds() {
        val image = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        val first = ShareExport.write(context, image)
        val second = ShareExport.write(context, image)
        assertNotEquals(first, second)
        assertTrue(first.exists())
        assertTrue(second.exists())
        first.setLastModified(System.currentTimeMillis() - 25 * 60 * 60 * 1000L)
        ShareExport.write(context, image)
        assertFalse(first.exists())
        assertTrue(second.exists())
        image.recycle()
    }

    @Test fun automaticInvitationsRespectCooldownDismissalsAndComposerOpened() {
        context.getSharedPreferences("share_prompt_policy", Context.MODE_PRIVATE).edit().clear().commit()
        val week = 7L * 24 * 60 * 60 * 1000
        assertTrue(SharePromptPolicy.claimShowing(context, week))
        assertFalse(SharePromptPolicy.claimShowing(context, week + 1))
        SharePromptPolicy.recordDismissed(context)
        assertTrue(SharePromptPolicy.claimShowing(context, 2 * week))
        SharePromptPolicy.recordDismissed(context)
        assertTrue(SharePromptPolicy.claimShowing(context, 3 * week))
        SharePromptPolicy.recordDismissed(context)
        assertFalse(SharePromptPolicy.claimShowing(context, 4 * week))
        context.getSharedPreferences("share_prompt_policy", Context.MODE_PRIVATE).edit().clear().commit()
        SharePromptPolicy.recordShared(context)
        assertFalse(SharePromptPolicy.claimShowing(context, 8 * week))
    }

    @Test fun renderGalleryForVisualReview() {
        val output = File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "sharing").apply { mkdirs() }
        for (night in listOf(true, false)) {
            ShareCardKit.dark = night
            val theme = if (night) "night" else "day"
            val images = linkedMapOf(
                "today" to ShareCards.dayCard(context, "Libra", "19 Oct", "Say the kind thing first", listOf("A slow coffee", "An honest reply", "Early night"), listOf("Overthinking texts", "Old arguments", "Rushing"), colour = "Rose", why = "The Moon in Virgo brings attention to daily routines.", focus = "Small everyday choices", date = java.time.LocalDate.of(2026, 10, 19)),
                "friend" to ShareCards.invitation(context, sign = "Libra"),
                "partner" to ShareCards.invitation(context, true),
                "reading" to ShareCards.reading(context, "Libra today", "Say the kind thing first. The person you are thinking of is waiting for you to go first.", sign = "Libra"),
                "reading_long" to ShareCards.reading(context, "A personal reading", "It leans yes: this is real for him, he just shows it slower than you need. Rahu in your 7th house makes love arrive fast and intense, then makes you doubt it. Venus in your 12th keeps affection private. From October 2027, when Jupiter enters your 7th house, the bond gets a stronger window.", provenance = listOf("Rahu in your 7th house", "Venus in Capricorn, 12th house", "Jupiter enters Leo, Oct 2027"), sign = "Aquarius"),
                "match" to ShareCards.synastry(context, "Me", "Pisces", "You", "Cancer", 87, "Trine", "120°", "An easy understanding", listOf("Communication" to 82, "Connection" to 91), "Start with a conversation."),
                "streak" to ShareCards.streak(context, "", 7, 14),
                "tarot" to ShareCards.tarot(context, "", "The Star", "XVII", "Major Arcana", "Hope, renewal and a clearer perspective.", "Make room for the things that restore you."),
                "wallpaper" to ShareCards.wallpaper(context, "Libra", "Pisces", "Virgo"),
                "reflection" to ShareCards.reflection(context, "You do not have to have it all figured out to take the next step.", "Today", "Write down one small step and take it before noon.", "19 October"),
            )
            for ((name, bitmap) in images) {
                assertEquals(1080, bitmap.width)
                assertEquals(1920, bitmap.height)
                if (System.getProperty("roborazzi.test.record") == "true") {
                    File(output, "${name}_$theme-story.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    val post = ShareFormat.POST.apply(bitmap)
                    File(output, "${name}_$theme-post.png").outputStream().use { post.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    post.recycle()
                }
                bitmap.recycle()
            }
        }
        ShareCardKit.dark = true
    }
}
