// SCREEN RECORD RE-ADD (2026-11-21) - REPLACE SpyScreen.kt.
// The live file had lost the Screen Record mode: Settings had only
// Back/Front camera. This restores the Nov 20 design on the live
// (renamed) file: Settings > Record has Back camera / Front camera /
// Screen Record (full-width below), only ONE active. Mic + Quality
// apply to all three. Start/Stop in the Record card follows the
// active mode, and the 500 ms poll watches BOTH SpyService and
// SpyScreenRecordService, so a recording started from the ball shows
// live here too ("Recording screen - mm:ss"), and Stop here stops it.
// BLUE FILM RENAME + MIC BUTTON + OPTIMIZATION (2026-11-20) -
// REPLACE. (1) The page is "Spy" again (title, "Saved to
// Spy." note, default folder "My Spy" in the Store).
// (2) MICROPHONE BUTTON: a Microphone On/Off toggle in Settings,
// next to Camera and Quality - the video records with sound
// only when the toggle is ON and the permission is granted
// (SpyService.savedMicEnabled). (3) OPTIMIZATION: folder
// covers + video counts are computed once in refreshAll() and
// kept in remembered state - the folders grid used to call
// listVideosInFolder() + folderCount() (disk I/O) for every
// folder on every recomposition, including the 500 ms
// recording-timer ticks. No logic / colour / % change otherwise.
// SCREEN RECORD (2026-11-20) - REPLACE. Settings has ONE
// "Record" section with three buttons: Back camera, Front
// camera, Screen Record (screen = the whole screen via
// MediaProjection, SpyScreenRecordService, same Mic + Quality).
// Only ONE of the three is ever active. The floating ball
// stays during a screen recording and opens the recording
// toolbar (pen / circle / square / triangle / clear / stop).
// Camera recording is unchanged.
// (The separate Mode section is gone - it left a camera
// button highlighted even in Screen mode, which was wrong.)
// THEME VARIABLES VERSION (2026-11-20) - colours only, no logic /
// design / text change: every colour in this file now comes from
// the theme (Color.kt) through MaterialTheme.colorScheme - nothing
// is hardcoded any more. Change a value in Color.kt and this
// screen changes with it. Mapping:
//   pageBg     = colorScheme.background
//   cardBg     = colorScheme.surfaceContainer
//   primary    = colorScheme.onBackground
//   secondary  = colorScheme.onSurfaceVariant
//   cardBorder = colorScheme.outline
//   thumbBg    = colorScheme.surfaceVariant
//   buttonBg   = colorScheme.onSurface
//   buttonText = colorScheme.surface
//   red        = CalNyxRed (same in both themes, like Clipboard;
//                dark was #EF5350 before - now the same deep red)
// darkTheme is still used for the status / navigation bar icons
// (SideEffect below), so it stays as a parameter.
// % VERSION (2026-11-07) - sizes only: every margin, padding,
// width, height, corner, icon and font is now % of the window
// (windowW / windowH / minDim). Only 1.dp hairline borders and
// .sp as the conversion of a % value remain fixed. Swipe
// threshold is 6.7% of minDim. No logic / colour / text change.
// SPY + PLAIN VERSION (2026-11-06) - REPLACE SpyScreen.kt.
//  1. PLAIN: no encryption any more (see SpyStore).
//     Play / thumbnails / Download use the stored .mp4
//     directly. "Damaged" now means the file itself is
//     unreadable, not a decrypt failure.
//  2. RENAMED: the page is now "Spy" (drawer + title).
//  3. DRAWER SWIPE: leftward drag anywhere opens the drawer.
// FILE: app/src/main/java/com/calnyx/app/ui/screens/SpyScreen.kt
// FOLDERS VERSION - replace your old SpyScreen.kt with this file.
// Based on V8.2. Only change: folder Rename + folder Delete.
// Long-press a folder card -> small options card (Rename / Delete).
// Single tap still opens the folder. Video long-press (Move),
// Rename video, Delete video, Play, thumbnails - all unchanged.
// The DEFAULT folder cannot be renamed or deleted (the options
// card says so instead of showing the buttons). B/W only, red
// only for the Delete button, English only.
// REPLACE the V8.1 file. V8.2 - title colour only:
//  The user does not like the red title after all:
//  "blue film title-eo lal color deoa ache, oi lal color
//  ta remove kore shada kalo kor, karon bhalo lagteche
//  na lal." So the "Spy" title is back to the normal
//  theme colour (black in light mode, off-white in dark
//  mode) - the dark-red titleRed is gone. Nothing else
//  changed: status bar match, no "Ready", folders, Play,
//  thumbnails, Rename, Delete, Move, Settings all as in
//  V8.1. The recording dot / "Recording" text / Delete
//  icon stay red - those mark a state, not a title.
// REPLACE the V8 file. V8.1 - compile fix ONLY, no design
// or behaviour change:
//  The build failed on `mutableStateSetOf` (Unresolved
//  reference) - that function only exists in Compose
//  Runtime 1.7+, and this project uses an older Compose.
//  Every other error in the log was a knock-on from that
//  one line (the set had no type, so .add/.remove could
//  not be resolved either). The damaged-names state is now
//  a plain `mutableStateOf<Set<String>>(emptySet())`,
//  which exists in every Compose version: add is
//  `damagedNames = damagedNames + name`, remove is
//  `damagedNames = damagedNames - name`. Same behaviour.
// REPLACE the V7 file. V8 changes - design only, from the
// user's screenshot (light mode, 11:24):
//  1. STATUS BAR MATCH: the top strip (clock, battery %,
//     WiFi, network) was pure white while the page below
//     is off-white cream - they did not match. Fixed two
//     ways: the page background is now drawn FIRST, before
//     the status/navigation bar padding, so it covers the
//     area behind the status bar too; AND the window's
//     status/navigation bar colors are set to the same
//     page background, with light/dark icons chosen for the
//     theme. Same in dark mode (dark page, light icons).
//  2. "Ready" REMOVED from the Record card - the card is
//     just the Start/Stop button now (plus the note when
//     there is one). "Recording - mm:ss" and "Starting..."
//     still show while recording / starting.
//  3. "Spy" title is now DARK RED (#B71C1C) in BOTH
//     dark and light mode - a deep red, same in both.
//  Nothing else changed: folders, Play, thumbnails,
//  Rename, Delete dialog, Move, Settings all as in V7.
// REPLACE the V6 file. V7 changes - from the user's video:
// Play tap gave ZERO feedback (ripple only, no note, no
// Toast, no player even 1.5s later) on BF_20261106_102802:
//  1. That video is the DAMAGED 10:28 file - its thumbnail
//     is the grey Videocam icon, not a real frame, which
//     proves decrypt fails for it. No code can play it.
//     Now such a video is MARKED on its card in red:
//     "Damaged - cannot play", so the user knows BEFORE
//     tapping instead of tapping and getting nothing.
//  2. A failed Play now shows a Toast with the exact reason
//     (visible wherever the user is), as well as the note.
//     "Nothing happens" is no longer possible: every tap
//     answers, success or failure.
//  3. Date and size are on separate lines in the grid card
//     (the video showed "8...." - the size was truncated).
//  4. Play itself is fixed in the Store (V7): the
//     resolveActivity gate is gone, decrypts are serialized.
//  Everything else from V6 is kept: folders grid, New
//  folder, long-press Move, Rename, Delete dialog, camera
//  toggle only in Settings, lifted header.
// REPLACE the V6 file. V6 changes, from the user's message + screenshot:
//  1. DELETE CONFIRM DIALOG: the two-tap "Tap Delete again"
//     is gone. Tapping Delete now opens a small confirmation
//     dialog - "Delete video?" with the video name, Delete
//     (red) and Cancel. Delete only happens on Delete;
//     Cancel closes it and nothing is deleted.
//  2. FOLDERS ARE BACK, AS A GRID: videos live INSIDE
//     folders, never loose on the page. The page first shows
//     the folders as a 2-column grid - each folder card shows
//     its first video's thumbnail as the cover, its name,
//     and how many videos are inside. Tap a folder to open
//     it; inside, the videos are the same thumbnail grid
//     as V5. "+ New folder" creates more folders.
//  3. MOVE: long-press a video card (press and hold) to
//     move it - a small card lists the other folders, tap
//     one and the video moves there. A hint under the
//     folder title says so.
//  4. CAMERA TOGGLE ONLY ONCE: Back/Front was in both the
//     Settings card AND the Record card. It is now only in
//     Settings (with Quality). The Record card is just
//     Ready + Start/Stop.
//  5. Kept from V5: thumbnails, external-only Play (fast,
//     pre-decrypted in the background), Rename, red Delete,
//     lifted header, dark mode, % sizing, no animation.
//     Every Text has an explicit color, every Icon an
//     explicit tint, screenW = maxWidth and
//     screenH = maxHeight captured once.
package com.calnyx.app.spy

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import com.calnyx.app.icons.Download
import androidx.compose.material.icons.filled.Edit
import com.calnyx.app.icons.FiberManualRecord
import com.calnyx.app.icons.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import com.calnyx.app.icons.Stop
import com.calnyx.app.icons.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.media.projection.MediaProjectionManager
import com.calnyx.app.spy.SpyService
import com.calnyx.app.spy.SpyStore
import com.calnyx.app.spy.SpyScreenRecordService
import com.calnyx.app.theme.CalNyxRed
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// combinedClickable (long-press to move) is an experimental
// foundation API - opt in so the build does not fail on it.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpyScreen(
    darkTheme: Boolean,
    onOpenDrawer: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // All colours come from the theme (Color.kt) - see the note at
    // the top of this file. darkTheme is still used below for the
    // status / navigation bar icon colours.
    val colorScheme = MaterialTheme.colorScheme
    val pageBg = colorScheme.background
    val cardBg = colorScheme.surfaceContainer
    val primary = colorScheme.onBackground
    val secondary = colorScheme.onSurfaceVariant
    val cardBorder = colorScheme.outline
    val thumbBg = colorScheme.surfaceVariant
    val buttonBg = colorScheme.onSurface
    val buttonText = colorScheme.surface
    val red = CalNyxRed
    // No red title any more - the user does not like red
    // on the title. It uses the normal theme colour now.

    // Status bar + navigation bar match the page background:
    // the top strip (clock, battery, WiFi, network) must be
    // the same colour as the page below it, in both themes,
    // with icons light in dark mode and dark in light mode.
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = pageBg.toArgb()
            window.navigationBarColor = pageBg.toArgb()
            val controller = WindowInsetsControllerCompat(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    var isRecording by remember { mutableStateOf(SpyService.isRecording) }
    var isStarting by remember { mutableStateOf(SpyService.isStarting) }
    var elapsedSec by remember { mutableStateOf(0L) }
    var note by remember { mutableStateOf<String?>(null) }
    var deleteFile by remember { mutableStateOf<File?>(null) }
    var facing by remember { mutableStateOf(SpyService.savedFacing(context)) }
    var quality by remember { mutableStateOf(SpyService.savedQuality(context)) }
    // MIC BUTTON (2026-11-20): the user's choice, saved in
    // SharedPreferences. The video records with sound only
    // when this is ON and the permission is granted.
    var micOn by remember { mutableStateOf(SpyService.savedMicEnabled(context)) }
    // SCREEN RECORD (2026-11-20): "camera" or "screen", saved.
    // Mic + Quality below apply to both modes.
    var recordMode by remember { mutableStateOf(SpyScreenRecordService.savedMode(context)) }
    var isScreenRecording by remember { mutableStateOf(SpyScreenRecordService.isRecording) }
    // True between tapping Start (screen mode) and the system
    // dialog answering - the button stays disabled meanwhile.
    var waitingProjection by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var folders by remember { mutableStateOf(SpyStore.listFolders(context)) }
    // OPTIMIZATION (2026-11-20): folder covers + video counts,
    // computed once here (first composition) and kept fresh by
    // refreshAll(). The folders grid reads these instead of
    // calling listVideosInFolder() + folderCount() (disk I/O)
    // for every folder on every recomposition.
    // Filled by refreshAll() on the IO thread (2026-12-21) -
    // first composition no longer scans every folder on the
    // main thread.
    var folderCovers by remember { mutableStateOf<Map<String, File?>>(emptyMap()) }
    var folderCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var currentFolder by remember { mutableStateOf<String?>(null) }
    var videos by remember { mutableStateOf<List<File>>(emptyList()) }
    var newFolderName by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var moveFile by remember { mutableStateOf<File?>(null) }
    var renameFile by remember { mutableStateOf<File?>(null) }
    var renameText by remember { mutableStateOf("") }
    // FOLDERS: long-press a folder card opens the options card.
    var folderOptions by remember { mutableStateOf<String?>(null) }
    var folderToRename by remember { mutableStateOf<String?>(null) }
    var renameFolderText by remember { mutableStateOf("") }
    var folderToDelete by remember { mutableStateOf<String?>(null) }
    val thumbBitmaps = remember { mutableStateMapOf<String, ImageBitmap>() }
    // Videos whose decrypt failed in the background prep -
    // shown as "Damaged - cannot play" on their card.
    // Plain Set state on purpose: mutableStateSetOf needs
    // Compose Runtime 1.7+, this project is older.
    var damagedNames by remember { mutableStateOf<Set<String>>(emptySet()) }

    // OPTIMIZATION (2026-12-21): the disk scan runs on IO and
    // only the finished lists land on the main thread, so
    // opening this page / finishing a recording never janks,
    // however many videos are stored.
    fun refreshAll() {
        val folderAtCall = currentFolder
        scope.launch(Dispatchers.IO) {
            val newFolders = SpyStore.listFolders(context)
            val newVideos = if (folderAtCall != null) {
                SpyStore.listVideosInFolder(context, folderAtCall)
            } else {
                emptyList()
            }
            val newCovers = newFolders.associateWith {
                SpyStore.listVideosInFolder(context, it).firstOrNull()
            }
            val newCounts = newFolders.associateWith { SpyStore.folderCount(context, it) }
            withContext(Dispatchers.Main) {
                folders = newFolders
                // Do not overwrite the list if the user already
                // moved to another folder while scanning.
                if (currentFolder == folderAtCall) videos = newVideos
                folderCovers = newCovers
                folderCounts = newCounts
            }
        }
    }

    fun openFolder(folder: String) {
        currentFolder = folder
        moveFile = null
        renameFile = null
        deleteFile = null
        folderOptions = null
        folderToRename = null
        folderToDelete = null
        videos = emptyList()
        scope.launch(Dispatchers.IO) {
            val loaded = SpyStore.listVideosInFolder(context, folder)
            withContext(Dispatchers.Main) {
                if (currentFolder == folder) videos = loaded
            }
        }
    }

    // MIC: Camera + Microphone are asked together, so a Spy video
    // records with sound. If the mic is denied, the video still
    // records - silently - and the note says so, instead of the
    // recording silently having no sound.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val cameraOk = result[Manifest.permission.CAMERA] == true
        val micOk = result[Manifest.permission.RECORD_AUDIO] == true
        if (cameraOk) {
            SpyService.start(context, facing)
            note = if (micOk) {
                null
            } else {
                "Microphone permission was not given - this video will have no sound."
            }
        } else {
            note = "Camera permission was not given."
        }
    }

    // SCREEN RECORD: the system asks once per recording, with
    // its own dialog (Android's rule - it cannot be skipped).
    // OK = the service starts with the granted token; anything
    // else = the recording does not start.
    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        waitingProjection = false
        val projectionData = result.data
        if (result.resultCode == Activity.RESULT_OK && projectionData != null) {
            SpyScreenRecordService.start(context, result.resultCode, projectionData, micOn, quality)
            note = null
        } else {
            note = "Screen recording was not allowed."
        }
    }

    fun startRecording() {
        if (isRecording || isStarting || waitingProjection) return
        if (recordMode == "screen") {
            // Screen mode: ask the system for a capture token.
            val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            waitingProjection = true
            try {
                projectionLauncher.launch(manager.createScreenCaptureIntent())
            } catch (_: Exception) {
                waitingProjection = false
                note = "Screen recording is not available on this phone."
            }
            return
        }
        val cameraOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (cameraOk) {
            SpyService.start(context, facing)
            note = if (micOk) {
                null
            } else {
                "Microphone permission was not given - this video will have no sound."
            }
        } else {
            // Notifications ride along on Android 13+ so the
            // recording status notification can show; denied is
            // fine, recording still runs.
            val toAsk = mutableListOf(
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO
            )
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                toAsk.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permissionLauncher.launch(toAsk.toTypedArray())
        }
    }

    // External player only. The decrypted temp is usually
    // already prepared by the background prep below, so this
    // is just FileProvider + startActivity - instant.
    // A failed Play ALWAYS answers with a Toast (visible
    // wherever the user is) as well as the note - a tap
    // must never silently do nothing.
    fun playFile(file: File) {
        scope.launch(Dispatchers.IO) {
            val err = SpyStore.playVideoError(context, file)
            withContext(Dispatchers.Main) {
                val message = when (err) {
                    null -> null
                    "no_file" -> "Video file is missing."
                    "no_fileprovider" -> "FileProvider path is missing. Replace res/xml/file_paths.xml with the merged one."
                    "no_player" -> "No video player app found on this phone."
                    else -> "Player could not be started."
                }
                note = message
                if (message != null) {
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun downloadFile(file: File) {
        note = "Downloading..."
        scope.launch(Dispatchers.IO) {
            val ok = SpyStore.exportToGallery(context, file)
            withContext(Dispatchers.Main) {
                note = if (ok) "Downloaded to Movies / CalNyx." else "Download failed."
            }
        }
    }

    LaunchedEffect(Unit) { refreshAll() }

    LaunchedEffect(Unit) {
        var wasRecording = false
        while (true) {
            val camRec = SpyService.isRecording
            val scrRec = SpyScreenRecordService.isRecording
            val rec = camRec || scrRec
            val starting = SpyService.isStarting || SpyScreenRecordService.isStarting
            if (rec != isRecording) isRecording = rec
            if (starting != isStarting) isStarting = starting
            if (scrRec != isScreenRecording) isScreenRecording = scrRec
            if (rec) {
                val startedAt = if (scrRec) SpyScreenRecordService.startedAtMillis
                else SpyService.startedAtMillis
                elapsedSec = (System.currentTimeMillis() - startedAt) / 1000
            } else if (wasRecording) {
                elapsedSec = 0L
                refreshAll()
                note = "Saved to Third Eye."
            }
            wasRecording = rec
            delay(1000)
        }
    }

    // Background prep, once per video: check the file reads
    // (so Play is instant later) + make a thumbnail frame.
    // In the folders view it preps the first video of each
    // folder (the folder cover); inside a folder it preps
    // every video there. Nothing here blocks the UI.
    LaunchedEffect(videos, folders, currentFolder) {
        withContext(Dispatchers.IO) {
            val targets = if (currentFolder != null) {
                videos
            } else {
                folders.mapNotNull { SpyStore.listVideosInFolder(context, it).firstOrNull() }
            }
            for (file in targets) {
                val name = SpyStore.displayName(file)
                if (thumbBitmaps.containsKey(name) || damagedNames.contains(name)) continue
                // If the file itself is missing / empty the
                // video is damaged and can never play - mark
                // it on the card instead of letting the user
                // tap it and get nothing.
                val tmp = SpyStore.prepareTemp(context, file)
                if (tmp == null) {
                    withContext(Dispatchers.Main) { damagedNames = damagedNames + name }
                    continue
                }
                val thumb = SpyStore.prepareThumbnail(context, file)
                if (thumb != null) {
                    val bmp = BitmapFactory.decodeFile(thumb.absolutePath)?.asImageBitmap()
                    if (bmp != null) {
                        withContext(Dispatchers.Main) { thumbBitmaps[name] = bmp }
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        // Background FIRST, then the bar paddings: the page
        // colour covers the area behind the status bar too,
        // so the top strip matches the page below it.
        modifier = Modifier.fillMaxSize()
            .background(pageBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val screenW = maxWidth
        val screenH = maxHeight
        val minDim = minOf(screenW, screenH)
        // % sizes, all of minDim (minDim ~360.dp on a phone, so
        // 28.sp = 7.8%, 18.sp = 5.0%, 16.sp = 4.4%, 14.sp = 3.9%).
        val cornerCard = minDim * 0.044f
        val cornerBtn = minDim * 0.033f
        val fTitle = (minDim * 0.078f).value.sp
        val fSection = (minDim * 0.050f).value.sp
        val fCard = (minDim * 0.044f).value.sp
        val fBtn = (minDim * 0.042f).value.sp
        val fBody = (minDim * 0.039f).value.sp
        val fSmall = (minDim * 0.036f).value.sp
        val fCount = (minDim * 0.033f).value.sp
        val fMeta = (minDim * 0.031f).value.sp
        val padX = screenW * 0.04f
        val padY = screenH * 0.015f
        val gap = screenH * 0.015f
        val cardPad = screenW * 0.035f
        val iconBox = screenW * 0.13f
        val thumbH = screenW * 0.30f
        val actionBtn = minDim * 0.10f

        // DRAWER SWIPE (universal rule, 2026-11-06): a LEFTWARD
        // drag anywhere on this screen opens the app drawer.
        // Rightward drags are not consumed here. A tap (no real
        // movement) does nothing, so buttons still work.
        // Threshold is 6.7% of minDim; keyed on minDim so the
        // detector restarts with a new threshold on resize.
        val drawerSwipe = Modifier.pointerInput(minDim) {
            val thresholdPx = (minDim * 0.067f).toPx()
            var totalDx = 0f
            var done = false
            detectHorizontalDragGestures(
                onDragStart = { totalDx = 0f; done = false },
                onDragEnd = { totalDx = 0f; done = false },
                onDragCancel = { totalDx = 0f; done = false },
                onHorizontalDrag = { change, dragAmount ->
                    if (done) return@detectHorizontalDragGestures
                    totalDx += dragAmount
                    if (totalDx < -thresholdPx) {
                        done = true
                        onOpenDrawer()
                        change.consume()
                    }
                }
            )
        }

        Column(
            modifier = Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = padX)
                .then(drawerSwipe),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            // TOP HEADER - no spacer above it, no top padding.
            // Settings on the LEFT, title next to it.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(iconBox)
                        .clip(CircleShape)
                        .background(thumbBg)
                        .clickable { showSettings = !showSettings },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = primary,
                        modifier = Modifier.size(iconBox * 0.55f)
                    )
                }
                Spacer(modifier = Modifier.width(screenW * 0.03f))
                Text(
                    "Third Eye",
                    fontWeight = FontWeight.Bold,
                    fontSize = fTitle,
                    color = primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            // SETTINGS CARD - camera toggle lives ONLY here now.
            if (showSettings) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(cornerCard))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(cornerCard))
                        .padding(cardPad),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    Text("Settings", fontWeight = FontWeight.Bold, fontSize = fSection, color = primary)
                    // RECORD (2026-11-20): ONE section, three
                    // buttons - Back camera, Front camera, Screen
                    // Record. Only one is ever active: a camera
                    // button counts only when the mode is camera,
                    // Screen counts only when the mode is screen.
                    // Mic + Quality below apply to all three.
                    Text("Record", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = primary)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(if (recordMode == "camera" && facing == CameraCharacteristics.LENS_FACING_BACK) buttonBg else cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                                .clickable(enabled = !isRecording && !isStarting) {
                                    recordMode = "camera"
                                    SpyScreenRecordService.saveMode(context, "camera")
                                    facing = CameraCharacteristics.LENS_FACING_BACK
                                    SpyService.saveFacing(context, facing)
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Back camera", fontWeight = FontWeight.SemiBold, fontSize = fBody,
                                color = if (recordMode == "camera" && facing == CameraCharacteristics.LENS_FACING_BACK) buttonText else primary)
                        }
                        Spacer(modifier = Modifier.width(screenW * 0.02f))
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(if (recordMode == "camera" && facing == CameraCharacteristics.LENS_FACING_FRONT) buttonBg else cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                                .clickable(enabled = !isRecording && !isStarting) {
                                    recordMode = "camera"
                                    SpyScreenRecordService.saveMode(context, "camera")
                                    facing = CameraCharacteristics.LENS_FACING_FRONT
                                    SpyService.saveFacing(context, facing)
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Front camera", fontWeight = FontWeight.SemiBold, fontSize = fBody,
                                color = if (recordMode == "camera" && facing == CameraCharacteristics.LENS_FACING_FRONT) buttonText else primary)
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(cornerBtn))
                            .background(if (recordMode == "screen") buttonBg else cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                            .clickable(enabled = !isRecording && !isStarting) {
                                recordMode = "screen"
                                SpyScreenRecordService.saveMode(context, "screen")
                            }
                            .padding(vertical = padY),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Screen Record", fontWeight = FontWeight.SemiBold, fontSize = fBody,
                            color = if (recordMode == "screen") buttonText else primary)
                    }
                    Text("Quality", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = primary)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(if (quality == 720) buttonBg else cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                                .clickable(enabled = !isRecording && !isStarting) {
                                    quality = 720
                                    SpyService.saveQuality(context, 720)
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("720p", fontWeight = FontWeight.SemiBold, fontSize = fBody,
                                color = if (quality == 720) buttonText else primary)
                        }
                        Spacer(modifier = Modifier.width(screenW * 0.02f))
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(if (quality == 1080) buttonBg else cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                                .clickable(enabled = !isRecording && !isStarting) {
                                    quality = 1080
                                    SpyService.saveQuality(context, 1080)
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("1080p", fontWeight = FontWeight.SemiBold, fontSize = fBody,
                                color = if (quality == 1080) buttonText else primary)
                        }
                    }
                    // MICROPHONE BUTTON (2026-11-20): On = the video
                    // records WITH sound (when the permission is
                    // granted); Off = silent video. Same two-box
                    // style as Camera and Quality, same rule:
                    // cannot change while a recording runs.
                    Text("Microphone", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = primary)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(if (micOn) buttonBg else cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                                .clickable(enabled = !isRecording && !isStarting) {
                                    micOn = true
                                    SpyService.saveMicEnabled(context, true)
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("On", fontWeight = FontWeight.SemiBold, fontSize = fBody,
                                color = if (micOn) buttonText else primary)
                        }
                        Spacer(modifier = Modifier.width(screenW * 0.02f))
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(if (!micOn) buttonBg else cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                                .clickable(enabled = !isRecording && !isStarting) {
                                    micOn = false
                                    SpyService.saveMicEnabled(context, false)
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Off", fontWeight = FontWeight.SemiBold, fontSize = fBody,
                                color = if (!micOn) buttonText else primary)
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(cornerBtn))
                            .background(buttonBg)
                            .clickable { showSettings = false }
                            .padding(vertical = padY),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Done", fontWeight = FontWeight.SemiBold, fontSize = fBtn, color = buttonText)
                    }
                }
            }

            // RECORD CARD - no camera toggle here any more.
            Column(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(cornerCard))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(cornerCard))
                    .padding(cardPad),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                // No "Ready" text any more - the card is just
                // the Start/Stop button. Recording / Starting
                // still show their status while they run.
                if (isRecording || isStarting) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (isRecording) {
                                if (isScreenRecording) "Recording screen - ${formatElapsed(elapsedSec)}"
                                else "Recording - ${formatElapsed(elapsedSec)}"
                            } else "Starting...",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = fCard,
                            color = if (isRecording) red else primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isRecording) {
                            Box(modifier = Modifier.size(screenW * 0.03f).clip(CircleShape).background(red))
                        }
                    }
                }
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(cornerBtn))
                        .background(buttonBg)
                        .clickable(enabled = !isStarting && !waitingProjection) {
                            if (isRecording) {
                                if (isScreenRecording) SpyScreenRecordService.stop(context)
                                else SpyService.stop(context)
                            } else startRecording()
                        }
                        .padding(vertical = padY * 1.2f),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                            contentDescription = null,
                            modifier = Modifier.size(screenW * 0.06f),
                            tint = if (isRecording) red else buttonText
                        )
                        Spacer(modifier = Modifier.width(screenW * 0.025f))
                        Text(
                            if (isRecording) "Stop Recording"
                            else if (recordMode == "screen") "Start Screen Recording"
                            else "Start Recording",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = fCard,
                            color = buttonText,
                            maxLines = 1
                        )
                    }
                }
                if (note != null) {
                    Text(note!!, fontSize = fSmall, fontWeight = FontWeight.SemiBold, color = primary,
                        maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }

            // RENAME CARD
            if (renameFile != null) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(cornerCard))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(cornerCard))
                        .padding(cardPad),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    Text("Rename video", fontWeight = FontWeight.Bold, fontSize = fCard, color = primary)
                    BasicTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = primary, fontSize = fBody),
                        decorationBox = { inner ->
                            if (renameText.isEmpty()) {
                                Text("Video name", fontSize = fBody, color = secondary)
                            }
                            inner()
                        },
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(cornerBtn))
                            .background(thumbBg)
                            .padding(horizontal = screenW * 0.03f, vertical = padY)
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(buttonBg)
                                .clickable {
                                    scope.launch(Dispatchers.IO) {
                                        val renamed = SpyStore.renameVideo(context, renameFile!!, renameText)
                                        withContext(Dispatchers.Main) {
                                            if (renamed != null) {
                                                thumbBitmaps.remove(SpyStore.displayName(renameFile!!))
                                                damagedNames = damagedNames - SpyStore.displayName(renameFile!!)
                                                renameFile = null
                                                renameText = ""
                                                refreshAll()
                                                note = "Renamed."
                                            } else {
                                                note = "Could not rename. Use a different name."
                                            }
                                        }
                                    }
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Save", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = buttonText)
                        }
                        Spacer(modifier = Modifier.width(screenW * 0.02f))
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                                .clickable { renameFile = null; renameText = "" }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = primary)
                        }
                    }
                }
            }

            // MOVE CARD - opened by long-pressing a video card.
            if (moveFile != null) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(cornerCard))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(cornerCard))
                        .padding(cardPad),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    Text("Move to folder", fontWeight = FontWeight.Bold, fontSize = fCard, color = primary)
                    Text(
                        SpyStore.displayName(moveFile!!),
                        fontSize = fSmall, color = secondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    folders.filter { it != currentFolder }.forEach { target ->
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(buttonBg)
                                .clickable {
                                    scope.launch(Dispatchers.IO) {
                                        val ok = SpyStore.moveVideo(context, moveFile!!, target)
                                        withContext(Dispatchers.Main) {
                                            moveFile = null
                                            refreshAll()
                                            note = if (ok) "Moved to $target." else "Move failed."
                                        }
                                    }
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(target, fontWeight = FontWeight.SemiBold, fontSize = fBody,
                                color = buttonText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(cornerBtn))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                            .clickable { moveFile = null }
                            .padding(vertical = padY),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = primary)
                    }
                }
            }

            // FOLDER OPTIONS CARD - opened by long-pressing a folder card.
            // Same small-card style as the Move card. Rename and Delete
            // are hidden for the DEFAULT folder (it cannot be renamed
            // or deleted) - a note says so instead.
            if (folderOptions != null) {
                val folder = folderOptions!!
                val isDefault = folder == SpyStore.DEFAULT_FOLDER
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(cornerCard))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(cornerCard))
                        .padding(cardPad),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    Text(folder, fontWeight = FontWeight.Bold, fontSize = fCard, color = primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (isDefault) {
                        Text(
                            "The default folder cannot be renamed or deleted.",
                            fontSize = fSmall, color = secondary
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(buttonBg)
                                .clickable {
                                    folderToRename = folder
                                    renameFolderText = folder
                                    folderOptions = null
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Rename", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = buttonText)
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(cardBg)
                                .border(1.dp, red, RoundedCornerShape(cornerBtn))
                                .clickable { folderToDelete = folder; folderOptions = null }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Delete", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = red)
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(cornerBtn))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                            .clickable { folderOptions = null }
                            .padding(vertical = padY),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = primary)
                    }
                }
            }

            // RENAME FOLDER CARD - opened from the folder options card.
            // Same style as the "Rename video" card, same Save/Cancel.
            if (folderToRename != null) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(cornerCard))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(cornerCard))
                        .padding(cardPad),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    Text("Rename folder", fontWeight = FontWeight.Bold, fontSize = fCard, color = primary)
                    BasicTextField(
                        value = renameFolderText,
                        onValueChange = { renameFolderText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = primary, fontSize = fBody),
                        decorationBox = { inner ->
                            if (renameFolderText.isEmpty()) {
                                Text("Folder name", fontSize = fBody, color = secondary)
                            }
                            inner()
                        },
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(cornerBtn))
                            .background(thumbBg)
                            .padding(horizontal = screenW * 0.03f, vertical = padY)
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(buttonBg)
                                .clickable {
                                    val oldName = folderToRename!!
                                    scope.launch(Dispatchers.IO) {
                                        val ok = SpyStore.renameFolder(context, oldName, renameFolderText)
                                        withContext(Dispatchers.Main) {
                                            if (ok) {
                                                if (currentFolder == oldName) currentFolder = null
                                                folderToRename = null
                                                renameFolderText = ""
                                                refreshAll()
                                                note = "Folder renamed."
                                            } else {
                                                note = "Could not rename folder."
                                            }
                                        }
                                    }
                                }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Save", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = buttonText)
                        }
                        Spacer(modifier = Modifier.width(screenW * 0.02f))
                        Box(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(cornerBtn))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                                .clickable { folderToRename = null; renameFolderText = "" }
                                .padding(vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = primary)
                        }
                    }
                }
            }

            if (currentFolder == null) {
                // FOLDERS GRID VIEW
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Folders",
                        fontWeight = FontWeight.Bold,
                        fontSize = fSection,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${folders.size} folders",
                        fontSize = fCount,
                        color = secondary,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(cornerBtn))
                        .background(buttonBg)
                        .clickable { showCreate = !showCreate }
                        .padding(vertical = padY),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (showCreate) "Cancel" else "+ New folder",
                        fontWeight = FontWeight.SemiBold, fontSize = fBody, color = buttonText)
                }
                if (showCreate) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(cornerBtn))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(cornerBtn))
                            .padding(cardPad),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            singleLine = true,
                            textStyle = TextStyle(color = primary, fontSize = fBody),
                            decorationBox = { inner ->
                                if (newFolderName.isEmpty()) {
                                    Text("Folder name", fontSize = fBody, color = secondary)
                                }
                                inner()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(screenW * 0.02f))
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(cornerBtn))
                                .background(buttonBg)
                                .clickable {
                                    if (SpyStore.createFolder(context, newFolderName)) {
                                        newFolderName = ""
                                        showCreate = false
                                        refreshAll()
                                        note = "Folder created."
                                    } else {
                                        note = "Could not create folder. Use a different name."
                                    }
                                }
                                .padding(horizontal = screenW * 0.04f, vertical = padY),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Create", fontWeight = FontWeight.SemiBold, fontSize = fBody, color = buttonText)
                        }
                    }
                }
                if (folders.isEmpty()) {
                    Text("No folders yet.", fontSize = fBody, color = secondary)
                }
                folders.chunked(2).forEach { rowFolders ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(screenW * 0.02f)
                    ) {
                        rowFolders.forEach { folder ->
                            val first = folderCovers[folder]
                            val cover = first?.let { thumbBitmaps[SpyStore.displayName(it)] }
                            Column(
                                modifier = Modifier.weight(1f)
                                    .clip(RoundedCornerShape(cornerCard))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(cornerCard))
                                    .combinedClickable(
                                        onClick = { openFolder(folder) },
                                        onLongClick = { folderOptions = folder }
                                    )
                            ) {
                                if (cover != null) {
                                    Image(
                                        cover,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(thumbH)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxWidth()
                                            .height(thumbH)
                                            .background(thumbBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Folder,
                                            contentDescription = null,
                                            tint = secondary,
                                            modifier = Modifier.size(screenW * 0.12f)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(screenW * 0.025f),
                                    verticalArrangement = Arrangement.spacedBy(screenH * 0.004f)
                                ) {
                                    Text(
                                        folder,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = fBody,
                                        color = primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${folderCounts[folder] ?: 0} videos",
                                        fontSize = fCount,
                                        color = secondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (rowFolders.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                // INSIDE A FOLDER - VIDEOS GRID
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { currentFolder = null; moveFile = null; renameFile = null; deleteFile = null; refreshAll() },
                        modifier = Modifier.size(actionBtn)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back to folders", tint = primary)
                    }
                    Text(
                        currentFolder!!,
                        fontWeight = FontWeight.Bold,
                        fontSize = fSection,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${videos.size} videos",
                        fontSize = fCount,
                        color = secondary,
                        maxLines = 1
                    )
                }
                Text(
                    "Long-press a video to move it to another folder.",
                    fontSize = fCount,
                    color = secondary,
                    maxLines = 2
                )
                if (videos.isEmpty()) {
                    Text("No videos in this folder yet.", fontSize = fBody, color = secondary)
                }
                videos.chunked(2).forEach { rowVideos ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(screenW * 0.02f)
                    ) {
                        rowVideos.forEach { file ->
                            val name = SpyStore.displayName(file)
                            Column(
                                modifier = Modifier.weight(1f)
                                    .clip(RoundedCornerShape(cornerCard))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(cornerCard))
                                    .combinedClickable(
                                        onClick = { playFile(file) },
                                        onLongClick = { moveFile = file }
                                    )
                            ) {
                                val bmp = thumbBitmaps[name]
                                if (bmp != null) {
                                    Image(
                                        bmp,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(thumbH)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxWidth()
                                            .height(thumbH)
                                            .background(thumbBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Videocam,
                                            contentDescription = null,
                                            tint = secondary,
                                            modifier = Modifier.size(screenW * 0.12f)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(screenW * 0.025f),
                                    verticalArrangement = Arrangement.spacedBy(screenH * 0.004f)
                                ) {
                                    Text(
                                        name,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = fCount,
                                        color = primary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        SpyStore.displayDate(file),
                                        fontSize = fMeta,
                                        color = secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        SpyStore.sizeText(file),
                                        fontSize = fMeta,
                                        color = secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (damagedNames.contains(name)) {
                                        Text(
                                            "Damaged - cannot play",
                                            fontSize = fMeta,
                                            fontWeight = FontWeight.SemiBold,
                                            color = red,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { playFile(file) },
                                            modifier = Modifier.size(actionBtn)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = primary)
                                        }
                                        IconButton(
                                            onClick = { downloadFile(file) },
                                            modifier = Modifier.size(actionBtn)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = "Download to gallery", tint = primary)
                                        }
                                        IconButton(
                                            onClick = {
                                                renameFile = file
                                                renameText = name
                                            },
                                            modifier = Modifier.size(actionBtn)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Rename", tint = primary)
                                        }
                                        IconButton(
                                            onClick = { deleteFile = file },
                                            modifier = Modifier.size(actionBtn)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = red)
                                        }
                                    }
                                }
                            }
                        }
                        if (rowVideos.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(padY))
        }

        // DELETE CONFIRM DIALOG
        if (deleteFile != null) {
            AlertDialog(
                onDismissRequest = { deleteFile = null },
                title = {
                    Text(
                        "Delete video?",
                        fontWeight = FontWeight.Bold,
                        fontSize = fSection,
                        color = primary
                    )
                },
                text = {
                    Text(
                        SpyStore.displayName(deleteFile!!) + " will be deleted.",
                        fontSize = fBody,
                        color = secondary
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val file = deleteFile!!
                        val name = SpyStore.displayName(file)
                        if (SpyStore.deleteVideo(context, file)) {
                            thumbBitmaps.remove(name)
                            damagedNames = damagedNames - name
                            note = "Deleted."
                            refreshAll()
                        } else {
                            note = "Delete failed."
                        }
                        deleteFile = null
                    }) {
                        Text("Delete", fontWeight = FontWeight.Bold, fontSize = fBtn, color = red)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteFile = null }) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = fBtn, color = primary)
                    }
                },
                containerColor = cardBg,
                titleContentColor = primary,
                textContentColor = secondary
            )
        }

        // DELETE FOLDER CONFIRM DIALOG - same style as "Delete video?",
        // but the text states how many videos go with the folder.
        if (folderToDelete != null) {
            val folder = folderToDelete!!
            val count = SpyStore.folderCount(context, folder)
            AlertDialog(
                onDismissRequest = { folderToDelete = null },
                title = {
                    Text(
                        "Delete folder?",
                        fontWeight = FontWeight.Bold,
                        fontSize = fSection,
                        color = primary
                    )
                },
                text = {
                    Text(
                        if (count == 1) "$folder will be deleted with its 1 video."
                        else "$folder will be deleted with its $count videos.",
                        fontSize = fBody,
                        color = secondary
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (SpyStore.deleteFolder(context, folder)) {
                            if (currentFolder == folder) currentFolder = null
                            note = "Folder deleted."
                            refreshAll()
                        } else {
                            note = "Delete failed."
                        }
                        folderToDelete = null
                    }) {
                        Text("Delete", fontWeight = FontWeight.Bold, fontSize = fBtn, color = red)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { folderToDelete = null }) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold, fontSize = fBtn, color = primary)
                    }
                },
                containerColor = cardBg,
                titleContentColor = primary,
                textContentColor = secondary
            )
        }
    }
}

private fun formatElapsed(totalSec: Long): String {
    val m = totalSec / 60
    val s = totalSec % 60
    return "%02d:%02d".format(m, s)
}
