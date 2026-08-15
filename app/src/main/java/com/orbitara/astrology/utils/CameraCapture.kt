package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Where the camera writes, and how the photo comes back.
 *
 * This exists because of a bug worth not repeating. The palm scanner used to create its
 * capture file at the root of `cacheDir` and hand it straight to
 * [FileProvider.getUriForFile]. `res/xml/file_paths.xml` declares no path covering the
 * cache root, so that call threw `IllegalArgumentException` — into an empty catch block.
 * The result was a capture button that did nothing at all, on every device, with no error
 * anywhere. Routing every capture through [newCaptureUri] keeps the file and its declared
 * provider path in one place, and this one throws rather than swallowing.
 */
object CameraCapture {

    /** Must match the `camera_captures` cache-path in res/xml/file_paths.xml. */
    private const val CAPTURE_DIR = "camera"

    /**
     * The longest edge a decoded capture is allowed to have.
     *
     * A modern phone camera returns 12 MP or more; at ARGB_8888 that is ~48 MB in a single
     * allocation. Holding one is what pushes a mid-range device into the low-memory killer
     * while the camera activity is still foreground — which the user experiences as the app
     * restarting when they come back. 1600px is far more detail than the palm analysis or
     * the on-screen preview can use.
     */
    private const val MAX_EDGE = 1600

    /**
     * A fresh file for the camera to write into, and the Uri to hand the capture contract.
     *
     * @throws IllegalArgumentException if no FileProvider path covers the capture
     *   directory. Deliberately not caught here: that is a manifest/resource bug, and the
     *   caller reporting it beats a button that quietly does nothing.
     */
    fun newCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, CAPTURE_DIR).apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Decodes a capture at a sane size, rotated the way the user held the phone.
     *
     * Two passes: bounds first to pick an `inSampleSize`, then the real decode. Without the
     * first pass the full-resolution bitmap has already been allocated by the time it could
     * be scaled down, which defeats the point.
     *
     * EXIF matters here specifically — most phones record portrait shots as landscape pixels
     * plus an orientation tag. A palm decoded without it arrives rotated 90°, and the aspect
     * ratio check in the scanner then rejects a perfectly good photo.
     *
     * @return null when the Uri could not be read or decoded.
     */
    fun decodeSampled(context: Context, uri: Uri, maxEdge: Int = MAX_EDGE): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }

        val decoded = if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            null
        } else {
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxEdge)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
        }

        decoded?.let { applyExifRotation(context, uri, it) }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        // Recoverable: the caller shows "couldn't read that photo" rather than dying.
        null
    }

    /** Largest power of two that keeps both edges at or under [maxEdge]. */
    private fun sampleSizeFor(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        while (width / (sample * 2) >= maxEdge || height / (sample * 2) >= maxEdge) {
            sample *= 2
        }
        return sample
    }

    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val degrees = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                ) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (e: Exception) {
            0f
        }

        if (degrees == 0f) return bitmap
        return try {
            val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        } catch (e: OutOfMemoryError) {
            bitmap
        }
    }

    /**
     * Deletes captures from previous sessions.
     *
     * Every capture is a full-resolution JPEG in the cache. Left alone they accumulate
     * until the OS clears the cache, which on a device that is not short of space can be
     * never. Called when the scanner returns to idle.
     */
    fun clearOldCaptures(context: Context, keep: Uri? = null) {
        try {
            val keepName = keep?.lastPathSegment
            File(context.cacheDir, CAPTURE_DIR).listFiles()?.forEach { file ->
                if (file.name != keepName) file.delete()
            }
        } catch (e: Exception) {
            // Housekeeping. A failure here costs disk, not correctness.
        }
    }
}
