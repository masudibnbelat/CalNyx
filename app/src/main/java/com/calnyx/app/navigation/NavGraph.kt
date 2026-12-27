// NETWORK + THEME VARIABLES VERSION (2026-11-20) - REPLACE NavGraph.kt.
//  1. NEW Screen.Network ("network", "Network", Icons.Default.SignalCellularAlt),
//     in menuScreens after Screen.Moan, with its own composable below.
//     Network is a tool screen (in persistRoutes, NOT in calculatorRoutes),
//     so reopening saves Normal instead, like every other tool screen.
//  2. COLOURS: the hardcoded Nav* palette (NavOffWhite / NavOffBlack /
//     NavCardWhite / NavCardBlack / NavBorder* / NavDrawerEdgeDark /
//     NavThumb*) is gone - pageBg / cardBg / onPageColor / borders now
//     come from the theme (Color.kt) through MaterialTheme.colorScheme.
//     The red drawer badge is CalNyxRed now (same value as NavRed).
//     The update status colours (green / yellow / red) stay as they
//     are - they are the user's explicit exception to the B/W rule
//     (green = up to date, yellow = checking, red = update available).
//     The drawer scrim stays black, as before.
//  3. LauncherSettings is NOT in this file any more (removed 2026-11-14,
//     user decision) - only its old header comment above remains.
// LAUNCHER SETTINGS VERSION (2026-11-12) - REPLACE NavGraph.kt.
// NO-ANIMATION FIX (2026-11-12): NavHost transitions removed - Enter/Exit None.
// The fade+slide transition showed the old screen behind the new one
// and felt slow. Navigation is now instant. Drawer slide/scrim kept
// (that is the drawer itself, not a screen transition).
//  Based on NAVBAR % + SCROLLABLE DRAWER (the full NavGraph pasted 2026-11-12).
//  ONLY Launcher Settings changes, everything else byte-identical:
//  1. NEW Screen.LauncherSettings ("launcher_settings", "Launcher", Icons.Default.Home).
//  2. menuScreens: Screen.LauncherSettings added last, after Screen.Clipboard.
//  3. NEW NavHost entry composable(Screen.LauncherSettings.route) -> LauncherSettingsScreen(onOpenDrawer = { drawerOpen = true }).
//  4. NEW imports: Icons.Default.Home and com.calnyx.app.launcher.LauncherSettingsScreen.
//  Reopen rule unchanged: LauncherSettings is in persistRoutes but NOT in calculatorRoutes,
//  so reopening saves Normal instead, like every other tool screen.
// NAVBAR % + SCROLLABLE DRAWER VERSION (2026-11-07) - REPLACE NavGraph.kt.
// REOPEN RULE FIX (2026-11-08, V-REOPEN), base = dev-contact NavGraph:
//  The saved route only fixed a FRESH start. Minimise + reopen keeps
//  the live back stack, so Spy (or any tool screen) stayed on top and
//  its drawer item stayed active - even while recording. Now the
//  ON_START guard sends ANY non-calculator screen back to the
//  remembered calculator (Normal, or Scientific / CalTape if that
//  was the last calculator). A restore effect covers process death
//  while in front, where the backgrounded flag is false. Spy
//  RECORDING itself is untouched: the foreground service keeps
//  recording, only the visible screen resets to the calculator.
//  Decoy (App Lock) still always lands on Normal, vault privacy
//  pop still runs first, rotation / picker return are unaffected
//  (no backgrounded flag is set for them).
//  Mini/split/floating-e drawer scroll hoto na, karon: (1) drawer width
//  LocalConfiguration (DEVICE width) * 2/3 chilo - window choto holeo
//  drawer device-er moto choura hoto, screen-er baire chole jeto;
//  (2) drawer Column-e kono verticalScroll chilo na, ar Spacer
//  weight(1f) About item-ke niche thele window-er baire pathato.
//  V: drawer width = WINDOW width-er % (normal 66.7%, mini 85%),
//  tools list = weight(1f) + verticalScroll, About = fixed footer
//  (kokhono baire jabe na), header/icon/font/padding/gap - sob %.
//  Top bar-o % -e. Logic/routes/swipe/privacy - kichu bodlayni.
// ONBOARDING VERSION (2026-11-06) - REPLACE NavGraph.kt.
//  1. FIRST RUN: if OnboardingPrefs says the introduction was
//     never finished, CalNyxNavGraph shows OnboardingScreen
//     INSTEAD of the calculator (early return, before any
//     other remember). Finishing it (or Skip) saves done=true
//     and the calculator appears. Clearing app data shows it
//     again. Nothing else in the graph changed.
//  2. ABOUT: the About modal now has a Permissions section
//     (same OnboardingPermissions list as the introduction),
//     with each permission's state and a Grant button, so a
//     permission missed or skipped in the introduction can
//     be granted later from here.
// ABOUT-CRASH FIX (2026-11-06) - REPLACE NavGraph.kt.
//  About tapped -> app closed. Likely cause: the dialog
//  loaded the launcher icon with painterResource(
//  R.mipmap.ic_launcher). On this project the launcher
//  icon is an ADAPTIVE icon (mipmap-anydpi-v26 XML),
//  and painterResource cannot load an adaptive-icon
//  drawable - it throws and the app dies. Fixed by
//  loading the icon through PackageManager instead
//  (getApplicationIcon -> draw into a Bitmap ->
//  asImageBitmap), which works for ANY drawable,
//  adaptive included, with a Calculate-icon fallback
//  if even that fails. No other change.
// SPY + HARDWARE/SOUND + ABOUT VERSION (2026-11-06) - REPLACE NavGraph.kt.
//  1. RENAMED (drawer + page titles only; routes, function
//     names and behaviour unchanged): Hardcore -> Hardware,
//     Moan -> Sound, Spy -> Spy.
//  2. DRAWER SWIPE: HardcoreScreen / MoanScreen /
//     SpyScreen / ThirdEyeScreen now get onOpenDrawer, so a leftward
//     swipe anywhere on Hardware, Sound or Spy opens the
//     drawer (universal drawer rule).
//  3. ABOUT / UPDATE (swapped 2026-11-07): the header
//     top-right icon is now an Info (i) button - tap it and
//     the About modal opens; the bottom footer item is now
//     Update - tap it and the UpdateDialog opens. Function
//     unchanged, only the places swapped. The About modal
//     itself: app icon + CalNyx + version on top,
//     a Check for updates button (opens the existing
//     UpdateDialog), a description of the app, and below
//     it a Developer Contact row - tap it to open
//     masudibnbelat.vercel.app in the browser.
// FILE: app/src/main/java/com/calnyx/app/navigation/NavGraph.kt
// DRAWER-THEME VERSION (2026-11-06) - replace your old NavGraph.kt
// with this file. Based on CLIPBOARD. ONLY two drawer changes:
//  1. Header: the app logo circle is GONE. In its place is a
//     sun/moon circle — tap it and the theme changes at once
//     (Moon in light mode -> dark, Sun in dark mode -> light).
//  2. Bottom: the Dark/Light mode toggle is GONE. In its place is
//     "About this app" - tap it and the About modal opens
//     (WEBSITE_URL below, the developer's website).
//  Everything else is unchanged (drawer items, swipe, privacy,
//  reopen rule, Clipboard, Spy folders).
//  1. New drawer item LAST: Clipboard (ContentPaste icon).
//  2. New composable for Screen.Clipboard, passing onOpenDrawer
//     so a leftward swipe anywhere on the Clipboard screen opens
//     this right drawer (universal drawer rule).
//  3. REOPEN RULE - VERIFIED, logic NOT changed: Clipboard is in
//     menuScreens, so it is in persistRoutes, but it is NOT in
//     calculatorRoutes (only Normal / Scientific / CalTape are).
//     The LaunchedEffect(currentRoute) below therefore saves
//     Normal whenever Clipboard is open, so reopening the app
//     always lands on the Normal calculator, like every other
//     tool screen. No change to that logic was needed.
// RIGHTDRAWER VERSION - replace your old NavGraph.kt with this file.
// Based on SPLIT. Only the drawer changes:
//  1. The drawer now opens from the RIGHT, not the left.
//     Material3's ModalNavigationDrawer only opens from the
//     left, so the right drawer is a custom panel (scrim +
//     2/3-wide sheet sliding in from the right edge).
//  2. RIGHT-EDGE SWIPE opens it on every screen (a 28dp
//     strip on the right edge; drag left to open). LEFT-edge
//     swipe no longer opens anything. The 3-dot menu button
//     (top-right) still opens it, and tapping a tool,
//     the scrim, or dragging the panel right closes it.
//  3. Everything else is unchanged: drawer content
//     (logo, version, Info icon, tools list, theme
//     toggle), the 2/3 width, the 0.65 scrim, the reopen
//     rule, blackhole hiding.
// RIGHTDRAWER VERSION - replace your old NavGraph.kt with this file.
// SPLIT VERSION - replace your old NavGraph.kt with this file.
// Based on MOAN (DRAWER + FIXED2). Only changes:
// 1. NO TABS. MoanControl is split into two drawer sections:
//    Hardcore (Power + Network + Ball) and Moan (Sound only).
// 2. History drawer entry REMOVED. History route still exists
//    for the Normal calculator, only the drawer entry is gone.
// 3. Drawer is 2/3 of screen width, not full screen. Remaining
//    1/3 is dimmed by a stronger scrim (0.65 black).
// 4. Colours: white and black only. Red (NavRed) is used in
//    exactly one place - a small red dot as the badge on a
//    selected Moan / Hardcore item, to mark it as special.
//    No other colour anywhere. Theme toggle at the bottom stays.
// 5. REOPEN RULE: only the three calculator screens (Normal,
//    Scientific, CalTape) are remembered across close/reopen.
//    Any other menu screen (Converter, Base System, ICT,
//    Hardcore, Moan) saves Normal instead, so reopening the
//    app always lands on the Normal calculator.
// Based on FIXED2 (ON_RESUME session kill stays removed, AppLock
// Service still owns the session). Only the menu changes:
// 1. Top-right 3-dot button REMOVED. Top-LEFT hamburger (3-bar)
//    button now, same 36dp translucent circle style as before.
// 2. Bottom sheet REMOVED. Left ModalNavigationDrawer opens from
//    the left on hamburger tap (and left-edge swipe). The hamburger
//    button itself sits at the TOP-RIGHT, not top-left: CalTape
//    has its own top-left 3-dot button, and the two bars mixed
//    together. Top-right is the better spot - it is the standard
//    menu corner, it never clashes with a screen's own top-left
//    controls, and the hamburger icon stays (it opens a drawer).
//    History keeps its Back button on the top-left.
// 3. Drawer header (top): theme toggle circle (sun/moon — tap to
//    change theme at once), CalNyx, version, Info icon (opens
//    About). The bottom footer is Update. The old
//    app logo circle was removed here (2026-11-06).
//    Below: tools as a vertical list - icon + title per row.
//    History is in the list too. BlackHole / BlackHoleSetup / AppLock are
//    NOT in the drawer - they stay hidden, no menu trace.
// 4. To add a feature later: add its Screen to menuScreens below,
//    or add a NavigationDrawerItem in the drawer list section.
// Design: off-white / off-black only, no colour accents.

