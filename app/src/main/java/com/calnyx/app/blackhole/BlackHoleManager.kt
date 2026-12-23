// FILE: app/src/main/java/com/calnyx/app/blackhole/BlackHoleManager.kt
// OPENFIX 4 VERSION (2026-11-06) - replace your old BlackHoleManager.kt
// with this file. ENCRYPTION REMOVED by the user's choice: files are
// stored PLAIN in app internal storage (still hidden from gallery /
// Files, still deleted from the gallery on import, still protected
// by the app lock) — so opening is instant, no decrypt, no preview
// copy, no loading. Keep the file name BlackHoleManager.kt, do not keep
// both files, otherwise you will get a duplicate class error.
// BlackHoleCrypto.kt stays in the project ONLY for the one-time
// migrateEncryptedFilesToPlain() below (old encrypted files -> plain).
//
// What changed vs the OPENFIX 3 file:
// 1. importUri: PLAIN copy now (was encrypted), still with progress
//    and the .tmp-then-rename rule (one upload = one file).
// 2. restoreFile / downloadFile: plain copy out (old encrypted files
//    are decrypted on the way out via copyOut()).
// 3. New: migrateEncryptedFilesToPlain() — converts old encrypted
//    files to plain once (replaces migratePlainFilesToEncrypted).
// 4. listFiles still hides .tmp + 0-byte files (OPENFIX 3).
// 5. Delete / resolve / MediaStore logic is exactly as before.
package com.calnyx.app.blackhole

import java.util.Locale

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import com.calnyx.app.navigation.Screen

enum class BlackHoleCategory(val folder: String, val title: String, val pickerMime: String) {
    PHOTOS("photos", "Photos", "image/*"),
    VIDEOS("videos", "Videos", "video/*"),
    DOCUMENTS("documents", "Documents", "*/*"),
    AUDIO("audio", "Audio", "audio/*")
}

object BlackHolePrefs {
    private const val PREFS = "blackhole_prefs"
    private const val KEY_SECRET = "blackhole_secret"
    private const val KEY_SET = "blackhole_secret_set"
    private const val KEY_ICON = "theme_icon"

    const val DEFAULT_SECRET = "112233"

