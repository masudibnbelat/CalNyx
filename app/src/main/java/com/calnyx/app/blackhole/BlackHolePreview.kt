package com.calnyx.app.blackhole

// In-app preview (2026-12-23): photo / video / audio /
// documents open INSIDE Black Hole, smoothly, offline.
//  - Photo: sampled decode + pinch zoom / pan
//  - Video: VideoView with controls, autoplay
//  - Audio: MediaPlayer with play/pause + seek
//  - PDF: PdfRenderer pages, rendered lazily per page
//  - Text: read capped, scrollable
//  - Anything else: info + Open with another app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.calnyx.app.icons.Pause
import androidx.compose.material.icons.filled.PlayArrow
import com.calnyx.app.icons.Description
import com.calnyx.app.icons.MusicNote
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun extOf(file: File): String =
    file.extension.lowercase()

@Composable
fun BlackHolePreviewScreen(
    file: File,
    category: BlackHoleCategory,
    onClose: () -> Unit,
    onOpenExternal: () -> Unit
) {
    BackHandler { onClose() }
    val bg = MaterialTheme.colorScheme.background
    val onPage = MaterialTheme.colorScheme.onBackground

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(bg)
    ) {
        val w = maxWidth
        val h = maxHeight
        val minDim = minOf(w, h)
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = w * 0.03f, vertical = h * 0.012f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = onPage,
                        modifier = Modifier.size(minDim * 0.065f)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        file.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (minDim.value * 0.045f).sp,
                        color = onPage
                    )
                    Text(
                        BlackHoleManager.fileSizeString(file),
                        fontSize = (minDim.value * 0.035f).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    category == BlackHoleCategory.PHOTOS ->
                        PhotoPreview(file)
                    category == BlackHoleCategory.VIDEOS ->
                        VideoPreview(file)
                    category == BlackHoleCategory.AUDIO ->
                        AudioPreview(file)
                    extOf(file) == "pdf" -> PdfPreview(file)
                    extOf(file) in setOf("txt", "md", "log", "csv", "json") ->
                        TextPreview(file)
                    else -> OtherPreview(file, onOpenExternal)
                }
            }
        }
    }
}

@Composable
private fun PhotoPreview(file: File) {
    var bitmap by remember(file) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file) {
        // Thumbnail first (instant), full size right after.
        bitmap = withContext(Dispatchers.IO) {
            BlackHoleManager.decodeSampledBitmap(file, 256)
        }
        val full = withContext(Dispatchers.IO) {
            BlackHoleManager.decodeSampledBitmap(file, 1280)
        }
        if (full != null) bitmap = full
    }
    val bmp = bitmap
    if (bmp == null) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        return
    }
    var scale by remember(file) { mutableFloatStateOf(1f) }
    var offset by remember(file) { mutableStateOf(Offset.Zero) }
    Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(file) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    offset = if (scale > 1f) offset + pan else Offset.Zero
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }
    )
}

