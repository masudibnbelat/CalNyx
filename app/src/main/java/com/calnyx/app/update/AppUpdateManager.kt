// UPDATE FIX (2026-11-20) - REPLACE.
// The GitHub API check is unauthenticated, so GitHub allows only
// 60 requests/hour per IP. On mobile data the IP is shared, the
// quota runs out and the API answers 403 - the dialog then showed
// "GitHub returned 403" on phones that did nothing wrong.
// Fix (no token - a token baked into the APK can be extracted, and
// every user would share its quota): the API stays the first check
// (it returns the notes, the exact APK asset URL and its size), but
// when it fails at the HTTP/network level the check falls back to
// the GitHub web page https://github.com/.../releases/latest,
// which has no API quota. That page answers 302 to
// /releases/tag/<tag>; the tag is read from the Location header,
// compared with the installed version, and the download link is
// built directly (the release APK is always CalNyx-<tag>.apk,
// verified on v3.0.8). Notes are empty and size 0 on this path -
// the dialog already hides both in that case, and downloadApk
// falls back to contentLength for progress. The dialog now only
// shows an error when GitHub itself is unreachable.
// Public API UNCHANGED (currentVersion / checkForUpdate /
// downloadApk / installApk / compareVersions / UpdateInfo).
package com.calnyx.app.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// A newer release found on GitHub.
data class UpdateInfo(
    val version: String,
    val downloadUrl: String,
    val notes: String,
    val sizeBytes: Long
)

// GitHub-Releases based updater (same scheme as Tk Koi Gelo):
// check releases/latest -> compare with the installed version ->
// download the attached APK -> hand it to the system installer.
object AppUpdateManager {

    private const val RELEASES_URL =
        "https://api.github.com/repos/masudibnbelat/CalNyx/releases/latest"

    // GitHub web page for the latest release - no API quota.
    // Answers 302 to /releases/tag/<tag> when a release exists.
    private const val LATEST_PAGE_URL =
        "https://github.com/masudibnbelat/CalNyx/releases/latest"