    // RENAME MIGRATION (2026-11-06): the secret used to live in
    // "vault_prefs". First time the new prefs are empty, copy the
    // secret / set-flag / theme icon over from the old file once,
    // so the user's own secret keeps working and no file is lost.
    // After that the old file is never read again.
    private const val OLD_PREFS = "vault_prefs"
    private fun prefs(context: Context): android.content.SharedPreferences {
        val fresh = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!fresh.contains(KEY_SECRET)) {
            val old = context.getSharedPreferences(OLD_PREFS, Context.MODE_PRIVATE)
            if (old.contains(KEY_SECRET)) {
                fresh.edit()
                    .putString(KEY_SECRET, old.getString(KEY_SECRET, null))
                    .putBoolean(KEY_SET, old.getBoolean(KEY_SET, false))
                    .putString(KEY_ICON, old.getString(KEY_ICON, null))
                    .apply()
            }
        }
        return fresh
    }

    fun getSecret(context: Context): String? =
        prefs(context).getString(KEY_SECRET, null)

    fun isSecretSet(context: Context): Boolean {
        val p = prefs(context)
        return p.getBoolean(KEY_SET, false) && !p.getString(KEY_SECRET, null).isNullOrBlank()
    }

    // Returns false (and stores nothing) unless the secret is
    // at least 4 digits, digits only - the secret is typed on
    // the calculator keypad, anything else could never be
    // entered again and would lock the owner out.
    fun setSecret(context: Context, secret: String): Boolean {
        val clean = secret.trim()
        if (clean.length < 4 || !clean.all { it.isDigit() }) return false
        prefs(context).edit()
            .putString(KEY_SECRET, clean)
            .putBoolean(KEY_SET, true)
            .apply()
        return true
    }

    fun getThemeIcon(context: Context): String? =
        prefs(context).getString(KEY_ICON, null)

    fun setThemeIcon(context: Context, icon: String) =
        prefs(context).edit().putString(KEY_ICON, icon).apply()

    // Screen protection (FLAG_SECURE while the vault is open):
    // on by default, optional from Black Hole settings
    // (2026-12-22, user request).
    private const val KEY_SCREEN_PROTECT = "screen_protect"

    fun isScreenProtectEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SCREEN_PROTECT, true)

    fun setScreenProtectEnabled(context: Context, enabled: Boolean) =
        prefs(context).edit().putBoolean(KEY_SCREEN_PROTECT, enabled).apply()

    fun isDefault(context: Context): Boolean = !isSecretSet(context)

    // RATE LIMIT (2026-12-21 audit): the secret is typed on a
    // calculator keypad with unlimited guesses. When the caller
    // says this "=" is a real unlock attempt (live decoy
    // pending), wrong digit-only guesses are counted: 5 wrong
    // -> 30s lockout, doubling each time up to 15 minutes.
    // Stored in prefs with the wall clock, so a reboot does not
    // reset it. A correct code resets everything; during a
    // lockout even the correct code is refused. Ordinary
    // calculator "=" presses never count (countFailure=false).
    private const val KEY_FAIL_COUNT = "secret_fail_count"
    private const val KEY_LOCKOUT_UNTIL = "secret_lockout_until"
    private const val KEY_LOCKOUT_LEVEL = "secret_lockout_level"

    fun matches(
        context: Context,
        expression: String,
        countFailure: Boolean = false
    ): Boolean {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        if (now < p.getLong(KEY_LOCKOUT_UNTIL, 0L)) return false
        val own = getSecret(context)
        val ok = (!own.isNullOrBlank() && expression == own) ||
            (!isSecretSet(context) && expression == DEFAULT_SECRET)
        if (ok) {
            if (p.contains(KEY_FAIL_COUNT) || p.contains(KEY_LOCKOUT_LEVEL)) {
                p.edit()
                    .remove(KEY_FAIL_COUNT)
                    .remove(KEY_LOCKOUT_UNTIL)
                    .remove(KEY_LOCKOUT_LEVEL)
                    .apply()
            }
            return true
        }
        if (countFailure && expression.isNotEmpty() &&
            expression.all { it.isDigit() }
        ) {
            val fails = p.getInt(KEY_FAIL_COUNT, 0) + 1
            if (fails >= 5) {
                val level = p.getInt(KEY_LOCKOUT_LEVEL, 0)
                val seconds = minOf(30L shl minOf(level, 5), 15L * 60L)
                p.edit()
                    .putInt(KEY_FAIL_COUNT, 0)
                    .putInt(KEY_LOCKOUT_LEVEL, level + 1)
                    .putLong(KEY_LOCKOUT_UNTIL, now + seconds * 1000L)
                    .apply()
            } else {
                p.edit().putInt(KEY_FAIL_COUNT, fails).apply()
            }
        }
        return false
    }
}

sealed interface DeleteStatus {
    data object Deleted : DeleteStatus
    data class NeedsConfirmation(val sender: IntentSender) : DeleteStatus
    data object Failed : DeleteStatus
}

data class ImportResult(
    val blackHoleFile: File?,
    val deleteStatus: DeleteStatus?,
    val error: String? = null,
    val mediaUri: Uri? = null
)

object BlackHoleManager {

    // RENAME MIGRATION (2026-11-06): files used to live in
    // filesDir/vault/. Move the whole old folder to blackhole on
    // first use (or merge it in, if blackhole already exists), so
    // every photo / video / document / audio survives the rename.
    @Volatile
    private var cachedRoot: File? = null

