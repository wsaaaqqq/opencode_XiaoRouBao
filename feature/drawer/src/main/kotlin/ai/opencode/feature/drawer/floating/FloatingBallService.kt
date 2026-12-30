package ai.opencode.feature.drawer.floating

import ai.opencode.core.log.AppLog
import ai.opencode.core.sharing.Handedness
import ai.opencode.core.sharing.SharedKeys
import ai.opencode.core.sharing.shared
import ai.opencode.core.ui.OpenCodeAppTheme
import ai.opencode.core.ui.SFSymbol
import ai.opencode.feature.drawer.R
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The floating ball over other apps. A foreground service owns one overlay window: collapsed it is
 * the round ball (drag to move, tap to open), expanded it is the quick panel (the latest reply and
 * a composer). The panel drives the open window's store through [FloatingBallRegistry]; the
 * window stays alive in the background while the ball runs (see `MainActivity`'s back handling).
 */
class FloatingBallService : Service() {
    private lateinit var windowManager: WindowManager
    private var view: FloatingOverlayView? = null
    private var params: WindowManager.LayoutParams? = null
    private val lifecycleOwner = OverlayLifecycleOwner()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Compose reads this to switch the window between the ball and the panel. */
    private val expanded = mutableStateOf(false)

    private var screenWidth = 0
    private var screenHeight = 0
    private var statusBarHeight = 0
    private var navBarHeight = 0
    private var ballSize = 0
    private var panelWidth = 0
    private var panelMargin = 0
    private var touchSlop = 0

    // Where the ball rests (its window's top-left), kept across expand/collapse and launches.
    private var ballX = 0
    private var ballY = 0

    private var dragging = false
    private var downRawX = 0f
    private var downRawY = 0f
    private var downWinX = 0
    private var downWinY = 0
    private var downAt = 0L

    private val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        lifecycleOwner.create()
        readMetrics()
        try {
            showOverlay()
        } catch (error: Exception) {
            // The overlay permission was revoked between the toggle and the service starting.
            AppLog.app.notice("floating_ball_overlay_failed ${error.javaClass.simpleName}")
            stopSelf()
            return
        }
        FloatingBall.isRunning = true
        AppLog.app.notice("floating_ball_started")
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotation or window bounds changed (split screen): re-read the screen and keep the window
        // inside it.
        readMetrics()
        val layout = params ?: return
        val overlay = view ?: return
        if (expanded.value) {
            layout.width = panelWidth
            placeExpanded()
        } else {
            val maxX = max(0, screenWidth - ballSize)
            val maxY = max(statusBarHeight, screenHeight - navBarHeight - ballSize)
            layout.x = ballX.coerceIn(0, maxX)
            layout.y = ballY.coerceIn(statusBarHeight, maxY)
            runCatching { windowManager.updateViewLayout(overlay, layout) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        promoteToForeground()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        FloatingBall.isRunning = false
        scope.cancel()
        view?.let { runCatching { windowManager.removeViewImmediate(it) } }
        view = null
        params = null
        expanded.value = false
        lifecycleOwner.destroy()
        AppLog.app.notice("floating_ball_stopped")
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // The app's task is gone: its store went with it, so the panel has nothing to drive.
        stopSelf()
    }

    private fun promoteToForeground() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (error: Exception) {
            AppLog.app.error { "floating_ball_foreground_failed ${error.javaClass.simpleName}" }
            stopSelf()
        }
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.floating_ball_notification_channel), NotificationManager.IMPORTANCE_LOW).apply {
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                },
            )
        }
        val open = PendingIntent.getActivity(
            this,
            0,
            openAppIntent(),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingBallService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(SFSymbol.BubbleLeftFill.drawable)
            .setContentTitle(getString(R.string.floating_ball_notification_title))
            .setContentText(getString(R.string.floating_ball_notification_text))
            .setContentIntent(open)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, SFSymbol.Xmark.drawable),
                    getString(R.string.floating_ball_notification_stop),
                    stop,
                ).build(),
            )
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun openAppIntent(): Intent =
        packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        } ?: Intent().setPackage(packageName)

    private fun readMetrics() {
        val density = resources.displayMetrics.density
        val display: DisplayMetrics = resources.displayMetrics
        screenWidth = display.widthPixels
        screenHeight = display.heightPixels
        fun dimen(name: String): Int {
            val id = resources.getIdentifier(name, "dimen", "android")
            return if (id != 0) resources.getDimensionPixelSize(id) else 0
        }
        statusBarHeight = dimen("status_bar_height")
        navBarHeight = dimen("navigation_bar_height")
        ballSize = (FloatingBallMetrics.ballSize.value * density).toInt()
        panelWidth = min((FloatingBallMetrics.panelWidth.value * density).toInt(), screenWidth - 2 * (FloatingBallMetrics.panelMargin.value * density).toInt())
        panelMargin = (FloatingBallMetrics.panelMargin.value * density).toInt()
        touchSlop = (8 * density).toInt()
    }

    private fun showOverlay() {
        val overlay = FloatingOverlayView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val compose = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
            setContent {
                OpenCodeAppTheme {
                    FloatingOverlayContent()
                }
            }
        }
        overlay.addView(compose, android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        overlay.onTouch = ::handleBallTouch
        overlay.onOutsideTouch = { if (expanded.value) { collapse(); true } else false }
        overlay.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (expanded.value) placeExpanded()
        }

        val layout = WindowManager.LayoutParams(
            ballSize,
            ballSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val maxX = max(0, screenWidth - ballSize)
            val maxY = max(statusBarHeight, screenHeight - navBarHeight - ballSize)
            val handedness = shared(SharedKeys.handedness).value
            val defaultX = if (handedness == Handedness.Left) 0 else maxX
            val savedX = if (prefs.getString(KEY_HANDEDNESS, null) == handedness.name) {
                prefs.getInt(KEY_X, defaultX)
            } else {
                defaultX
            }
            ballX = savedX.coerceIn(0, maxX)
            ballY = prefs.getInt(KEY_Y, (screenHeight - ballSize) / 2).coerceIn(statusBarHeight, maxY)
            prefs.edit().putString(KEY_HANDEDNESS, handedness.name).apply()
            x = ballX
            y = ballY
        }
        windowManager.addView(overlay, layout)
        view = overlay
        params = layout
        // The ball belongs to other apps: hidden while NoPC itself is on screen, unless the user
        // has the quick panel open over it.
        scope.launch {
            snapshotFlow { FloatingBall.appInForeground to expanded.value }
                .distinctUntilChanged()
                .collect { (appVisible, isExpanded) ->
                    val visibility = if (appVisible && !isExpanded) android.view.View.GONE else android.view.View.VISIBLE
                    if (overlay.visibility != visibility) overlay.visibility = visibility
                }
        }
    }

    @Composable
    private fun FloatingOverlayContent() {
        val isOpen = expanded.value
        Box {
            if (!isOpen) {
                FloatingBallContent()
            } else {
                val host = FloatingBallRegistry.host
                val home = host?.home?.collectAsState(initial = null)?.value
                FloatingPanelContent(
                    model = floatingPanelModel(home),
                    onSend = { message -> host?.let { floatingSend(it, message) } },
                    onOpenApp = { openApp() },
                    onCollapse = { collapse() },
                    onClose = { stopSelf() },
                )
            }
        }
    }

    private fun expand() {
        val overlay = view ?: return
        val layout = params ?: return
        if (expanded.value) return
        ballX = layout.x
        ballY = layout.y
        expanded.value = true
        overlay.onTouch = null
        layout.width = panelWidth
        layout.height = WindowManager.LayoutParams.WRAP_CONTENT
        layout.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        layout.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        runCatching { windowManager.updateViewLayout(overlay, layout) }
    }

    private fun collapse() {
        val overlay = view ?: return
        val layout = params ?: return
        if (!expanded.value) return
        expanded.value = false
        overlay.onTouch = ::handleBallTouch
        hideKeyboard(overlay)
        layout.width = ballSize
        layout.height = ballSize
        layout.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        layout.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED
        val maxX = max(0, screenWidth - ballSize)
        val maxY = max(statusBarHeight, screenHeight - navBarHeight - ballSize)
        layout.x = ballX.coerceIn(0, maxX)
        layout.y = ballY.coerceIn(statusBarHeight, maxY)
        runCatching { windowManager.updateViewLayout(overlay, layout) }
    }

    private fun hideKeyboard(overlay: FloatingOverlayView) {
        val controller = runCatching {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.hideSoftInputFromWindow(overlay.windowToken, 0)
        }
        controller.getOrNull()
    }

    /**
     * Places the expanded panel near the top edge, on the ball's side. Overlay windows get no IME
     * insets (and are not panned for the keyboard), so sitting high keeps the whole panel, input
     * included, above the keyboard whenever it opens.
     */
    private fun placeExpanded() {
        val overlay = view ?: return
        val layout = params ?: return
        if (!expanded.value) return
        if (overlay.height <= 0) return
        val maxX = max(0, screenWidth - layout.width)
        val fromRight = ballX + ballSize / 2 >= screenWidth / 2
        val targetX = if (fromRight) max(0, screenWidth - layout.width - panelMargin) else min(panelMargin, maxX)
        val targetY = statusBarHeight + panelMargin * 2
        if (layout.x != targetX || layout.y != targetY) {
            layout.x = targetX
            layout.y = targetY
            runCatching { windowManager.updateViewLayout(overlay, layout) }
        }
    }

    private fun openApp() {
        runCatching { startActivity(openAppIntent()) }
        collapse()
        // Leave the app in front; the ball stays put for the next time the user leaves it.
    }

    /** The ball's touch stream: drag moves the window (raw screen coordinates), tap opens it. */
    private fun handleBallTouch(event: MotionEvent): Boolean {
        val layout = params ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = false
                downRawX = event.rawX
                downRawY = event.rawY
                downWinX = layout.x
                downWinY = layout.y
                downAt = SystemClock.uptimeMillis()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging && hypot(dx.toDouble(), dy.toDouble()) > touchSlop) dragging = true
                if (dragging) {
                    val maxX = max(0, screenWidth - ballSize)
                    val maxY = max(statusBarHeight, screenHeight - navBarHeight - ballSize)
                    val nx = (downWinX + dx.toInt()).coerceIn(0, maxX)
                    val ny = (downWinY + dy.toInt()).coerceIn(statusBarHeight, maxY)
                    if (nx != layout.x || ny != layout.y) {
                        layout.x = nx
                        layout.y = ny
                        runCatching { windowManager.updateViewLayout(view, layout) }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    snapToEdge()
                } else if (SystemClock.uptimeMillis() - downAt < 600) {
                    expand()
                }
                dragging = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                return true
            }
        }
        return true
    }

    /** After a drag the ball settles against the nearer side and remembers where it rests. */
    private fun snapToEdge() {
        val layout = params ?: return
        val maxX = max(0, screenWidth - ballSize)
        val maxY = max(statusBarHeight, screenHeight - navBarHeight - ballSize)
        val snappedX = if (layout.x + ballSize / 2 < screenWidth / 2) 0 else maxX
        val snappedY = layout.y.coerceIn(statusBarHeight, maxY)
        layout.x = snappedX
        layout.y = snappedY
        ballX = snappedX
        ballY = snappedY
        prefs.edit().putInt(KEY_X, ballX).putInt(KEY_Y, ballY).apply()
        runCatching { windowManager.updateViewLayout(view, layout) }
    }

    /** The overlay's root: takes the ball's touches, lets the panel's through to Compose. */
    private class FloatingOverlayView(context: Context) : android.widget.FrameLayout(context) {
        var onTouch: ((MotionEvent) -> Boolean)? = null
        var onOutsideTouch: (() -> Boolean)? = null

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                onOutsideTouch?.invoke()
                return true
            }
            val handler = onTouch
            if (handler != null && handler(ev)) return true
            return super.dispatchTouchEvent(ev)
        }
    }

    /** Lifecycle for a Compose tree in an overlay window (no Activity under it). */
    private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val store = ViewModelStore()
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore: ViewModelStore get() = store
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        private var created = false

        fun create() {
            if (created) return
            created = true
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            if (!created) return
            created = false
            registry.currentState = Lifecycle.State.DESTROYED
            store.clear()
        }
    }

    companion object {
        private const val CHANNEL_ID = "floating_ball"
        private const val NOTIFICATION_ID = 4107
        private const val ACTION_STOP = "ai.opencode.floating.STOP"
        private const val PREFS = "nopc_floating_ball"
        private const val KEY_X = "ball_x"
        private const val KEY_Y = "ball_y"
        private const val KEY_HANDEDNESS = "ball_handedness"
    }
}