package com.calnyx.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.calnyx.app.icons.Calculate
import androidx.compose.material.icons.filled.Check
import com.calnyx.app.icons.Computer
import com.calnyx.app.icons.ContentPaste
import com.calnyx.app.icons.DarkMode
import com.calnyx.app.icons.Language
import com.calnyx.app.icons.Calculate
import androidx.compose.material.icons.filled.Info
import com.calnyx.app.icons.Functions
import com.calnyx.app.icons.Github
import com.calnyx.app.icons.History
import androidx.compose.material.icons.filled.Home
import com.calnyx.app.icons.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import com.calnyx.app.icons.PowerSettingsNew
import com.calnyx.app.icons.Visibility
import com.calnyx.app.icons.Videocam
import com.calnyx.app.icons.VolumeUp
import com.calnyx.app.icons.Numbers
import com.calnyx.app.icons.ReceiptLong
import com.calnyx.app.icons.SignalCellularAlt
import com.calnyx.app.icons.SwapHoriz
import com.calnyx.app.icons.Update
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import android.app.Activity
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.calnyx.app.core.ThemePrefs
import com.calnyx.app.onboarding.AppPermission
import com.calnyx.app.onboarding.OnboardingPermissions
import com.calnyx.app.onboarding.PermissionKind
import com.calnyx.app.applock.AppLockManager
import com.calnyx.app.blackhole.BlackHolePickerGuard
import com.calnyx.app.ball.FloatingBallService
import com.calnyx.app.moan.MoanControlPrefs
import com.calnyx.app.navigation.NavStateDatabase
import com.calnyx.app.spy.SpyScreen
import com.calnyx.app.hardcore.HardcoreScreen
import com.calnyx.app.moan.MoanScreen
import com.calnyx.app.network.NetworkScreen
import com.calnyx.app.theme.CalNyxRed
import com.calnyx.app.calculator.CalTapeCalculatorScreen
import com.calnyx.app.clipboard.ClipboardScreen
import com.calnyx.app.calculator.ConverterCalculatorScreen
import com.calnyx.app.calculator.HistoryScreen
import com.calnyx.app.calculator.IctCalculatorScreen
import com.calnyx.app.calculator.NormalCalculatorScreen
import com.calnyx.app.calculator.BaseSystemCalculatorScreen
import com.calnyx.app.calculator.ScientificCalculatorScreen
import com.calnyx.app.blackhole.BlackHoleScreen
import com.calnyx.app.blackhole.BlackHoleSetupScreen
import com.calnyx.app.update.AppUpdateManager
import com.calnyx.app.update.UpdateDialog
import com.calnyx.app.update.UpdateInfo
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.calnyx.app.applock.AppLockService

sealed class Screen(
        val route: String,
        val title: String,
        val subtitle: String,
        val icon: ImageVector
) {
    object Normal : Screen("normal", "Normal", "Everyday calculator", Icons.Default.Calculate)
    object Scientific :
            Screen("scientific", "Scientific", "Advanced functions", Icons.Default.Functions)
    object CalTape :
            Screen("caltape", "CalTape", "Tape with sheets & totals", Icons.Default.ReceiptLong)
    object Converter :
            Screen(
                    "converter",
                    "Converter",
                    "Length, weight, volume & more",
                    Icons.Default.SwapHoriz
            )
    object BaseSystem :
            Screen(
                    "numbersystem",
                    "Base System",
                    "Binary, decimal, octal & hex",
                    Icons.Default.Numbers
            )
    object Ict :
            Screen(
                    "ict",
                    "ICT Calculator",
                    "Binary, octal, decimal & hex arithmetic",
                    Icons.Default.Computer
            )
    object History : Screen("history", "History", "Past calculations", Icons.Default.History)
    object Hardcore :
            Screen("hardcore", "Hardcore", "Power & ball", Icons.Default.PowerSettingsNew)
    object Moan :
            Screen("moan", "Moan", "Sound", Icons.Default.VolumeUp)
    object Network :
            Screen(
                    "network",
                    "Network",
                    "WhatsApp chat & network switcher",
                    Icons.Default.SignalCellularAlt
            )
    // RENAMED (2026-12-21): the recorder formerly called "Spy" is
    // now "Third Eye" (drawer + title), with the eye icon. The
    // route stays "blue_film" so saved state / back stacks from
    // older versions keep working.
    object Spy :
            Screen("blue_film", "Third Eye", "Camera & screen recorder", Icons.Default.Visibility)
    // LEGACY ROUTE ONLY (2026-12-21): the old Third Eye hub
    // (Screen Share + Camera Live) is removed and is NOT in
    // menuScreens. This route stays registered solely so a back
    // stack restored from an older version (process death /
    // app update while that screen was open) redirects to the
    // recorder instead of crashing on an unknown destination.
    object ThirdEye :
            Screen("third_eye", "Third Eye", "Camera & screen recorder", Icons.Default.Visibility)
    object Clipboard :
            Screen(
                    "clipboard",
                    "Clipboard",
                    "Copied text & images",
                    Icons.Default.ContentPaste
            )
    // Hidden blackhole — menuScreens-এ যোগ করা হয়নি, তাই মেনুতে
    // দেখাবে না। শুধু Normal calculator-এ সিক্রেট হিসাব
    // লিখে = চাপলেই এই রুটে যাওয়া যাবে।
    object BlackHole : Screen("blackhole", "Black Hole", "Hidden space", Icons.Default.Lock)

    // Setup — blackhole-এর মতোই মেনুতে নেই।
    // Normal calculator-e "=" long-press করলে যাওয়া যাবে।
    // Prothombar purono secret lagbe na, pore bodlate
    // chaile purono secret dite hobe।
    object BlackHoleSetup :
            Screen("blackhole_setup", "Black Hole Setup", "Set hidden space code", Icons.Default.Lock)

    // Hidden app lock — menuScreens-এ যোগ করা হয়নি, তাই মেনুতে
    // দেখাবে না। শুধু BlackHole-এর App Lock কার্ড থেকে যাওয়া যাবে।
    object AppLock :
            Screen("app_lock", "App Lock", "Locked apps", Icons.Default.Lock)
}

// Route strings of menuScreens as constants, so startup code
// (persist check) never has to build the drawer list or its
// icon vectors just to test membership. Keep in sync with
// menuScreens below.
private val MENU_ROUTES = setOf(
    "normal", "caltape", "scientific", "converter", "numbersystem",
    "ict", "hardcore", "moan", "network", "clipboard", "blue_film"
)

// ORDER (2026-11-20): Clipboard sits above Spy in the drawer
// (swapped - Clipboard was the last item before).
// ORDER (2026-11-21): Third Eye is the LAST drawer item (new hub:
// Screen Share on top, Camera Live below).
val menuScreens =
        listOf(
                Screen.Normal,
                Screen.CalTape,
                Screen.Scientific,
                Screen.Converter,
                Screen.BaseSystem,
                Screen.Ict,
                Screen.Hardcore,
                Screen.Moan,
                Screen.Network,
                Screen.Clipboard,
                Screen.Spy,
        )

// The old MODERN palette (NavOffWhite / NavOffBlack / NavCardWhite /
// NavCardBlack / NavBorderLight / NavBorderDark / NavDrawerEdgeDark /
// NavThumbLight / NavThumbDark) is gone - those colours now live in
// the theme (Color.kt) and are read through MaterialTheme.colorScheme
// inside the composables below. The red drawer badge is CalNyxRed
// (same value the old NavRed had). The update status colours
// (green / yellow / red, below) stay - they are the user's explicit
// exception to the black/white-only rule.

// Website shown in the About dialog under "Developer Contact"
// (2026-11-07): the developer email was removed and replaced
// with this link. To change it, edit this one line - the
// browser intent below uses it.
private const val WEBSITE_URL = "https://masudibnbelat.vercel.app"
private const val GITHUB_URL = "https://github.com/masudibnbelat/CalNyx"

// PRIVACY (2026-11-07): "was backgrounded" flag, PERSISTED in
// SharedPreferences (not just remember) so it survives a process
// death while CalNyx is stopped. Set only on a REAL ON_STOP
// (picker closed, not a config change); the ON_START guard below
// consumes it. commit() on set: the flag must reach disk before a
// possible immediate process kill; apply() on clear is enough.
private const val PRIVACY_PREFS = "calnyx_privacy"
private const val KEY_WAS_BACKGROUNDED = "was_backgrounded"

private fun wasPrivacyBackgrounded(context: Context): Boolean =
    context.getSharedPreferences(PRIVACY_PREFS, Context.MODE_PRIVATE)
        .getBoolean(KEY_WAS_BACKGROUNDED, false)

