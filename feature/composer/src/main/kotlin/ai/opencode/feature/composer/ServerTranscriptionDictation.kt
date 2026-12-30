package ai.opencode.feature.composer

import ai.opencode.core.log.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Dictation through the connected OpenCode server (`POST /api/experimental/generate/transcription`).
 * Records 16 kHz mono PCM locally and uploads a WAV file with the server's transcription model.
 */
internal object ServerTranscriptionDictation {
    private const val SAMPLE_RATE = 16_000

    fun model(transcribe: suspend (ByteArray, String) -> String): DictationModel {
        val channel = Channel<DictationResult>(Channel.UNLIMITED)
        val pcm = ByteArrayOutputStream()
        val sink = object : DictationInputSink {
            override fun yield(samples: ShortArray) {
                val bytes = ByteArray(samples.size * 2)
                val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                for (sample in samples) buffer.putShort(sample)
                pcm.write(bytes)
            }

            override fun finish() = Unit
        }
        return DictationModel(
            start = { input, format ->
                input.connect(
                    BufferConverter(format, DictationAudioFormat(sampleRate = SAMPLE_RATE, channelCount = 1)),
                    sink,
                )
                channel
            },
            finish = {
                try {
                    val started = System.nanoTime()
                    val audio = pcm.toByteArray()
                    val wav = wav(audio, SAMPLE_RATE)
                    val text = withContext(Dispatchers.IO) { transcribe(wav, "audio/wav") }
                    AppLog.voice.info(
                        "dictation_server pcm=${audio.size} wav=${wav.size} ms=${(System.nanoTime() - started) / 1_000_000}",
                    )
                    if (text.isNotBlank()) channel.trySend(DictationResult(text.trim(), isFinal = true))
                    channel.close()
                } catch (_: Throwable) {
                    channel.close(DictationError.Server())
                }
            },
            cancel = { channel.close() },
            usesRecognizerMic = false,
        )
    }

    private fun wav(pcm: ByteArray, sampleRate: Int): ByteArray {
        val out = ByteArrayOutputStream(44 + pcm.size)
        fun int(value: Int) = out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array())
        fun short(value: Int) = out.write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value.toShort()).array())
        out.write("RIFF".toByteArray())
        int(36 + pcm.size)
        out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray())
        int(16)
        short(1)
        short(1)
        int(sampleRate)
        int(sampleRate * 2)
        short(2)
        short(16)
        out.write("data".toByteArray())
        int(pcm.size)
        out.write(pcm)
        return out.toByteArray()
    }
}
