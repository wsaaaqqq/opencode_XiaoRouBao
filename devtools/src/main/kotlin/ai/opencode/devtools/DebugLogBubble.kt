package ai.opencode.devtools

import ai.opencode.core.diagnostics.DiagnosticsEvent
import ai.opencode.core.diagnostics.DiagnosticsRecorder
import ai.opencode.core.log.AppLog
import ai.opencode.core.sharing.Handedness
import ai.opencode.core.sharing.shared
import ai.opencode.core.ui.LocalHandedness
import ai.opencode.core.ui.OpenCodeTheme
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import java.time.Instant
import kotlin.math.roundToInt

/** Floating ball in Developer settings: clear logs, copy network log, copy app log. Drag it anywhere on screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebugLogBubble(modifier: Modifier = Modifier) {
    val enabled by remember { shared(DevToolsKeys.debugBubble) }.flow.collectAsState()
    if (!enabled) return
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val networkKinds = setOf(
        DiagnosticsEvent.Kind.RequestStart,
        DiagnosticsEvent.Kind.RequestEnd,
        DiagnosticsEvent.Kind.NetworkMetrics,
        DiagnosticsEvent.Kind.Stream,
    )
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val handedness = LocalHandedness.current
        val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val bubblePx = with(density) { BubbleSize.toPx() }
        val marginPx = with(density) { EdgeMargin.toPx() }
        val safeLeft = safe.getLeft(density, direction).toFloat() + marginPx
        val safeTop = safe.getTop(density).toFloat() + marginPx
        val safeRight = constraints.maxWidth - safe.getRight(density, direction).toFloat() - marginPx
        val safeBottom = constraints.maxHeight - safe.getBottom(density).toFloat() - marginPx
        // Starts on the side matching the one-handed preference, vertically centred, offset from there.
        val baseX = if (handedness == Handedness.Left) 0f else constraints.maxWidth - bubblePx
        val baseY = (constraints.maxHeight - bubblePx) / 2f
        fun clamp(dx: Float, dy: Float): Offset {
            val minX = safeLeft - baseX
            val maxX = safeRight - bubblePx - baseX
            val minY = safeTop - baseY
            val maxY = safeBottom - bubblePx - baseY
            return Offset(
                dx.coerceIn(minOf(minX, maxX), maxOf(minX, maxX)),
                dy.coerceIn(minOf(minY, maxY), maxOf(minY, maxY)),
            )
        }
        val offsetX = rememberSaveable { mutableFloatStateOf(0f) }
        val offsetY = rememberSaveable { mutableFloatStateOf(0f) }
        LaunchedEffect(handedness) {
            offsetX.floatValue = 0f
            offsetY.floatValue = 0f
        }
        Box(
            Modifier
                .offset {
                    val placed = clamp(offsetX.floatValue, offsetY.floatValue)
                    IntOffset((baseX + placed.x).roundToInt(), (baseY + placed.y).roundToInt())
                }
                .size(BubbleSize)
                .background(Color(0xCC1F6FEB), CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                .pointerInput(constraints.maxWidth, constraints.maxHeight) {
                    detectDragGestures(
                        onDragStart = { open = false },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val next = clamp(offsetX.floatValue + dragAmount.x, offsetY.floatValue + dragAmount.y)
                            offsetX.floatValue = next.x
                            offsetY.floatValue = next.y
                        },
                    )
                }
                .clickable { open = true }
                .semantics { contentDescription = "Debug log bubble" },
            contentAlignment = Alignment.Center,
        ) {
            Text("LOG", color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text("清空日志") }, onClick = {
                    open = false
                    AppLog.clear()
                    DiagnosticsRecorder.shared.clear()
                    Toast.makeText(context, "日志已清空", Toast.LENGTH_SHORT).show()
                })
                DropdownMenuItem(text = { Text("复制网络日志") }, onClick = {
                    open = false
                    val events = DiagnosticsRecorder.shared.snapshot().filter { it.kind in networkKinds }
                    val text = DiagnosticsRecorder.exportText(events, wallClock = true)
                    copy(context, "NoPC network log", text)
                    Toast.makeText(context, "已复制网络日志 (${events.size})", Toast.LENGTH_SHORT).show()
                })
                DropdownMenuItem(text = { Text("复制 App 日志") }, onClick = {
                    open = false
                    val lines = AppLog.recentLines(Instant.EPOCH)
                    val text = lines.joinToString("\n")
                    copy(context, "NoPC app log", text)
                    Toast.makeText(context, "已复制 App 日志 (${lines.size})", Toast.LENGTH_SHORT).show()
                })
            }
        }
    }
}

private val BubbleSize = 44.dp
private val EdgeMargin = 8.dp

private fun copy(context: android.content.Context, label: String, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
}
