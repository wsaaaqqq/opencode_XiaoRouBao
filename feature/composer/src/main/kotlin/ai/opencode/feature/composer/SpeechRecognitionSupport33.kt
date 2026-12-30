package ai.opencode.feature.composer

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** What a recognizer lists as supported, without the Android 13 types older systems can't load. */
internal data class SpeechLanguages(
    val online: List<String> = emptyList(),
    val installedOnDevice: List<String> = emptyList(),
    val pendingOnDevice: List<String> = emptyList(),
    val supportedOnDevice: List<String> = emptyList(),
)

/**
 * The Android 13 recognition support check, in its own object: `RecognitionSupport` and its
 * callback don't exist before 13, so only code that runs there may name them.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object SpeechRecognitionSupport33 {
    suspend fun check(context: Context, onDevice: Boolean, executor: Executor): SpeechLanguages? =
        withContext(Dispatchers.Main) {
            val recognizer =
                if (onDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                else SpeechRecognizer.createSpeechRecognizer(context)
            try {
                suspendCancellableCoroutine { continuation ->
                    recognizer.checkRecognitionSupport(
                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH),
                        executor,
                        object : RecognitionSupportCallback {
                            override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                                if (!continuation.isActive) return
                                continuation.resume(
                                    SpeechLanguages(
                                        online = recognitionSupport.onlineLanguages,
                                        installedOnDevice = recognitionSupport.installedOnDeviceLanguages,
                                        pendingOnDevice = recognitionSupport.pendingOnDeviceLanguages,
                                        supportedOnDevice = recognitionSupport.supportedOnDeviceLanguages,
                                    ),
                                )
                            }

                            override fun onError(error: Int) {
                                if (continuation.isActive) continuation.resume(null)
                            }
                        },
                    )
                }
            } finally {
                recognizer.destroy()
            }
        }
}
