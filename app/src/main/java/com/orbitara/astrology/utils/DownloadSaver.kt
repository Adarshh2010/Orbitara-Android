package com.orbitara.astrology.utils

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

/**
 * What happened when the app tried to put a file in the user's Downloads folder.
 *
 * Modelled rather than returned as a nullable Uri because the three outcomes need three
 * different things from the UI: a real path to show, a share sheet to fall back to, or an
 * error to report. Collapsing them into null was how the old export could fail silently.
 */
sealed interface SaveResult {
    /** The file is on the device. [uri] is openable; [displayName] is what the user will see. */
    data class Saved(val uri: Uri, val displayName: String) : SaveResult

    /**
     * The file exists in app storage but could not be written to Downloads — on API 28 and
     * below that usually means the storage permission was declined. The caller should
     * offer [DownloadSaver.share] instead so the user still gets their file.
     */
    data class NeedsShareFallback(val file: File) : SaveResult

    /** Nothing was written. [message] is safe to display. */
    data class Failed(val message: String) : SaveResult
}

/**
 * Puts a generated file into the user's Downloads folder.
 *
 * "Download the PDF" has to mean the file lands somewhere the user can find it again from
 * their file manager — not somewhere inside the app's cache that a share sheet momentarily
 * exposes. Two code paths, because the platform changed underneath this:
 *
 * - API 29+: MediaStore owns Downloads. Inserting there needs no permission at all, and
 *   the file survives the app being uninstalled.
 * - API 24-28: MediaStore has no Downloads collection, so the public directory is written
 *   directly. That needs `WRITE_EXTERNAL_STORAGE`, which is a *runtime* permission on
 *   these versions — declaring it in the manifest (capped at `maxSdkVersion="28"`) grants
 *   nothing on its own. Callers ask for it via [needsLegacyStoragePermission] before
 *   downloading; if the user declines, [saveToPublicDirectory] returns
 *   [SaveResult.NeedsShareFallback] rather than throwing, so the share sheet still gets
 *   them the file they paid for.
 */
object DownloadSaver {

    /**
     * Whether the caller should ask for storage access before downloading.
     *
     * Only ever true below API 29. The permission is not optional there: without it the
     * public Downloads directory is outside the app's storage view entirely, so every
     * write fails and "download" quietly degrades to a share sheet.
     */
    fun needsLegacyStoragePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED

    /**
     * Copies [source] into Downloads under [displayName].
     *
     * Never overwrites: a user who exports the same chart twice gets `name.pdf` and
     * `name (1).pdf` rather than losing the first copy. On API 29+ MediaStore handles the
     * de-duplication itself; below that it is done here.
     */
    fun saveToDownloads(
        context: Context,
        source: File,
        displayName: String,
        mimeType: String = "application/pdf",
    ): SaveResult = saveToDownloads(context, source, displayName, mimeType) { true }