// START ROUTE (2026-12-21 optimization): the remembered
// calculator route lives in SharedPreferences now, read
// synchronously in the first composition, so NavHost composes
// on the first frame instead of after a Room query (blank
// screen). The old Room nav_state row is migrated once, in the
// background, the first time the pref is missing.
private const val NAV_PREFS = "calnyx_nav"
private const val KEY_START_ROUTE = "start_route"

private fun savedStartRoute(context: Context): String? =
    context.getSharedPreferences(NAV_PREFS, Context.MODE_PRIVATE)
        .getString(KEY_START_ROUTE, null)

private fun saveStartRoute(context: Context, route: String) {
    context.getSharedPreferences(NAV_PREFS, Context.MODE_PRIVATE)
        .edit().putString(KEY_START_ROUTE, route).apply()
}

private fun setPrivacyBackgrounded(context: Context, value: Boolean) {
    val edit = context.getSharedPreferences(PRIVACY_PREFS, Context.MODE_PRIVATE)
        .edit().putBoolean(KEY_WAS_BACKGROUNDED, value)
    if (value) edit.commit() else edit.apply()
}

@OptIn(ExperimentalMaterial3Api::class)
// Drawer update status (2026-11-07): the footer "Check update"
// item's live state. Top-level on purpose - Kotlin does not
// allow an enum declared inside a function (local enum).
enum class DrawerUpdateStatus { Idle, Checking, UpToDate, Available }

