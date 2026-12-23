package com.calnyx.app.blackhole

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import java.io.File
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

// MEDIA MANAGER (2026-12-23): tapping Add photos / videos /
// documents / audio in Black Hole opens this gallery-like
// manager instead of the system picker. Everything on the
// phone is grouped by folder/album; open an album, select
// files, tap Add - they import into Black Hole exactly like
// picker imports did. "Browse files" keeps the old system
// picker as a fallback (also the only way to reach documents
// Android hides from MediaStore on newer versions).

data class ManagerItem(
    val uri: Uri,
    val name: String,
    val album: String,
    val sizeBytes: Long
)

private fun managerPermissions(category: BlackHoleCategory): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) {
        when (category) {
            BlackHoleCategory.PHOTOS ->
                arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
            BlackHoleCategory.VIDEOS ->
                arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
            BlackHoleCategory.AUDIO ->
                arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
            BlackHoleCategory.DOCUMENTS -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        }
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private fun hasManagerPermission(
    context: Context,
    category: BlackHoleCategory
): Boolean {
    // Documents: MediaStore hides other apps' documents on
    // Android 11+, so the manager scans the filesystem and
    // needs all-files access (2026-12-23 - documents existed
    // in storage but never listed).
    if (category == BlackHoleCategory.DOCUMENTS &&
        Build.VERSION.SDK_INT >= 30
    ) {
        return Environment.isExternalStorageManager()
    }
    return managerPermissions(category).any {
        ContextCompat.checkSelfPermission(context, it) ==
            PackageManager.PERMISSION_GRANTED
    }
}

private fun requestManagerPermission(
    context: Context,
    category: BlackHoleCategory,
    launchRuntime: () -> Unit
) {
    if (category == BlackHoleCategory.DOCUMENTS &&
        Build.VERSION.SDK_INT >= 30
    ) {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + context.packageName)
                )
            )
            return
        } catch (_: Exception) {
        }
        try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            )
            return
        } catch (_: Exception) {
        }
    }
    launchRuntime()
}

// Filesystem document scan (all-files access): walk shared
// storage, document extensions only, grouped by folder.
private val documentExtensions = setOf(
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
    "txt", "csv", "md", "rtf", "odt", "ods", "odp",
    "epub", "zip", "rar", "7z", "tar", "gz"
)

private fun scanDocuments(
    album: String?
): List<ManagerItem> {
    val root = Environment.getExternalStorageDirectory()
        ?: return emptyList()
    val found = mutableListOf<Pair<File, Long>>()
    fun walk(dir: File, depth: Int) {
        if (depth > 6 || found.size >= 5000) return
        val children = try { dir.listFiles() } catch (_: Exception) {
            null
        } ?: return
        for (child in children) {
            if (child.name.startsWith(".")) continue
            if (child.isDirectory) {
                if (child.name == "Android") {
                    // Only Android/media is user-visible content;
                    // data/obb stay untouched.
                    val media = File(child, "media")
                    if (media.isDirectory) walk(media, depth + 1)
                } else {
                    walk(child, depth + 1)
                }
            } else if (child.extension.lowercase() in
                documentExtensions && child.length() > 0
            ) {
                found += child to child.lastModified()
            }
        }
    }
    walk(root, 0)
    return found
        .sortedByDescending { it.second }
        .map { (file, _) ->
            ManagerItem(
                uri = Uri.fromFile(file),
                name = file.name,
                album = file.parentFile?.name ?: "Other",
                sizeBytes = file.length()
            )
        }
        .filter { album == null || it.album == album }
}

data class ManagerAlbum(
    val name: String,
    val count: Int,
    val cover: ManagerItem
)

// Album list first (2026-12-23 optimization): only id + bucket
// are read for the whole phone, full rows load per album when
// it opens - a phone with 10k photos stays fast and light.
private suspend fun loadManagerAlbums(
    context: Context,
    category: BlackHoleCategory
): List<ManagerAlbum> {
    val all = loadManagerItems(context, category, albumOnly = true)
    return all.groupBy { it.album }
        .map { (name, files) -> ManagerAlbum(name, files.size, files.first()) }
        .sortedByDescending { it.count }
}

