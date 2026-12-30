package ai.opencode.feature.drawer.floating

import ai.opencode.feature.drawer.HomeFeature
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.StateFlow

/**
 * The live Home state the floating ball's quick panel reads, and the action sink it sends through.
 * `:app` registers the window's store once the app is alive; the panel shows “Open NoPC” when
 * there is none (the window finished, or another process owns the state).
 */
interface FloatingBallHost {
    val home: StateFlow<HomeFeature.State?>
    fun send(action: HomeFeature.Action)
}

/**
 * The window whose store the floating panel drives. A Compose state, so the panel recomposes when
 * a recreated activity registers a new host. Only touched on the main thread.
 */
object FloatingBallRegistry {
    var host: FloatingBallHost? by mutableStateOf(null)
}

/** Turns the floating ball on and off, and the overlay permission it needs. */
object FloatingBall {
    /** The service is up (the ball is on screen, collapsed or expanded). */
    var isRunning: Boolean by mutableStateOf(false)
        internal set

    /**
     * NoPC's own window is on screen. The ball then stays out of its way (hidden while collapsed):
     * it is for other apps, not for covering NoPC itself.
     */
    var appInForeground: Boolean by mutableStateOf(false)

    /** Whether Android lets this app draw over other apps. */
    fun hasPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** The system page where “Display over other apps” is granted. */
    fun permissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    /** Shows the ball. Call on the main thread while the app is in front (the drawer button). */
    fun start(context: Context) {
        if (!hasPermission(context)) return
        runCatching { ContextCompat.startForegroundService(context, Intent(context, FloatingBallService::class.java)) }
    }

    fun stop(context: Context) {
        runCatching { context.stopService(Intent(context, FloatingBallService::class.java)) }
    }
}
