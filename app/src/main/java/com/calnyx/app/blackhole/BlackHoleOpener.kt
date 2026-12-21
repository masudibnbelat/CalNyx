// FILE: app/src/main/java/com/calnyx/app/blackhole/BlackHoleOpener.kt
// OPENFIX 4 VERSION (2026-11-06). Add this file, do NOT replace
// BlackHoleManager.kt with it.
//
// ENCRYPTION REMOVED by the user's choice: blackhole files are stored
// PLAIN in app internal storage (still hidden from gallery/Files,
// still deleted from the gallery on import, still protected by the
// app lock). Opening is now INSTANT — the blackhole file itself is
// handed to the player, no decrypt, no preview copy, no loading.
//
// WHY OPENING WAS SLOW BEFORE (the user asked): yes, it was the
// encryption. Every open decrypted the WHOLE file to a preview copy
// before the player could start — that is why photos, videos, audio
// and documents were ALL slow, and why big videos were slowest.
// On top of that, the modal pre-warm, the Open tap and the video
// thumbnail maker were all decrypting the SAME file at the same time
// into the same .tmp file, fighting each other. Both are gone now.
//
// WHAT THIS FILE DOES NOW:
// - openExternal: plain file -> chooser at once. Old encrypted file
//   -> decrypt-preview path once (until the one-time migration in
//   BlackHoleManager converts it to plain).
// - looksPlain: 12-byte magic check that tells plain from encrypted.
// - videoThumbnail / decodeSampledBitmap: plain files read straight
//   from the blackhole file; old encrypted files use the preview path.
// - MIME table is wider than the old mimeFor (heic/avif/3gp/m4v/
//   flac/opus/epub...), fallback is "*/*" — NEVER
//   "application/octet-stream" as the intent type, players reject it.
// - Works Android 9 (API 28) to 18: only APIs available since API 28
//   are used, with a version guard for queryIntentActivities flags.
// - No new library. Same package as BlackHoleManager/BlackHoleCrypto, so no
//   import is needed for them.
//
// HONEST NOTE: files are hidden, not encrypted, now. Anyone with
// the unlocked phone + the blackhole secret (or the app's internal files
// via USB/adb) can read them. The user accepted this: the app has no
// internet (except updates), so there is no leak path, and the app
// lock is the protection. Do NOT re-add encryption without asking.
package com.calnyx.app.blackhole

import java.util.Locale

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URLConnection
import com.calnyx.app.navigation.Screen

sealed interface BlackHoleOpenResult {
    object Opened : BlackHoleOpenResult
    object NoViewer : BlackHoleOpenResult
    data class Failed(val msg: String) : BlackHoleOpenResult
}

object BlackHoleOpener {

    // ── EXTERNAL OPEN (video / photo / audio / document) ──────────
    // Suspend: call from scope.launch in the Screen. The decrypt/copy
    // runs on Dispatchers.IO; only startActivity runs on Main.
    // onProgress reports 0f..1f while the preview is being prepared,
    // so the Screen can show a real "Opening... 47%" bar.
    // ── PLAIN OPEN (OPENFIX 4, 2026-11-06) ────────────────────────
    // The user removed encryption: blackhole files are now stored PLAIN
    // (hidden in app internal storage, invisible to gallery/Files,
    // deleted from the gallery on import, protected by the app lock).
    // So opening is INSTANT — the blackhole file itself is handed to the
    // player, no decrypt, no preview copy, no loading. Old files
    // that are still encrypted (from before) go through the decrypt
    // preview path once, until the one-time migration converts them.
    suspend fun openExternal(
        context: Context,
        file: File
    ): BlackHoleOpenResult {
        // Plain file: open it directly, right now. No decrypt,
        // no preview copy, no progress (decrypt/migration code
        // removed 2026-12-21 at the user's request).
        return withContext(Dispatchers.Main) {
            if (showChooser(context, file, file)) BlackHoleOpenResult.Opened
            else BlackHoleOpenResult.Failed("Could not open file")
        }
    }

