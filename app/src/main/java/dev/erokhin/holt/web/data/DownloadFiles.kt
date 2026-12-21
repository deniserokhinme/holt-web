package dev.erokhin.holt.web.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import dev.erokhin.holt.web.state.DownloadNames
import java.io.File
import java.io.OutputStream

/** A finished download on the TV. [uri] is what other apps (and the installer) open. */
data class SavedFile(val uri: Uri, val name: String, val mime: String, val size: Long, val time: Long)

/**
 * Where downloads go. Android 10 and newer: the TV's shared Download folder (MediaStore, no
 * permission needed). Only the files Holt Web saved there are listed (with the photo permission
 * MediaStore would show other apps' pictures too). Android 8 and 9: Holt Web's own Download
 * folder, shared with other apps through a FileProvider (the shared folder would need the
 * storage permission there); a file being written is "name.holtpart" until it's complete.
 */
class DownloadFiles(private val context: Context) {
    /** A file being written: [out] takes the bytes, then [finish] or [discard]. */
    class Pending(val uri: Uri?, val name: String, val out: OutputStream, internal val part: File?)

    private val legacyDir: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }

    fun create(name: String, mime: String): Pending =
        if (Build.VERSION.SDK_INT >= 29) createShared(name, mime) else createLegacy(name)

    @RequiresApi(29)
    private fun createShared(name: String, mime: String): Pending {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("MediaStore refused $name")
        val out = resolver.openOutputStream(uri) ?: run {
            resolver.delete(uri, null, null)
            error("Can't write $name")
        }
        // MediaStore picks "name (1).ext" itself when the name is taken.
        val actual = resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: name
        return Pending(uri, actual, out, null)
    }

    /** A free name, claimed at once (createNewFile), so two downloads at the same time don't share it. */
    private fun createLegacy(name: String): Pending {
        val dir = legacyDir
        var n = 0
        while (true) {
            val candidate = if (n == 0) name else DownloadNames.numbered(name, n)
            n++
            if (File(dir, candidate).exists()) continue
            val part = File(dir, "$candidate$PART")
            if (part.createNewFile()) return Pending(null, candidate, part.outputStream(), part)
        }
    }

    /** The bytes are all there: the file shows up in the Download folder. */
    fun finish(p: Pending, mime: String, size: Long): SavedFile {
        p.out.close()
        val now = System.currentTimeMillis()
        if (p.part == null) {
            val values = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            context.contentResolver.update(p.uri!!, values, null, null)
            return SavedFile(p.uri, p.name, mime, size, now)
        }
        // Android 8 and 9: "name.part" → "name" (or the next free number, if one appeared meanwhile).
        val dir = p.part.parentFile ?: legacyDir
        var target = File(dir, p.name)
        var n = 1
        while (target.exists()) target = File(dir, DownloadNames.numbered(p.name, n++))
        if (!p.part.renameTo(target)) error("Can't rename ${p.part.name}")
        return SavedFile(uriFor(target), target.name, mime, size, now)
    }

    /** Failed or cancelled: nothing is left behind. */
    fun discard(p: Pending) {
        runCatching { p.out.close() }
        if (p.part != null) p.part.delete() else p.uri?.let { uri -> runCatching { context.contentResolver.delete(uri, null, null) } }
    }

    /**
     * Leftovers of downloads cut short by the app being closed (no download runs yet when this is
     * called): pending MediaStore rows and ".part" files.
     */
    fun cleanUp() {
        runCatching {
            if (Build.VERSION.SDK_INT >= 30) {
                val args = Bundle().apply {
                    putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.Downloads.IS_PENDING} = 1 AND ${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?")
                    putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(context.packageName))
                    putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
                }
                context.contentResolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, args)
            } else if (Build.VERSION.SDK_INT == 29) {
                @Suppress("DEPRECATION")
                context.contentResolver.delete(
                    MediaStore.setIncludePending(MediaStore.Downloads.EXTERNAL_CONTENT_URI),
                    "${MediaStore.Downloads.IS_PENDING} = 1 AND ${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?",
                    arrayOf(context.packageName),
                )
            } else {
                legacyDir.listFiles()?.filter { it.name.endsWith(PART) }?.forEach { it.delete() }
            }
        }
    }

    /** The finished downloads, newest first. */
    fun list(): List<SavedFile> = if (Build.VERSION.SDK_INT >= 29) listShared() else listLegacy()

    @RequiresApi(29)
    private fun listShared(): List<SavedFile> {
        val columns = arrayOf(
            MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME, MediaStore.Downloads.MIME_TYPE,
            MediaStore.Downloads.SIZE, MediaStore.Downloads.DATE_ADDED,
        )
        val result = mutableListOf<SavedFile>()
        context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI, columns,
            "${MediaStore.Downloads.IS_PENDING} = 0 AND ${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?",
            arrayOf(context.packageName),
            "${MediaStore.Downloads.DATE_ADDED} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0))
                result += SavedFile(uri, c.getString(1) ?: "", c.getString(2) ?: "", c.getLong(3), c.getLong(4) * 1000)
            }
        }
        return result
    }

    private fun listLegacy(): List<SavedFile> =
        (legacyDir.listFiles() ?: emptyArray())
            .filter { it.isFile && !it.name.endsWith(PART) }
            .sortedByDescending { it.lastModified() }
            .mapNotNull { f ->
                val type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase())
                runCatching { SavedFile(uriFor(f), f.name, DownloadNames.mimeType(type, f.name) { null }, f.length(), f.lastModified()) }.getOrNull()
            }

    fun delete(file: SavedFile): Boolean =
        if (file.uri.authority == authority) {
            File(legacyDir, file.uri.lastPathSegment ?: return false).delete()
        } else {
            runCatching { context.contentResolver.delete(file.uri, null, null) > 0 }.getOrDefault(false)
        }

    private val authority get() = "${context.packageName}.downloads"

    private fun uriFor(file: File): Uri = FileProvider.getUriForFile(context, authority, file)

    private companion object {
        /** Not ".part": a site may well send a file called that. */
        const val PART = ".holtpart"
    }
}