@Composable
fun CalNyxNavGraph(darkTheme: Boolean, onToggleTheme: () -> Unit) {
    val context = LocalContext.current

    // NO INTRODUCTION (2026-12-21): the 6-page first-run
    // onboarding was removed at the user's request - installing
    // and opening the app goes straight to the calculator, with
    // no steps in between. Permissions are still asked only when
    // the feature that needs them is used, and the full list is
    // in About.

    val navController = rememberNavController()
    // REOPEN RULE (2026-11-08): only Normal / Scientific / CalTape
    // are remembered. Defined HERE (before the lifecycle observer
    // below) because the observer and the restore effect both need
    // it, and the old calculatorRoutes val is declared much later.
    // The later val just reuses this set.
    // Route strings, not Screen objects: touching Screen.Normal
    // here would build its icon vector on the startup path.
    val rememberedCalculatorRoutes = setOf("normal", "scientific", "caltape")
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // PRIVACY: BlackHole / BlackHoleSetup / AppLock khola rekhe app theke
    // ber hole (onno app, recents, screen lock — jekono ON_STOP),
    // fire asle ar sei private screen dekhabe na. ON_STOP-ei
    // backstack Normal calculator-e firiye deoa hoy, tai fire
    // asar somoy BlackHole-er ek jholok-o dekhabe na. Normal
    // calculator theke locked app unlock korle eta kichu kore na,
    // karon tokhon route Normal-i thake.
    // ON_START GUARD (2026-11-07): ON_STOP pop jodi kono karone na
    // chole (purono NavGraph, pop fail, process death-e backstack
    // restore), tahole fire asar somoy ON_START-e abar Normal-e
    // firiye deoa hoy. Picker theke fira / rotation-e eta fire na.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, navController) {
        // PRIVACY POP (shared by the ON_STOP close and the ON_START
        // guard below): if a private screen is on top, go back to
        // the Normal calculator, never showing the vault again.
        // DECOY POP (2026-11-07): back stack-ke Normal-e ferano,
        // kono shorto chara. Fresh start-e NavHost na thakle
        // (back stack entry null) kichu kore na — tokhon start
        // destination-i (niche, decoy hole Normal) kaj kore.
        val popToNormal: () -> Unit = {
            // Fresh start-e NavHost na thakle (back stack entry
            // null) kichu kore na — tokhon start destination-i
            // (niche, decoy hole Normal) kaj kore.
            if (navController.currentBackStackEntry != null) {
                if (!navController.popBackStack(Screen.Normal.route, false)) {
                    navController.navigate(Screen.Normal.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            }
        }
        val popPrivateToNormal: () -> Unit = {
            val route = navController.currentBackStackEntry?.destination?.route
            if (route == Screen.BlackHole.route ||
                route == Screen.BlackHoleSetup.route ||
                route == Screen.AppLock.route
            ) {
                popToNormal()
            }
        }
        // RETURN-TO-CALCULATOR (2026-11-08): the saved route only
        // fixes a FRESH start. Minimise + reopen keeps the live
        // back stack, so Spy (or any tool screen) stayed on top
        // and its drawer item stayed active. Read the saved
        // calculator (Normal / Scientific / CalTape) and go there
        // when the current screen is not one of them. Scientific /
        // CalTape are left alone - they ARE remembered.
        val goToSavedCalculator: () -> Unit = {
            val saved = savedStartRoute(context)
            val target =
                if (saved != null && saved in rememberedCalculatorRoutes) saved
                else Screen.Normal.route
            val current = navController.currentBackStackEntry?.destination?.route
            if (current != null && current !in rememberedCalculatorRoutes) {
                try {
                    navController.navigate(target) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                } catch (_: Exception) {
                }
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            // FIXED2: NO ON_RESUME session handling here any more.
            // AppLockService-FIXED2.kt handles CalNyx foreground:
            // decoy launch (pending != null) is not an exit,
            // manual CalNyx open (pending == null, session != null)
            // is an exit. Doing it in NavGraph fired during the
            // unlock handoff and killed a live session mid-use.
            // This observer now only does the PRIVACY ON_STOP below.
            if (event == Lifecycle.Event.ON_RESUME) {
                try {
                    AppLockManager.clearDecoyLaunch(context)
                } catch (_: Exception) {
                }
            }
            // Rotation-e activity recreate hoy, seta ber hoye jaoa na —
            // tai rotation-e BlackHole bondho hobe na, sudhu sotti ber holei hobe.
            // IMPORT FIX (2026-11-06): do NOT close the blackhole while
            // the system file picker (or the system delete-confirm
            // dialog) is open. That picker is a separate activity,
            // so CalNyx goes ON_STOP while it is on screen — but
            // the user has NOT left the blackhole, they are in the
            // middle of adding a file. Closing here popped the
            // BlackHole, the picker result had nowhere to return to,
            // and the import never ran. Real exits (other app,
            // recents, screen lock) have the guard clear, so they
            // still close the blackhole exactly as before.
            if (event == Lifecycle.Event.ON_STOP &&
                !BlackHolePickerGuard.isPickerOpen() &&
                (context as? Activity)?.isChangingConfigurations != true
            ) {
                // REAL backgrounding: remember it (persisted, so it
                // survives a process death while stopped). The
                // ON_START guard below re-checks even if this pop
                // fails or the process dies before it runs.
                setPrivacyBackgrounded(context, true)
                popPrivateToNormal()
            }
            // ON_START GUARD (2026-11-07, defense in depth): the
            // ON_STOP pop above is not enough on its own - if the
            // installed NavGraph is older (no observer), or the
            // pop fails, or the process dies while stopped and the
            // back stack is restored with the vault on top, the
            // vault would show again on reopen. So on every return
            // to foreground after a REAL backgrounding, close a
            // private screen again. Safe by construction:
            // - picker return: ON_STOP had the guard open, so the
            //   flag was never set - the import flow is untouched.
            // - rotation: a config-change ON_STOP never sets the
            //   flag, so rotating inside the vault keeps it open.
            // - unlock handoff: the decoy lands on Normal (and this
            //   guard pops a stale vault to Normal first), so the
            //   secret-code "=" handler runs with pending intact.
            if (event == Lifecycle.Event.ON_START) {
                val wasBg = wasPrivacyBackgrounded(context)
                val pickerOpen = BlackHolePickerGuard.isPickerOpen()
                if (wasBg && !pickerOpen) {
                    popPrivateToNormal()
                }
                // DECOY (2026-11-07): App Lock ekta locked app-e tap
                // koray CalNyx-ke decoy hisebe khuleche. Decoy-te
                // SOBSOMOY Normal calculator dekhate hobe — user
                // jekhane chilo (Converter / Scientific / CalTape)
                // seta kokhono na. Launch-ta SINGLE_TOP, tai minimize
                // kora CalNyx sudhu samne ase, back stack jemon chilo
                // temoni thake — ei pop na thakle last section-tai
                // dekhay. ON_RESUME niche flag clear kore, tai proti
                // decoy launch-e ekbari chole; normal open-e flag
                // set hoy na, tai tokhon kichu kore na.
                if (AppLockManager.isDecoyLaunch(context)) {
                    popToNormal()
                } else if (wasBg && !pickerOpen) {
                    // REOPEN RULE (2026-11-08): minimised from Spy /
                    // Converter / any tool screen -> back to the
                    // remembered calculator (Normal, or Scientific /
                    // CalTape if that was the last calculator).
                    // The vault pop above already ran first, and the
                    // decoy branch above always wins over this one.
                    goToSavedCalculator()
                }
                setPrivacyBackgrounded(context, false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var normalHistoryOpen by remember { mutableStateOf(false) }

    // THEME PERSISTENCE (2026-11-06): the mode the user last picked
    // is saved in SharedPreferences (ThemePrefs) and restored on
    // launch, so reopening the app — even days later — shows the
    // same mode (light stays light, dark stays dark) instead of
    // falling back to dark. The parent still owns the live
    // darkTheme state; this just syncs it once at startup and
    // saves every change. One-frame note: on launch the app may
    // show the parent's default for a single frame before this
    // sync flips it to the saved mode; the clean, flash-free fix
    // is to initialise the parent's state from ThemePrefs too.
    // Theme starts in the saved mode from MainActivity
    // (2026-12-21), so no startup sync effect is needed here.

    // FLOATING BALL (2026-11-07): the ball was only ever started
    // from the Hardware screen, so after the app was killed or
    // the phone rebooted it stayed gone until the user opened
    // Hardware. Restore it on every app launch when the toggle
    // is ON and the overlay permission is granted. start() is a
    // no-op without the permission, and re-starting an already
    // running service just re-applies the prefs.
    LaunchedEffect(Unit) {
        try {
            if (MoanControlPrefs.isBallEnabled(context) &&
                FloatingBallService.canDrawOverlays(context)
            ) {
                FloatingBallService.start(context)
            }
        } catch (_: Exception) {
        }
    }
    LaunchedEffect(darkTheme) {
        ThemePrefs.setDarkTheme(context, darkTheme)
    }
    // App Lock on but Accessibility off = no lock at all, and
    // silently. Warn once per app open so it is never a
    // surprise (2026-12-21 audit).
    LaunchedEffect(Unit) {
        try {
            if (AppLockManager.isEnabled(context) &&
                !AppLockManager.isAccessibilityEnabled(context)
            ) {
                Toast.makeText(
                    context,
                    "App Lock is on but Accessibility is off - locked apps are not protected",
                    Toast.LENGTH_LONG
                ).show()
            }
        } catch (_: Exception) {
        }
    }

    var showUpdate by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    // RIGHT DRAWER state - a plain boolean, not DrawerState:
    // Material3's ModalNavigationDrawer only opens from the
    // LEFT, so the right drawer is a custom sliding panel
    // (see the overlay at the bottom of this file). The
    // hamburger, the right-edge swipe and the scrim all
    // drive this one value.
    var drawerOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // DRAWER UPDATE STATUS (2026-11-07, drawer only): the footer
    // "Check update" item is a live status. Auto-check runs once
    // per app launch when a data connection appears (WiFi or
    // mobile data): Idle -> Checking -> UpToDate / Available.
    // A failed check falls back to Idle, so tapping the item
    // retries by hand (the UpdateDialog checks again). Status
    // colours are the user's explicit exception to the
    // black/white-only rule: green = up to date, yellow =
    // checking, red = update available.
    var updateStatus by remember { mutableStateOf(DrawerUpdateStatus.Idle) }
    var latestVersion by remember { mutableStateOf("") }
    val updateGreen = Color(0xFF43A047)
    val updateYellow = Color(0xFFFFB300)
    val updateRed = Color(0xFFE53935)

    // Spin for the checking icon: the infinite transition only
    // exists while Checking, so it never ticks (or even gets
    // created) in the Idle / UpToDate / Available states.
    val updateSpin = if (updateStatus == DrawerUpdateStatus.Checking) {
        val spin by rememberInfiniteTransition(label = "updateSpin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "updateSpinAngle"
        )
        spin
    } else {
        0f
    }

    // AUTO UPDATE (2026-12-23, replaces the 2026-12-21
    // no-auto-check rule): a few seconds after launch, check
    // GitHub in the background and download a newer APK right
    // away. When the download finishes, the install modal
    // opens by itself. "Later" silences that version only.
    // Startup itself stays fast - this runs after first frame.
    var autoUpdateReady by remember {
        mutableStateOf<Pair<UpdateInfo, File>?>(null)
    }
    LaunchedEffect(Unit) {
        delay(2500)
        AppUpdateManager.startBackgroundUpdate(context)
    }
    // Re-check every time the drawer opens, so the footer
    // never shows a stale "update available" version.
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            AppUpdateManager.startBackgroundUpdate(context)
        }
    }
    // When the background download finishes, open the install
    // modal by itself (unless "Later" silenced this version).
    LaunchedEffect(Unit) {
        AppUpdateManager.autoState.collect { auto ->
            if (auto is AppUpdateManager.AutoUpdateState.Downloading) {
                latestVersion = auto.info.version
                updateStatus = DrawerUpdateStatus.Available
            }
            if (auto is AppUpdateManager.AutoUpdateState.Ready) {
                latestVersion = auto.info.version
                updateStatus = DrawerUpdateStatus.Available
                if (!AppUpdateManager.isAutoPromptDismissed(
                        context, auto.info.version
                    )
                ) {
                    autoUpdateReady = auto.info to auto.file
                }
            }
        }
    }

    // App version from PackageManager (BuildConfig is not enabled
    // in build.gradle.kts, so do not use BuildConfig.VERSION_NAME).
    // Read off the composition path: the drawer header and About
    // show it, and both appear long after this effect lands.
    var appVersion by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        appVersion = try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    // All colours come from the theme (Color.kt) - see the note at
    // the top of this file.
    val colorScheme = MaterialTheme.colorScheme
    val pageBg = colorScheme.background
    val cardBg = colorScheme.surfaceContainer
    val onPageColor = colorScheme.onBackground

    // All menu routes (for detecting a tool screen below).
    val persistRoutes = MENU_ROUTES
    // Only these three calculator screens are remembered across
    // close / reopen. A tool screen must NOT be remembered:
    // reopening must land on the Normal calculator.
    val calculatorRoutes = remember { rememberedCalculatorRoutes }

    // First frame already has the start destination: prefs are
    // read synchronously here, no Room query, no blank screen.
    val startRoute = remember {
        val saved = savedStartRoute(context)
        if (AppLockManager.isDecoyLaunch(context)) {
            // DECOY (2026-11-07): lock block theke fresh
            // start — decoy Normal-ei khulbe, mone rakha
            // calculator-e (Scientific / CalTape) na.
            Screen.Normal.route
        } else if (saved != null && saved in calculatorRoutes) {
            saved
        } else {
            Screen.Normal.route
        }
    }
    // One-time migration from the old Room nav_state row. Runs
    // in the background and only fills the pref for the NEXT
    // launch; it never navigates this launch and never
    // overwrites a route the user picks meanwhile (the persist
    // effect below writes the pref on any real navigation, and
    // this effect re-checks that the pref is still missing).
    var migrationPending by remember {
        mutableStateOf(savedStartRoute(context) == null)
    }
    LaunchedEffect(Unit) {
        if (!migrationPending) return@LaunchedEffect
        val saved = try {
            NavStateDatabase.get(context).navStateDao().observe().first()?.route
        } catch (_: Exception) {
            null
        }
        if (savedStartRoute(context) == null) {
            saveStartRoute(
                context,
                if (saved != null && saved in calculatorRoutes) saved
                else Screen.Normal.route
            )
        }
        migrationPending = false
    }

    // RESTORE FIX (2026-11-08): process death while in front
    // restores the back stack with the tool screen (Spy etc.) on
    // top, and the ON_START guard above needs the backgrounded
    // flag, which is false when the process died while in front.
    // So on the first composition with a start route, a restored
    // non-calculator top is sent to the saved calculator as well.
    // Fresh starts are unaffected: the start destination is already
    // a calculator route, so this returns at once. Decoy launches
    // are unaffected too: the decoy branch above already forces
    // Normal, and the ON_START guard is the one that pops there.
    // Keyed on currentRoute with a once-only guard: on the very
    // first frame the back stack may not exist yet, so the check
    // must wait for the first real route instead of giving up.
    var restoreChecked by remember { mutableStateOf(false) }
    LaunchedEffect(currentRoute) {
        if (restoreChecked) return@LaunchedEffect
        val restored = navController.currentBackStackEntry?.destination?.route
                ?: return@LaunchedEffect
        restoreChecked = true
        if (restored in calculatorRoutes) return@LaunchedEffect
        if (AppLockManager.isDecoyLaunch(context)) return@LaunchedEffect
        val saved = savedStartRoute(context)
        val target =
                if (saved != null && saved in calculatorRoutes) saved
                else Screen.Normal.route
        try {
            navController.navigate(target) {
                popUpTo(navController.graph.findStartDestination().id) {
                    inclusive = true
                }
                launchSingleTop = true
            }
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(currentRoute) {
        val route = currentRoute ?: return@LaunchedEffect
        // While the Room migration is still pending, the initial
        // route must not be written over the value being
        // migrated. Any real navigation (route != start) wins
        // over the migration and is saved at once.
        if (migrationPending && route == startRoute) return@LaunchedEffect
        if (route in calculatorRoutes) {
            // Normal / Scientific / CalTape: remember it, so
            // reopen restores this calculator.
            saveStartRoute(context, route)
        } else if (route in persistRoutes) {
            // Converter / Base System / ICT / Hardcore / Moan /
            // Third Eye / Clipboard: remember Normal instead, so
            // reopen lands on the Normal calculator, not on the tool.
            saveStartRoute(context, Screen.Normal.route)
        }
        // History / BlackHole / BlackHoleSetup / AppLock: do not touch
        // the saved route. BlackHole is already popped to Normal
        // on ON_STOP by the privacy observer above.
    }

    fun closeDrawerAndGo(route: String?, after: () -> Unit = {}) {
        drawerOpen = false
        scope.launch {
            // Let the panel slide away before navigating,
            // like ModalNavigationDrawer's close() did.
            delay(0)
            after()
            if (route != null && route != currentRoute) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    // Right drawer - header + list. BlackHole / AppLock are NOT listed here.
    val drawerVisible = currentRoute != Screen.BlackHole.route &&
        currentRoute != Screen.BlackHoleSetup.route &&
        currentRoute != Screen.AppLock.route
    // Drawer width/offset/scrim - niche outer BoxWithConstraints-er
    // WINDOW size theke % hisab hobe (device size theke na).
    // The drawer must never stay open on a screen that hides
    // it (BlackHole / BlackHoleSetup / AppLock).
    LaunchedEffect(drawerVisible) { if (!drawerVisible) drawerOpen = false }
    // NAVBAR % ROOT: BoxWithConstraints window-er asol size dey -
    // split-e half height, floating-e choto window - sob % ekhan theke.
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(pageBg)) {
        val windowW = maxWidth
        val windowH = maxHeight
        val isMiniWindow = windowW < 320.dp || windowH < 480.dp
        // Drawer width % of WINDOW: normal 66.7% (2/3), mini-te 85%
        // (choto window-e 2/3 khub soru hoye jeto, item porte kosto hoto).
        val drawerWidth = if (isMiniWindow) windowW * 0.85f else windowW * 0.667f
        // Smooth slide (2026-12-21): 220 ms instead of an instant
        // jump, scrim fades with it.
        val drawerOffset by animateDpAsState(
            targetValue = if (drawerOpen) 0.dp else drawerWidth,
            animationSpec = tween(220), label = "drawerOffset"
        )
        val scrimAlpha by animateFloatAsState(
            targetValue = if (drawerOpen) 0.65f else 0f,
            animationSpec = tween(220), label = "scrimAlpha"
        )
        // Drawer % vars - sob drawerWidth / windowH-er %.
        val drawerPadH = drawerWidth * 0.067f // 16dp / 240dp
        val drawerPadV = windowH * 0.014f // 12dp / 850dp
        val drawerGapH = windowH * 0.019f // 16dp
        val drawerGapS = windowH * 0.009f // 8dp
        val headerCircle = drawerWidth * 0.217f // 52dp
        val headerIcon = headerCircle * 0.54f // 28dp
        val drawerTitleFont = (drawerWidth.value * 0.092f).sp // 22sp
        val drawerVersionFont = (drawerWidth.value * 0.05f).sp // 12sp
        val drawerItemFont = (drawerWidth.value * 0.062f).sp // 15sp
        val drawerAboutFont = (drawerWidth.value * 0.054f).sp // 13sp
        val drawerIconSize = drawerWidth * 0.10f // 24dp
        val drawerBadge = drawerWidth * 0.033f // 8dp
        val drawerCorner = drawerWidth * 0.067f // 16dp
        val drawerShadow = drawerWidth * 0.067f // 16dp
        val drawerBorder = drawerWidth * 0.004f // ~1dp
        val edgeZoneW = windowW * 0.078f // 28dp / 360dp
        val topBarPadH = windowW * 0.028f // 10dp
        val topBarPadV = windowH * 0.005f // 4dp
        val topBarCircle = windowW * 0.133f // 48dp
        val topBarHit = windowW * 0.155f // 56dp
        val topBarIcon = windowW * 0.061f // 22dp
        run {
            NavHost(
                    navController = navController,
                    startDestination = startRoute,
                    modifier = Modifier.fillMaxSize(),
                    // SCREEN ANIMATION (2026-12-21): screens used
                    // to swap instantly (Enter/Exit None), which
                    // felt abrupt. Now a short fade + small
                    // horizontal slide, mirrored on back. Kept
                    // under 250ms so navigation still feels fast.
                    enterTransition = {
                        fadeIn(tween(220)) +
                            slideInHorizontally(tween(220)) { it / 14 }
                    },
                    exitTransition = {
                        fadeOut(tween(160)) +
                            slideOutHorizontally(tween(160)) { -it / 20 }
                    },
                    popEnterTransition = {
                        fadeIn(tween(220)) +
                            slideInHorizontally(tween(220)) { -it / 14 }
                    },
                    popExitTransition = {
                        fadeOut(tween(160)) +
                            slideOutHorizontally(tween(160)) { it / 20 }
                    }
            ) {
                composable(Screen.Normal.route) {
                    NormalCalculatorScreen(
                            darkTheme = darkTheme,
                            onToggleTheme = onToggleTheme,
                            onOpenHistory = { navController.navigate(Screen.History.route) },
                            onHistoryVisibilityChange = { normalHistoryOpen = it },
                            onOpenBlackHole = { navController.navigate(Screen.BlackHole.route) },
                            onOpenBlackHoleSetup = { navController.navigate(Screen.BlackHoleSetup.route) },
                            // SWIPE FIX (2026-11-06): the calculator's own
                            // swipe detector calls this to open the drawer.
                            // A leftward swipe anywhere on the calculator
                            // opens the drawer; a rightward swipe opens
                            // History. The NavGraph's 28dp right-edge zone
                            // stays as well, for the other screens.
                            onOpenDrawer = { drawerOpen = true }
                    )
                }
                composable(Screen.Scientific.route) {
                    ScientificCalculatorScreen(
                        darkTheme = darkTheme,
                        onToggleTheme = onToggleTheme,
                        onOpenDrawer = { drawerOpen = true }
                    )
                }
                composable(Screen.CalTape.route) {
                    CalTapeCalculatorScreen(
                        darkTheme = darkTheme,
                        onToggleTheme = onToggleTheme,
                        // CALTAPE SWIPE FIX (2026-11-06): a leftward drag
                        // anywhere on CalTape now opens this drawer —
                        // the 28dp right-edge zone alone never fired
                        // there, because CalTape's own Sheets drawer
                        // sits on top of it.
                        onOpenDrawer = { drawerOpen = true }
                    )
                }
                composable(Screen.Converter.route) {
                    ConverterCalculatorScreen(
                        darkTheme = darkTheme,
                        onToggleTheme = onToggleTheme,
                        onOpenDrawer = { drawerOpen = true }
                    )
                }
                composable(Screen.BaseSystem.route) {
                    BaseSystemCalculatorScreen(
                            darkTheme = darkTheme,
                            onToggleTheme = onToggleTheme,
                            onOpenDrawer = { drawerOpen = true }
                    )
                }
                composable(Screen.Ict.route) {
                    IctCalculatorScreen(
                        darkTheme = darkTheme,
                        onToggleTheme = onToggleTheme,
                        onOpenDrawer = { drawerOpen = true }
                    )
                }
                composable(Screen.Hardcore.route) {
                    HardcoreScreen(darkTheme = darkTheme, onOpenDrawer = { drawerOpen = true })
                }
                composable(Screen.Moan.route) {
                    MoanScreen(darkTheme = darkTheme, onOpenDrawer = { drawerOpen = true })
                }
                composable(Screen.Network.route) {
                    NetworkScreen(darkTheme = darkTheme, onOpenDrawer = { drawerOpen = true })
                }
                composable(Screen.Spy.route) {
                    SpyScreen(darkTheme = darkTheme, onOpenDrawer = { drawerOpen = true })
                }
                composable(Screen.ThirdEye.route) {
                    // Legacy redirect (see Screen.ThirdEye above):
                    // never shown in the drawer; a restored old
                    // back stack lands on the recorder instead.
                    LaunchedEffect(Unit) {
                        try {
                            navController.navigate(Screen.Spy.route) {
                                popUpTo(Screen.ThirdEye.route) { inclusive = true }
                                launchSingleTop = true
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
                composable(Screen.Clipboard.route) {
                    ClipboardScreen(
                        darkTheme = darkTheme,
                        onToggleTheme = onToggleTheme,
                        // CLIPBOARD (2026-11-06): leftward swipe
                        // anywhere on the Clipboard screen opens
                        // the drawer (universal drawer rule).
                        onOpenDrawer = { drawerOpen = true }
                    )
                }
                composable(Screen.History.route) {
                    HistoryScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.BlackHole.route) {
                    BlackHoleScreen(
                            onBack = { navController.popBackStack() },
                            // THEME (2026-11-06): BlackHole follows the app's
                            // own toggle, not the system theme. No drawer
                            // here — it stays hidden, no menu trace.
                            darkTheme = darkTheme
                    )
                }
                composable(Screen.BlackHoleSetup.route) {
                    BlackHoleSetupScreen(
                            onBack = { navController.popBackStack() },
                            // THEME (2026-11-06): app toggle, not system.
                            // No drawer here — hidden screen.
                            darkTheme = darkTheme,
                            onSaved = {
                                navController.popBackStack()
                                navController.navigate(Screen.BlackHole.route)
                            }
                    )
                }
            }

            // Top bar — no big bar, no app name on top.
            // Only a floating hamburger (3-bar) on the top-RIGHT
            // (top-left clashed with CalTape's own 3-dot button).
            // History shows Back on the left instead.
            // BlackHole / BlackHoleSetup / AppLock hide it, they have
            // their own back bar.
            AnimatedVisibility(
                    visible =
                            !(currentRoute == Screen.Normal.route && normalHistoryOpen) &&
                                    currentRoute != Screen.BlackHole.route &&
                                    currentRoute != Screen.BlackHoleSetup.route &&
                                    currentRoute != Screen.AppLock.route,
                    enter = fadeIn(animationSpec = tween(0)),
                    exit = fadeOut(animationSpec = tween(0))
            ) {
                Row(
                        modifier =
                                Modifier.fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = topBarPadH, vertical = topBarPadV),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                ) {
                    when (currentRoute) {
                        Screen.History.route -> {
                            // Back stays on the top-LEFT (standard).
                            TopBarCircleButton(onClick = { navController.popBackStack() }, buttonSize = topBarCircle) {
                                Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(topBarIcon)
                                )
                            }
                            Spacer(modifier = Modifier.size(topBarHit))
                        }
                        else -> {
                            // DRAWER: 3-DOT menu on the top-RIGHT (the user
                            // asked for the 3-bar hamburger to become a
                            // 3-dot menu). Same translucent circle, now
                            // 48dp with a 56dp hit area — it opens the
                            // right drawer.
                            // Top-left is left empty on purpose: CalTape
                            // has its own top-left 3-dot button, and the
                            // two bars mixed together when both were left.
                            Spacer(modifier = Modifier.size(topBarHit))
                            TopBarCircleButton(onClick = { drawerOpen = true }, buttonSize = topBarCircle) {
                                Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = "Menu",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(topBarIcon)
                                )
                            }
                        }
                    }
                }
            }

            if (showUpdate) {
                UpdateDialog(onDismiss = { showUpdate = false })
            } else if (autoUpdateReady != null) {
                val ready = autoUpdateReady!!
                UpdateDialog(
                    onDismiss = {
                        AppUpdateManager.dismissAutoPrompt(
                            context, ready.first.version
                        )
                        autoUpdateReady = null
                    },
                    initialReady = ready
                )
            }
            if (showAbout) {
                AboutPage(
                    appVersion = appVersion,
                    darkTheme = darkTheme,
                    screenMin = minOf(windowW, windowH),
                    onClose = { showAbout = false },
                    onCheckUpdate = {
                        showAbout = false
                        showUpdate = true
                    }
                )
            }
        }

        // RIGHT DRAWER - custom panel sliding in from the
        // right. Material3's ModalNavigationDrawer only
        // opens from the left, so this is built by hand:
        // a scrim over the content, a panel 2/3 wide
        // sliding in from the right edge, and a 28dp
        // swipe zone on the right edge that opens it.
        // Left-edge swipe no longer opens anything.
        if (drawerVisible) {
            if (scrimAlpha > 0.01f) {
                Box(
                    modifier = Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = scrimAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { drawerOpen = false }
                )
            }
            if (drawerOpen || drawerOffset < drawerWidth) {
                Box(
                    modifier = Modifier.align(Alignment.CenterEnd)
                        .offset(x = drawerOffset)
                        .width(drawerWidth)
                        .fillMaxHeight()
                        .shadow(drawerShadow)
                        .background(cardBg)
                        .border(
                            drawerBorder,
                            colorScheme.outline
                        )
                        .pointerInput(drawerWidth) {
                            var acc = 0f
                            val closeThreshold = drawerWidth.toPx() * 0.25f
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { _, dragAmount ->
                                    acc += dragAmount
                                    if (acc > closeThreshold) {
                                        drawerOpen = false
                                        acc = 0f
                                    }
                                },
                                onDragEnd = { acc = 0f },
                                onDragCancel = { acc = 0f }
                            )
                        }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = drawerPadH, vertical = drawerPadV)
                    ) {
                        // Header (FIXED - scroll hoy na): theme circle + CalNyx + version + Update.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(headerCircle)
                                    .shadow(drawerWidth * 0.025f, CircleShape)
                                    .clip(CircleShape)
                                    .background(colorScheme.onSurface)
                                    .clickable { drawerOpen = false; onToggleTheme() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = "Toggle theme",
                                    tint = colorScheme.surface,
                                    modifier = Modifier.size(headerIcon)
                                )
                            }
                            Spacer(modifier = Modifier.width(drawerWidth * 0.05f))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CalNyx",
                                    fontSize = drawerTitleFont,
                                    fontWeight = FontWeight.Bold,
                                    color = onPageColor
                                )
                                if (appVersion.isNotEmpty()) {
                                    Text(
                                        text = "Version $appVersion",
                                        fontSize = drawerVersionFont,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            // INFO (header, 2026-11-07): the only i
                            // button in the drawer. Opens the About
                            // dialog. The Update icon moved to the
                            // bottom footer.
                            IconButton(onClick = { closeDrawerAndGo(null) { showAbout = true } }) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = "About this app",
                                    tint = onPageColor,
                                    modifier = Modifier.size(drawerIconSize)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(drawerGapH))
                        HorizontalDivider(color = colorScheme.outline)
                        Spacer(modifier = Modifier.height(drawerGapS))
                        // Tools list (SCROLLABLE - V fix): weight(1f) +
                        // verticalScroll, tai mini/split/floating-e list
                        // jotoi lomba hok, scroll kore sob item-e jaoa jay.
                        // Age ekhane kono scroll chilo na, ar niche
                        // Spacer(weight 1f) About-ke baire thele dito.
                        Column(
                            modifier = Modifier.fillMaxWidth().weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(windowH * 0.005f)
                        ) {
                            menuScreens.forEach { screen ->
                                NavigationDrawerItem(
                                    label = {
                                        Text(
                                            screen.title,
                                            fontSize = drawerItemFont,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (currentRoute == screen.route) FontWeight.SemiBold else FontWeight.Medium
                                        )
                                    },
                                    icon = {
                                        // BASE SYSTEM (2026-11-20): its
                                        // icon is the "69" text logo, not
                                        // the "#" (Numbers) icon. A bold
                                        // "69" centred in the icon box,
                                        // tinted by the drawer's content
                                        // colour like the other icons.
                                        if (screen == Screen.BaseSystem) {
                                            Box(
                                                modifier = Modifier.size(drawerIconSize),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "69",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = (drawerIconSize.value * 0.8f).sp,
                                                    maxLines = 1
                                                )
                                            }
                                        } else {
                                            Icon(
                                                screen.icon,
                                                contentDescription = screen.title,
                                                modifier = Modifier.size(drawerIconSize)
                                            )
                                        }
                                    },
                                    selected = currentRoute == screen.route,
                                    onClick = { closeDrawerAndGo(screen.route) },
                                    badge = {
                                        if (currentRoute == screen.route &&
                                            (screen.route == Screen.Moan.route ||
                                                screen.route == Screen.Hardcore.route)
                                        ) {
                                            Box(
                                                modifier = Modifier.size(drawerBadge)
                                                    .clip(CircleShape)
                                                    .background(CalNyxRed)
                                            )
                                        }
                                    },
                                    colors = NavigationDrawerItemDefaults.colors(
                                        selectedContainerColor = colorScheme.onSurface,
                                        selectedIconColor = colorScheme.surface,
                                        selectedTextColor = colorScheme.surface,
                                        unselectedContainerColor = Color.Transparent,
                                        unselectedIconColor = onPageColor,
                                        unselectedTextColor = onPageColor
                                    ),
                                    shape = RoundedCornerShape(drawerCorner),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        // CHECK UPDATE (FIXED FOOTER - scroll hoy na,
                        // kokhono window-er baire jabe na, mini-teo
                        // sobsomoy dekha jabe). Live status, drawer
                        // only. Idle: "Check update" black/white.
                        // Checking: "Checking update", yellow text +
                        // spinning yellow icon, version hidden.
                        // UpToDate: "Updated" green + current version
                        // below. Available: "Update available" red +
                        // old -> new version below, red. Tap always
                        // opens the UpdateDialog.
                        HorizontalDivider(color = colorScheme.outline)
                        Spacer(modifier = Modifier.height(drawerGapS))
                        NavigationDrawerItem(
                            label = {
                                when (updateStatus) {
                                    DrawerUpdateStatus.Idle -> Text(
                                        "Check update",
                                        fontSize = drawerAboutFont,
                                        fontWeight = FontWeight.Medium
                                    )
                                    DrawerUpdateStatus.Checking -> Text(
                                        "Checking update",
                                        fontSize = drawerAboutFont,
                                        fontWeight = FontWeight.Medium,
                                        color = updateYellow
                                    )
                                    DrawerUpdateStatus.UpToDate -> Column {
                                        Text(
                                            "Updated",
                                            fontSize = drawerAboutFont,
                                            fontWeight = FontWeight.Bold,
                                            color = updateGreen
                                        )
                                        Text(
                                            "v$appVersion",
                                            fontSize = drawerVersionFont,
                                            color = updateGreen
                                        )
                                    }
                                    DrawerUpdateStatus.Available -> Column {
                                        Text(
                                            "Update available",
                                            fontSize = drawerAboutFont,
                                            fontWeight = FontWeight.Bold,
                                            color = updateRed
                                        )
                                        Text(
                                            "v$appVersion → v$latestVersion",
                                            fontSize = drawerVersionFont,
                                            color = updateRed
                                        )
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    Icons.Default.Update,
                                    contentDescription = "App update",
                                    tint = when (updateStatus) {
                                        DrawerUpdateStatus.Idle -> onPageColor
                                        DrawerUpdateStatus.Checking -> updateYellow
                                        DrawerUpdateStatus.UpToDate -> updateGreen
                                        DrawerUpdateStatus.Available -> updateRed
                                    },
                                    modifier = Modifier.size(drawerIconSize)
                                        .then(
                                            if (updateStatus == DrawerUpdateStatus.Checking) {
                                                Modifier.rotate(updateSpin)
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            },
                            selected = false,
                            onClick = { closeDrawerAndGo(null) { showUpdate = true } },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = Color.Transparent,
                                unselectedContainerColor = Color.Transparent,
                                unselectedIconColor = onPageColor,
                                unselectedTextColor = onPageColor
                            ),
                            shape = RoundedCornerShape(drawerCorner),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(drawerGapS))
                    }
                }
            }
            // Right-edge swipe zone to open the drawer.
            // Only while it is closed; taps pass through
            // (only a leftward drag is claimed).
            if (!drawerOpen) {
                Box(
                    modifier = Modifier.align(Alignment.CenterEnd)
                        .width(edgeZoneW)
                        .fillMaxHeight()
                        .pointerInput(windowW) {
                            var acc = 0f
                            val openThreshold = windowW.toPx() * 0.17f
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { _, dragAmount ->
                                    acc += dragAmount
                                    if (acc < -openThreshold) {
                                        drawerOpen = true
                                        acc = 0f
                                    }
                                },
                                onDragEnd = { acc = 0f },
                                onDragCancel = { acc = 0f }
                            )
                        }
                )
            }
        }
    }
}

// Top-bar circle button — 48dp visible circle inside a 56dp hit
// area, light translucent surfaceVariant background, no shadow /
// border / black button. (Was 36dp: the user reported on 2026-11-06
// that the 3-dot menu on CalTape was hard to tap — a tap anywhere
// around the dot now opens the drawer.) ONE click handler only, on
// the outer Box, so the Back button can never fire twice.
@Composable
private fun TopBarCircleButton(
        onClick: () -> Unit,
        buttonSize: Dp, // % size - callers pass topBarCircle (window %)
        content: @Composable () -> Unit
) {
    Box(
            modifier =
                    Modifier.size(buttonSize * 1.167f)
                            .clip(CircleShape)
                            .clickable { onClick() },
            contentAlignment = Alignment.Center
    ) {
        Box(
                modifier =
                        Modifier.size(buttonSize)
                                .clip(CircleShape)
                                .background(
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                ),
                contentAlignment = Alignment.Center
        ) { content() }
    }
}

// ABOUT DIALOG (2026-11-06): opened from the drawer's bottom
// "About this app" item. Black / white only, English only.
// Top: app icon + CalNyx + version. Then a Check for updates
// button (opens the existing UpdateDialog - no new update
// mechanism), a description of the app, and a Developer Contact
// row (tap it to open masudibnbelat.vercel.app in the browser).

// APP ICON PREVIEW: the three launcher icons drawn in Compose
// (the real ones are adaptive-icon XML, which painterResource
// cannot load). Default = black circles on white, Black =
// white circles on black, Green = dark green circles on light
// green. Large, circles almost touching like the original.
@Composable
private fun AppIconPreview(variant: String, size: Dp) {
    val bg = when (variant) {
        "black" -> Color.Black
        "green" -> Color(0xFFE1F0E8)
        "blue" -> Color(0xFFE1EAF6)
        "purple" -> Color(0xFFECE5F7)
        "orange" -> Color(0xFFFBEAD9)
        "pink" -> Color(0xFFF9E3EC)
        "red" -> Color(0xFFF9E3E3)
        "teal" -> Color(0xFFDFF2F2)
        else -> Color.White
    }
    val circle = when (variant) {
        "black" -> Color.White
        "green" -> Color(0xFF10543C)
        "blue" -> Color(0xFF144A8A)
        "purple" -> Color(0xFF4B2A85)
        "orange" -> Color(0xFF9A4A08)
        "pink" -> Color(0xFF8A2450)
        "red" -> Color(0xFF8A1F1F)
        "teal" -> Color(0xFF0E5A5A)
        else -> Color.Black
    }
    val symbol = if (variant == "black") Color.Black else Color.White
    val block = size * 0.66f
    val gap = block * -0.004f
    val dia = (block - gap) / 2
    Box(
            modifier = Modifier.size(size)
                    .clip(RoundedCornerShape(size * 0.22f))
                    .background(bg),
            contentAlignment = Alignment.Center
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            listOf(listOf("\u2212", "\u00D7"), listOf("+", "=")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { sym ->
                        Box(
                                modifier = Modifier.size(dia)
                                        .clip(CircleShape)
                                        .background(circle),
                                contentAlignment = Alignment.Center
                        ) {
                            Text(
                                    text = sym,
                                    fontSize = (dia.value * 0.52f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = symbol
                            )
                        }
                    }
                }
            }
        }
    }
}

// ABOUT PAGE (redesigned 2026-12-23): opened from the drawer's
// i button. A hero card (icon, name, version pill, description,
// Check for updates), then grouped cards - App icon, Permissions,
// Developer Contact - each fading/rising in one after another.
// All colours from the theme, all sizes % of screenMin.
@Composable
private fun AboutPage(
        appVersion: String,
        darkTheme: Boolean,
        screenMin: Dp,
        onClose: () -> Unit,
        onCheckUpdate: () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val cardBg = colorScheme.surfaceContainer
    val onPageColor = colorScheme.onBackground
    val border = colorScheme.outline
    val muted = colorScheme.onSurfaceVariant
    // % sizes (screenMin = smaller screen side).
    val pad = screenMin * 0.045f
    val gap = screenMin * 0.033f        // 12dp
    val gapSm = screenMin * 0.022f      // 8dp
    val corner = screenMin * 0.083f
    val cornerSm = screenMin * 0.056f
    val heroIcon = screenMin * 0.29f
    val iconMd = screenMin * 0.061f     // 22dp
    val iconLg = screenMin * 0.067f     // 24dp
    val iconXs = screenMin * 0.056f     // 20dp
    val badge = screenMin * 0.125f      // 45dp
    val btnH = screenMin * 0.14f        // 50dp
    val fTitle = (screenMin.value * 0.09f).sp
    val fHead = (screenMin.value * 0.047f).sp   // 17sp
    val fBtn = (screenMin.value * 0.042f).sp    // 15sp
    val fBody = (screenMin.value * 0.039f).sp   // 14sp
    val fSub = (screenMin.value * 0.036f).sp    // 13sp

    val permissions = remember { OnboardingPermissions.all() }
    // Permissions state, refreshed after grants and on resume.
    var permStates by remember {
        mutableStateOf(OnboardingPermissions.checkAll(context))
    }
    fun refreshPerms() {
        permStates = OnboardingPermissions.checkAll(context)
    }
    val aboutRuntimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshPerms() }
    val aboutLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(aboutLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshPerms()
        }
        aboutLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { aboutLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    fun grantPermission(permission: AppPermission) {
        try {
            if (permission.kind == PermissionKind.RUNTIME) {
                if (permission.runtimePermissions.isNotEmpty()) {
                    aboutRuntimeLauncher.launch(
                        permission.runtimePermissions.toTypedArray()
                    )
                } else {
                    refreshPerms()
                }
            } else {
                val intent =
                    OnboardingPermissions.settingsIntent(context, permission)
                if (intent != null) context.startActivity(intent)
            }
        } catch (_: Exception) {
        }
    }

    // App icon choice: which launcher alias is enabled right now
    // ("default", "black" or "green").
    fun aliasEnabled(suffix: String): Boolean = try {
        context.packageManager.getComponentEnabledSetting(
            ComponentName(
                context.packageName,
                context.packageName + suffix
            )
        ) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    } catch (_: Exception) {
        false
    }
    var selectedIcon by remember {
        mutableStateOf(
            when {
                aliasEnabled(".MainActivityBlack") -> "black"
                aliasEnabled(".MainActivityGreen") -> "green"
                aliasEnabled(".MainActivityBlue") -> "blue"
                aliasEnabled(".MainActivityPurple") -> "purple"
                aliasEnabled(".MainActivityOrange") -> "orange"
                aliasEnabled(".MainActivityPink") -> "pink"
                aliasEnabled(".MainActivityRed") -> "red"
                aliasEnabled(".MainActivityTeal") -> "teal"
                else -> "default"
            }
        )
    }
    fun setAppIcon(variant: String) {
        if (variant == selectedIcon) return
        try {
            val pm = context.packageManager
            val aliases = mapOf(
                "default" to ".MainActivityDefault",
                "black" to ".MainActivityBlack",
                "green" to ".MainActivityGreen",
                "blue" to ".MainActivityBlue",
                "purple" to ".MainActivityPurple",
                "orange" to ".MainActivityOrange",
                "pink" to ".MainActivityPink",
                "red" to ".MainActivityRed",
                "teal" to ".MainActivityTeal"
            )
            // Enable the chosen alias first so the launcher never
            // sees zero icons, then disable the other two.
            pm.setComponentEnabledSetting(
                ComponentName(
                    context.packageName,
                    context.packageName + aliases.getValue(variant)
                ),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            aliases.forEach { (key, suffix) ->
                if (key != variant) {
                    pm.setComponentEnabledSetting(
                        ComponentName(
                            context.packageName,
                            context.packageName + suffix
                        ),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            selectedIcon = variant
            Toast.makeText(
                context, "App icon changed", Toast.LENGTH_SHORT
            ).show()
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "Could not change the app icon",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Staggered entrance: hero, icon, permissions, contact.
    var stage by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        for (next in 1..4) {
            stage = next
            delay(80)
        }
    }

    BackHandler { onClose() }
    Box(
            modifier = Modifier.fillMaxSize()
                    .background(colorScheme.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                    modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = gapSm, vertical = gapSm),
                    verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = onPageColor
                    )
                }
                Text(
                        text = "About",
                        fontSize = (screenMin.value * 0.061f).sp,
                        fontWeight = FontWeight.Bold,
                        color = onPageColor
                )
            }
            Column(
                    modifier = Modifier.fillMaxWidth().weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = gapSm, vertical = gapSm),
                    verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                // ---------- HERO ----------
                AnimatedVisibility(
                    visible = stage >= 1,
                    enter = fadeIn(tween(360)) +
                        slideInVertically(tween(360)) { it / 8 }
                ) {
                    Column(
                            modifier = Modifier.fillMaxWidth()
                                    .shadow(gapSm, RoundedCornerShape(corner))
                                    .clip(RoundedCornerShape(corner))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                colorScheme.primaryContainer,
                                                cardBg,
                                                colorScheme.secondaryContainer
                                            )
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        border.copy(alpha = 0.35f),
                                        RoundedCornerShape(corner)
                                    )
                                    .padding(pad),
                            horizontalAlignment =
                                Alignment.CenterHorizontally,
                            verticalArrangement =
                                Arrangement.spacedBy(gapSm)
                    ) {
                        AppIconPreview(
                            variant = selectedIcon,
                            size = heroIcon
                        )
                        Text(
                                text = "CalNyx",
                                fontSize = fTitle,
                                fontWeight = FontWeight.Bold,
                                color = onPageColor
                        )
                        if (appVersion.isNotEmpty()) {
                            Box(
                                    modifier = Modifier
                                            .clip(
                                                RoundedCornerShape(
                                                    percent = 50
                                                )
                                            )
                                            .background(onPageColor)
                                            .padding(
                                                horizontal = gap,
                                                vertical = gapSm / 2
                                            )
                            ) {
                                Text(
                                        text = "Version $appVersion",
                                        fontSize = fSub,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.background
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(gapSm))
                        Box(
                                modifier = Modifier.fillMaxWidth()
                                        .height(btnH)
                                        .clip(RoundedCornerShape(cornerSm))
                                        .background(onPageColor)
                                        .clickable { onCheckUpdate() },
                                contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Icon(
                                        Icons.Default.Update,
                                        contentDescription = null,
                                        tint = colorScheme.background,
                                        modifier = Modifier.size(iconXs)
                                )
                                Spacer(modifier = Modifier.width(gapSm))
                                Text(
                                        text = "Check for updates",
                                        fontSize = fBtn,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.background
                                )
                            }
                        }
                    }
                }

                // ---------- APP ICON ----------
                AnimatedVisibility(
                    visible = stage >= 2,
                    enter = fadeIn(tween(360)) +
                        slideInVertically(tween(360)) { it / 8 }
                ) {
                    Column(
                            modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(corner))
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        border.copy(alpha = 0.35f),
                                        RoundedCornerShape(corner)
                                    )
                                    .padding(pad),
                            verticalArrangement =
                                Arrangement.spacedBy(gap)
                    ) {
                        Column {
                            Text(
                                    text = "App icon",
                                    fontSize = fHead,
                                    fontWeight = FontWeight.Bold,
                                    color = onPageColor
                            )
                            Text(
                                    text = "Tap one to set it as the " +
                                        "launcher icon.",
                                    fontSize = fSub,
                                    color = muted
                            )
                        }
                        listOf(
                            "default", "black", "green",
                            "blue", "purple", "orange",
                            "pink", "red", "teal"
                        ).chunked(3).forEach { rowVariants ->
                        Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement =
                                    Arrangement.spacedBy(gap)
                        ) {
                            rowVariants.forEach { variant ->
                                val selected = selectedIcon == variant
                                val optionScale by animateFloatAsState(
                                    targetValue = if (selected) 1.04f
                                        else 1f,
                                    animationSpec = tween(250),
                                    label = "iconOptionScale"
                                )
                                Column(
                                        horizontalAlignment =
                                            Alignment.CenterHorizontally,
                                        verticalArrangement =
                                            Arrangement.spacedBy(gapSm),
                                        modifier = Modifier.weight(1f)
                                                .graphicsLayer {
                                                    scaleX = optionScale
                                                    scaleY = optionScale
                                                }
                                                .clip(
                                                    RoundedCornerShape(
                                                        cornerSm
                                                    )
                                                )
                                                .background(
                                                    colorScheme.background
                                                        .copy(alpha = 0.6f)
                                                )
                                                .border(
                                                    if (selected) {
                                                        screenMin * 0.007f
                                                    } else {
                                                        1.dp
                                                    },
                                                    if (selected) onPageColor
                                                    else border,
                                                    RoundedCornerShape(
                                                        cornerSm
                                                    )
                                                )
                                                .clickable {
                                                    setAppIcon(variant)
                                                }
                                                .padding(gap)
                                ) {
                                    AppIconPreview(
                                        variant = variant,
                                        size = screenMin * 0.20f
                                    )
                                    Row(
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {
                                        if (selected) {
                                            Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = onPageColor,
                                                    modifier = Modifier
                                                        .size(iconXs)
                                            )
                                            Spacer(
                                                modifier = Modifier
                                                    .width(gapSm / 2)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                        }
                }

                // ---------- PERMISSIONS ----------
                AnimatedVisibility(
                    visible = stage >= 3,
                    enter = fadeIn(tween(360)) +
                        slideInVertically(tween(360)) { it / 8 }
                ) {
                    Column(
                            modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(corner))
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        border.copy(alpha = 0.35f),
                                        RoundedCornerShape(corner)
                                    )
                                    .padding(pad),
                            verticalArrangement =
                                Arrangement.spacedBy(gapSm)
                    ) {
                        Column {
                            Text(
                                    text = "Permissions",
                                    fontSize = fHead,
                                    fontWeight = FontWeight.Bold,
                                    color = onPageColor
                            )
                            Text(
                                    text = "Only what a feature needs, " +
                                        "asked when you use it.",
                                    fontSize = fSub,
                                    color = muted
                            )
                        }
                        Spacer(modifier = Modifier.height(gapSm))
                        permissions
                            .forEachIndexed { index, permission ->
                                val granted =
                                    permStates[permission.id] == true
                                val isStop = permission.id ==
                                    OnboardingPermissions
                                        .ID_STOP_NOTIFICATIONS
                                val isToggle = permission.kind ==
                                    PermissionKind.TOGGLE
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = border.copy(alpha = 0.5f)
                                    )
                                }
                                Row(
                                        modifier = Modifier.fillMaxWidth()
                                                .padding(
                                                    vertical = gapSm
                                                ),
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                ) {
                                    Box(
                                            modifier = Modifier.size(badge)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (granted &&
                                                            !isStop
                                                        ) {
                                                            onPageColor
                                                        } else {
                                                            colorScheme
                                                                .surfaceVariant
                                                        }
                                                    ),
                                            contentAlignment =
                                                Alignment.Center
                                    ) {
                                        Icon(
                                                permission.icon,
                                                contentDescription = null,
                                                tint = if (granted &&
                                                    !isStop
                                                ) {
                                                    colorScheme.background
                                                } else {
                                                    onPageColor
                                                },
                                                modifier = Modifier
                                                    .size(iconMd)
                                        )
                                    }
                                    Spacer(
                                        modifier = Modifier.width(gap)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                                text = permission.title,
                                                fontSize = fBtn,
                                                fontWeight =
                                                    FontWeight.Bold,
                                                color = onPageColor
                                        )
                                        Text(
                                                text = if (granted) {
                                                    if (isStop) {
                                                        "Notifications are off"
                                                    } else if (isToggle) {
                                                        "Hidden"
                                                    } else {
                                                        "Granted"
                                                    }
                                                } else {
                                                    permission.description
                                                },
                                                fontSize = fSub,
                                                color = muted
                                        )
                                    }
                                    Spacer(
                                        modifier = Modifier.width(gapSm)
                                    )
                                    if (isToggle) {
                                        Switch(
                                                checked = granted,
                                                onCheckedChange = {
                                                    OnboardingPermissions
                                                        .setToggle(
                                                            context,
                                                            permission, it
                                                        )
                                                    refreshPerms()
                                                },
                                                colors =
                                                    SwitchDefaults.colors(
                                                        checkedThumbColor =
                                                            colorScheme
                                                                .background,
                                                        checkedTrackColor =
                                                            onPageColor,
                                                        uncheckedThumbColor =
                                                            onPageColor,
                                                        uncheckedTrackColor =
                                                            border
                                                    )
                                        )
                                    } else if (granted) {
                                        Box(
                                                modifier = Modifier
                                                        .size(iconLg)
                                                        .clip(CircleShape)
                                                        .background(
                                                            onPageColor
                                                        ),
                                                contentAlignment =
                                                    Alignment.Center
                                        ) {
                                            Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = colorScheme
                                                        .background,
                                                    modifier = Modifier
                                                        .size(iconXs)
                                            )
                                        }
                                    } else {
                                        Box(
                                                modifier = Modifier
                                                        .clip(
                                                            RoundedCornerShape(
                                                                percent = 50
                                                            )
                                                        )
                                                        .background(
                                                            onPageColor
                                                        )
                                                        .clickable {
                                                            grantPermission(
                                                                permission
                                                            )
                                                        }
                                                        .padding(
                                                            horizontal = gap,
                                                            vertical = gapSm
                                                        )
                                        ) {
                                            Text(
                                                    text = if (isStop) {
                                                        "Turn off"
                                                    } else {
                                                        "Grant"
                                                    },
                                                    fontSize = fBody,
                                                    fontWeight =
                                                        FontWeight.Bold,
                                                    color = colorScheme
                                                        .background
                                            )
                                        }
                                    }
                                }
                            }
                    }
                }

                // ---------- DEVELOPER CONTACT ----------
                AnimatedVisibility(
                    visible = stage >= 4,
                    enter = fadeIn(tween(360)) +
                        slideInVertically(tween(360)) { it / 8 }
                ) {
                    Column(
                            modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(corner))
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        border.copy(alpha = 0.35f),
                                        RoundedCornerShape(corner)
                                    )
                                    .padding(pad),
                            verticalArrangement =
                                Arrangement.spacedBy(gap)
                    ) {
                        Text(
                                text = "Developer Contact",
                                fontSize = fHead,
                                fontWeight = FontWeight.Bold,
                                color = onPageColor
                        )
                        // Website row.
                        Row(
                                modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(cornerSm))
                                        .background(
                                            colorScheme.background
                                                .copy(alpha = 0.6f)
                                        )
                                        .border(
                                            1.dp, border,
                                            RoundedCornerShape(cornerSm)
                                        )
                                        .clickable {
                                            try {
                                                context.startActivity(
                                                    Intent(
                                                        Intent.ACTION_VIEW,
                                                        Uri.parse(WEBSITE_URL)
                                                    )
                                                )
                                            } catch (_: Exception) {
                                                Toast.makeText(
                                                    context,
                                                    "Could not open " +
                                                        "the website",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        .padding(gap),
                                verticalAlignment =
                                    Alignment.CenterVertically
                        ) {
                            Box(
                                    modifier = Modifier.size(badge)
                                            .clip(CircleShape)
                                            .background(onPageColor),
                                    contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                        Icons.Default.Language,
                                        contentDescription = null,
                                        tint = colorScheme.background,
                                        modifier = Modifier.size(iconLg)
                                )
                            }
                            Spacer(modifier = Modifier.width(gap))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                        text = "Website",
                                        fontSize = fBtn,
                                        fontWeight = FontWeight.Bold,
                                        color = onPageColor
                                )
                                Text(
                                        text = WEBSITE_URL
                                            .removePrefix("https://"),
                                        fontSize = fSub,
                                        color = muted
                                )
                            }
                            Text(
                                    text = "›",
                                    fontSize = fTitle,
                                    color = muted
                            )
                        }
                        // Open Source row: GitHub icon + repo link.
                        Row(
                                modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(cornerSm))
                                        .background(
                                            colorScheme.background
                                                .copy(alpha = 0.6f)
                                        )
                                        .border(
                                            1.dp, border,
                                            RoundedCornerShape(cornerSm)
                                        )
                                        .clickable {
                                            try {
                                                context.startActivity(
                                                    Intent(
                                                        Intent.ACTION_VIEW,
                                                        Uri.parse(GITHUB_URL)
                                                    )
                                                )
                                            } catch (_: Exception) {
                                                Toast.makeText(
                                                    context,
                                                    "Could not open GitHub",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        .padding(gap),
                                verticalAlignment =
                                    Alignment.CenterVertically
                        ) {
                            Box(
                                    modifier = Modifier.size(badge)
                                            .clip(CircleShape)
                                            .background(onPageColor),
                                    contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                        Icons.Default.Github,
                                        contentDescription = "GitHub",
                                        tint = colorScheme.background,
                                        modifier = Modifier.size(iconLg)
                                )
                            }
                            Spacer(modifier = Modifier.width(gap))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                        text = "Open Source",
                                        fontSize = fBtn,
                                        fontWeight = FontWeight.Bold,
                                        color = onPageColor
                                )
                                Text(
                                        text = GITHUB_URL
                                            .removePrefix("https://"),
                                        fontSize = fSub,
                                        color = muted
                                )
                            }
                            Text(
                                    text = "›",
                                    fontSize = fTitle,
                                    color = muted
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(gap))
            }
        }
    }
}
