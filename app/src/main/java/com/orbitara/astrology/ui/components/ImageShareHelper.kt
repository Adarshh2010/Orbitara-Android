package com.orbitara.astrology.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import com.orbitara.astrology.utils.ShareExport

/** Legacy entry points use the same URI grants, cache lifetime and error handling as the studio. */
object ImageShareHelper {
    @Suppress("UNUSED_PARAMETER")
    suspend fun shareBitmap(
        context: Context,
        bitmap: Bitmap,
        cardType: String,
        shareText: String = "My reading, from Orbitara.",
        chooserTitle: String = "Share your reading",
    ): Boolean = ShareExport.share(context, bitmap, cardType, shareText)

    suspend fun shareImageBitmap(
        context: Context,
        imageBitmap: ImageBitmap,
        cardType: String,
        shareText: String = "My reading, from Orbitara.",
        chooserTitle: String = "Share your reading",
    ): Boolean = shareBitmap(context, imageBitmap.asAndroidBitmap(), cardType, shareText, chooserTitle)
}
