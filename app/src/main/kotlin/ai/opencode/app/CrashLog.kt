package ai.opencode.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * NoPC's crash log. The phone is where a crash happens and its user has no logcat, so the last
 * uncaught exception is written beside the app's files and the next launch offers it for copying
 * (see [CrashLogPrompt]) - the user pastes the text to the developer.
 */
object CrashLog {
    private const val DIRECTORY = "crashes"
    private const val KEEP = 5

    /** Chains onto whatever handler the process already had, so the platform's crash flow stays. */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                write(app, thread, error)
            } catch (_: Throwable) {
                // A failure while logging the crash: the original still goes to the platform.
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun write(context: Context, thread: Thread, error: Throwable) {
        val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }
        File(directory, "crash-$stamp.txt").writeText(
            buildString {
                appendLine("NoPC crash $stamp")
                appendLine("version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                appendLine("device: ${Build.MODEL} (${Build.DEVICE}), Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT}")
                appendLine("thread: ${thread.name}")
                appendLine()
                append(trace)
            },
        )
        directory.listFiles()?.sortedBy { it.name }?.dropLast(KEEP)?.forEach { it.delete() }
    }

    /** The most recent crash the user hasn't copied yet, if any. */
    fun latest(context: Context): File? = File(context.filesDir, DIRECTORY).listFiles()?.maxByOrNull { it.name }

    fun text(file: File): String = try {
        file.readText()
    } catch (_: Throwable) {
        ""
    }

    fun discard(file: File) {
        file.delete()
    }

    /** Adds a pending crash to the in-app Troubleshooting timeline, then removes the file. */
    fun recordPendingToDiagnostics(context: Context) {
        val file = latest(context) ?: return
        val text = text(file).trim()
        if (text.isNotEmpty()) {
            val detail = text.replace('\n', ' ').take(6000)
            ai.opencode.core.diagnostics.DiagnosticsRecorder.shared.recordLink("app_crash", detail)
        }
        discard(file)
    }
}

/**
 * The next launch's prompt: the stored crash offered as text to copy. Copying deletes the log;
 * ignoring keeps it for the next launch.
 */
@Composable
fun CrashLogPrompt(onShowingChanged: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    var crash by remember { mutableStateOf(CrashLog.latest(context)) }
    var dismissed by remember { mutableStateOf(false) }
    val file = crash
    val text = remember(file) { file?.let { CrashLog.text(it) }.orEmpty() }
    val showing = file != null && !dismissed && text.isNotEmpty()
    LaunchedEffect(showing) { onShowingChanged(showing) }
    if (!showing) return
    // The trace's first frames, under the header: enough to recognise it at a glance.
    val summary = remember(text) { text.substringAfter("\n\n").lines().take(4).joinToString("\n") }
    AlertDialog(
        onDismissRequest = { dismissed = true },
        title = { Text("上次运行发生崩溃") },
        text = { Text("复制这条日志发给我，就能定位问题。\n\n$summary") },
        confirmButton = {
            TextButton(
                onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(ClipData.newPlainText("NoPC crash log", text))
                    Toast.makeText(context, "已复制崩溃日志", Toast.LENGTH_SHORT).show()
                    CrashLog.discard(file)
                    crash = null
                },
            ) { Text("复制日志") }
        },
        dismissButton = { TextButton(onClick = { dismissed = true }) { Text("忽略") } },
    )
}