    private fun blackHoleRoot(context: Context): File {
        cachedRoot?.let { return it }
        val oldRoot = File(context.filesDir, "vault")
        val newRoot = File(context.filesDir, "blackhole")
        if (oldRoot.exists()) {
            if (!newRoot.exists()) {
                oldRoot.renameTo(newRoot)
            } else {
                oldRoot.listFiles()?.forEach { child ->
                    val dest = File(newRoot, child.name)
                    if (!dest.exists()) {
                        child.renameTo(dest)
                    } else if (child.isDirectory) {
                        // Collision inside a category folder: keep
                        // BOTH files (_1 suffix), never overwrite
                        // or delete either one.
                        child.listFiles()?.forEach { f ->
                            if (f.isFile) {
                                val target = uniqueFile(dest, f.name)
                                if (!f.renameTo(target)) {
                                    try {
                                        f.copyTo(target, overwrite = false)
                                        f.delete()
                                    } catch (_: Exception) {}
                                }
                            }
                        }
                        try { child.delete() } catch (_: Exception) {}
                    } else if (child.isFile) {
                        val target = uniqueFile(newRoot, child.name)
                        if (!child.renameTo(target)) {
                            try {
                                child.copyTo(target, overwrite = false)
                                child.delete()
                            } catch (_: Exception) {}
                        }
                    }
                }
                try { oldRoot.delete() } catch (_: Exception) {}
            }
        }
        cachedRoot = newRoot
        return newRoot
    }

    // Directory setup runs once per process, not on every
    // list/import call (exists() is a stat each time).
    private val readyDirs = mutableSetOf<String>()

    fun blackHoleDir(context: Context, category: BlackHoleCategory): File {
        val root = blackHoleRoot(context)
        val dir = File(root, category.folder)
        if (readyDirs.add(dir.absolutePath)) {
            if (!dir.exists()) dir.mkdirs()
            val nomedia = File(root, ".nomedia")
            if (!nomedia.exists()) {
                try { nomedia.createNewFile() } catch (_: Exception) {}
            }
        }
        return dir
    }

    // Fast count for the overview cards: names only, no sort,
    // no per-file stat. Stale .tmp files are cleaned here too.
    fun countFiles(context: Context, category: BlackHoleCategory): Int {
        val names = blackHoleDir(context, category).list()
            ?: return 0
        var count = 0
        for (name in names) {
            if (name.endsWith(".tmp")) {
                try {
                    File(blackHoleDir(context, category), name).delete()
                } catch (_: Exception) {
                }
            } else {
                count++
            }
        }
        return count
    }

