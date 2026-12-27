// THEME VARIABLES VERSION (2026-11-20) - colours only, no logic /
// design / text change: every colour in this file now comes from
// the theme (Color.kt) through MaterialTheme.colorScheme - nothing
// is hardcoded any more. Change a value in Color.kt and this
// screen changes with it. Mapping:
//   pageBg          = colorScheme.background
//   cardBg          = colorScheme.surfaceContainer
//   cardBorderColor = colorScheme.outline
//   onPageColor     = colorScheme.onBackground
//   thumbBg         = colorScheme.surfaceVariant
//   Add button      = onSurface / surface (dark: white button,
//                     light: black button - same as before)
//   Video thumb bg  = Color.Black (a video area is always black,
//                     in both themes - deliberate, not a theme colour)
//   Play badge / spinner = Color.White (on the black video area)
// darkTheme is kept only because NavGraph passes it; colours no
// longer depend on it.
// FILE: app/src/main/java/com/calnyx/app/ui/screens/BlackHoleScreen.kt
// % -BASED RESPONSIVE MODERN VERSION (2026-11-07) - REPLACE BlackHoleScreen.kt.
// MULTI-SELECT IMPORT (2026-11-07): GetContent() -> GetMultipleContents(),
// one file or many in one batch, one delete-confirm dialog at the end.
// Apply TOGETHER with BlackHoleManager.kt from this same folder
// (it adds the list version of createDeleteRequestSender).
// Based on the OPENFIX version (Black Hole names: com.calnyx.app.blackhole,
// BlackHoleManager / BlackHoleCategory / BlackHolePrefs / BlackHoleOpener /
// BlackHolePickerGuard / DeleteStatus). All logic is UNCHANGED, only the
// layout/design changed:
//  1. REMOVED the top "N files secured / Private storage" summary card
//     entirely (user: "মার্ক করা কার্ড দরকার নাই") - the screen now
//     starts with the Folders section. totalFiles is gone with it
//     (folderCounts, the per-folder counts, still works).
//  2. MODERN: one corner system (card 5.6% / small 4.4% / button 3.3% /
//     dialog 6.7% of minDim), one shadow (minDim x 1.7%), cards distinct
//     from the page bg via cardBg + 1dp hairline border + shadow.
//     Black/white only, red only for Delete. No emojis, English only.
//  3. % EVERYWHERE: root BoxWithConstraints (windowW / windowH / minDim /
//     isLandscape / isMiniWindow / isSmallWindow). ALL layout sizes are %
//     of window / minDim / cell - paddings, margins, gaps, card heights,
//     icon sizes, fonts, corner radii. Folder grid 2 cols portrait /
//     3-4 landscape; photo grid 3 portrait / 4-5 landscape. Overview
//     scrolls, so floating / split / mini / short windows never clip.
//     No fixed dp/sp size left except: size-class thresholds (dp
//     comparisons, not sizes), 0.dp, and 1.dp hairline borders.
//     (Material3 defaults - AlertDialog internal padding, IconButton
//     touch target, HorizontalDivider 1dp - are framework values, not
//     code values.)
// OPENFIX flow kept as-is: tap = options modal (Open / Download /
// Rename / Restore / Delete); video thumbnails (real frames);
// "Importing... %" bar with .tmp writes; plain storage, instant open;
// migrateEncryptedFilesToPlain() one-time migration. BACKFIX kept:
// system back from a folder goes to the overview first, second back
// to the calculator.
// NO DRAWER SWIPE on this screen: it is a hidden screen - NavGraph
// deliberately hides the drawer and top bar on the BlackHole route,
// and the blackhole must stay hidden with no menu trace. Do NOT add
// any onOpenDrawer param or swipe detector here.
package com.calnyx.app.blackhole

import java.util.Locale

import android.app.Activity
import android.content.ContextWrapper
import android.view.WindowManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import com.calnyx.app.icons.Description
import com.calnyx.app.icons.Image
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import com.calnyx.app.icons.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import com.calnyx.app.icons.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.calnyx.app.blackhole.DeleteStatus
import com.calnyx.app.blackhole.BlackHoleCategory
import com.calnyx.app.blackhole.BlackHoleManager
import com.calnyx.app.blackhole.BlackHoleOpener
import com.calnyx.app.blackhole.BlackHolePickerGuard
import com.calnyx.app.blackhole.BlackHolePrefs
import com.calnyx.app.applock.AppLockManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

// The old emoji theme-icon picker is removed with the picker below.

// The old MODERN palette (OffWhite / OffBlack / CardWhite /
// CardBlack / BorderLight / BorderDark / ThumbBgLight / ThumbBgDark)
// is gone - those colours now live in the theme (Color.kt) and are
// read through MaterialTheme.colorScheme in the composable below.

private val categoryInfo = mapOf(
    BlackHoleCategory.PHOTOS    to Icons.Filled.Image,
    BlackHoleCategory.VIDEOS    to Icons.Filled.Videocam,
    BlackHoleCategory.DOCUMENTS to Icons.Filled.Description,
    BlackHoleCategory.AUDIO     to Icons.Filled.MusicNote,
)

