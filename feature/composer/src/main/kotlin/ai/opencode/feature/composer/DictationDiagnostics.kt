package ai.opencode.feature.composer

import ai.opencode.core.diagnostics.DiagnosticsRecorder
import android.content.Context

/** Adds dictation failures to the app's Troubleshooting diagnostics timeline. */
object DictationDiagnostics {
    fun install(context: Context) = Unit

    fun record(details: Map<String, Any?>) {
        val detail = details.entries.joinToString(" ") { "${it.key}=${it.value}" }
        DiagnosticsRecorder.shared.recordVoice("dictation_failure", sessionID = null, detail = detail)
    }

    fun write(context: Context, details: Map<String, Any?>) = record(details)
}
