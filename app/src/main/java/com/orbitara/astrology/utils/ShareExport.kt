package com.orbitara.astrology.utils

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.ReferralManager
import com.orbitara.astrology.data.SharePromptPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** A successful result means a composer opened, never that a post was published. */
object ShareExport {
    enum class Destination(val label: String, val packageName: String?) {
        WHATSAPP("WhatsApp", "com.whatsapp"),
        INSTAGRAM("Instagram", "com.instagram.android"),
        MORE("More apps", null),
    }

    fun link(context: Context, cardType: String): String =
        buildLink(cardType, runCatching { ReferralManager.shareCode(context) }.getOrNull())

    private fun buildLink(cardType: String, code: String?): String =
        if (cardType == "friend_invite_card") InviteLink.forInvite(code) else InviteLink.forShare(cardType, code)

    internal fun imageIntent(uri: android.net.Uri, caption: String, link: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, "Made with Orbitara")
            putExtra(Intent.EXTRA_TEXT, "$caption\n\n$link")
            clipData = ClipData.newRawUri("Orbitara card", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    suspend fun share(
        context: Context,
        bitmap: Bitmap,
        cardType: String,
        caption: String,
        destination: Destination = Destination.MORE,
    ): Boolean = try {
        val file = withContext(Dispatchers.IO) { write(context, bitmap) }
        val code = runCatching { ReferralManager.shareCode(context) }.getOrNull() ?: if (cardType == "friend_invite_card") {
            kotlinx.coroutines.withTimeoutOrNull(4_000) {
                withContext(Dispatchers.IO) {
                    try { ReferralManager.awaitShareCode(context) }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { null }
                }
            }
        } else null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        withContext(Dispatchers.Main) {
            val intent = imageIntent(uri, caption, buildLink(cardType, code))
            val packages = when (destination) {
                Destination.WHATSAPP -> listOf("com.whatsapp", "com.whatsapp.w4b")
                Destination.INSTAGRAM -> listOf("com.instagram.android")
                Destination.MORE -> emptyList()
            }
            var opened = destination == Destination.INSTAGRAM && openStoryComposer(context, uri, buildLink(cardType, code))
            for (pkg in packages) {
                if (opened) break
                try {
                    context.startActivity(Intent(intent).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    opened = true
                    break
                } catch (_: android.content.ActivityNotFoundException) {
                    // WhatsApp Business is a valid destination too. Fall back to Android's chooser.
                } catch (_: SecurityException) {
                    // A disabled or restricted app must not strand the card.
                }
            }
            if (!opened) {
                if (packages.isNotEmpty()) android.widget.Toast.makeText(context,
                    "${destination.label} isn't available. Choose another app or save your card.",
                    android.widget.Toast.LENGTH_LONG).show()
                context.startActivity(Intent.createChooser(intent, "Share your Orbitara card")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            AnalyticsManager.logShare(contentType = cardType, itemId = destination.name.lowercase())
            SharePromptPolicy.recordShared(context)
            if (cardType == "friend_invite_card") com.orbitara.astrology.ui.home.today.OfferRotation.markInvited(context)
        }
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    /**
     * Instagram's story composer with the card as the background, one tap from the share sheet
     * to a ready story. Instagram requires a Meta app id for this since 2023; without one, or
     * when Instagram can't take it, the caller falls back to Instagram's own share sheet.
     */
    private fun openStoryComposer(context: Context, uri: android.net.Uri, link: String): Boolean {
        val appId = com.orbitara.astrology.BuildConfig.META_APP_ID
        if (appId.isBlank()) return false
        val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
            setDataAndType(uri, "image/png")
            putExtra("source_application", appId)
            setPackage("com.instagram.android")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.grantUriPermission("com.instagram.android", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
            // A story can't carry the link itself; it goes on the clipboard for a link sticker.
            runCatching {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Orbitara", link))
                android.widget.Toast.makeText(context, "Link copied. Add it as a link sticker.", android.widget.Toast.LENGTH_LONG).show()
            }
            true
        } catch (_: android.content.ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Hands the image to Android's "Use as" picker, where the reader chooses the wallpaper app
     * and crops it themselves. Needs no wallpaper permission.
     */
    suspend fun setAsWallpaper(context: Context, bitmap: Bitmap): Boolean = try {
        val file = withContext(Dispatchers.IO) { write(context, bitmap) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        withContext(Dispatchers.Main) {
            val intent = Intent(Intent.ACTION_ATTACH_DATA).apply {
                setDataAndType(uri, "image/png")
                putExtra("mimeType", "image/png")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Set as wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            AnalyticsManager.logFeatureUsed("wallpaper_opened")
        }
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    internal fun write(context: Context, bitmap: Bitmap): File {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        dir.listFiles()?.filter {
            (it.name.startsWith("orbitara_share_") || it.name.startsWith("card_")) && it.lastModified() < cutoff
        }?.forEach { it.delete() }
        val file = File(dir, "orbitara_share_${UUID.randomUUID()}.png")
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } catch (error: Exception) {
            file.delete()
            throw error
        }
        return file
    }
}
