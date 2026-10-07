package com.orbitara.astrology.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import com.orbitara.astrology.data.ReferralManager
import com.orbitara.astrology.utils.InviteLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Writes a rendered card to the cache and opens the share sheet.
 *
 * Everything shareable in the app funnels through here so there is one place that knows
 * the cache subdirectory (`images/`, which is what `res/xml/file_paths.xml` declares) and
 * one place that reports failure. Sharing used to swallow every exception, so a card that
 * failed to encode looked exactly like a user who changed their mind.
 */
object ImageShareHelper {

    /**
     * @param cardType the surface this card came from — `compatibility`, `palmistry`.
     *   Required rather than defaulted because it becomes the install link's `utm_medium`,
     *   and a share that cannot say which screen produced it is a share that cannot be
     *   compared against the others.
     * @return true if the share sheet opened. Callers surface a message on false rather
     *   than leaving a tapped share button looking dead.
     */
    suspend fun shareBitmap(
        context: Context,
        bitmap: Bitmap,
        cardType: String,
        shareText: String = "My reading, from Orbitara.",
        chooserTitle: String = "Share your reading",
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }

            // Old cards are dead weight the moment a new one is written; the share sheet
            // has already copied whatever the user picked.
            imagesDir.listFiles()
                ?.filter { it.name.startsWith("orbitara_share_") }
                ?.forEach { it.delete() }

            val file = File(imagesDir, "orbitara_share_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    return@withContext false
                }
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )

            withContext(Dispatchers.Main) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    // The link goes on its own line under the caption. Chat apps linkify
                    // the last token; burying the URL mid-sentence gets it broken by a
                    // trailing full stop on some clients. It carries the sender's referral
                    // code when one has been registered, so a card shared for its own sake
                    // still pays both sides if it converts.
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "$shareText\n\n${InviteLink.forShare(cardType, ReferralManager.shareCode(context))}",
                    )
                    clipData = android.content.ClipData.newRawUri(shareText, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Compose-native overload, for callers holding an [ImageBitmap] from a graphics layer. */
    suspend fun shareImageBitmap(
        context: Context,
        imageBitmap: ImageBitmap,
        cardType: String,
        shareText: String = "My reading, from Orbitara.",
        chooserTitle: String = "Share your reading",
    ): Boolean = shareBitmap(context, imageBitmap.asAndroidBitmap(), cardType, shareText, chooserTitle)
}
