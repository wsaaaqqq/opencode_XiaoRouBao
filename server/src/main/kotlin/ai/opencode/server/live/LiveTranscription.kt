package ai.opencode.server.live

import ai.opencode.server.OpenCodeServer
import ai.opencode.server.model.OpenCodeModel
import ai.opencode.server.model.OpenCodeModelRef
import ai.opencode.server.retry.RetryPolicy
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.seconds

/** Models the server can transcribe with (`GET /api/model?types=transcription`). */
internal suspend fun requestTranscriptionModels(server: OpenCodeServer, directory: String?): List<OpenCodeModel> {
    val query = locationQuery(directory) + listOf("types" to "transcription")
    val payload = request<DataPayload<List<ModelInfoPayload>>>(
        "/api/model",
        query = query,
        timeout = 20.seconds,
        server = server,
    )
    return payload.data.filter { it.enabled && it.status in ModelInfoPayload.listedStatuses }.map { it.model }
}

@Serializable private data class TranscriptionModelBody(val providerID: String, val id: String)
@Serializable private data class TranscriptionAudioBody(val data: String, val mime: String)
@Serializable private data class TranscriptionBody(
    val model: TranscriptionModelBody,
    val audio: TranscriptionAudioBody,
    val language: String? = null,
)
@Serializable private data class TranscriptionPayload(val text: String)

/** Transcribes audio base64-wrapped in `{model, audio}` (`POST /api/experimental/generate/transcription`). */
internal suspend fun requestTranscribe(
    server: OpenCodeServer,
    model: OpenCodeModelRef,
    audio: ByteArray,
    mime: String,
    language: String?,
): String {
    val body = TranscriptionBody(
        model = TranscriptionModelBody(model.providerID, model.id),
        audio = TranscriptionAudioBody(Base64.getEncoder().encodeToString(audio), mime),
        language = language?.takeIf { it.isNotBlank() },
    )
    return request<DataPayload<TranscriptionPayload>>(
        "/api/experimental/generate/transcription",
        method = "POST",
        body = encodedBody(body, "transcription"),
        timeout = 120.seconds,
        retry = RetryPolicy.once,
        server = server,
    ).data.text
}
