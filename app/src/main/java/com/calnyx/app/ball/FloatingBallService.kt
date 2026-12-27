// SNAP + TUCK (2026-11-22): the ball never rests mid-screen any more.
// On drag release it glides (~260ms, decelerate) to the NEARER edge
// (left / right by centre ratio) and stays fully visible there. Push
// it past the edge it is docked on and it TUCKS: 2/3 hidden in the
// wall, 1/3 visible outside. A tap on the tucked ball only slides
// it back out to the edge - it never opens the panel / toolbar.
// Dragging a tucked ball inward undocks it. Docked edge + tucked
// flag are persisted in MoanControlPrefs, so a restart restores
// the same state. Lock / panel / recording / hide-show logic below
// is unchanged.
// LOCK-SCREEN FIX (2026-11-21): the floating ball must NOT show on the
// lock screen (FLAG_SHOW_WHEN_LOCKED removed from showBall). The user
// must unlock first. The ball still stays during screen recording while unlocked.
// FILE: app/src/main/java/com/calnyx/app/ball/FloatingBallService.kt
// CRASHFIX VERSION - white ball, NO border, shadow only.
// Size / opacity changes NO LONGER stop + restart the service.
// That restart (stopSelf, then startForegroundService right
// after) crashed the app when the user moved the size / opacity
// slider. Now the slider sends ACTION_UPDATE and the running
// service re-applies size + opacity to the existing ball view
// in place (updateViewLayout) - no destroy, no recreate, no
// foreground-service restart, so no crash, and the ball does
// not blink away and back.
// Ball: totally white fill, no stroke/border. Shadow via elevation
// (8dp) so it stays visible on white. Still clamped inside screen.
// Tap opens BallPanelActivity (transparent Compose Material 3
// panel). The old View-based panel is removed - Compose needs a
// real Activity, and only an Activity can request Camera
// permission for the flashlight. Size / opacity come from
// MoanControlPrefs. Tap = panel, double-tap = paste clipboard
// into the focused text field (via Accessibility), drag = move.
package com.calnyx.app.ball

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.calnyx.app.spy.SpyScreenRecordService
import com.calnyx.app.applock.AppLockService
import com.calnyx.app.R
import com.calnyx.app.moan.BallAction
import com.calnyx.app.moan.MoanControlPrefs
import com.calnyx.app.hardcore.OrientationGuard

class FloatingBallService : Service() {