    internal fun saveToDownloads(
        context: Context,
        source: File,
        displayName: String,
        mimeType: String = "application/pdf",
        allowPublish: () -> Boolean,
    ): SaveResult {
        if (!allowPublish()) return accountChanged()
        if (!source.exists() || source.length() == 0L) {
            return SaveResult.Failed("The file couldn't be generated. Please try again.")
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveViaMediaStore(context, source, displayName, mimeType, allowPublish)
            } else {
                saveToPublicDirectory(context, source, displayName, allowPublish)
            }
        } catch (e: Exception) {
            // Past the guard above the rendered file provably exists, so failing to place
            // a copy in Downloads is never a dead end — it is a worse route to the same
            // file. Returning Failed here used to strand a paying user on an error that
            // said "try sharing it instead" next to no share button. Declined storage
            // permission, a full volume and an unwritable volume all land here.
            android.util.Log.w("DownloadSaver", "Could not write to Downloads", e)
            if (allowPublish()) SaveResult.NeedsShareFallback(source) else accountChanged()
        }
    }

    private fun accountChanged() = SaveResult.Failed("The account changed while preparing the PDF.")

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveViaMediaStore(
        context: Context,
        source: File,
        displayName: String,
        mimeType: String,
        allowPublish: () -> Boolean,
    ): SaveResult {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            // IS_PENDING hides the entry from other apps until the bytes are all there, so
            // a file manager can never show a half-written PDF.
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return SaveResult.NeedsShareFallback(source)

        var published = false
        try {
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { it.copyTo(out) }
            } ?: return SaveResult.NeedsShareFallback(source)

            if (!allowPublish()) return accountChanged()
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            if (resolver.update(uri, values, null, null) == 0) {
                return SaveResult.NeedsShareFallback(source)
            }
            published = true
        } finally {
            if (!published) runCatching { resolver.delete(uri, null, null) }
        }

        return SaveResult.Saved(uri, actualDisplayName(context, uri) ?: displayName)
    }

    /**
     * What MediaStore actually named the file.
     *
     * It de-duplicates on its own, so a second export of the same chart becomes
     * "name (1).pdf". Echoing back the name we asked for would send the user hunting
     * through their file manager for a file that is not there.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun actualDisplayName(context: Context, uri: Uri): String? = try {
        context.contentResolver
            .query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    } catch (e: Exception) {
        null
    }

    private fun saveToPublicDirectory(
        context: Context,
        source: File,
        displayName: String,
        allowPublish: () -> Boolean,
    ): SaveResult {
        // Checked rather than assumed. Without the grant the directory is not merely
        // unwritable, it is absent from this process's storage mount, so exists() and
        // mkdirs() both report false and the real cause never surfaces.
        if (needsLegacyStoragePermission(context)) {
            return SaveResult.NeedsShareFallback(source)
        }

        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!downloads.exists() && !downloads.mkdirs()) {
            return SaveResult.NeedsShareFallback(source)
        }

        val pending = File.createTempFile(".orbitara-", ".pending", downloads)
        try {
            source.copyTo(pending, overwrite = true)
            return synchronized(this) {
                if (!allowPublish()) return@synchronized accountChanged()
                val target = uniqueFile(downloads, displayName)
                if (pending.renameTo(target)) SaveResult.Saved(Uri.fromFile(target), target.name)
                else SaveResult.NeedsShareFallback(source)
            }
        } finally {
            pending.delete()
        }
    }

    /** "chart.pdf" -> "chart (1).pdf" when taken, matching what a browser download does. */
    private fun uniqueFile(dir: File, displayName: String): File {
        val base = displayName.substringBeforeLast('.', displayName)
        val extension = displayName.substringAfterLast('.', "").let { if (it.isBlank()) "" else ".$it" }
        var candidate = File(dir, displayName)
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index)$extension")
            index++
        }
        return candidate
    }

    /**
     * Opens the saved file in whatever app handles its type.
     *
     * @return false when the device has nothing that can open it — the caller should say
     *   so rather than leaving a tapped button looking broken.
     */
    fun open(context: Context, uri: Uri, mimeType: String = "application/pdf"): Boolean {
        // A file:// Uri would trip StrictMode's FileUriExposedException on API 24+, so the
        // pre-Q save path's Uri is re-issued through the provider before it leaves the app.
        val shareable = if (uri.scheme == "file") {
            val path = uri.path ?: return false
            providerUri(context, File(path)) ?: return false
        } else {
            uri
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(shareable, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Share sheet fallback for when Downloads is not writable. */
    fun share(context: Context, file: File, mimeType: String = "application/pdf", title: String): Boolean {
        val uri = providerUri(context, file) ?: return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, title))
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun providerUri(context: Context, file: File): Uri? {
        val authority = "${context.packageName}.fileprovider"
        try {
            return FileProvider.getUriForFile(context, authority, file)
        } catch (e: IllegalArgumentException) {
            // The file sits outside every path declared in res/xml/file_paths.xml. Logged as the
            // configuration bug it is, then recovered: the report PDFs were staged in
            // cacheDir/reports, which no declared path covers, so every share of a compatibility
            // or Your 2027 report failed here and the caller's share sheet never appeared.
            android.util.Log.e("DownloadSaver", "No FileProvider path covers ${file.absolutePath}", e)
        }
        // Copy into the cache folders the provider is known to expose (the chart prints and the
        // shared images), and offer that copy instead.
        for (dirName in listOf("prints", "images")) {
            try {
                val dir = File(context.cacheDir, dirName).apply { mkdirs() }
                val copy = File(dir, file.name)
                if (copy.canonicalPath != file.canonicalPath) file.copyTo(copy, overwrite = true)
                return FileProvider.getUriForFile(context, authority, copy)
            } catch (e: Exception) {
                android.util.Log.w("DownloadSaver", "FileProvider fallback via $dirName failed", e)
            }
        }
        return null
    }
}