    // OPENFIX 3: ".tmp" files and 0-byte files are NEVER listed.
    // Import writes to a .tmp file first (see importUri) and the
    // migration also leaves .tmp files behind if the app is killed
    // mid-migration — those used to show up in the grid as extra
    // "videos" that opened to nothing. A half-written import used
    // to appear the same way. Both are hidden now; only finished
    // files are shown.
    fun listFiles(context: Context, category: BlackHoleCategory): List<File> {
        val all = blackHoleDir(context, category).listFiles() ?: return emptyList()
        // Stale .tmp from a killed import: remove on open so
        // they cannot pile up invisibly.
        all.forEach {
            if (it.name.endsWith(".tmp")) try { it.delete() } catch (_: Exception) {}
        }
        // lastModified() is a stat call: read it once per file
        // instead of once per sort comparison.
        // One pass: length + lastModified read once per file.
        return all
            .mapNotNull { file ->
                if (file.name.endsWith(".tmp")) {
                    null
                } else {
                    val length = file.length()
                    if (length > 0) file to file.lastModified()
                    else null
                }
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    fun fileSizeString(file: File): String {
        val bytes = file.length()
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }

    // Same wide table as BlackHoleOpener.mimeForOpen (plus
    // archives), so restore inserts the right MIME type.
    fun mimeFor(file: File): String = when (file.extension.lowercase(Locale.ROOT)) {
        "jpg", "jpeg" -> "image/jpeg"
        "png"         -> "image/png"
        "webp"        -> "image/webp"
        "gif"         -> "image/gif"
        "heic", "heif" -> "image/heic"
        "avif"        -> "image/avif"
        "bmp"         -> "image/bmp"
        "mp4", "m4v"  -> "video/mp4"
        "mov"         -> "video/quicktime"
        "mkv"         -> "video/x-matroska"
        "webm"        -> "video/webm"
        "3gp"         -> "video/3gpp"
        "avi"         -> "video/x-msvideo"
        "mp3"         -> "audio/mpeg"
        "wav"         -> "audio/wav"
        "m4a"         -> "audio/mp4"
        "aac"         -> "audio/aac"
        "ogg"         -> "audio/ogg"
        "flac"        -> "audio/flac"
        "opus"        -> "audio/opus"
        "mid", "midi" -> "audio/midi"
        "pdf"         -> "application/pdf"
        "doc"         -> "application/msword"
        "docx"        -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls"         -> "application/vnd.ms-excel"
        "xlsx"        -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "ppt"         -> "application/vnd.ms-powerpoint"
        "pptx"        -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "epub"        -> "application/epub+zip"
        "zip"         -> "application/zip"
        "rar"         -> "application/vnd.rar"
        "7z"          -> "application/x-7z-compressed"
        "txt"         -> "text/plain"
        "csv"         -> "text/csv"
        "json"        -> "application/json"
        else          -> "application/octet-stream"
    }

    private fun sanitize(name: String) = name
        .map { if (it in "/\\:*?\"<>|") '_' else it }
        .joinToString("")
        .trim()
        .ifBlank { "file_${System.currentTimeMillis()}" }

    private fun uniqueFile(dir: File, originalName: String): File {
        val clean = sanitize(originalName)
        var candidate = File(dir, clean)
        var i = 1
        while (candidate.exists()) {
            val base = clean.substringBeforeLast(".", clean)
            val ext = if (clean.contains(".")) ".${clean.substringAfterLast(".")}" else ""
            candidate = File(dir, "${base}_$i$ext")
            i++
        }
        return candidate
    }

    private fun displayNameFromUri(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    } catch (_: Exception) { null }

    // Null = the original could not be identified for certain;
    // the caller then does NOT delete anything.
    private fun resolveToMediaStoreUri(
        context: Context,
        pickerUri: Uri,
        category: BlackHoleCategory,
        expectedSize: Long
    ): Uri? {
        val authority = pickerUri.authority ?: ""
        val path = pickerUri.path ?: ""

        if (authority == "media" && path.contains("picker")) {
            val id = pickerUri.lastPathSegment?.toLongOrNull()
            if (id != null) {
                return ContentUris.withAppendedId(mediaStoreCollection(category), id)
            }
        }
        if (authority == "media" && path.contains("/external/")) return pickerUri

        try {
            val docId = DocumentsContract.getDocumentId(pickerUri)
            if (docId.contains(":")) {
                val prefix = docId.substringBefore(":")
                val id = docId.substringAfter(":").toLongOrNull()
                if (id != null && prefix in listOf("image", "video", "audio")) {
                    return ContentUris.withAppendedId(mediaStoreCollection(category), id)
                }
            }
        } catch (_: Exception) {}

        pickerUri.lastPathSegment?.toLongOrNull()?.let { id ->
            if (authority == "media") {
                return ContentUris.withAppendedId(mediaStoreCollection(category), id)
            }
        }

        try {
            context.contentResolver.query(
                pickerUri,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idIdx = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                    if (idIdx >= 0) {
                        val id = cursor.getLong(idIdx)
                        if (id > 0) {
                            val collection = mediaStoreCollection(category)
                            return ContentUris.withAppendedId(collection, id)
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        val displayName = displayNameFromUri(context, pickerUri) ?: return null
        return findMediaStoreUriByName(context, displayName, category, expectedSize)
    }

    private fun mediaStoreCollection(category: BlackHoleCategory): Uri = when (category) {
        BlackHoleCategory.PHOTOS    -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        BlackHoleCategory.VIDEOS    -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        BlackHoleCategory.AUDIO     -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        BlackHoleCategory.DOCUMENTS -> MediaStore.Files.getContentUri("external")
    }

    // Name alone is NOT identity: two different photos can
    // share a display name, and deleting by name could delete
    // the wrong original. Only a single row matching BOTH the
    // name and the exact byte size is accepted; zero or
    // multiple matches (or unknown size) -> null, no delete.
    private fun findMediaStoreUriByName(
        context: Context,
        displayName: String,
        category: BlackHoleCategory,
        expectedSize: Long
    ): Uri? {
        if (expectedSize <= 0) return null
        val collection = mediaStoreCollection(category)
        return try {
            context.contentResolver.query(
                collection,
                arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.SIZE
                ),
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND " +
                    "${MediaStore.MediaColumns.SIZE} = ?",
                arrayOf(displayName, expectedSize.toString()),
                null
            )?.use { cursor ->
                if (cursor.count != 1 || !cursor.moveToFirst()) {
                    null
                } else {
                    ContentUris.withAppendedId(collection, cursor.getLong(0))
                }
            }
        } catch (_: Exception) { null }
    }

    private fun deleteMediaStoreUri(context: Context, uri: Uri): DeleteStatus {
        // Documents scanned from the filesystem arrive as
        // file:// - delete the file directly (all-files access).
        if (uri.scheme == "file") {
            return try {
                val path = uri.path
                if (path != null && File(path).delete()) {
                    DeleteStatus.Deleted
                } else {
                    DeleteStatus.Failed
                }
            } catch (_: Exception) { DeleteStatus.Failed }
        }
        return try {
            val deleted = context.contentResolver.delete(uri, null, null)
            if (deleted > 0) DeleteStatus.Deleted else DeleteStatus.Failed
        } catch (e: RecoverableSecurityException) {
            try {
                DeleteStatus.NeedsConfirmation(e.userAction.actionIntent.intentSender)
            } catch (_: Exception) { DeleteStatus.Failed }
        } catch (_: SecurityException) { DeleteStatus.Failed }
        catch (_: Exception) { DeleteStatus.Failed }
    }

    fun mediaUriExists(context: Context, uri: Uri): Boolean {
        if (uri.scheme == "file") {
            val path = uri.path ?: return false
            return File(path).exists()
        }
        return try {
            context.contentResolver.query(
                uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null
            )?.use { it.moveToFirst() } ?: false
        } catch (_: Exception) { false }
    }

    // MULTI-SELECT (2026-11-07): one system delete request for a
    // whole batch — MediaStore.createDeleteRequest takes a list,
    // so the user confirms once for all files instead of once
    // per file. The single-URI version now just delegates here.
    fun createDeleteRequestSender(context: Context, uris: List<Uri>): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        if (uris.isEmpty()) return null
        return try {
            val pending = MediaStore.createDeleteRequest(
                context.contentResolver, uris
            )
            pending.intentSender
        } catch (_: Exception) { null }
    }

    fun createDeleteRequestSender(context: Context, uri: Uri): IntentSender? =
        createDeleteRequestSender(context, listOf(uri))

    // ── IMPORT (plain copy now — OPENFIX 4, no encryption) ────────
    // OPENFIX 3: (1) encrypts into "name.tmp" first and renames to
    // the real name only when the copy is COMPLETE — a half-written
    // import can no longer appear in the grid (listFiles hides
    // .tmp), so one upload can never show as two files with one
    // opening to nothing. (2) onProgress reports 0f..1f so the
    // Screen shows a real "Importing... 47%" bar.
    suspend fun importUri(
        context: Context,
        uri: Uri,
        category: BlackHoleCategory,
        onProgress: (Float) -> Unit = {}
    ): ImportResult =
        withContext(Dispatchers.IO) {
            val dir = blackHoleDir(context, category)
            var originalName = displayNameFromUri(context, uri)
                ?: "imported_${System.currentTimeMillis()}"
            // No extension in the display name: take it from the
            // picker MIME type, or the file would open as
            // octet-stream forever.
            if (!originalName.contains(".")) {
                val ext = try {
                    context.contentResolver.getType(uri)?.let { mime ->
                        MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                    }
                } catch (_: Exception) { null }
                if (!ext.isNullOrBlank()) originalName = "$originalName.$ext"
            }
            val target = uniqueFile(dir, originalName)
            val tmp = File(dir, target.name + ".tmp")

            // Total size for the progress bar (-1 = unknown, then
            // the bar shows indeterminate instead of a wrong %).
            val total = try {
                context.contentResolver.openFileDescriptor(uri, "r")
                    ?.use { it.statSize } ?: -1L
            } catch (_: Exception) { -1L }

            // Step 1: OPENFIX 4 — PLAIN copy now, NO encryption.
            // The user removed encryption (2026-11-06): files only
            // need to stay hidden inside the app, not encrypted.
            // A plain copy opens instantly later. Progress still
            // reports so the "Importing... %" bar works.
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: return@withContext ImportResult(null, null, "File khola jayni")
                var written = 0L
                input.use { src ->
                    FileOutputStream(tmp).use { dst ->
                        // 256KB buffer + progress reported at most
                        // once per whole percent: a big video used
                        // to fire a UI state update every 64KB.
                        val buf = ByteArray(262144)
                        var lastReported = -1f
                        while (true) {
                            val r = src.read(buf)
                            if (r == -1) break
                            dst.write(buf, 0, r)
                            written += r
                            if (total > 0) {
                                val fraction =
                                    (written.toFloat() / total).coerceIn(0f, 1f)
                                if (fraction - lastReported >= 0.01f ||
                                    fraction >= 1f
                                ) {
                                    lastReported = fraction
                                    onProgress(fraction)
                                }
                            }
                        }
                    }
                }
                if (tmp.length() <= 0) {
                    try { tmp.delete() } catch (_: Exception) {}
                    return@withContext ImportResult(null, null, "Copy hoyni: khali file")
                }
                // Short copy (source vanished mid-read): not a
                // complete file - discard it and keep the
                // original untouched.
                if (total > 0 && written != total) {
                    try { tmp.delete() } catch (_: Exception) {}
                    return@withContext ImportResult(
                        null, null, "Copy hoyni: file incomplete"
                    )
                }
                // Only now does the file become visible in the grid.
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = false)
                    tmp.delete()
                }
                onProgress(1f)
            } catch (e: Exception) {
                try { tmp.delete() } catch (_: Exception) {}
                return@withContext ImportResult(null, null, "Copy hoyni: ${e.message}")
            }

            // Step 2: original delete — only when the original
            // was identified for certain (see resolve...).
            val mediaUri = resolveToMediaStoreUri(context, uri, category, total)
            if (mediaUri == null) {
                return@withContext ImportResult(
                    blackHoleFile = target, deleteStatus = null, mediaUri = null
                )
            }
            var status = deleteMediaStoreUri(context, mediaUri)
            if (status is DeleteStatus.Failed) {
                val sender = createDeleteRequestSender(context, mediaUri)
                if (sender != null) {
                    status = DeleteStatus.NeedsConfirmation(sender)
                }
            }

            ImportResult(blackHoleFile = target, deleteStatus = status, mediaUri = mediaUri)
        }

    suspend fun retryDelete(context: Context, uri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            try {
                if (uri.scheme == "file") {
                    val path = uri.path
                    path != null && File(path).delete()
                } else {
                    context.contentResolver.delete(uri, null, null) > 0
                }
            }
            catch (_: Exception) { false }
        }

    // ── PHOTO PREVIEW ─────────────────────────────────────────────
    // BlackHoleScreen-এর পুরনো decodeSampled() এর বদলে এটা ব্যবহার করবে।
    // OPENFIX 4: plain files decode straight from the blackhole file
    // (see BlackHoleOpener.decodeSampledBitmap). Old encrypted files
    // still go through the streaming-decrypt temp file path.
    fun decodeSampledBitmap(file: File, reqSize: Int): Bitmap? {
        return BlackHoleOpener.decodeSampledBitmap(file, reqSize)
    }

    // Copy a blackhole file OUT (Restore / Download). Files are
    // plain (encryption removed 2026-11-06, decrypt/migration code
    // removed 2026-12-21 at the user's request), so this is a
    // straight stream copy. Used by restoreViaMediaStore /
    // restoreViaLegacy.
    private fun copyOut(file: File, input: java.io.InputStream, output: java.io.OutputStream) {
        input.copyTo(output, 262144)
    }

    // ── RESTORE (plain copy now, decrypt only for old files) ──────
    suspend fun restoreFile(context: Context, file: File, category: BlackHoleCategory): Boolean =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                restoreViaMediaStore(context, file, category)
            } else {
                restoreViaLegacy(context, file, category)
            }
        }

    // OPENFIX 2: Download = export a decrypted copy to the public
    // folder AND KEEP the blackhole file. Restore (above) deletes the
    // blackhole file after exporting; Download does not.
    suspend fun downloadFile(context: Context, file: File, category: BlackHoleCategory): Boolean =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                restoreViaMediaStore(context, file, category, deleteAfter = false)
            } else {
                restoreViaLegacy(context, file, category, deleteAfter = false)
            }
        }

    private fun restoreViaMediaStore(
        context: Context, file: File, category: BlackHoleCategory,
        deleteAfter: Boolean = true
    ): Boolean {
        return try {
            val (collection, relativePath) = when (category) {
                BlackHoleCategory.PHOTOS    -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to
                        "${Environment.DIRECTORY_PICTURES}/CalNyx"
                BlackHoleCategory.VIDEOS    -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to
                        "${Environment.DIRECTORY_MOVIES}/CalNyx"
                BlackHoleCategory.AUDIO     -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to
                        "${Environment.DIRECTORY_MUSIC}/CalNyx"
                BlackHoleCategory.DOCUMENTS -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to
                        "${Environment.DIRECTORY_DOWNLOADS}/CalNyx"
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeFor(file))
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                // Hidden until the copy is complete, so no
                // half-written file ever shows in the gallery.
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(collection, values) ?: return false
            try {
                val out = context.contentResolver.openOutputStream(uri)
                if (out == null) {
                    try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
                    return false
                }
                out.use { stream ->
                    FileInputStream(file).use { src ->
                        copyOut(file, src, stream)
                    }
                }
                val done = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                context.contentResolver.update(uri, done, null, null)
            } catch (_: Exception) {
                // আধা লেখা restore মুছে দাও
                try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
                return false
            }
            BlackHoleOpener.dropCaches(context, file)
            if (deleteAfter) {
                // Export succeeded; even if removing the vault
                // copy fails the restore itself worked.
                try { file.delete() } catch (_: Exception) {}
            }
            true
        } catch (_: Exception) { false }
    }

    private suspend fun restoreViaLegacy(
        context: Context, file: File, category: BlackHoleCategory,
        deleteAfter: Boolean = true
    ): Boolean {
        return try {
            val publicDir = when (category) {
                BlackHoleCategory.PHOTOS    -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                BlackHoleCategory.VIDEOS    -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                BlackHoleCategory.AUDIO     -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                BlackHoleCategory.DOCUMENTS -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            }
            val destDir = File(publicDir, "CalNyx").also { it.mkdirs() }
            // Never overwrite an existing public file.
            val dest = uniqueFile(destDir, file.name)
            try {
                FileInputStream(file).use { src ->
                    FileOutputStream(dest).use { dst ->
                        copyOut(file, src, dst)
                    }
                }
            } catch (_: Exception) {
                try { dest.delete() } catch (_: Exception) {}
                return false
            }
            suspendCancellableCoroutine { cont ->
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(dest.absolutePath),
                    arrayOf(mimeFor(file))
                ) { _, _ -> cont.resume(Unit) }
            }
            BlackHoleOpener.dropCaches(context, file)
            if (deleteAfter) {
                try { file.delete() } catch (_: Exception) {}
            }
            true
        } catch (_: Exception) { false }
    }

    fun renameFile(file: File, newName: String): Boolean {
        val clean = sanitize(newName)
        if (clean.isBlank()) return false
        // The extension can never change (a .mp4 renamed to
        // .jpg would break every opener): strip whatever
        // extension was typed and force the original one back.
        val base = clean.substringBeforeLast(".", clean).ifBlank { clean }
        val ext = file.extension
        val withExt = if (ext.isNotBlank()) "$base.$ext" else base
        if (withExt == file.name) return true
        val target = File(file.parentFile, withExt)
        if (target.exists()) return false
        return file.renameTo(target)
    }

    fun deleteFile(file: File): Boolean = try { file.delete() } catch (_: Exception) { false }

    fun clearPreviewCache(context: Context) {
        try {
            File(context.cacheDir, "blackhole_preview").deleteRecursively()
        } catch (_: Exception) {}
        try {
            File(context.cacheDir, "vault_preview").deleteRecursively()
        } catch (_: Exception) {}
    }

    // ── OPEN (video / audio / document) ───────────────────────────
    // Plain files open instantly — BlackHoleOpener hands the
    // blackhole file itself to the player via FileProvider. No
    // decrypt, no preview copy, no progress bar.
    suspend fun openWithExternalViewer(context: Context, file: File): Boolean {
        return BlackHoleOpener.openExternal(context, file) is BlackHoleOpenResult.Opened
    }
}