private suspend fun loadManagerItems(
    context: Context,
    category: BlackHoleCategory,
    album: String? = null,
    albumOnly: Boolean = false
): List<ManagerItem> = withContext(Dispatchers.IO) {
    if (category == BlackHoleCategory.DOCUMENTS &&
        Build.VERSION.SDK_INT >= 30 &&
        Environment.isExternalStorageManager()
    ) {
        return@withContext scanDocuments(album)
    }
    val collection: Uri
    val selection: String?
    val selectionArgs: Array<String>?
    when (category) {
        BlackHoleCategory.PHOTOS -> {
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            selection = null; selectionArgs = null
        }
        BlackHoleCategory.VIDEOS -> {
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            selection = null; selectionArgs = null
        }
        BlackHoleCategory.AUDIO -> {
            collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            selection = null; selectionArgs = null
        }
        BlackHoleCategory.DOCUMENTS -> {
            collection = MediaStore.Files.getContentUri("external")
            val mimes = arrayOf(
                "application/pdf",
                "application/msword",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.ms-powerpoint",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "text/plain",
                "text/csv",
                "text/markdown",
                "application/rtf",
                "application/vnd.oasis.opendocument.text",
                "application/vnd.oasis.opendocument.spreadsheet",
                "application/vnd.oasis.opendocument.presentation",
                "application/epub+zip",
                "application/zip",
                "application/x-zip-compressed",
                "application/x-rar-compressed",
                "application/vnd.rar",
                "application/x-7z-compressed",
                "application/x-tar",
                "application/gzip"
            )
            selection = mimes.joinToString(" OR ") {
                "${MediaStore.Files.FileColumns.MIME_TYPE} = ?"
            }
            selectionArgs = mimes
        }
    }
    var finalSelection: String? = selection
    var finalArgs: Array<String>? = selectionArgs
    if (album != null) {
        val albumSel =
            "${MediaStore.MediaColumns.BUCKET_DISPLAY_NAME} = ?"
        finalSelection = if (selection == null) {
            albumSel
        } else {
            "($selection) AND $albumSel"
        }
        finalArgs = ((selectionArgs?.toList() ?: emptyList()) +
            album).toTypedArray()
    }
    val projection = if (albumOnly) {
        arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
        )
    } else {
        arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH
        )
    }
    val items = mutableListOf<ManagerItem>()
    try {
        context.contentResolver.query(
            collection,
            projection,
            finalSelection,
            finalArgs,
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(
                MediaStore.MediaColumns._ID
            )
            val nameCol = cursor.getColumnIndex(
                MediaStore.MediaColumns.DISPLAY_NAME
            )
            val sizeCol = cursor.getColumnIndex(
                MediaStore.MediaColumns.SIZE
            )
            val bucketCol = cursor.getColumnIndex(
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
            )
            val pathCol = cursor.getColumnIndex(
                MediaStore.MediaColumns.RELATIVE_PATH
            )
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val album = (if (bucketCol >= 0) {
                    cursor.getString(bucketCol)
                } else {
                    null
                }) ?: (if (pathCol >= 0) {
                    cursor.getString(pathCol)
                        ?.trim('/')?.substringAfterLast('/')
                } else {
                    null
                }) ?: "Other"
                items += ManagerItem(
                    uri = ContentUris.withAppendedId(collection, id),
                    name = (if (nameCol >= 0) {
                        cursor.getString(nameCol)
                    } else {
                        null
                    }) ?: "file",
                    album = album.ifBlank { "Other" },
                    sizeBytes = if (sizeCol >= 0) {
                        cursor.getLong(sizeCol)
                    } else {
                        0L
                    }
                )
            }
        }
    } catch (_: Exception) {
    }
    items
}

// Thumbnail memory cache: scrolling back never re-decodes.
private val managerThumbSemaphore =
    kotlinx.coroutines.sync.Semaphore(4)

private val thumbCache =
    android.util.LruCache<String, Bitmap>(300)

private suspend fun loadThumb(
    context: Context,
    item: ManagerItem,
    category: BlackHoleCategory
): Bitmap? {
    thumbCache.get(item.uri.toString())?.let { return it }
    val bmp = withContext(Dispatchers.IO) {
    managerThumbSemaphore.acquire()
    try {
        if (Build.VERSION.SDK_INT >= 29) {
            context.contentResolver.loadThumbnail(
                item.uri, Size(192, 192), null
            )
        } else if (category == BlackHoleCategory.PHOTOS) {
            context.contentResolver.openInputStream(item.uri)?.use {
                BitmapFactory.decodeStream(
                    it, null,
                    BitmapFactory.Options().apply { inSampleSize = 4 }
                )
            }
        } else {
            null
        }
    } catch (_: Exception) {
        null
    } finally {
        managerThumbSemaphore.release()
    }
    }
    if (bmp != null) thumbCache.put(item.uri.toString(), bmp)
    return bmp
}

