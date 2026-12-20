// FILE: app/src/main/java/com/calnyx/app/clipboard/ClipboardCaptureActivity.kt
// NEW FILE - Clipboard fix (2026-11-20).
// Target: app/src/main/java/com/calnyx/app/clipboard/ClipboardCaptureActivity.kt
// First package line: package com.calnyx.app.clipboard
// First class line: class ClipboardCaptureActivity : Activity()
// Transparent, no-UI activity. It exists for ONE reason: while it is
// resumed, CalNyx IS the focused app, so Android 10+ allows
// ClipboardManager.getPrimaryClip() to return the real clip. It
// reads once via ClipboardCapture.saveNow(), then finishes. No
// layout, no animation, noHistory, excluded from Recents (see the
// manifest block in AndroidManifest-CLIPBOARD-ACTIVITY.xml).
// The read happens in onResume(), not onCreate(): focus is only
// guaranteed once the activity is resumed. A 1.5 s watchdog finishes
// it even if the read hangs (for example a slow image decode), so
// it can never get stuck on screen.
package com.calnyx.app.clipboard

import android.app.Activity
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ClipboardCaptureActivity : Activity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var saveStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // No setContentView: the translucent theme shows whatever
        // was underneath. Watchdog: never stay alive past 2.5 s.
        scope.launch {
            delay(2500L)
            if (!isFinishing) {
                try {
                    finish()
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Fallback only: if window focus never arrives (some OEM
        // builds), still try the read after a short wait instead
        // of finishing without saving anything.
        scope.launch {
            delay(700L)
            startSave()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // FOCUS FIX: the read used to happen in onResume(), but
        // clipboard access needs the WINDOW to be focused, which
        // happens a moment AFTER onResume(). Reading too early
        // returned null (BLOCKED), the activity finished at
        // once, and the copy was lost. Now the read starts when
        // this window actually gains focus.
        if (hasFocus) startSave()
    }

    private fun startSave() {
        if (saveStarted || isFinishing) return
        saveStarted = true
        scope.launch {
            try {
                val first = withContext(Dispatchers.IO) {
                    ClipboardCapture.saveNow(applicationContext, assumeFocused = true)
                }
                if (first != SaveResult.SAVED) {
                    // RACE FIX: a "Copy" tap launches this activity
                    // possibly BEFORE the other app has put the new
                    // text on the clipboard, so the first read sees
                    // the OLD clip (DUPLICATE) or nothing (EMPTY).
                    // Wait briefly and read once more - by then the
                    // new copy is there. Dedup stops any double save.
                    delay(400L)
                    withContext(Dispatchers.IO) {
                        ClipboardCapture.saveNow(applicationContext, assumeFocused = true)
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    finish()
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