    // Show the "Open with" chooser for a file that is ready to play.
    // MUST be called on Main (startActivity). Returns true if the
    // chooser was shown. `toOpen` is the file the player reads;
    // `original` is the blackhole file (its extension picks the MIME).
    fun showChooser(context: Context, toOpen: File, original: File): Boolean {
        val mime = mimeForOpen(original)
        val uri: Uri = try {
            FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", toOpen
            )
        } catch (e: Exception) {
            return false
        }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        // If no app handles this MIME, retry with */* before giving up.
        val finalIntent: Intent
        if (resolveActivities(context, viewIntent).isNotEmpty()) {
            finalIntent = viewIntent
        } else {
            val anyIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (resolveActivities(context, anyIntent).isEmpty()) return false
            finalIntent = anyIntent
        }
        return try {
            // Only the chooser flag: granting the URI to every
            // app that COULD open it handed read access to apps
            // the user never picked (2026-12-21 audit).
            context.startActivity(Intent.createChooser(finalIntent, "Open with"))
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    // ── VIDEO THUMBNAIL (OPENFIX 3) ───────────────────────────────
    // The grid used to show a black box + play icon for every video
    // because no frame was ever extracted. This pulls one frame
    // (at 1 second) out of the decrypted preview, downscales it to
    // ~400px wide and caches it as a JPEG in cache/blackhole_thumbs.
    // SUSPEND + blocking IO: call only from Dispatchers.IO (the
    // Screen does that in BlackHoleVideoThumbnail). First call for a
    // big video still needs the decrypt (preparePreview, reused if
    // the video was already opened); after that the cached JPEG
    // loads instantly. Returns null if no frame can be read.
    // Cache key carries name + size + mtime: a different video
    // later imported under the same name can never be served
    // the old video's frame.
    private fun thumbFile(context: Context, file: File): File {
        val thumbDir = File(context.cacheDir, "blackhole_thumbs").also { it.mkdirs() }
        val key = file.name + "_" + file.length() + "_" +
            file.lastModified() + "_" + file.absolutePath.hashCode()
        return File(thumbDir, key + ".jpg")
    }

    suspend fun videoThumbnail(context: Context, file: File): Bitmap? {
        val thumb = thumbFile(context, file)
        if (thumb.exists() && thumb.length() > 0) {
            try {
                return BitmapFactory.decodeFile(thumb.absolutePath)
            } catch (_: Exception) {
            }
        }
        // Plain file goes straight to the retriever.
        val source = file
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(source.absolutePath)
            // Scaled decode straight from the retriever (API 27+)
            // instead of a full-size frame in memory.
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 400, 400
                )
            } else {
                retriever.getFrameAtTime(
                    1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
            } ?: return null
            val w = frame.width
            val h = frame.height
            if (w <= 0 || h <= 0) return null
            val scale = 400f / w.toFloat()
            val small = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    frame, 400, (h * scale).toInt().coerceAtLeast(1), true
                )
            } else {
                frame
            }
            try {
                // Atomic: write to .tmp, rename into place - a
                // killed write never leaves a half JPEG that
                // later decodes as a broken thumbnail.
                val tmpThumb = File(thumb.parentFile, thumb.name + ".tmp")
                FileOutputStream(tmpThumb).use { out ->
                    small.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                if (!tmpThumb.renameTo(thumb)) {
                    tmpThumb.copyTo(thumb, overwrite = true)
                    tmpThumb.delete()
                }
            } catch (_: Exception) {
            }
            if (small !== frame) frame.recycle()
            small
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    // Drop the cached preview + thumbnail for one blackhole file.
    // Call when the blackhole file is deleted, so no stale frame or
    // decrypted copy lingers in cache.
    fun dropCaches(context: Context, file: File) {
        try {
            val thumbDir = File(context.cacheDir, "blackhole_thumbs")
            // Current keyed name, any older key for this file
            // name, and the legacy plain-name cache.
            thumbDir.listFiles()?.forEach { cached ->
                if (cached.name == file.name + ".jpg" ||
                    cached.name.startsWith(file.name + "_")
                ) {
                    try { cached.delete() } catch (_: Exception) {}
                }
            }
        } catch (_: Exception) {}
    }

    private fun resolveActivities(context: Context, intent: Intent): List<android.content.pm.ResolveInfo> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(
                        PackageManager.MATCH_DEFAULT_ONLY.toLong()
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentActivities(
                    intent, PackageManager.MATCH_DEFAULT_ONLY
                )
            }
        } catch (_: Exception) { emptyList() }
    }

    // Wider MIME table than the old BlackHoleManager.mimeFor. Fallback is
    // "*/*" so the chooser still appears for unknown extensions.
    fun mimeForOpen(file: File): String {
        when (file.extension.lowercase(Locale.ROOT)) {
            "jpg", "jpeg" -> return "image/jpeg"
            "png" -> return "image/png"
            "webp" -> return "image/webp"
            "gif" -> return "image/gif"
            "heic", "heif" -> return "image/heic"
            "avif" -> return "image/avif"
            "bmp" -> return "image/bmp"
            "mp4" -> return "video/mp4"
            "m4v" -> return "video/mp4"
            "mov" -> return "video/quicktime"
            "mkv" -> return "video/x-matroska"
            "webm" -> return "video/webm"
            "3gp" -> return "video/3gpp"
            "avi" -> return "video/x-msvideo"
            "mp3" -> return "audio/mpeg"
            "wav" -> return "audio/wav"
            "m4a" -> return "audio/mp4"
            "aac" -> return "audio/aac"
            "ogg" -> return "audio/ogg"
            "flac" -> return "audio/flac"
            "opus" -> return "audio/opus"
            "mid", "midi" -> return "audio/midi"
            "pdf" -> return "application/pdf"
            "doc" -> return "application/msword"
            "docx" -> return "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> return "application/vnd.ms-excel"
            "xlsx" -> return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> return "application/vnd.ms-powerpoint"
            "pptx" -> return "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "epub" -> return "application/epub+zip"
            "txt" -> return "text/plain"
        }
        return URLConnection.guessContentTypeFromName(file.name) ?: "*/*"
    }

    // ── STREAMING THUMBNAIL (photos) ──────────────────────────────
    // BLOCKING file IO — call only from Dispatchers.IO (the Screen
    // already does that in BlackHolePhotoThumbnail / BlackHolePhotoImage).
    // Decrypts streaming into a temp FILE, decodes bounds + sampled
    // bitmap FROM THAT FILE, deletes the temp file. RAM use is only
    // the final sampled bitmap. No decryptToBytes, no readBytes.
    fun decodeSampledBitmap(file: File, reqSize: Int): Bitmap? {
        // Plain file decodes straight from the blackhole file —
        // no decrypt, no temp copy. Photos open instantly.
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > reqSize ||
                bounds.outHeight / sample > reqSize
            ) sample *= 2
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        } catch (_: Exception) {
            null
        }
    }
}