// Import এর পরে delete confirm এর জন্য state
// MULTI-SELECT (2026-11-07): এক ব্যাচে অনেক ফাইল এলে একটাই
// ডায়ালগ — সব ফাইলের নামের বদলে সংখ্যা, আর delete-এর জন্য
// URI-র লিস্ট। NeedsConfirmation গুলো একটাই সিস্টেম রিকোয়েস্টে
// যায় (MediaStore.createDeleteRequest লিস্ট নেয়), Failed
// গুলো সরাসরি retry হয়।
private data class PendingDelete(
    val fileNames: List<String>,
    // System confirm dialog লাগবে এমন আসল MediaStore URI
    val confirmUris: List<Uri>,
    // Import-এ direct delete ব্যর্থ — সরাসরি retry করার URI
    val retryUris: List<Uri>,
    // Import-এর সময়ই সরাসরি মুছে গেছে এমন ফাইলের সংখ্যা
    val alreadyDeleted: Int
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BlackHoleScreen(
    onBack: () -> Unit,
    onOpenAppLock: () -> Unit = {},
    darkTheme: Boolean = isSystemInDarkTheme()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Screen protection: FLAG_SECURE while the vault is open -
    // no screenshots, no Recents thumbnail (2026-12-21 audit).
    // Optional from settings, on by default (2026-12-22): the
    // switch applies immediately, off clears the flag.
    var screenProtect by remember {
        mutableStateOf(BlackHolePrefs.isScreenProtectEnabled(context))
    }
    DisposableEffect(context, screenProtect) {
        var ctx: android.content.Context? = context
        var activity: Activity? = null
        while (ctx != null) {
            if (ctx is Activity) {
                activity = ctx
                break
            }
            ctx = (ctx as? ContextWrapper)?.baseContext
        }
        if (screenProtect) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    // All colours come from the theme (Color.kt) - see the note at
    // the top of this file. darkTheme is kept only because NavGraph
    // passes it; colours no longer depend on it.
    val colorScheme = MaterialTheme.colorScheme
    val pageBg = colorScheme.background
    val cardBg = colorScheme.surfaceContainer
    val cardBorderColor = colorScheme.outline
    val onPageColor = colorScheme.onBackground
    val thumbBg = colorScheme.surfaceVariant
    // Modern filled input: no outline, container colour steps
    // away from the dialog background and changes again on
    // focus - all theme variables, so it follows light/dark.
    val inputColors = TextFieldDefaults.colors(
        focusedContainerColor = colorScheme.surfaceContainerHighest,
        unfocusedContainerColor = thumbBg.copy(alpha = 0.65f),
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        focusedTextColor = onPageColor,
        unfocusedTextColor = onPageColor,
        cursorColor = onPageColor,
        focusedPlaceholderColor = onPageColor.copy(alpha = 0.38f),
        unfocusedPlaceholderColor = onPageColor.copy(alpha = 0.38f),
        focusedLeadingIconColor = onPageColor.copy(alpha = 0.55f),
        unfocusedLeadingIconColor = onPageColor.copy(alpha = 0.35f)
    )
    val switchColors = SwitchDefaults.colors(
        checkedTrackColor = onPageColor,
        checkedThumbColor = pageBg,
        uncheckedTrackColor = cardBorderColor.copy(alpha = 0.55f),
        uncheckedThumbColor = onPageColor.copy(alpha = 0.7f)
    )

    var selectedCategory by remember { mutableStateOf<BlackHoleCategory?>(null) }
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    var refreshKey by remember { mutableStateOf(0) }
    var pendingImportCategory by remember { mutableStateOf<BlackHoleCategory?>(null) }
    // MEDIA MANAGER (2026-12-23): Add opens the gallery-like
    // manager for that category; null = manager closed.
    var managerCategory by remember { mutableStateOf<BlackHoleCategory?>(null) }

    var actionFile by remember { mutableStateOf<File?>(null) }
    // In-app preview (2026-12-23): tap opens preview inside
    // Black Hole; long-press opens the action sheet.
    var previewFile by remember { mutableStateOf<File?>(null) }
    // OPENFIX 3: real progress 0f..1f for the "Importing..." bar
    // (null = no import running). While non-null the Add button is
    // disabled and a second picker result is ignored, so one tap
    // can never start two imports of the same video.
    var importingProgress by remember { mutableStateOf<Float?>(null) }
    // MULTI-SELECT: ব্যাচে কত নম্বর ফাইল চলছে — "3 of 12" দেখাবে।
    var importingCount by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    // Open from the modal: plain files open instantly, so there
    // is no "Opening..." dialog or progress any more (the decrypt
    // path it existed for was removed 2026-12-21).
    val openFile: (File) -> Unit = { f ->
        scope.launch {
            val ok = BlackHoleManager.openWithExternalViewer(context, f)
            if (!ok) {
                Toast.makeText(context, "Could not open file", Toast.LENGTH_SHORT).show()
            }
        }
    }
    var renamingFile by remember { mutableStateOf<File?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deletingFile by remember { mutableStateOf<File?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var secretText by remember { mutableStateOf("") }
    var secretConfirmText by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf("⚫") }

    // Import এর পরে delete confirm dialog
    var pendingDelete by remember { mutableStateOf<PendingDelete?>(null) }
    // System permission dialog (Android 11+ video/audio) — ব্যাচের
    // সব NeedsConfirmation URI একটাই রিকোয়েস্টে যাবে।
    var pendingSystemDeleteUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    // সিস্টেম ডায়ালগের পরে সরাসরি retry করার URI (Failed গুলো)
    var pendingRetryDeleteUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    var settingsSaveKey by remember { mutableStateOf(0) }

    // BACK FIX: folder-er vitore thakle system back (back button /
    // back gesture) age folder theke overview-e firbe, BlackHole
    // route pop kore calculator-e jabe na. Overview-e thakle
    // BackHandler off, tai tokhon normal back-e calculator-e jabe.
    // Kono dialog khola thakle BackHandler off, tai dialog-i
    // age bondho hobe, folder na.
    BackHandler(
        enabled = selectedCategory != null &&
            actionFile == null &&
            renamingFile == null &&
            deletingFile == null &&
            !showSettingsDialog &&
            pendingDelete == null
    ) {
        selectedCategory = null
    }

    LaunchedEffect(Unit) {
        selectedIcon = BlackHolePrefs.getThemeIcon(context) ?: "⚫"
        secretText = BlackHolePrefs.getSecret(context) ?: ""
    }
    LaunchedEffect(settingsSaveKey) {
        if (settingsSaveKey > 0) selectedIcon = BlackHolePrefs.getThemeIcon(context) ?: "⚫"
    }

    // Folder counts + file list are directory IO: keep them off
    // the main thread so opening the vault never janks (2026-12-21).
    var folderCounts by remember {
        mutableStateOf<Map<BlackHoleCategory, Int>>(emptyMap())
    }
    var firstPhoto by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(refreshKey) {
        // One IO scan for counts + the Photos card cover.
        // Before, the cover called listFiles() inside
        // composition - a directory scan + sort on the main
        // thread on every recomposition (2026-12-22).
        val (counts, cover) = withContext(Dispatchers.IO) {
            // Counts are name-only scans now; only Photos is
            // listed fully, for the card cover.
            val counts = BlackHoleCategory.entries.associateWith {
                BlackHoleManager.countFiles(context, it)
            }
            counts to BlackHoleManager
                .listFiles(context, BlackHoleCategory.PHOTOS)
                .firstOrNull()
        }
        folderCounts = counts
        firstPhoto = cover
        // Prewarm video thumbnails in background so the
        // Videos folder opens with frames ready.
        withContext(Dispatchers.IO) {
            try {
                BlackHoleManager.listFiles(
                    context, BlackHoleCategory.VIDEOS
                ).take(60).forEach { video ->
                    BlackHoleOpener.videoThumbnail(context, video)
                }
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(selectedCategory, refreshKey) {
        val cat = selectedCategory
        files = if (cat != null) {
            withContext(Dispatchers.IO) { BlackHoleManager.listFiles(context, cat) }
        } else {
            emptyList()
        }
    }

    // Android 11+ system permission dialog result
    // MULTI-SELECT: এক ব্যাচের সব URI-র হিসাব একসাথে।
    val systemDeleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        // IMPORT FIX: the system delete-confirm dialog is over —
        // the privacy close may fire again from now on.
        BlackHolePickerGuard.end()
        val uris = pendingSystemDeleteUris
        val retries = pendingRetryDeleteUris
        pendingSystemDeleteUris = emptyList()
        pendingRetryDeleteUris = emptyList()
        if (uris.isEmpty() && retries.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            // FIX2: createDeleteRequest-এর ক্ষেত্রে সিস্টেম নিজেই
            // Confirm চাপলে মুছে দেয়, তাই retry 0 ফেরত দিলেও
            // URI-টা আর না থাকলে সেটাই সফল ধরা হবে।
            var okCount = 0
            var total = 0
            if (result.resultCode == Activity.RESULT_OK) {
                for (uri in uris) {
                    total++
                    if (BlackHoleManager.retryDelete(context, uri) ||
                        !BlackHoleManager.mediaUriExists(context, uri)
                    ) okCount++
                }
            } else {
                for (uri in uris) {
                    total++
                    if (!BlackHoleManager.mediaUriExists(context, uri)) okCount++
                }
            }
            for (uri in retries) {
                total++
                if (BlackHoleManager.retryDelete(context, uri) ||
                    !BlackHoleManager.mediaUriExists(context, uri)
                ) okCount++
            }
            Toast.makeText(
                context,
                if (okCount == total) "Deleted from gallery"
                else "Deleted $okCount of $total — please delete the rest from the gallery yourself",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // File picker
    // MULTI-SELECT (2026-11-07): GetContent() একটাই ফাইল নিত —
    // GetMultipleContents() একটা বা অনেকগুলো, দুটোই নেয়। একটা
    // সিলেক্ট করলে আগের মতোই একটাই আসে (list-এ 1টা), অনেকগুলো
    // সিলেক্ট করলে সবগুলো একে একে import হয় — এনক্রিপশন নেই বলে
    // plain copy, তাই ব্যাচও দ্রুত শেষ হয়। সব ফাইলের জন্য শেষে
    // একটাই delete-confirm ডায়ালগ আসে।
    // OPENFIX 3: an import already running ignores a second picker
    // result, and the progress bar shows the real % while it runs.
    fun deleteOriginals(confirms: List<Uri>, retries: List<Uri>) {
        if (confirms.isNotEmpty()) {
            val sender = BlackHoleManager
                .createDeleteRequestSender(context, confirms)
            if (sender != null) {
                pendingSystemDeleteUris = confirms
                pendingRetryDeleteUris = retries
                BlackHolePickerGuard.begin()
                systemDeleteLauncher.launch(
                    IntentSenderRequest.Builder(sender).build()
                )
                return
            }
        }
        val all = confirms + retries
        if (all.isEmpty()) {
            Toast.makeText(
                context, "Saved to Black Hole ✓", Toast.LENGTH_SHORT
            ).show()
            return
        }
        scope.launch {
            var okCount = 0
            for (uri in all) {
                if (BlackHoleManager.retryDelete(context, uri) ||
                    !BlackHoleManager.mediaUriExists(context, uri)
                ) okCount++
            }
            Toast.makeText(
                context,
                if (okCount == all.size) {
                    "Removed from phone storage ✓"
                } else {
                    "Removed $okCount of ${all.size} — " +
                        "please delete the rest yourself"
                },
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Shared import for the system picker AND the media
    // manager: same progress, originals auto-removed after.
    fun importUris(uris: List<Uri>, cat: BlackHoleCategory) {
        if (uris.isEmpty() || importingProgress != null) return
        scope.launch {
            importingProgress = 0f
            importingCount = 0 to uris.size
            val importedNames = mutableListOf<String>()
            val confirmUris = mutableListOf<Uri>()
            val retryUris = mutableListOf<Uri>()
            var alreadyDeleted = 0
            var failed = 0
            try {
                // Parallel import (2026-12-23): up to 3 copies
                // at once; progress counts finished files.
                val importSemaphore = Semaphore(3)
                var doneCount = 0
                val results = coroutineScope {
                    uris.map { uri ->
                        async(Dispatchers.IO) {
                            importSemaphore.withPermit {
                                uri to BlackHoleManager.importUri(
                                    context, uri, cat
                                ) { }
                            }
                        }
                    }.awaitAll()
                }
                for ((uri, result) in results) {
                    doneCount++
                    importingProgress = doneCount.toFloat() / uris.size
                    importingCount = doneCount to uris.size
                    if (result.blackHoleFile == null) {
                        failed++
                    } else {
                        importedNames += result.blackHoleFile.name
                        when (val status = result.deleteStatus) {
                            is DeleteStatus.Deleted -> alreadyDeleted++
                            is DeleteStatus.NeedsConfirmation -> confirmUris += (result.mediaUri ?: uri)
                            is DeleteStatus.Failed -> retryUris += (result.mediaUri ?: uri)
                            null -> {}
                        }
                    }
                }
                refreshKey++
                if (failed > 0) {
                    Toast.makeText(context, "$failed file(s) could not be imported", Toast.LENGTH_LONG).show()
                }
                if (importedNames.isNotEmpty()) {
                    // AUTO-REMOVE (2026-12-23): originals leave
                    // the phone storage right away - no app
                    // dialog. Android itself shows one consent
                    // dialog for the batch; that one cannot be
                    // skipped for other apps' files.
                    deleteOriginals(confirmUris, retryUris)
                }
            } finally {
                importingProgress = null
                importingCount = null
            }
        }
    }

    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        BlackHolePickerGuard.end()
        val cat = pendingImportCategory ?: selectedCategory
            ?: return@rememberLauncherForActivityResult
        importUris(uris, cat)
    }

    val category = selectedCategory

    // % LAYOUT - root BoxWithConstraints: every size below is % of
    // the WINDOW (windowW/windowH) or of its smaller side (minDim),
    // so floating / split / mini / landscape all stay unbroken.
    // (dp values here are only size-class THRESHOLDS - comparisons,
    // not sizes.)
    // PREVIEW overlay: full page over Black Hole.
    val preview = previewFile
    val previewCat = selectedCategory
    if (preview != null && previewCat != null) {
        BlackHolePreviewScreen(
            file = preview,
            category = previewCat,
            onClose = { previewFile = null },
            onOpenExternal = { openFile(preview) }
        )
        return
    }

    // MEDIA MANAGER overlay: full page over Black Hole.
    val managerCat = managerCategory
    if (managerCat != null) {
        MediaManagerScreen(
            category = managerCat,
            onClose = { managerCategory = null },
            onBrowseFiles = {
                managerCategory = null
                pendingImportCategory = managerCat
                BlackHolePickerGuard.begin()
                pickerLauncher.launch(managerCat.pickerMime)
            },
            onAdd = { uris ->
                managerCategory = null
                importUris(uris, managerCat)
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val windowW = maxWidth
        val windowH = maxHeight
        val minDim = minOf(windowW, windowH)
        val isLandscape = windowW > windowH
        val isMiniWindow = windowW < 320.dp || windowH < 480.dp
        val isSmallWindow = windowW < 360.dp || windowH < 620.dp

        // Corners - % of minDim (20dp / 16dp / 12dp / 24dp at 360dp)
        val cardCorner = minDim * 0.056f
        val cardCornerSm = minDim * 0.044f
        val btnCorner = minDim * 0.033f
        val dialogCorner = minDim * 0.067f
        val thumbCorner = minDim * 0.039f
        // One shadow - 6dp at 360dp
        val shadowElev = minDim * 0.017f
        // Page padding / gaps - % of window
        val padPageW = if (isSmallWindow) windowW * 0.033f else windowW * 0.044f
        val padTopStartW = windowW * 0.011f
        val padTopEndW = windowW * 0.022f
        val padTopH = windowH * 0.005f
        val gapSectionH = windowH * 0.018f
        val gapRowW = windowW * 0.033f
        val gapCardH = windowH * 0.011f
        val gapSmallH = windowH * 0.013f
        val gapTinyH = windowH * 0.005f
        val gapXsH = windowH * 0.008f
        val gapGrid = windowW * 0.008f
        val gapListH = windowH * 0.011f
        val gapBtnH = windowH * 0.021f
        val gap2H = windowH * 0.003f
        val gapIconW = windowW * 0.039f
        val gapBtnW = windowW * 0.022f
        // Grids adapt to the window
        val folderCols = if (isLandscape) (if (isMiniWindow) 3 else 4) else 2
        val photoCols = if (isLandscape) (if (isMiniWindow) 4 else 5) else 3
        // Fonts - % of minDim
        val titleFont = (minDim.value * 0.056f).sp
        val folderNameFont = (minDim.value * 0.044f).sp
        val bodyFont = (minDim.value * 0.039f).sp
        val smallFont = (minDim.value * 0.036f).sp
        val labelFont = (minDim.value * 0.033f).sp
        val emptyTitleFont = (minDim.value * 0.047f).sp
        val labelSpacing = (minDim.value * 0.0014f).sp
        // Icons - % of minDim
        val iconBar = minDim * 0.067f
        val iconSm = minDim * 0.05f
        // Card icons: bigger, borderless, low opacity (2026-12-22)
        val folderIconBig = minDim * 0.17f
        val cardIconBig = minDim * 0.105f
        val emptyIconBig = minDim * 0.18f
        // Card sizes - % of minDim / window
        val folderThumbH = minDim * 0.233f
        val listThumb = minDim * 0.144f
        val addBtnH = windowH * 0.074f
        val sheetPhotoH = windowH * 0.237f
        val folderTextPadW = minDim * 0.039f
        val folderTextPadH = windowH * 0.016f
        val appLockPad = minDim * 0.044f
        val listRowPad = minDim * 0.039f

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = pageBg,
            contentColor = onPageColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                AnimatedContent(
                    targetState = category,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(240)) +
                            slideInHorizontally(animationSpec = tween(240)) { fullWidth ->
                                if (targetState == null) -fullWidth / 12 else fullWidth / 12
                            }) togetherWith
                            (fadeOut(animationSpec = tween(180)) +
                                slideOutHorizontally(animationSpec = tween(180)) { fullWidth ->
                                    if (targetState == null) fullWidth / 16 else -fullWidth / 16
                                })
                    },
                    label = "blackHoleCategory"
                ) { animatedCategory ->
                Column(modifier = Modifier.fillMaxSize()) {
                if (animatedCategory == null) {
                    // ══════════════════════════════════════
                    //  OVERVIEW (summary card REMOVED - the screen
                    //  starts with Folders now)
                    // ══════════════════════════════════════
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = padTopStartW, end = padTopEndW, top = padTopH, bottom = padTopH)
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                modifier = Modifier.size(iconBar)
                            )
                        }
                        Text(
                            "Black Hole",
                            fontWeight = FontWeight.Bold,
                            fontSize = titleFont,
                            color = onPageColor,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            secretText = BlackHolePrefs.getSecret(context) ?: ""
                            selectedIcon = BlackHolePrefs.getThemeIcon(context) ?: "⚫"
                            showSettingsDialog = true
                        }) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Settings",
                                modifier = Modifier.size(iconBar)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = padPageW),
                        verticalArrangement = Arrangement.spacedBy(gapSectionH)
                    ) {
                        Text(
                            "Folders",
                            fontSize = labelFont,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = labelSpacing
                        )

                        BlackHoleCategory.entries.chunked(folderCols).forEach { rowItems ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(gapRowW),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowItems.forEach { cat ->
                                    val count = folderCounts[cat] ?: 0
                                    val categoryIcon = categoryInfo[cat]!!
                                    val coverPhoto = if (cat == BlackHoleCategory.PHOTOS)
                                        firstPhoto else null

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .shadow(shadowElev, RoundedCornerShape(cardCorner))
                                            .clip(RoundedCornerShape(cardCorner))
                                            .background(cardBg)
                                            .clickable { selectedCategory = cat }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(folderThumbH)
                                                .clip(RoundedCornerShape(topStart = cardCorner, topEnd = cardCorner))
                                                .background(thumbBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (coverPhoto != null) {
                                                BlackHolePhotoThumbnail(
                                                    file = coverPhoto,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    categoryIcon,
                                                    contentDescription = null,
                                                    tint = onPageColor.copy(alpha = 0.32f),
                                                    modifier = Modifier.size(folderIconBig)
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.padding(horizontal = folderTextPadW, vertical = folderTextPadH)
                                        ) {
                                            Text(
                                                cat.title,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = folderNameFont,
                                                color = onPageColor
                                            )
                                            Spacer(Modifier.height(gap2H))
                                            Text(
                                                if (count == 0) "Empty" else "$count files",
                                                fontSize = smallFont,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (rowItems.size < folderCols) {
                                    repeat(folderCols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                        Text(
                            "Security",
                            fontSize = labelFont,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = labelSpacing
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(shadowElev, RoundedCornerShape(cardCorner))
                                .clip(RoundedCornerShape(cardCorner))
                                .background(cardBg)
                                .clickable { onOpenAppLock() }
                                .padding(appLockPad)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = onPageColor.copy(alpha = 0.45f),
                                    modifier = Modifier.size(cardIconBig)
                                )
                                Spacer(Modifier.width(gapIconW))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "App Lock",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = folderNameFont,
                                        color = onPageColor
                                    )
                                    Spacer(Modifier.height(gap2H))
                                    val appLockOn = AppLockManager.isEnabled(context)
                                    val appLockCount = AppLockManager.getLockedPackages(context).size
                                    Text(
                                        if (!appLockOn) "Off"
                                        else if (appLockCount == 0) "On • No apps locked yet"
                                        else if (appLockCount == 1) "On • 1 app locked"
                                        else "On • $appLockCount apps locked",
                                        fontSize = smallFont,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    Icons.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(iconBar)
                                )
                            }
                        }
                        Spacer(Modifier.height(gapCardH))
                    }

                } else {
                    // ══════════════════════════════════════
                    //  INSIDE FOLDER
                    // ══════════════════════════════════════
                    val category = animatedCategory!!
                    val categoryIcon = categoryInfo[category]!!

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = padTopStartW, end = padTopEndW, top = padTopH, bottom = padTopH)
                    ) {
                        IconButton(onClick = { selectedCategory = null }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                modifier = Modifier.size(iconBar)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                category.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = titleFont,
                                color = onPageColor
                            )
                            Text(
                                if (files.isEmpty()) "Empty" else "${files.size} files",
                                fontSize = smallFont,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            secretText = BlackHolePrefs.getSecret(context) ?: ""
                            selectedIcon = BlackHolePrefs.getThemeIcon(context) ?: "⚫"
                            showSettingsDialog = true
                        }) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Settings",
                                modifier = Modifier.size(iconBar)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = padPageW)
                    ) {
                        Button(
                            // OPENFIX 3: disabled while an import runs —
                            // no double-tap = no duplicate file.
                            enabled = importingProgress == null,
                            onClick = {
                                // MEDIA MANAGER: gallery-like view
                                // of the phone's files by album.
                                managerCategory = category
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(shadowElev, RoundedCornerShape(cardCornerSm))
                                .height(addBtnH),
                            shape = RoundedCornerShape(cardCornerSm),
                            colors = ButtonDefaults.buttonColors(
                                // MODERN: light mode-এ কালো বাটন, dark mode-এ সাদা বাটন
                                containerColor = colorScheme.onSurface,
                                contentColor = colorScheme.surface
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(iconSm))
                            Spacer(Modifier.width(gapBtnW))
                            Text("Add ${category.title.lowercase(Locale.ENGLISH)}", fontSize = bodyFont)
                        }

                        Spacer(Modifier.height(gapBtnH))

                        if (files.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(gapSmallH)
                                ) {
                                    Icon(
                                        categoryIcon,
                                        contentDescription = null,
                                        tint = onPageColor.copy(alpha = 0.28f),
                                        modifier = Modifier.size(emptyIconBig)
                                    )
                                    Text(
                                        "Nothing here yet",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = emptyTitleFont,
                                        color = onPageColor
                                    )
                                    Text(
                                        "Tap Add to import files",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = smallFont,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else if (category == BlackHoleCategory.PHOTOS || category == BlackHoleCategory.VIDEOS) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(photoCols),
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(gapGrid),
                                verticalArrangement = Arrangement.spacedBy(gapGrid)
                            ) {
                                items(files, key = { it.absolutePath }) { f ->
                                    Box(
                                        modifier = Modifier
                                            .animateItem()
                                            .aspectRatio(1f)
                                            // No shadow: blur per item
                                            // while scrolling is jank
                                            // (same lesson as App Lock rows).
                                            .clip(RoundedCornerShape(cardCornerSm))
                                            .background(cardBg)
                                            .combinedClickable(
                                                onClick = { previewFile = f },
                                                onLongClick = { actionFile = f }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (category == BlackHoleCategory.PHOTOS) {
                                            BlackHolePhotoThumbnail(file = f, modifier = Modifier.fillMaxSize())
                                        } else {
                                            // OPENFIX 3: real video frame,
                                            // not a black box. While the
                                            // frame is being made (first
                                            // time only, background), the
                                            // old black box + play icon
                                            // shows, so the grid never
                                            // looks broken.
                                            BlackHoleVideoThumbnail(file = f, modifier = Modifier.fillMaxSize())
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(gapListH)
                            ) {
                                items(files, key = { it.absolutePath }) { f ->
                                    // Cached per file: length() is a
                                    // stat call and SimpleDateFormat
                                    // is heavy to build per row.
                                    val fileMeta = remember(f) {
                                        BlackHoleManager.fileSizeString(f) to
                                            SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
                                                .format(Date(f.lastModified()))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .animateItem()
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(cardCornerSm))
                                            .background(cardBg)
                                            .combinedClickable(
                                                onClick = { previewFile = f },
                                                onLongClick = { actionFile = f }
                                            )
                                            .padding(listRowPad),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(listThumb)
                                                .clip(RoundedCornerShape(thumbCorner))
                                                .background(thumbBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                categoryIcon,
                                                contentDescription = null,
                                                tint = onPageColor.copy(alpha = 0.5f),
                                                modifier = Modifier.size(cardIconBig)
                                            )
                                        }
                                        Spacer(Modifier.width(gapIconW))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                f.name,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = folderNameFont,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.height(gap2H))
                                            Text(
                                                "${fileMeta.first}  •  ${fileMeta.second}",
                                                fontSize = smallFont,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
                }
            }
        }

        // ══════════════════════════════════════
        //  DELETE CONFIRM DIALOG (after import)
        // ══════════════════════════════════════
        val pd = pendingDelete
        if (pd != null) {
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                shape = RoundedCornerShape(dialogCorner),
                title = {
                    Text("Delete original files?", fontWeight = FontWeight.Bold, fontSize = folderNameFont, color = onPageColor)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(gapCardH)) {
                        Text(
                            "${pd.fileNames.size} file(s) saved to Black Hole",
                            fontWeight = FontWeight.Medium,
                            fontSize = bodyFont,
                            color = onPageColor
                        )
                        Spacer(Modifier.height(gapTinyH))
                        Text(
                            "Delete the originals from Gallery / Files as well?",
                            fontSize = bodyFont,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val confirms = pd.confirmUris
                            val retries = pd.retryUris
                            pendingDelete = null
                            if (confirms.isNotEmpty()) {
                                // Android 11+ — ONE system permission dialog for the whole batch
                                val sender = BlackHoleManager.createDeleteRequestSender(context, confirms)
                                if (sender != null) {
                                    pendingSystemDeleteUris = confirms
                                    pendingRetryDeleteUris = retries
                                    // IMPORT FIX: same guard — the system
                                    // confirm dialog must not close the blackhole.
                                    BlackHolePickerGuard.begin()
                                    systemDeleteLauncher.launch(
                                        IntentSenderRequest.Builder(sender).build()
                                    )
                                } else {
                                    // No system dialog available — direct retry of everything
                                    scope.launch {
                                        var okCount = 0
                                        var total = 0
                                        for (uri in confirms + retries) {
                                            total++
                                            if (BlackHoleManager.retryDelete(context, uri) ||
                                                !BlackHoleManager.mediaUriExists(context, uri)
                                            ) okCount++
                                        }
                                        Toast.makeText(
                                            context,
                                            if (okCount == total) "Deleted from gallery"
                                            else "Deleted $okCount of $total — please delete the rest from the gallery yourself",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            } else if (retries.isNotEmpty()) {
                                // No system dialog needed — direct retry
                                scope.launch {
                                    var okCount = 0
                                    for (uri in retries) {
                                        if (BlackHoleManager.retryDelete(context, uri) ||
                                            !BlackHoleManager.mediaUriExists(context, uri)
                                        ) okCount++
                                    }
                                    Toast.makeText(
                                        context,
                                        if (okCount == retries.size) "Deleted from gallery"
                                        else "Deleted $okCount of ${retries.size} — please delete the rest from the gallery yourself",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            } else {
                                // Everything was already deleted during import
                                Toast.makeText(context, "Deleted ✓", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(btnCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) { Text("Delete originals", fontSize = bodyFont) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) {
                        Text("Keep originals", fontSize = bodyFont)
                    }
                }
            )
        }

        // ── File action sheet ──
        val file = actionFile
        if (file != null && selectedCategory != null) {
            val cat = selectedCategory!!
            // categoryIcon is not needed in the action sheet
            AlertDialog(
                onDismissRequest = { actionFile = null },
                shape = RoundedCornerShape(dialogCorner),
                title = {
                    Text(
                        file.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Medium, fontSize = folderNameFont, color = onPageColor
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(gapSmallH)) {
                        if (cat == BlackHoleCategory.PHOTOS) {
                            BlackHolePhotoThumbnail(
                                file = file,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(sheetPhotoH)
                                    .clip(RoundedCornerShape(cardCornerSm))
                            )
                        }
                        Text(
                            "${BlackHoleManager.fileSizeString(file)}  •  ${
                                SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
                                    .format(Date(file.lastModified()))
                            }",
                            fontSize = smallFont,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(gapTinyH)) {
                            FilledTonalButton(
                                onClick = {
                                    actionFile = null
                                    openFile(file)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(btnCorner)
                            ) { Text("Open", fontSize = bodyFont) }

                            FilledTonalButton(
                                onClick = {
                                    actionFile = null
                                    scope.launch {
                                        val ok = BlackHoleManager.downloadFile(context, file, cat)
                                        Toast.makeText(
                                            context,
                                            if (ok) "Downloaded" else "Download failed",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(btnCorner)
                            ) { Text("Download", fontSize = bodyFont) }

                            FilledTonalButton(
                                onClick = {
                                    renamingFile = file
                                    renameText = file.nameWithoutExtension
                                    actionFile = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(btnCorner)
                            ) { Text("Rename", fontSize = bodyFont) }

                            FilledTonalButton(
                                onClick = {
                                    actionFile = null
                                    scope.launch {
                                        val ok = BlackHoleManager.restoreFile(context, file, cat)
                                        Toast.makeText(
                                            context,
                                            if (ok) "Restored to gallery" else "Restore failed",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        refreshKey++
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(btnCorner)
                            ) { Text("Restore to Gallery", fontSize = bodyFont) }

                            Button(
                                onClick = { deletingFile = file; actionFile = null },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(btnCorner),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) { Text("Delete permanently", fontSize = bodyFont) }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { actionFile = null }) { Text("Cancel", fontSize = bodyFont) } }
            )
        }

        // ── OPENFIX 3: "Importing..." — the old code imported with no
        // feedback at all, so the user could not tell whether the upload
        // was running, and tapped Add again — creating the duplicate
        // file. Now the real % shows, and the Add button is disabled
        // until the import finishes.
        val imp = importingProgress
        if (imp != null) {
            AlertDialog(
                onDismissRequest = {},
                shape = RoundedCornerShape(dialogCorner),
                title = { Text("Importing...", fontSize = folderNameFont, color = onPageColor) },
                text = {
                    Column {
                        LinearProgressIndicator(
                            progress = imp,
                            modifier = Modifier.fillMaxWidth(),
                            color = onPageColor
                        )
                        Spacer(Modifier.height(gapCardH))
                        val count = importingCount
                        Text(
                            if (count != null) "${count.first} of ${count.second} — ${(imp * 100).toInt()}%"
                            else "${(imp * 100).toInt()}% — please wait, do not close the app",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = smallFont
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {}
            )
        }

        // ── Rename ──
        val toRename = renamingFile
        if (toRename != null) {
            AlertDialog(
                onDismissRequest = { renamingFile = null },
                shape = RoundedCornerShape(dialogCorner),
                title = { Text("Rename", fontSize = folderNameFont, color = onPageColor) },
                text = {
                    TextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        shape = RoundedCornerShape(cardCorner),
                        colors = inputColors,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = folderNameFont),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                cardBorderColor,
                                RoundedCornerShape(cardCorner)
                            )
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (BlackHoleManager.renameFile(toRename, renameText)) {
                            BlackHoleOpener.dropCaches(context, toRename)
                            Toast.makeText(context, "Renamed ✓", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Rename failed", Toast.LENGTH_SHORT).show()
                        }
                        renamingFile = null
                        refreshKey++
                    }) { Text("Save", fontSize = bodyFont) }
                },
                dismissButton = { TextButton(onClick = { renamingFile = null }) { Text("Cancel", fontSize = bodyFont) } }
            )
        }

        // ── Delete from Black Hole confirm ──
        val toDelete = deletingFile
        if (toDelete != null) {
            AlertDialog(
                onDismissRequest = { deletingFile = null },
                shape = RoundedCornerShape(dialogCorner),
                title = { Text("Delete permanently?", fontSize = folderNameFont, color = onPageColor) },
                text = {
                    Text(
                        "\"${toDelete.name}\" will be permanently deleted from Black Hole.",
                        fontSize = bodyFont,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            BlackHoleManager.deleteFile(toDelete)
                            // OPENFIX 3: drop the cached preview + video
                            // frame too, so a deleted file leaves nothing
                            // decrypted behind in cache.
                            BlackHoleOpener.dropCaches(context, toDelete)
                            deletingFile = null
                            refreshKey++
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(btnCorner)
                    ) { Text("Delete", fontSize = bodyFont) }
                },
                dismissButton = { TextButton(onClick = { deletingFile = null }) { Text("Cancel", fontSize = bodyFont) } }
            )
        }

        // ── Settings ── redesigned modal (2026-12-22): custom
        // Dialog card, big low-opacity Lock icon in the
        // background, modern filled inputs whose container
        // colour changes with the background / on focus, and
        // the optional Screen protection switch. All colours
        // are theme variables; all sizes are %.
        if (showSettingsDialog) {
            Dialog(
                onDismissRequest = {
                    showSettingsDialog = false
                    secretConfirmText = ""
                }
            ) {
                var modalVisible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { modalVisible = true }
                AnimatedVisibility(
                    visible = modalVisible,
                    enter = fadeIn(animationSpec = tween(220)) +
                        scaleIn(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                            initialScale = 0.92f
                        )
                ) {
                    Surface(
                        shape = RoundedCornerShape(dialogCorner),
                        color = cardBg,
                        contentColor = onPageColor,
                        shadowElevation = shadowElev,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.clip(RoundedCornerShape(dialogCorner))) {
                            // Background icon, low opacity
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = onPageColor.copy(alpha = 0.055f),
                                modifier = Modifier
                                    .size(minDim * 0.62f)
                                    .align(Alignment.TopEnd)
                                    .offset(x = minDim * 0.14f, y = -minDim * 0.14f)
                            )
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = windowW * 0.06f,
                                    vertical = windowH * 0.028f
                                ),
                                verticalArrangement = Arrangement.spacedBy(gapSmallH)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Settings,
                                        contentDescription = null,
                                        tint = onPageColor.copy(alpha = 0.5f),
                                        modifier = Modifier.size(cardIconBig)
                                    )
                                    Spacer(Modifier.width(windowW * 0.033f))
                                    Column {
                                        Text(
                                            "Settings",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = titleFont,
                                            color = onPageColor
                                        )
                                        Text(
                                            "Secret code & screen protection",
                                            fontSize = smallFont,
                                            color = onPageColor.copy(alpha = 0.55f)
                                        )
                                    }
                                }
                                if (BlackHolePrefs.getSecret(context) == null) {
                                    Text(
                                        "Default secret is still active. Set your own long secret - anyone who reads the source code knows the default.",
                                        fontSize = smallFont,
                                        color = Color(0xFFFF9800)
                                    )
                                }
                                Text(
                                    "SECRET CODE",
                                    fontSize = labelFont,
                                    color = onPageColor.copy(alpha = 0.6f),
                                    letterSpacing = (minDim.value * 0.0028f).sp
                                )
                                TextField(
                                    value = secretText,
                                    onValueChange = { v ->
                                        secretText = v.filter { c -> c.isDigit() }
                                    },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword
                                    ),
                                    placeholder = { Text("Enter secret", fontSize = bodyFont) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(iconSm)
                                        )
                                    },
                                    shape = RoundedCornerShape(cardCorner),
                                    colors = inputColors,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = folderNameFont),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            cardBorderColor,
                                            RoundedCornerShape(cardCorner)
                                        )
                                        .height((windowH * 0.07f).coerceAtLeast(minDim * 0.14f))
                                )
                                TextField(
                                    value = secretConfirmText,
                                    onValueChange = { v ->
                                        secretConfirmText = v.filter { c -> c.isDigit() }
                                    },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword
                                    ),
                                    placeholder = { Text("Confirm secret", fontSize = bodyFont) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(iconSm)
                                        )
                                    },
                                    shape = RoundedCornerShape(cardCorner),
                                    colors = inputColors,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = folderNameFont),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            cardBorderColor,
                                            RoundedCornerShape(cardCorner)
                                        )
                                        .height((windowH * 0.07f).coerceAtLeast(minDim * 0.14f))
                                )
                                // Screen protection: optional on/off,
                                // applies immediately.
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(cardCorner))
                                        .background(thumbBg.copy(alpha = 0.5f))
                                        .padding(
                                            horizontal = windowW * 0.044f,
                                            vertical = windowH * 0.014f
                                        )
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Screen protection",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = folderNameFont,
                                            color = onPageColor
                                        )
                                        Text(
                                            "Block screenshots & Recents preview",
                                            fontSize = smallFont,
                                            color = onPageColor.copy(alpha = 0.55f)
                                        )
                                    }
                                    Switch(
                                        checked = screenProtect,
                                        onCheckedChange = {
                                            screenProtect = it
                                            BlackHolePrefs.setScreenProtectEnabled(context, it)
                                        },
                                        colors = switchColors
                                    )
                                }
                                Button(
                                    onClick = {
                                        when {
                                            secretText.length < 4 -> {
                                                Toast.makeText(
                                                    context,
                                                    "Secret must be at least 4 digits",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            secretText != secretConfirmText -> {
                                                Toast.makeText(
                                                    context,
                                                    "Secrets do not match",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            !BlackHolePrefs.setSecret(context, secretText) -> {
                                                Toast.makeText(
                                                    context,
                                                    "Secret must be at least 4 digits",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            else -> {
                                                BlackHolePrefs.setThemeIcon(context, selectedIcon)
                                                settingsSaveKey++
                                                secretConfirmText = ""
                                                showSettingsDialog = false
                                                Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = onPageColor,
                                        contentColor = pageBg
                                    ),
                                    shape = RoundedCornerShape(cardCorner),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((windowH * 0.064f).coerceAtLeast(minDim * 0.13f))
                                ) { Text("Save", fontSize = bodyFont, fontWeight = FontWeight.SemiBold) }
                                TextButton(
                                    onClick = {
                                        showSettingsDialog = false
                                        secretConfirmText = ""
                                    },
                                    colors = ButtonDefaults.textButtonColors(contentColor = onPageColor),
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) { Text("Cancel", fontSize = bodyFont) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Thumbnail memory cache (2026-12-21): scrolling back over the
// grid no longer decrypts + decodes the same thumbnail again.
// Keyed by path + size + modified time, capped at ~8 MB.
// At most 4 thumbnail decodes at once: a fast scroll used to
// fire dozens of parallel decodes and jank the grid.
private val thumbSemaphore = kotlinx.coroutines.sync.Semaphore(4)

private object BlackHoleThumbCache {
    private val cache = object : android.util.LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    // Path only: length()/lastModified() here were two stat
    // calls on the main thread for every grid item, every
    // recomposition. Import/delete/rename drop the cache.
    private fun key(file: File): String = file.absolutePath
    fun get(file: File): Bitmap? = cache.get(key(file))
    fun put(file: File, bitmap: Bitmap) { cache.put(key(file), bitmap) }
}

@Composable
private fun BlackHolePhotoThumbnail(file: File, modifier: Modifier = Modifier) {
    var bitmap by remember(file) { mutableStateOf(BlackHoleThumbCache.get(file)) }
    LaunchedEffect(file) {
        if (bitmap == null) {
            val decoded = withContext(Dispatchers.IO) {
                thumbSemaphore.acquire()
                try { decodeSampled(file, 192) } finally {
                    thumbSemaphore.release()
                }
            }
            if (decoded != null) BlackHoleThumbCache.put(file, decoded)
            bitmap = decoded
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        // % icon: 22% of this thumbnail's own smaller side.
        BoxWithConstraints(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val cellMin = minOf(maxWidth, maxHeight)
            Icon(
                Icons.Filled.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(cellMin * 0.34f)
            )
        }
    }
}

// OPENFIX 3: video thumbnail — a real frame, not a black box.
// The frame is made on Dispatchers.IO (decrypt + extract, cached
// as a JPEG after the first time), so the grid never freezes.
// While the frame is being made, the old black box + play icon
// shows. The play icon stays on top of the frame too.
@Composable
private fun BlackHoleVideoThumbnail(file: File, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(file) { mutableStateOf(BlackHoleThumbCache.get(file)) }
    LaunchedEffect(file) {
        if (bitmap == null) {
            val decoded = withContext(Dispatchers.IO) {
                BlackHoleOpener.videoThumbnail(context, file)
            }
            if (decoded != null) BlackHoleThumbCache.put(file, decoded)
            bitmap = decoded
        }
    }
    val bmp = bitmap
    // % sizes: play badge 29% of this thumbnail's smaller side,
    // play icon 16% of it. RoundedCornerShape(50) is already a
    // percent (50% = fully round).
    BoxWithConstraints(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        val cellMin = minOf(maxWidth, maxHeight)
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .size(cellMin * 0.29f)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(cellMin * 0.16f)
            )
        }
    }
}

@Composable
private fun BlackHolePhotoImage(file: File, modifier: Modifier = Modifier) {
    var bitmap by remember(file) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file) {
        bitmap = withContext(Dispatchers.IO) { decodeSampled(file, 1600) }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    } else {
        // % spinner: 11% of this viewer's own smaller side.
        BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
            val cellMin = minOf(maxWidth, maxHeight)
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(cellMin * 0.111f))
        }
    }
}

// ENCRYPTED UPDATE: আগের BitmapFactory.decodeFile() এখানে আর নেই।
// Encrypted ফাইল সরাসরি decode করলে ছবি আসত না, তাই এখন
// BlackHoleManager মেমোরিতে ডিক্রিপ্ট করে Bitmap বানায়।
private fun decodeSampled(file: File, reqSize: Int): Bitmap? {
    return BlackHoleManager.decodeSampledBitmap(file, reqSize)
}
