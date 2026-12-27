// FILE: app/src/main/java/com/calnyx/app/applock/AppLockScreen.kt
// SPEED FIX (2026-11-22) - replace your old AppLockScreen.kt with this file.
// Base: the LOCK-ON-EXIT (2026-11-07) version, reorg package applock.
// Why it was slow + laggy:
// 1. Every open re-ran the full app list load (queryIntentActivities
//    + loadLabel for ~150 apps) behind a spinner - so every open
//    felt slow. Now the list is cached in memory (AppListCache):
//    first open loads once, every later open shows instantly.
// 2. EVERY row card had a .shadow() - Compose renders a blur
//    shadow per card while scrolling, which is what made it feel
//    laggy on this phone. Rows now have border only (same look,
//    no blur cost). The one static header card keeps its shadow.
// 3. Icons were 96x96 ARGB_8888 bitmaps. Now 64x64 RGB_565 -
//    half the memory per icon, faster to decode, same look at
//    this size. The per-row icon cache is unchanged.
// Nothing else changed: same % sizes, B/W, English only, no drawer.
// Package is applock (reorg) - AppLockManager needs no import now.
package com.calnyx.app.applock
// Based on SMOOTH, only these changes:
// 1. Restricted Settings help (Android 13+ sideloaded apps only):
//    when Accessibility is off and needsRestrictedSetting() is true,
//    show the exact steps App info > 3 dots > Allow restricted
//    settings, with a button that opens App info directly.
//    Code cannot bypass this - the user must tap Allow once.
// 2. Battery optimisation note for Realme/Oppo (service gets killed).
// No design change: same black/white, English only, title only.
// Crash fix: in the earlier version all app icons were
// decoded to bitmaps together on IO. One bad icon / label
// crashed the whole list load, at the same place every time.
// Now:
// 1. Each app in the list load has its own try/catch, a bad
//    app is skipped and the whole list does not crash.
// 2. Icons are no longer loaded together, each row loads its
//    own icon, and a bad one shows only a letter in that row.
// 3. Icons are scaled to 96x96, so they use less memory.
// % ONLY (2026-11-07): every size on this screen is a % of the
// window (windowW / windowH / minDim from BoxWithConstraints) -
// no fixed dp/sp anywhere except 1.dp hairline borders.
// LOCK-ON-EXIT (2026-11-07): the "Auto-lock after" time setting is
// removed completely - a locked app now locks the instant you leave
// it (Home, Recents, another app, screen off), every time, with no
// timer and no free re-entry window. So this screen has no duration
// picker and no Custom time dialog any more; the space is freed.
// No design change otherwise: same black/white, English only,
// title only.
// NO DRAWER SWIPE on this screen: it is a hidden screen —
// NavGraph deliberately hides the drawer and top bar on the
// AppLock route, and the vault must stay hidden with no menu
// trace. Do NOT add any onOpenDrawer param or swipe detector here.

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class LaunchableApp(
    val packageName: String,
    val label: String
)

private fun drawableToBitmapScaled(drawable: Drawable): Bitmap? {
    return try {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, 64, 64)
        drawable.draw(canvas)
        bitmap
    } catch (_: Exception) { null }
}

// SMOOTHNESS: before, every time a row scrolled back into
// view its icon loaded from IO again, causing flicker and
// jank. Now an icon stays in the memory cache once loaded,
// so scrolling needs no more IO.
private object AppIconCache {
    private val bitmaps = mutableMapOf<String, Bitmap>()
    private val failed = mutableSetOf<String>()
    @Synchronized fun get(packageName: String): Bitmap? = bitmaps[packageName]
    @Synchronized fun isFailed(packageName: String): Boolean = packageName in failed
    @Synchronized fun put(packageName: String, bitmap: Bitmap?) {
        if (bitmap != null) bitmaps[packageName] = bitmap else failed.add(packageName)
    }
}

// SPEED FIX: the app list (labels + packages) is loaded once per
// process and kept here. Reopening the screen reuses it instantly
// instead of re-querying ~150 apps behind a spinner every time.
// Icons are cached separately above, per row.
private object AppListCache {
    @Volatile var apps: List<LaunchableApp>? = null
}