    @Suppress("DEPRECATION")
    fun currentVersion(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
        } catch (e: Exception) {
            "0"
        }
    }

    // null = already up to date; failure = could not check.
    suspend fun checkForUpdate(context: Context): Result<UpdateInfo?> =
        withContext(Dispatchers.IO) {
            // 1) GitHub API first - full info (notes, exact asset URL,
            //    size). 2) If it fails at the HTTP/network level
            //    (403 rate limit on a shared mobile IP is the usual
            //    one), fall back to the GitHub web page. A definitive
            //    API answer (up to date, or a release with no APK) is
            //    returned as-is and never falls back.
            checkViaApi(context) ?: checkViaWeb(context)
        }

    // Returns null when the API could not be reached at the
    // HTTP/network level - the caller then tries the web fallback.
    // A non-null result is definitive: up to date, an update with
    // full info, or a real failure (e.g. release has no APK).
    private fun checkViaApi(context: Context): Result<UpdateInfo?>? {
        return try {
            val connection = URL(RELEASES_URL).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "CalNyx")
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val latest = json.optString("tag_name").trim()
                .removePrefix("v").removePrefix("V")
            if (latest.isEmpty()) {
                return Result.success(null)
            }
            if (compareVersions(latest, currentVersion(context)) <= 0) {
                return Result.success(null)
            }
            val assets = json.optJSONArray("assets")
            var apkAsset: JSONObject? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apkAsset = asset
                        break
                    }
                }
            }
            val asset = apkAsset ?: return Result.failure(
                Exception("No APK attached to the release")
            )
            Result.success(
                UpdateInfo(
                    version = latest,
                    downloadUrl = asset.optString("browser_download_url"),
                    notes = json.optString("body").trim(),
                    sizeBytes = asset.optLong("size")
                )
            )
        } catch (e: Exception) {
            null
        }
    }

    // Web fallback: no API quota. GET /releases/latest with
    // redirects off and read the tag from the Location header.
    private fun checkViaWeb(context: Context): Result<UpdateInfo?> {
        return try {
            val connection = URL(LATEST_PAGE_URL).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "CalNyx")
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            // 302 -> /releases/tag/<tag>. A 200 here means the repo
            // has no releases at all.
            val location = connection.getHeaderField("Location") ?: ""
            val tag = location.substringAfterLast("/releases/tag/", "")
                .substringBefore("?").substringBefore("#").trim()
            if (tag.isEmpty()) {
                return Result.failure(Exception("Could not check for updates"))
            }
            val latest = tag.removePrefix("v").removePrefix("V")
            if (compareVersions(latest, currentVersion(context)) <= 0) {
                return Result.success(null)
            }
            Result.success(
                UpdateInfo(
                    version = latest,
                    downloadUrl = "https://github.com/masudibnbelat/CalNyx/releases/download/$tag/CalNyx-$tag.apk",
                    notes = "",
                    sizeBytes = 0
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, "CalNyx-${info.version}.apk")
        // Download to a .part file first: a half-finished download
        // must never look like a ready-to-install APK.
        val partFile = File(dir, "CalNyx-${info.version}.apk.part")
        val connection = URL(info.downloadUrl).openConnection() as HttpURLConnection
        connection.setRequestProperty("User-Agent", "CalNyx")
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            throw java.io.IOException(
                "Download failed: HTTP ${connection.responseCode}"
            )
        }
        val total = if (info.sizeBytes > 0) {
            info.sizeBytes
        } else {
            connection.contentLength.toLong()
        }
        connection.inputStream.use { input ->
            partFile.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var downloaded = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    if (total > 0) {
                        onProgress((downloaded.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
        // A slow connection can end the stream early without an
        // exception - that truncated file is exactly what the
        // installer calls a parse problem. Refuse it here.
        if (total > 0 && partFile.length() != total) {
            val got = partFile.length()
            partFile.delete()
            throw java.io.IOException(
                "Download incomplete: $got of $total bytes"
            )
        }
        if (file.exists()) file.delete()
        partFile.renameTo(file)
        onProgress(1f)
        file
    }

    // The already-downloaded APK for this update, if a valid
    // complete copy is in the cache. An old corrupt or partial
    // file is deleted here, never handed to the installer
    // (that is the "problem parsing the package" error).
    fun downloadedApk(context: Context, info: UpdateInfo): File? {
        val file = File(
            File(context.cacheDir, "updates"),
            "CalNyx-${info.version}.apk"
        )
        if (!file.exists()) return null
        if (!isValidApk(context, file, info)) {
            file.delete()
            return null
        }
        return file
    }

    // A downloaded file is only an update if it really is a
    // complete CalNyx APK: right size (when GitHub told us),
    // ZIP magic, and Android itself can parse it as this app.
    fun isValidApk(context: Context, file: File, info: UpdateInfo): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        if (info.sizeBytes > 0 && file.length() != info.sizeBytes) {
            return false
        }
        try {
            file.inputStream().use { input ->
                if (input.read() != 'P'.code || input.read() != 'K'.code) {
                    return false
                }
            }
        } catch (_: Exception) {
            return false
        }
        val archive = try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(
                file.path,
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
            )
        } catch (_: Exception) {
            null
        }
        if (archive == null || archive.packageName != context.packageName) {
            return false
        }
        // SIGNATURE CHECK (2026-12-27): an APK signed with a
        // different key can never install over this app
        // (INSTALL_FAILED_UPDATE_INCOMPATIBLE). Reject it here
        // so the install modal is never shown for an update
        // Android will refuse.
        return try {
            val installed = context.packageManager.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
            )
            val archiveCerts = archive.signingInfo
                ?.apkContentsSigners
                ?.map { it.toByteArray().toList() }
                ?.toSet()
            val installedCerts = installed.signingInfo
                ?.apkContentsSigners
                ?.map { it.toByteArray().toList() }
                ?.toSet()
            archiveCerts != null && archiveCerts == installedCerts
        } catch (_: Exception) {
            false
        }
    }

    // AUTO UPDATE (2026-12-23): check in the background and
    // download the new APK right away, no tap needed. The
    // state is shared, so opening Check update while the
    // background download runs shows its live progress
    // instead of starting a second download. A cached
    // complete download is reused, never downloaded twice.
    sealed interface AutoUpdateState {
        object Idle : AutoUpdateState
        object Checking : AutoUpdateState
        data class Downloading(
            val info: UpdateInfo, val progress: Float
        ) : AutoUpdateState
        data class Ready(
            val info: UpdateInfo, val file: File
        ) : AutoUpdateState
        data class Failed(val message: String) : AutoUpdateState
    }

    private val _autoState =
        MutableStateFlow<AutoUpdateState>(AutoUpdateState.Idle)
    val autoState: StateFlow<AutoUpdateState> = _autoState
    private var autoJob: Job? = null
    private val autoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Launch-time background check + download. Safe to call
    // again: a running job or a ready download is kept.
    fun startBackgroundUpdate(context: Context) {
        if (autoJob?.isActive == true) return
        // Always re-check, even with a ready download: a newer
        // release may have come out since (the drawer showed
        // v3.5.9 while v3.6.2 was already latest, 2026-12-23).
        val appContext = context.applicationContext
        autoJob = autoScope.launch {
            val previous = _autoState.value
            if (previous !is AutoUpdateState.Ready) {
                _autoState.value = AutoUpdateState.Checking
            }
            val info = checkForUpdate(appContext).getOrNull()
            if (info == null) {
                // Up to date or check failed: keep a ready
                // download only if it is still newer than the
                // installed version, otherwise clear it.
                val keep = previous is AutoUpdateState.Ready &&
                    compareVersions(
                        previous.info.version,
                        currentVersion(appContext)
                    ) > 0
                _autoState.value = if (keep) {
                    previous
                } else {
                    AutoUpdateState.Idle
                }
                return@launch
            }
            if (previous is AutoUpdateState.Ready &&
                previous.info.version == info.version
            ) {
                _autoState.value = previous
                return@launch
            }
            downloadInBackground(appContext, info)
        }
    }

    // Download one known update in the background, publishing
    // progress to autoState for any open dialog to show.
    fun downloadInBackground(context: Context, info: UpdateInfo) {
        val current = _autoState.value
        if (current is AutoUpdateState.Downloading &&
            current.info.version == info.version
        ) {
            return
        }
        if (current is AutoUpdateState.Ready &&
            current.info.version == info.version
        ) {
            return
        }
        downloadedApk(context, info)?.let { file ->
            _autoState.value = AutoUpdateState.Ready(info, file)
            return
        }
        val appContext = context.applicationContext
        autoJob = autoScope.launch {
            // Two attempts: a corrupt/incomplete download is
            // deleted and fetched again, never installed.
            repeat(2) { attempt ->
                _autoState.value = AutoUpdateState.Downloading(info, 0f)
                try {
                    val file = downloadApk(appContext, info) { progress ->
                        _autoState.value =
                            AutoUpdateState.Downloading(info, progress)
                    }
                    if (isValidApk(appContext, file, info)) {
                        _autoState.value =
                            AutoUpdateState.Ready(info, file)
                        return@launch
                    }
                    file.delete()
                } catch (_: Exception) {
                }
                if (attempt == 1) {
                    _autoState.value = AutoUpdateState.Failed(
                        "Downloaded update cannot install over " +
                            "this app (incomplete file or " +
                            "signature mismatch)."
                    )
                }
            }
        }
    }

    // "Later" on the auto install prompt: do not pop the modal
    // again for that same version (a newer one still prompts,
    // and the manual check always works).
    fun isAutoPromptDismissed(context: Context, version: String): Boolean =
        context.getSharedPreferences("update_prefs", Context.MODE_PRIVATE)
            .getString("dismissed_version", null) == version

    fun dismissAutoPrompt(context: Context, version: String) {
        context.getSharedPreferences("update_prefs", Context.MODE_PRIVATE)
            .edit().putString("dismissed_version", version).apply()
    }

    fun installApk(context: Context, file: File) {
        // Android 8+: the app needs the "install unknown apps"
        // grant first - send the user to that settings page,
        // they come back and tap Install again.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return
        }
        // PackageInstaller session instead of an ACTION_VIEW
        // intent: the APK bytes go straight to the system
        // installer, no FileProvider URI for it to misread,
        // and failures come back with a real reason.
        try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            )
            params.setAppPackageName(context.packageName)
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                file.inputStream().use { input ->
                    session.openWrite(
                        "CalNyx-update", 0, file.length()
                    ).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val callback = Intent(
                    context, UpdateInstallReceiver::class.java
                )
                val pending = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callback,
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        PendingIntent.FLAG_MUTABLE
                )
                session.commit(pending.intentSender)
            }
        } catch (e: Exception) {
            android.widget.Toast.makeText(
                context,
                "Update failed: ${e.message ?: "could not start installer"}",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    // Numeric segment compare: "1.10.0" is newer than "1.9.0".
    fun compareVersions(a: String, b: String): Int {
        val partsA = a.split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(partsA.size, partsB.size)) {
            val x = partsA.getOrElse(i) { 0 }
            val y = partsB.getOrElse(i) { 0 }
            if (x != y) return x - y
        }
        return 0
    }
}