@Composable
fun MediaManagerScreen(
    category: BlackHoleCategory,
    onClose: () -> Unit,
    onBrowseFiles: () -> Unit,
    onAdd: (List<Uri>) -> Unit
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val onPageColor = colorScheme.onBackground
    val cardBg = colorScheme.surfaceContainer
    val border = colorScheme.outline

    var permissionGranted by remember {
        mutableStateOf(hasManagerPermission(context, category))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionGranted = hasManagerPermission(context, category)
    }
    LaunchedEffect(Unit) {
        if (!permissionGranted) {
            requestManagerPermission(context, category) {
                permissionLauncher.launch(managerPermissions(category))
            }
        }
    }
    // Returning from the all-files-access settings screen
    // refreshes the grant state.
    val lifecycleOwner = androidx.lifecycle.compose
        .LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver {
                _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                permissionGranted =
                    hasManagerPermission(context, category)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val albums by produceState<List<ManagerAlbum>?>(
        initialValue = null, permissionGranted
    ) {
        value = if (permissionGranted) {
            loadManagerAlbums(context, category)
        } else {
            emptyList()
        }
    }
    var openAlbum by remember { mutableStateOf<String?>(null) }
    val albumItems by produceState<List<ManagerItem>?>(
        initialValue = null, openAlbum, permissionGranted
    ) {
        val album = openAlbum
        value = if (album != null && permissionGranted) {
            loadManagerItems(context, category, album = album)
        } else {
            null
        }
    }
    val totalFiles = albums?.sumOf { it.count }
    var selected by remember { mutableStateOf<Set<Uri>>(emptySet()) }
    var searchQuery by remember { mutableStateOf("") }

    BackHandler {
        if (openAlbum != null) openAlbum = null else onClose()
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val minDim = minOf(maxWidth, maxHeight)
        val pad = minDim * 0.044f
        val gap = minDim * 0.028f
        val corner = minDim * 0.044f
        val titleFont = (minDim.value * 0.056f).sp
        val bodyFont = (minDim.value * 0.042f).sp
        val smallFont = (minDim.value * 0.036f).sp

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = gap, vertical = gap)
            ) {
                IconButton(onClick = {
                    if (openAlbum != null) openAlbum = null else onClose()
                }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = onPageColor
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = openAlbum ?: when (category) {
                            BlackHoleCategory.PHOTOS -> "Photo manager"
                            BlackHoleCategory.VIDEOS -> "Video manager"
                            BlackHoleCategory.DOCUMENTS ->
                                "Documents manager"
                            BlackHoleCategory.AUDIO -> "Audio manager"
                        },
                        fontSize = titleFont,
                        fontWeight = FontWeight.Bold,
                        color = onPageColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            albums == null -> "Loading…"
                            openAlbum == null ->
                                "$totalFiles files on this phone"
                            else ->
                                "${albumItems?.size ?: 0} files"
                        },
                        fontSize = smallFont,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onBrowseFiles) {
                    Text("Browse files", fontSize = bodyFont)
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        if (openAlbum == null) "Search folders"
                        else "Search files",
                        fontSize = bodyFont
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = pad)
            )
            Spacer(modifier = Modifier.height(gap))

            when {
                !permissionGranted -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(pad),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            if (category ==
                                BlackHoleCategory.DOCUMENTS
                            ) {
                                "All-files access is needed to " +
                                    "list documents on this phone."
                            } else {
                                "Permission needed to show files " +
                                    "on this phone."
                            },
                            fontSize = bodyFont,
                            color = onPageColor
                        )
                        Spacer(modifier = Modifier.height(gap))
                        Button(onClick = {
                            requestManagerPermission(context, category) {
                                permissionLauncher.launch(
                                    managerPermissions(category)
                                )
                            }
                        }) {
                            Text("Allow", fontSize = bodyFont)
                        }
                        TextButton(onClick = onBrowseFiles) {
                            Text("Browse files instead", fontSize = bodyFont)
                        }
                    }
                }
                albums == null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = onPageColor)
                    }
                }
                albums!!.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(pad),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Nothing found on this phone. " +
                                "Try Browse files.",
                            fontSize = bodyFont,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                openAlbum == null -> {
                    // Album / folder list with cover + count.
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize()
                            .padding(horizontal = pad),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        items(albums!!.filter { searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true) }, key = { it.name }) { albumInfo ->
                            val album = albumInfo.name
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(corner))
                                    .background(cardBg)
                                    .border(
                                        1.dp, border,
                                        RoundedCornerShape(corner)
                                    )
                                    .clickable { openAlbum = album }
                                    .padding(gap)
                            ) {
                                ManagerThumb(
                                    item = albumInfo.cover,
                                    category = category,
                                    modifier = Modifier.fillMaxWidth()
                                        .aspectRatio(1.4f)
                                        .clip(RoundedCornerShape(corner))
                                )
                                Spacer(modifier = Modifier.height(gap))
                                Text(
                                    album,
                                    fontSize = bodyFont,
                                    fontWeight = FontWeight.Bold,
                                    color = onPageColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${albumInfo.count} files",
                                    fontSize = smallFont,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                albumItems == null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = onPageColor)
                    }
                }
                else -> {
                    val albumItems = albumItems!!.filter {
                        searchQuery.isBlank() ||
                            it.name.contains(
                                searchQuery, ignoreCase = true
                            )
                    }
                    if (category == BlackHoleCategory.PHOTOS ||
                        category == BlackHoleCategory.VIDEOS
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.weight(1f)
                                .padding(horizontal = pad),
                            horizontalArrangement =
                                Arrangement.spacedBy(gap / 2),
                            verticalArrangement =
                                Arrangement.spacedBy(gap / 2)
                        ) {
                            items(albumItems, key = { it.uri }) { item ->
                                val isSelected = item.uri in selected
                                Box(
                                    modifier = Modifier.aspectRatio(1f)
                                        .clip(RoundedCornerShape(corner))
                                        .border(
                                            if (isSelected) {
                                                minDim * 0.008f
                                            } else {
                                                1.dp
                                            },
                                            if (isSelected) {
                                                onPageColor
                                            } else {
                                                border
                                            },
                                            RoundedCornerShape(corner)
                                        )
                                        .clickable {
                                            selected = if (isSelected) {
                                                selected - item.uri
                                            } else {
                                                selected + item.uri
                                            }
                                        }
                                ) {
                                    ManagerThumb(
                                        item = item,
                                        category = category,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(gap / 2)
                                                .size(minDim * 0.075f)
                                                .clip(CircleShape)
                                                .background(onPageColor),
                                            contentAlignment =
                                                Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = colorScheme.background,
                                                modifier = Modifier
                                                    .size(minDim * 0.05f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f)
                                .padding(horizontal = pad),
                            verticalArrangement =
                                Arrangement.spacedBy(gap / 2)
                        ) {
                            items(albumItems, key = { it.uri }) { item ->
                                val isSelected = item.uri in selected
                                Row(
                                    verticalAlignment =
                                        Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(corner))
                                        .background(cardBg)
                                        .border(
                                            if (isSelected) {
                                                minDim * 0.008f
                                            } else {
                                                1.dp
                                            },
                                            if (isSelected) {
                                                onPageColor
                                            } else {
                                                border
                                            },
                                            RoundedCornerShape(corner)
                                        )
                                        .clickable {
                                            selected = if (isSelected) {
                                                selected - item.uri
                                            } else {
                                                selected + item.uri
                                            }
                                        }
                                        .padding(gap)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            item.name,
                                            fontSize = bodyFont,
                                            fontWeight = FontWeight.SemiBold,
                                            color = onPageColor,
                                            maxLines = 1,
                                            overflow =
                                                TextOverflow.Ellipsis
                                        )
                                        Text(
                                            formatManagerSize(
                                                item.sizeBytes
                                            ),
                                            fontSize = smallFont,
                                            color = colorScheme
                                                .onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = onPageColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (selected.isNotEmpty()) {
                        Button(
                            onClick = { onAdd(selected.toList()) },
                            modifier = Modifier.fillMaxWidth()
                                .padding(pad)
                                .height(minDim * 0.15f),
                            shape = RoundedCornerShape(corner),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = onPageColor,
                                contentColor = colorScheme.background
                            )
                        ) {
                            Text(
                                "Add ${selected.size} to Black Hole",
                                fontSize = bodyFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagerThumb(
    item: ManagerItem,
    category: BlackHoleCategory,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, item.uri) {
        value = loadThumb(context, item, category)
    }
    Box(
        modifier = modifier.background(
            MaterialTheme.colorScheme.surfaceVariant
        ),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = item.name.substringAfterLast('.', "")
                    .uppercase(Locale.ENGLISH).take(4)
                    .ifBlank { "FILE" },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatManagerSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 ->
        String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 ->
        String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
