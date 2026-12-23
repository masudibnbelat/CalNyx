// FILE: app/src/main/java/com/calnyx/app/moan/MoanControlPrefs.kt
// NEW FILE - Moan Control settings. SharedPreferences only, offline.
// Ball: on/off, size (dp), opacity (%). No server, no account.
package com.calnyx.app.moan

import android.content.Context

// What a ball tap gesture does. Assigned per tap count
// (single / double / triple) in Hardcore > Floating Ball.
enum class BallAction(val id: String, val label: String) {
    PANEL("panel", "Open panel"),
    PASTE("paste", "Paste clipboard"),
    SCREENSHOT("screenshot", "Screenshot"),
    TORCH("torch", "Flashlight on/off"),
    POWER("power", "Power menu"),
    LOCK("lock", "Lock screen"),
    BACK("back", "Back"),
    HOME("home", "Home"),
    RECENTS("recents", "Recent apps"),
    NONE("none", "Do nothing");

    companion object {
        fun fromId(id: String?, fallback: BallAction): BallAction =
            entries.firstOrNull { it.id == id } ?: fallback
    }
}

object MoanControlPrefs {

    private const val PREFS = "moan_control_prefs"
    private const val KEY_BALL_ENABLED = "ball_enabled"
    private const val KEY_BALL_SIZE_DP = "ball_size_dp"
    private const val KEY_BALL_OPACITY = "ball_opacity_percent"
    private const val KEY_BALL_X = "ball_x"
    private const val KEY_BALL_Y = "ball_y"
    private const val KEY_BALL_TUCKED = "ball_tucked"
    private const val KEY_ORIENTATION = "orientation_mode"
    private const val KEY_TORCH_ON = "torch_on"
    private const val KEY_BALL_SINGLE_TAP = "ball_single_tap"
    private const val KEY_BALL_DOUBLE_TAP = "ball_double_tap"
    private const val KEY_BALL_TRIPLE_TAP = "ball_triple_tap"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isBallEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BALL_ENABLED, false)

    fun setBallEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BALL_ENABLED, enabled).apply()
    }

    // Ball size 32..64 dp, default 44 dp (as in the screenshot).
    fun getBallSizeDp(context: Context): Int =
        prefs(context).getInt(KEY_BALL_SIZE_DP, 44).coerceIn(32, 64)

    fun setBallSizeDp(context: Context, dp: Int) {
        prefs(context).edit().putInt(KEY_BALL_SIZE_DP, dp.coerceIn(32, 64)).apply()
    }

    // Opacity 30..100 %, default 70 %.
    fun getBallOpacity(context: Context): Int =
        prefs(context).getInt(KEY_BALL_OPACITY, 70).coerceIn(30, 100)

    fun setBallOpacity(context: Context, percent: Int) {
        prefs(context).edit().putInt(KEY_BALL_OPACITY, percent.coerceIn(30, 100)).apply()
    }

    fun getBallX(context: Context): Int = prefs(context).getInt(KEY_BALL_X, -1)
    fun getBallY(context: Context): Int = prefs(context).getInt(KEY_BALL_Y, -1)

    fun setBallPosition(context: Context, x: Int, y: Int) {
        prefs(context).edit().putInt(KEY_BALL_X, x).putInt(KEY_BALL_Y, y).apply()
    }

    // SNAP + TUCK (2026-11-22): true while the ball is tucked 2/3
    // into the wall. The saved X is always the docked edge - the
    // flag is what remembers the tuck across restarts.
    fun isBallTucked(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BALL_TUCKED, false)

    fun setBallTucked(context: Context, tucked: Boolean) {
        prefs(context).edit().putBoolean(KEY_BALL_TUCKED, tucked).apply()
    }

    // Screen Orientation mode: "up" (0 deg), "down" (180 deg)
    // or "normal". The old "auto" mode was removed (user
    // request) - a previously saved "auto" (or anything unknown)
    // now reads back as "normal", so the Hardcore page and the
    // ball always show one of the three real modes selected.
    // This only mirrors what was last set in the app; the real
    // setting lives in the phone's system settings
    // (ACCELEROMETER_ROTATION / USER_ROTATION), so it survives
    // closing the app and reboot, until changed again.
    fun getOrientationMode(context: Context): String =
        when (prefs(context).getString(KEY_ORIENTATION, "normal")) {
            "up" -> "up"
            "down" -> "down"
            else -> "normal"
        }

    fun setOrientationMode(context: Context, mode: String) {
        val safeMode = when (mode) {
            "up" -> "up"
            "down" -> "down"
            else -> "normal"
        }
        prefs(context).edit().putString(KEY_ORIENTATION, safeMode).apply()
    }

    // Flashlight: on until the user turns it off by hand.
    // Closing the ball panel must never change it. This only
    // mirrors what the app last set; the panel also listens
    // to the system's torch callback for the real state.
    fun isTorchOn(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TORCH_ON, false)

    fun setTorchOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_TORCH_ON, on).apply()
    }

    // Ball gestures: which action each tap count runs.
    // Defaults keep the old behaviour: single = panel,
    // double = paste clipboard, triple = nothing.
    fun getBallAction(context: Context, tapCount: Int): BallAction =
        when (tapCount) {
            1 -> BallAction.fromId(
                prefs(context).getString(KEY_BALL_SINGLE_TAP, null),
                BallAction.PANEL
            )
            2 -> BallAction.fromId(
                prefs(context).getString(KEY_BALL_DOUBLE_TAP, null),
                BallAction.PASTE
            )
            else -> BallAction.fromId(
                prefs(context).getString(KEY_BALL_TRIPLE_TAP, null),
                BallAction.NONE
            )
        }

    fun setBallAction(context: Context, tapCount: Int, action: BallAction) {
        val key = when (tapCount) {
            1 -> KEY_BALL_SINGLE_TAP
            2 -> KEY_BALL_DOUBLE_TAP
            else -> KEY_BALL_TRIPLE_TAP
        }
        prefs(context).edit().putString(key, action.id).apply()
    }
}