@Composable
private fun VideoPreview(file: File) {
    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                setVideoPath(file.absolutePath)
                val controller = MediaController(ctx)
                controller.setAnchorView(this)
                setMediaController(controller)
                setOnPreparedListener { it.start() }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun AudioPreview(file: File) {
    // prepareAsync: prepare() on the main thread janked the
    // preview open for big audio files.
    var player by remember(file) { mutableStateOf<MediaPlayer?>(null) }
    var playerReady by remember(file) { mutableStateOf(false) }
    LaunchedEffect(file) {
        try {
            val mp = MediaPlayer()
            mp.setDataSource(file.absolutePath)
            mp.setOnPreparedListener { playerReady = true }
            mp.prepareAsync()
            player = mp
        } catch (_: Exception) {
            player = null
        }
    }
    DisposableEffect(file) {
        onDispose {
            try { player?.release() } catch (_: Exception) {}
        }
    }
    val mp = player
    if (mp == null || !playerReady) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        return
    }
    var playing by remember(file) { mutableStateOf(false) }
    var position by remember(file) { mutableIntStateOf(0) }
    val duration = remember(file) {
        try { mp.duration.coerceAtLeast(1) } catch (_: Exception) { 1 }
    }
    LaunchedEffect(playing) {
        while (playing) {
            position = try { mp.currentPosition } catch (_: Exception) { 0 }
            if (!mp.isPlaying) playing = false
            delay(250)
        }
    }
    fun fmt(ms: Int): String {
        val s = ms / 1000
        return "%d:%02d".format(s / 60, s % 60)
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val minDim = minOf(maxWidth, maxHeight)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = maxWidth * 0.08f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(minDim * 0.04f)
        ) {
            Box(
                modifier = Modifier
                    .size(minDim * 0.34f)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(minDim * 0.16f)
                )
            }
            Slider(
                value = position.toFloat(),
                onValueChange = { v ->
                    position = v.toInt()
                    try { mp.seekTo(v.toInt()) } catch (_: Exception) {}
                },
                valueRange = 0f..duration.toFloat()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    fmt(position),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = (minDim.value * 0.038f).sp
                )
                Text(
                    fmt(duration),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = (minDim.value * 0.038f).sp
                )
            }
            IconButton(
                onClick = {
                    if (playing) {
                        mp.pause()
                        playing = false
                    } else {
                        mp.start()
                        playing = true
                    }
                },
                modifier = Modifier
                    .size(minDim * 0.18f)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(minDim * 0.09f)
                )
            }
        }
    }
}

@Composable
private fun PdfPreview(file: File) {
    val rendererState by produceState<PdfRenderer?>(
        initialValue = null, file
    ) {
        value = withContext(Dispatchers.IO) {
            try {
                PdfRenderer(
                    ParcelFileDescriptor.open(
                        file, ParcelFileDescriptor.MODE_READ_ONLY
                    )
                )
            } catch (_: Exception) {
                null
            }
        }
    }
    DisposableEffect(rendererState) {
        val renderer = rendererState
        onDispose {
            try { renderer?.close() } catch (_: Exception) {}
        }
    }
    val renderer = rendererState
    if (renderer == null) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        return
    }
    // Pages render one by one as they scroll into view; the
    // renderer itself is single-threaded, so renders are
    // serialised on IO.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(renderer.pageCount) { index ->
            var pageBitmap by remember(file, index) {
                mutableStateOf<Bitmap?>(null)
            }
            LaunchedEffect(file, index) {
                pageBitmap = withContext(Dispatchers.IO) {
                    synchronized(renderer) {
                        try {
                            renderer.openPage(index).use { page ->
                                var width = 900
                                var height = (width.toFloat() *
                                    page.height / page.width)
                                    .toInt().coerceAtLeast(1)
                                if (height > 2000) {
                                    width = (width.toFloat() * 2000 / height)
                                        .toInt().coerceAtLeast(1)
                                    height = 2000
                                }
                                val bmp = Bitmap.createBitmap(
                                    width, height, Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(
                                    android.graphics.Color.WHITE
                                )
                                page.render(
                                    bmp, null, null,
                                    PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                                )
                                bmp
                            }
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
            }
            val bmp = pageBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TextPreview(file: File) {
    val text by produceState<String?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) {
            try {
                file.inputStream().use { input ->
                    val buf = ByteArray(200_000)
                    val read = input.read(buf)
                    if (read <= 0) "" else String(buf, 0, read)
                }
            } catch (_: Exception) {
                null
            }
        }
    }
    val content = text
    if (content == null) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        return
    }
    Text(
        content,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    )
}

@Composable
private fun OtherPreview(file: File, onOpenExternal: () -> Unit) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val minDim = minOf(maxWidth, maxHeight)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(minDim * 0.03f),
            modifier = Modifier.padding(horizontal = maxWidth * 0.1f)
        ) {
            Box(
                modifier = Modifier
                    .size(minDim * 0.3f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(minDim * 0.15f)
                )
            }
            Text(
                file.name,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                "Preview is not available for this file type",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(minDim * 0.01f))
            Button(onClick = onOpenExternal) {
                Text("Open with another app")
            }
        }
    }
}