@Composable
private fun AppIcon(packageName: String, label: String, minDim: Dp) {
    val context = LocalContext.current
    var bitmap by remember(packageName) { mutableStateOf(AppIconCache.get(packageName)) }
    var failed by remember(packageName) { mutableStateOf(AppIconCache.isFailed(packageName)) }
    LaunchedEffect(packageName) {
        if (bitmap != null || failed) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            try {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                val drawable = pm.getApplicationIcon(appInfo)
                drawableToBitmapScaled(drawable)
            } catch (_: Exception) { null }
        }
        AppIconCache.put(packageName, loaded)
        if (loaded != null) bitmap = loaded else failed = true
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().padding(minDim * 0.017f)
        )
    } else {
        Text(
            label.firstOrNull()?.uppercase() ?: "?",
            fontSize = (minDim * 0.061f).value.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLockScreen(
    onBack: () -> Unit,
    darkTheme: Boolean = isSystemInDarkTheme()
) {
    val context = LocalContext.current
    // Colour variables only (2026-12-22): every colour comes
    // from the theme (Color.kt) through colorScheme, same
    // mapping as Black Hole. darkTheme is kept only because
    // NavGraph passes it; colours no longer depend on it.
    val colorScheme = MaterialTheme.colorScheme
    val pageBg = colorScheme.background
    val cardBg = colorScheme.surfaceContainer
    val cardBorderColor = colorScheme.outline
    val onPageColor = colorScheme.onBackground
    val thumbBg = colorScheme.surfaceVariant

    // Switch colours from the same variables: the theme
    // default checked track is the primary colour.
    val switchColors = SwitchDefaults.colors(
        checkedTrackColor = onPageColor,
        checkedThumbColor = pageBg,
        uncheckedTrackColor = cardBorderColor.copy(alpha = 0.55f),
        uncheckedThumbColor = onPageColor.copy(alpha = 0.7f)
    )

    var isEnabled by remember { mutableStateOf(AppLockManager.isEnabled(context)) }
    var lockedSet by remember { mutableStateOf(AppLockManager.getLockedPackages(context)) }
    var search by remember { mutableStateOf("") }
    val searchInteractionSource = remember { MutableInteractionSource() }
    val searchFocused by searchInteractionSource.collectIsFocusedAsState()
    val searchBg by animateColorAsState(
        targetValue = if (searchFocused) colorScheme.surfaceContainerHighest else cardBg,
        animationSpec = tween(220),
        label = "searchBg"
    )
    val searchBorder by animateColorAsState(
        targetValue = if (searchFocused) onPageColor.copy(alpha = 0.55f)
        else cardBorderColor.copy(alpha = 0.6f),
        animationSpec = tween(220),
        label = "searchBorder"
    )
    var apps by remember { mutableStateOf<List<LaunchableApp>>(AppListCache.apps ?: emptyList()) }
    var loading by remember { mutableStateOf(AppListCache.apps == null) }

    // Refreshed on every resume: returning from Accessibility
    // Settings must clear the warning without reopening the
    // screen (it used to read the state once at composition).
    var accessibilityOn by remember {
        mutableStateOf(AppLockManager.isAccessibilityEnabled(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityOn =
                    AppLockManager.isAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        // Cached: show instantly, no reload, no spinner.
        if (AppListCache.apps != null) return@LaunchedEffect
        val list = withContext(Dispatchers.IO) {
            try {
                @Suppress("DEPRECATION")
                val pm = context.packageManager
                val mainIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val infos = try {
                    pm.queryIntentActivities(mainIntent, 0)
                } catch (_: Exception) { emptyList() }
                // The home launcher and Settings can never be
                // locked: locking them loops the owner out of
                // the phone itself.
                val homePkg = try {
                    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                    }
                    pm.resolveActivity(homeIntent, 0)
                        ?.activityInfo?.packageName
                } catch (_: Exception) {
                    null
                }
                infos.mapNotNull { info ->
                    try {
                        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                        if (pkg == context.packageName) return@mapNotNull null
                        if (pkg == homePkg) return@mapNotNull null
                        if (AppLockManager.isSettingsPackage(pkg)) {
                            return@mapNotNull null
                        }
                        val label = try {
                            info.loadLabel(pm)?.toString() ?: pkg
                        } catch (_: Exception) { pkg }
                        LaunchableApp(pkg, label)
                    } catch (_: Exception) {
                        // One bad app must not break the whole list
                        null
                    }
                // CRASH FIX: one package can have several launcher
                // activities, e.g. com.android.stk appears twice.
                // Without distinctBy the same key would appear twice
                // in the LazyColumn and crash on scroll/fling with
                // IllegalArgumentException.
                }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
            } catch (_: Exception) {
                emptyList()
            }
        }
        AppListCache.apps = list
        apps = list
        loading = false
    }

    val filtered = remember(apps, search, lockedSet) {
        // Settings never appears, even from a list cached
        // before this rule existed.
        val lockable = apps.filter {
            !AppLockManager.isSettingsPackage(it.packageName)
        }
        val result = if (search.isBlank()) lockable
        else lockable.filter { it.label.contains(search, ignoreCase = true) }
        // Locked apps on top, then the rest; alphabetical
        // inside each group (2026-12-22).
        result.sortedWith(
            compareByDescending<LaunchableApp> { it.packageName in lockedSet }
                .thenBy { it.label.lowercase() }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = pageBg,
        contentColor = onPageColor
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val windowW = maxWidth
            val windowH = maxHeight
            val minDim = minOf(windowW, windowH)
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .padding(start = windowW * 0.011f, end = windowW * 0.022f, top = windowH * 0.006f, bottom = windowH * 0.006f)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(Modifier.weight(1f)) {
                    Text("App Lock", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (!isEnabled) "Off"
                        else if (lockedSet.isEmpty()) "On • No apps locked"
                        else "On • ${lockedSet.size} apps locked",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // Master switch lives in the header now (2026-12-21):
                // the big App Lock card below it was removed.
                Switch(
                    checked = isEnabled,
                    onCheckedChange = {
                        isEnabled = it
                        AppLockManager.setEnabled(context, it)
                    },
                    colors = switchColors
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = windowW * 0.044f),
                verticalArrangement = Arrangement.spacedBy(windowH * 0.019f)
            ) {
                AnimatedVisibility(
                    visible = isEnabled && !accessibilityOn,
                    enter = fadeIn(animationSpec = tween(240)) +
                        expandVertically(animationSpec = tween(240)),
                    exit = fadeOut(animationSpec = tween(180)) +
                        shrinkVertically(animationSpec = tween(180))
                ) {
                    // FIXED2: Android 13+ Restricted Settings.
                    // If the app was installed from an APK (not Play Store),
                    // Android blocks Accessibility until the user allows it
                    // once in App info. Show the steps only then.
                    val needsRestricted = remember { AppLockManager.needsRestrictedSetting(context) }
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .shadow(minDim * 0.028f, RoundedCornerShape(minDim * 0.067f))
                            .clip(RoundedCornerShape(minDim * 0.067f))
                            .background(cardBg)
                            .border(1.dp, cardBorderColor, RoundedCornerShape(minDim * 0.067f))
                            .padding(minDim * 0.044f),
                        verticalArrangement = Arrangement.spacedBy(windowH * 0.013f)
                    ) {
                        Text(
                            "Accessibility is off",
                            fontWeight = FontWeight.SemiBold,
                            color = onPageColor
                        )
                        if (needsRestricted) {
                            Text(
                                "Android 13+ blocks this for apps installed from APK. Do this once:\n1. Open App info below\n2. Tap 3 dots > Allow restricted settings\n3. Back, then open Accessibility below and turn on CalNyx",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                    }
                                },
                                shape = RoundedCornerShape(minDim * 0.033f),
                                colors = ButtonDefaults.buttonColors(containerColor = onPageColor, contentColor = pageBg)
                            ) { Text("Open App Info") }
                        }
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(minDim * 0.033f),
                            colors = ButtonDefaults.buttonColors(containerColor = onPageColor, contentColor = pageBg)
                        ) { Text("Open Accessibility Settings") }
                        Text(
                            "On Realme / Oppo also allow Autostart and turn off Battery optimisation for CalNyx, otherwise the service is killed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

            }

            Spacer(Modifier.height(windowH * 0.008f))

            // Compact search bar (2026-12-22): height and the
            // space above/below are % of the window, so it
            // stays responsive; background/border colours
            // animate on focus.
            Box(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = windowW * 0.044f)
                    .height((windowH * 0.058f).coerceAtLeast(minDim * 0.125f))
                    .clip(RoundedCornerShape(minDim * 0.039f))
                    .background(searchBg)
                    .border(1.dp, searchBorder, RoundedCornerShape(minDim * 0.039f))
                    .padding(horizontal = windowW * 0.033f),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = onPageColor.copy(alpha = if (searchFocused) 0.75f else 0.45f),
                        modifier = Modifier.size(minDim * 0.056f)
                    )
                    Spacer(Modifier.width(windowW * 0.022f))
                    Box(Modifier.weight(1f)) {
                        if (search.isEmpty()) {
                            Text(
                                "Search app",
                                color = onPageColor.copy(alpha = 0.4f),
                                fontSize = (minDim.value * 0.039f).sp
                            )
                        }
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = onPageColor,
                                fontSize = (minDim.value * 0.039f).sp
                            ),
                            cursorBrush = SolidColor(onPageColor),
                            interactionSource = searchInteractionSource,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    AnimatedVisibility(
                        visible = search.isNotEmpty(),
                        enter = fadeIn(animationSpec = tween(180)),
                        exit = fadeOut(animationSpec = tween(140))
                    ) {
                        IconButton(
                            onClick = { search = "" },
                            modifier = Modifier.size(minDim * 0.09f)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = onPageColor.copy(alpha = 0.55f),
                                modifier = Modifier.size(minDim * 0.05f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(windowH * 0.008f))

                if (loading) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(minDim * 0.067f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = onPageColor)
                    }
                } else if (filtered.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(minDim * 0.067f), contentAlignment = Alignment.Center) {
                        Text("No apps found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    // SCROLL FIX: before, the LazyColumn was fillMaxSize,
                    // so it did not account for the space above it and
                    // the end of the list was cut off / scrolling was wrong.
                    // Now weight(1f) takes only the remaining space,
                    // and contentPadding keeps the last row from hiding
                    // under the navigation bar. No animation, just smooth scroll.
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = windowW * 0.044f),
                        contentPadding = PaddingValues(bottom = windowH * 0.038f),
                        verticalArrangement = Arrangement.spacedBy(windowH * 0.013f)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val locked = app.packageName in lockedSet
                            val rowBg by animateColorAsState(
                                targetValue = if (locked) colorScheme.surfaceContainerHighest else cardBg,
                                animationSpec = tween(260),
                                label = "appRowBg"
                            )
                            // SPEED FIX: no .shadow() on rows - the blur
                            // per card while scrolling was the lag.
                            // Border + clip give the same look.
                            Row(
                                modifier = Modifier.animateItem()
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(minDim * 0.044f))
                                    .background(rowBg)
                                    .border(1.dp, cardBorderColor, RoundedCornerShape(minDim * 0.044f))
                                    .padding(minDim * 0.039f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(minDim * 0.144f)
                                        .clip(RoundedCornerShape(minDim * 0.039f))
                                        .background(thumbBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppIcon(packageName = app.packageName, label = app.label, minDim = minDim)
                                }
                                Spacer(Modifier.width(windowW * 0.039f))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        app.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(Modifier.height(windowH * 0.003f))
                                    Text(
                                        app.packageName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = locked,
                                    onCheckedChange = { checked ->
                                        AppLockManager.setLocked(context, app.packageName, checked)
                                        // Locking an app auto-turns the
                                        // master switch on (manager does
                                        // it); mirror it in the header
                                        // state so it does not still
                                        // read "Off" and the
                                        // accessibility warning can show.
                                        if (checked) isEnabled = true
                                        lockedSet = AppLockManager.getLockedPackages(context)
                                    },
                                    colors = switchColors
                                )
                            }
                        }
                    }
                }
        }
        }
    }
}