    companion object {
        const val ACTION_START = "com.calnyx.app.moan.START_BALL"
        const val ACTION_STOP = "com.calnyx.app.moan.STOP_BALL"
        const val ACTION_UPDATE = "com.calnyx.app.moan.UPDATE_BALL"
        private const val NOTIF_ID = 1001
        private const val CHANNEL_ID = "moan_ball"
        // Snap glide duration is scaled by distance between
        // these bounds, so a short hop is quick and a full
        // cross-screen glide does not feel rushed.
        private const val SNAP_ANIM_MIN_MS = 160L
        private const val SNAP_ANIM_MAX_MS = 340L
        // Fling speed (px/s) past which the release direction,
        // not the ball's position, picks the docked edge.
        private const val FLING_VELOCITY_PX_S = 800f

        fun canDrawOverlays(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
            }

        fun start(context: Context) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, FloatingBallService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
                // Foreground-service start refused from the
                // background (boot / OEM rule): never crash.
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingBallService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                try { context.stopService(intent) } catch (_: Exception) {}
            }
        }

        // Re-apply size / opacity to the ball that is already
        // showing, WITHOUT stopping or restarting the service.
        // Uses plain startService (not startForegroundService):
        // the service is already running, so this only delivers
        // the intent to onStartCommand - no foreground-service
        // restart, no WindowManager destroy / recreate race.
        fun update(context: Context) {
            val intent = Intent(context, FloatingBallService::class.java).apply {
                action = ACTION_UPDATE
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        // HIDE / SHOW (2026-11-20): the ball is hidden instead
        // of FLAG_SECURE (see showBall) - FLAG_SECURE made the
        // system refuse EVERY screenshot on this phone ("Cannot
        // capture screenshot. The page contains personal
        // information."), even on the plain home screen. So the
        // ball is removed from the screen when it must not be
        // captured, and put back after:
        //   hide(context, reshowAfterMs): reshowAfterMs > 0
        //   re-shows the ball after that delay (the Screenshot
        //   button: hide, shoot, ball comes back by itself);
        //   reshowAfterMs = 0 stays hidden until show().
        //   (The screen recorder NO LONGER hides the ball -
        //   2026-11-20, the tools are needed during recording.)
        // Both are no-ops when the ball is off in settings.
        private const val ACTION_HIDE = "com.calnyx.app.moan.HIDE_BALL"
        private const val ACTION_SHOW = "com.calnyx.app.moan.SHOW_BALL"
        private const val EXTRA_RESHOW_AFTER_MS = "reshow_after_ms"

        fun hide(context: Context, reshowAfterMs: Long = 0L) {
            if (!MoanControlPrefs.isBallEnabled(context)) return
            val intent = Intent(context, FloatingBallService::class.java).apply {
                action = ACTION_HIDE
                putExtra(EXTRA_RESHOW_AFTER_MS, reshowAfterMs)
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun show(context: Context) {
            if (!MoanControlPrefs.isBallEnabled(context)) return
            val intent = Intent(context, FloatingBallService::class.java).apply {
                action = ACTION_SHOW
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        // SCREEN RECORD (2026-11-20): bring the ball above the
        // draw overlay, without restarting the service. The
        // recorder calls this after adding its overlay and
        // whenever a tool is picked, so the ball stays tappable
        // while drawing. Plain startService: the service is
        // already running, so this only delivers the intent to
        // onStartCommand.
        private const val ACTION_BRING_TO_FRONT = "com.calnyx.app.moan.BRING_BALL_TO_FRONT"

        fun bringToFront(context: Context) {
            val intent = Intent(context, FloatingBallService::class.java).apply {
                action = ACTION_BRING_TO_FRONT
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }

    private var windowManager: WindowManager? = null
    // SNAP + TUCK state: the running glide animation (cancelled on
    // the next touch down / remove) and whether the ball is tucked.
    private var snapAnimator: ValueAnimator? = null
    private var isTucked: Boolean = false
    private var ballView: View? = null
    private var params: WindowManager.LayoutParams? = null

    // Delayed re-show for hide(reshowAfterMs). Cancelled on
    // show() and onDestroy().
    private val mainHandler = Handler(Looper.getMainLooper())
    private var reshowRunnable: Runnable? = null
    // Once startForeground has succeeded, UPDATE/HIDE/SHOW
    // (plain startService intents) must not rebuild the
    // notification and re-foreground on every slider tick.
    private var foregroundStarted = false
    private var cachedNotification: Notification? = null

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()

    // SNAP + TUCK: docked = fully visible at the edge, tucked =
    // 2/3 hidden in the wall, 1/3 visible outside.
    private fun dockedX(leftSide: Boolean, sizePx: Int): Int {
        val screenW = resources.displayMetrics.widthPixels
        return if (leftSide) 0 else (screenW - sizePx).coerceAtLeast(0)
    }

    private fun tuckedX(leftSide: Boolean, sizePx: Int): Int {
        val screenW = resources.displayMetrics.widthPixels
        return if (leftSide) -(sizePx * 2 / 3) else screenW - sizePx / 3
    }

    private fun isLeftSide(x: Int, sizePx: Int): Boolean {
        val screenW = resources.displayMetrics.widthPixels
        return x + sizePx / 2 < screenW / 2
    }

    // Clamp while DRAGGING: the ball may sink 2/3 into the wall
    // (that is how a tuck starts), but never further.
    private fun clampDragPosition(p: WindowManager.LayoutParams, sizePx: Int) {
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        p.x = p.x.coerceIn(-(sizePx * 2 / 3), (screenW - sizePx / 3).coerceAtLeast(0))
        p.y = p.y.coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
    }

    // Clamp the ball fully inside the screen, for the given size.
    // Used on start / size change when the ball is NOT tucked.
    private fun clampPosition(p: WindowManager.LayoutParams, sizePx: Int) {
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        p.x = p.x.coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
        p.y = p.y.coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
    }

    private fun cancelSnapAnimation() {
        try {
            snapAnimator?.cancel()
        } catch (_: Exception) {
        }
        snapAnimator = null
    }

    // Light snap animation: glide to targetX in ~260ms with a
    // decelerate ease, then run onDone (which persists the
    // settled position). No bounce, no overshoot - calm only.
    private fun animateBallTo(targetX: Int, tucked: Boolean, onDone: (() -> Unit)? = null) {
        val view = ballView ?: run { onDone?.invoke(); return }
        val p = params ?: run { onDone?.invoke(); return }
        val wm = windowManager ?: run { onDone?.invoke(); return }
        cancelSnapAnimation()
        val fromX = p.x
        if (fromX == targetX) {
            isTucked = tucked
            onDone?.invoke()
            return
        }
        val distance = kotlin.math.abs(targetX - fromX)
        val animator = ValueAnimator.ofInt(fromX, targetX).apply {
            duration = (140L + distance / 5L)
                .coerceIn(SNAP_ANIM_MIN_MS, SNAP_ANIM_MAX_MS)
            // Fast-out, slow-in: starts moving at once, then
            // settles into the edge instead of stopping dead.
            interpolator = OvershootInterpolator(0.9f)
            addUpdateListener {
                try {
                    p.x = it.animatedValue as Int
                    wm.updateViewLayout(view, p)
                } catch (_: Exception) {
                }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    isTucked = tucked
                    snapAnimator = null
                    onDone?.invoke()
                }

                override fun onAnimationCancel(animation: android.animation.Animator) {
                    snapAnimator = null
                }
            })
        }
        snapAnimator = animator
        animator.start()
    }

    // Settle after a drag release: pushed past the edge -> tuck;
    // otherwise snap to the nearer edge, fully visible. Persists
    // the docked edge + tucked flag once the glide finishes.
    private fun settleAfterDrag(sizePx: Int, velocityX: Float = 0f) {
        val p = params ?: return
        val screenW = resources.displayMetrics.widthPixels
        // A clear fling picks the edge by direction, so throwing
        // the ball left docks it left even if it was released
        // just right of centre (and the other way round).
        val leftSide = when {
            p.x < 0 -> true
            p.x > screenW - sizePx -> false
            velocityX < -FLING_VELOCITY_PX_S -> true
            velocityX > FLING_VELOCITY_PX_S -> false
            else -> isLeftSide(p.x, sizePx)
        }
        val docked = dockedX(leftSide, sizePx)
        if (p.x < 0 || p.x > screenW - sizePx) {
            val target = tuckedX(leftSide, sizePx)
            animateBallTo(target, true) {
                MoanControlPrefs.setBallPosition(this, docked, p.y)
                MoanControlPrefs.setBallTucked(this, true)
            }
        } else {
            animateBallTo(docked, false) {
                MoanControlPrefs.setBallPosition(this, docked, p.y)
                MoanControlPrefs.setBallTucked(this, false)
            }
        }
    }

    private fun createNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Floating Ball",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            try {
                nm.createNotificationChannel(channel)
            } catch (_: Exception) {
            }
        }
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pending = launchIntent?.let {
            PendingIntent.getActivity(
                this, 0, it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("CalNyx")
            .setContentText("Floating Ball is on")
            .setOngoing(true)
        if (pending != null) builder.setContentIntent(pending)
        return builder.build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Orientation guard: re-apply the saved rotation mode
        // (up / down) if the system reset it. Same package, no
        // import needed. No-op in Auto mode.
        try {
            OrientationGuard.refresh(this)
        } catch (_: Exception) {
        }
        if (intent?.action == ACTION_STOP) {
            removeBall()
            foregroundStarted = false
            cachedNotification = null
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_BRING_TO_FRONT) {
            // Re-add the ball above the draw overlay. No
            // re-foreground: the service is already running.
            bringBallToFront()
            return START_STICKY
        }
        // UPDATE/HIDE/SHOW arrive by plain startService while
        // already foreground: skip the notification rebuild +
        // startForeground entirely. A real (re)start still
        // foregrounds, reusing the cached notification.
        val alreadyForeground = foregroundStarted &&
            intent?.action in listOf(ACTION_UPDATE, ACTION_HIDE, ACTION_SHOW)
        var foregroundOk = alreadyForeground
        if (!alreadyForeground) {
            val notification = cachedNotification ?: createNotification()
                .also { cachedNotification = it }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NOTIF_ID,
                        notification,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(NOTIF_ID, notification)
                }
                foregroundOk = true
            } catch (_: Exception) {
                try {
                    startForeground(NOTIF_ID, notification)
                    foregroundOk = true
                } catch (_: Exception) {
                }
            }
            if (foregroundOk) foregroundStarted = true
        }
        if (!foregroundOk) {
            // Started as a foreground service but refused: stop
            // now, or Android kills the whole app process.
            removeBall()
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_HIDE -> {
                // Remove the ball now. If a re-show delay was
                // given, put it back after that delay (only if
                // the ball is still on in settings).
                removeBall()
                reshowRunnable?.let { mainHandler.removeCallbacks(it) }
                reshowRunnable = null
                val reshowAfter = intent.getLongExtra(EXTRA_RESHOW_AFTER_MS, 0L)
                if (reshowAfter > 0) {
                    val r = Runnable {
                        if (MoanControlPrefs.isBallEnabled(this)) showBall()
                    }
                    reshowRunnable = r
                    mainHandler.postDelayed(r, reshowAfter)
                }
            }
            ACTION_SHOW -> {
                reshowRunnable?.let { mainHandler.removeCallbacks(it) }
                reshowRunnable = null
                if (MoanControlPrefs.isBallEnabled(this)) showBall()
            }
            ACTION_UPDATE -> {
                // In-place update only: resize / re-alpha the ball
                // that is already showing. If there is no ball yet,
                // create it. Never stop / recreate the service here.
                if (ballView != null) {
                    applyPrefsToBall()
                } else {
                    showBall()
                }
            }
            else -> showBall()
        }
        return START_STICKY
    }

    private fun showBall() {
        if (!canDrawOverlays(this)) return
        if (ballView != null) {
            applyPrefsToBall()
            return
        }
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val sizeDp = MoanControlPrefs.getBallSizeDp(this)
        val sizePx = dpToPx(sizeDp)
        val view = FrameLayout(this)
        // Totally white, NO border. Shadow only, via elevation.
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFFFFFFFF.toInt())
        }
        view.background = bg
        view.elevation = dpToPx(8).toFloat()
        view.outlineProvider = ViewOutlineProvider.BACKGROUND
        view.clipToOutline = false

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val savedX = MoanControlPrefs.getBallX(this)
        val savedY = MoanControlPrefs.getBallY(this)
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val p = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            type,
            // NO FLAG_SECURE here (2026-11-20): it made the
            // system refuse EVERY screenshot on this phone
            // ("Cannot capture screenshot. The page contains
            // personal information."), even on the plain home
            // screen. The ball is hidden with hide() instead
            // when it must not be captured.
            // LOCK-SCREEN FIX (2026-11-21): the ball must NOT
            // show on the lock screen - no FLAG_SHOW_WHEN_LOCKED.
            // The user must unlock first. The ball still stays
            // during screen recording while unlocked.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (savedX >= 0) savedX else screenW - sizePx - dpToPx(16)
            y = if (savedY >= 0) savedY else screenH / 2
        }
        // SNAP + TUCK: restore the tucked state - the saved X is
        // always the docked edge, the flag says if it was tucked.
        isTucked = try {
            MoanControlPrefs.isBallTucked(this)
        } catch (_: Exception) {
            false
        }
        if (isTucked) {
            p.x = tuckedX(isLeftSide(p.x, sizePx), sizePx)
            p.y = p.y.coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
        } else {
            clampPosition(p, sizePx)
        }
        params = p
        applyPrefsToBall(view, p)
        // TOUCH FIX (2026-12-21): a tap used to count as a drag
        // after only 8 raw px of finger movement (~3dp), so a
        // normal tap almost always registered as a drag and the
        // panel never opened. Now the drag threshold is the
        // system touch slop (x1.5), the ball does not move at
        // all until the drag really starts, and the anchor is
        // reset at that moment so the ball does not jump.
        // Press / drag / release also scale the ball a little,
        // so a touch always gives visible feedback.
        // TOUCH FEEL (2026-12-23): plain system slop (was x1.5)
        // so a drag starts almost as soon as the finger moves,
        // and the follow below is smoothed so it still feels
        // soft instead of jumpy.
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
            .coerceAtLeast(dpToPx(6))
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        var velocityTracker: VelocityTracker? = null
        // Smoothed drag position: the ball eases toward the
        // finger target each move event (flexible feel, no
        // raw 1:1 jitter, no laggy dead zone either).
        var smoothX = 0f
        var smoothY = 0f

        fun pressScale(scale: Float, durationMs: Long, overshoot: Boolean = false) {
            view.animate().cancel()
            view.animate()
                .scaleX(scale)
                .scaleY(scale)
                .setDuration(durationMs)
                .setInterpolator(
                    if (overshoot) OvershootInterpolator(2.2f)
                    else PathInterpolator(0.2f, 0f, 0f, 1f)
                )
                .start()
        }

        // BALL GESTURES (2026-12-23): single / double / triple
        // tap each run the action assigned in Hardcore >
        // Floating Ball (defaults: panel / paste / nothing).
        // A tap waits 260ms only while a higher tap count has
        // a real action. A tucked ball still untucks at once.
        val tapHandler = Handler(Looper.getMainLooper())
        var pendingSingleTap: Runnable? = null
        var lastTapUpAt = 0L
        var tapCount = 0

        fun cancelPendingSingleTap() {
            pendingSingleTap?.let { tapHandler.removeCallbacks(it) }
            pendingSingleTap = null
            tapCount = 0
        }

        fun handleSingleTap(sizeNow: Int) {
            if (isTucked) {
                // TUCK: a tap on the tucked ball only
                // slides it back out to the edge - it
                // must NOT open the panel / toolbar.
                val leftSide = isLeftSide(p.x, sizeNow)
                val docked = dockedX(leftSide, sizeNow)
                animateBallTo(docked, false) {
                    MoanControlPrefs.setBallPosition(this, docked, p.y)
                    MoanControlPrefs.setBallTucked(this, false)
                }
            } else if (SpyScreenRecordService.isRecording) {
                // While a screen recording runs, the ball
                // opens the recording toolbar, not the
                // panel. Otherwise: open ONLY the panel.
                // The ball must NEVER open the app itself.
                // If the panel cannot open, just toast -
                // no fallback to CalNyx.
                try {
                    SpyScreenRecordService.openToolbar(this@FloatingBallService)
                } catch (_: Exception) {
                }
            } else {
                try {
                    val panel = Intent(
                        this@FloatingBallService,
                        BallPanelActivity::class.java
                    ).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                    startActivity(panel)
                } catch (_: Exception) {
                    try {
                        Toast.makeText(
                            this@FloatingBallService,
                            "Panel could not open.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } catch (_: Exception) {
                    }
                }
            }
        }

        fun toast(message: String) {
            try {
                Toast.makeText(
                    this@FloatingBallService, message, Toast.LENGTH_SHORT
                ).show()
            } catch (_: Exception) {
            }
        }

        fun toggleTorchFromBall() {
            try {
                val cm = getSystemService(Context.CAMERA_SERVICE)
                    as android.hardware.camera2.CameraManager
                val id = cm.cameraIdList.firstOrNull { camId ->
                    try {
                        cm.getCameraCharacteristics(camId).get(
                            android.hardware.camera2.CameraCharacteristics
                                .FLASH_INFO_AVAILABLE
                        ) == true
                    } catch (_: Exception) {
                        false
                    }
                }
                if (id == null) {
                    toast("This phone has no flash.")
                    return
                }
                val on = !MoanControlPrefs.isTorchOn(this)
                cm.setTorchMode(id, on)
                MoanControlPrefs.setTorchOn(this, on)
                toast(if (on) "Flashlight on" else "Flashlight off")
            } catch (_: Exception) {
                MoanControlPrefs.setTorchOn(this, false)
                toast("Flashlight did not work. Allow Camera permission for CalNyx.")
            }
        }

        // Run the action assigned to a tap count in
        // Hardcore > Floating Ball > Ball gestures.
        fun executeBallAction(action: BallAction, sizeNow: Int) {
            when (action) {
                BallAction.NONE -> Unit
                BallAction.PANEL -> handleSingleTap(sizeNow)
                BallAction.PASTE -> {
                    try {
                        view.performHapticFeedback(
                            HapticFeedbackConstants.LONG_PRESS
                        )
                    } catch (_: Exception) {
                    }
                    when (AppLockService.requestPasteClipboard()) {
                        true -> toast("Pasted")
                        false -> toast(
                            "Tap a text field first, then tap the ball."
                        )
                        null -> toast(
                            "Turn on Accessibility (App Lock) to paste with the ball."
                        )
                    }
                }
                BallAction.SCREENSHOT -> {
                    if (!AppLockService.requestOfficialScreenshot()) {
                        toast("Screenshot needs Accessibility on (App Lock).")
                    }
                }
                BallAction.TORCH -> toggleTorchFromBall()
                BallAction.POWER -> {
                    if (!AppLockService.requestPowerDialog()) {
                        toast("Power menu needs Accessibility on (App Lock).")
                    }
                }
                BallAction.LOCK -> {
                    if (!AppLockService.requestLockScreen()) {
                        toast("Lock screen needs Accessibility on (App Lock).")
                    }
                }
                BallAction.BACK -> {
                    if (!AppLockService.requestBack()) {
                        toast("Back needs Accessibility on (App Lock).")
                    }
                }
                BallAction.HOME -> {
                    if (!AppLockService.requestHome()) {
                        toast("Home needs Accessibility on (App Lock).")
                    }
                }
                BallAction.RECENTS -> {
                    if (!AppLockService.requestRecents()) {
                        toast("Recent apps needs Accessibility on (App Lock).")
                    }
                }
            }
        }

        view.setOnTouchListener { _, event ->
            // Read the CURRENT size every event: the size slider
            // can resize the ball while this listener lives, and
            // the captured sizePx would clamp / snap wrongly.
            val sizeNow = p.width
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    cancelSnapAnimation()
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain()
                    velocityTracker?.addMovement(event)
                    downX = event.rawX
                    downY = event.rawY
                    startX = p.x
                    startY = p.y
                    dragging = false
                    smoothX = p.x.toFloat()
                    smoothY = p.y.toFloat()
                    pressScale(0.85f, 90L)
                    try {
                        view.performHapticFeedback(
                            HapticFeedbackConstants.VIRTUAL_KEY
                        )
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    velocityTracker?.addMovement(event)
                    if (!dragging) {
                        val movedPx = kotlin.math.hypot(
                            event.rawX - downX,
                            event.rawY - downY
                        )
                        if (movedPx <= touchSlop) {
                            // Still a possible tap: do not move
                            // the ball under the finger at all.
                            return@setOnTouchListener true
                        }
                        dragging = true
                        cancelPendingSingleTap()
                        // Dragging a tucked ball inward undocks it.
                        isTucked = false
                        // Re-anchor here so the ball follows from
                        // where it is, with no jump by the slop.
                        downX = event.rawX
                        downY = event.rawY
                        startX = p.x
                        startY = p.y
                        pressScale(1.05f, 100L)
                    }
                    val targetX = startX + (event.rawX - downX)
                    val targetY = startY + (event.rawY - downY)
                    smoothX += (targetX - smoothX) * 0.8f
                    smoothY += (targetY - smoothY) * 0.8f
                    val newX = kotlin.math.round(smoothX).toInt()
                    val newY = kotlin.math.round(smoothY).toInt()
                    if (newX != p.x || newY != p.y) {
                        p.x = newX
                        p.y = newY
                        clampDragPosition(p, sizeNow)
                        try {
                            wm.updateViewLayout(view, p)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    velocityTracker?.addMovement(event)
                    velocityTracker?.computeCurrentVelocity(1000)
                    val velocityX = velocityTracker?.xVelocity ?: 0f
                    velocityTracker?.recycle()
                    velocityTracker = null
                    pressScale(1f, 260L, overshoot = true)
                    if (!dragging) {
                        if (isTucked) {
                            cancelPendingSingleTap()
                            handleSingleTap(sizeNow)
                        } else {
                            // Count taps: single / double /
                            // triple, each running its assigned
                            // action. Wait only while a higher
                            // tap count still has a real action,
                            // so a lone single tap stays instant.
                            val now = android.os.SystemClock.uptimeMillis()
                            tapCount = if (pendingSingleTap != null &&
                                now - lastTapUpAt <= 260L
                            ) {
                                tapCount + 1
                            } else {
                                1
                            }
                            lastTapUpAt = now
                            pendingSingleTap?.let {
                                tapHandler.removeCallbacks(it)
                            }
                            pendingSingleTap = null
                            val higherHasAction = (tapCount + 1..3).any {
                                MoanControlPrefs.getBallAction(
                                    this@FloatingBallService, it
                                ) != BallAction.NONE
                            }
                            val countNow = tapCount
                            if (countNow >= 3 || !higherHasAction) {
                                tapCount = 0
                                executeBallAction(
                                    MoanControlPrefs.getBallAction(
                                        this@FloatingBallService, countNow
                                    ),
                                    sizeNow
                                )
                            } else {
                                val runnable = Runnable {
                                    pendingSingleTap = null
                                    tapCount = 0
                                    executeBallAction(
                                        MoanControlPrefs.getBallAction(
                                            this@FloatingBallService,
                                            countNow
                                        ),
                                        sizeNow
                                    )
                                }
                                pendingSingleTap = runnable
                                tapHandler.postDelayed(runnable, 260L)
                            }
                        }
                    } else {
                        // Drag released: snap to the nearer edge
                        // (or the flung-to edge), or tuck if
                        // pushed past the edge.
                        settleAfterDrag(sizeNow, velocityX)
                    }
                    dragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    // The system took the gesture away (call,
                    // gesture navigation, second finger): never
                    // leave the ball mid-drag or half-scaled.
                    velocityTracker?.recycle()
                    velocityTracker = null
                    pressScale(1f, 180L)
                    cancelPendingSingleTap()
                    if (dragging) settleAfterDrag(sizeNow)
                    dragging = false
                    true
                }
                else -> true
            }
        }
        ballView = view
        try {
            wm.addView(view, p)
        } catch (_: Exception) {
            ballView = null
        }
    }

    private fun applyPrefsToBall() {
        val view = ballView ?: return
        val p = params ?: return
        applyPrefsToBall(view, p)
    }

    private fun applyPrefsToBall(view: View, p: WindowManager.LayoutParams) {
        val sizePx = dpToPx(MoanControlPrefs.getBallSizeDp(this))
        p.width = sizePx
        p.height = sizePx
        view.alpha = MoanControlPrefs.getBallOpacity(this) / 100f
        // Size changed while tucked: keep it tucked, recomputed
        // for the new size. Otherwise stay fully inside.
        if (isTucked) {
            p.x = tuckedX(isLeftSide(p.x, sizePx), sizePx)
            p.y = p.y.coerceIn(0, (resources.displayMetrics.heightPixels - sizePx).coerceAtLeast(0))
        } else {
            clampPosition(p, sizePx)
        }
        if (ballView == null) return
        try {
            windowManager?.updateViewLayout(view, p)
        } catch (_: Exception) {
        }
    }

    private fun removeBall() {
        cancelSnapAnimation()
        try {
            val view = ballView
            if (view != null) windowManager?.removeView(view)
        } catch (_: Exception) {
        }
        ballView = null
        params = null
    }

    // SCREEN RECORD (2026-11-20): re-add the ball above
    // everything else. The draw overlay is added after the
    // ball, so without this the ball would sit underneath it
    // and could not be tapped while drawing. A fresh addView
    // always lands on top, at the saved position.
    private fun bringBallToFront() {
        removeBall()
        showBall()
    }

    override fun onDestroy() {
        reshowRunnable?.let { mainHandler.removeCallbacks(it) }
        reshowRunnable = null
        foregroundStarted = false
        cachedNotification = null
        removeBall()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
