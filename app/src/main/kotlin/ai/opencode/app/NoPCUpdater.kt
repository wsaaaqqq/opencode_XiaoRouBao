package ai.opencode.app

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * NoPC's update check. Releases publish the same `version.json` and APK to GitHub and Gitee; the
 * app reads both manifests, picks the newest version, then probes both download URLs and downloads
 * from the faster reachable source, falling back to the other source when a download fails.
 *
 * Update hosts and repository names are public release information, never build secrets.
 */
object NoPCUpdate {
    private const val GITHUB_REPOSITORY = "wsaaaqqq/opencode_XiaoRouBao"
    private const val GITEE_REPOSITORY = "haitao666/opencode_XiaoRouBao"
    private const val PROBE_BYTES = 64 * 1024

    private data class Source(val name: String, val manifestUrl: String)
    private data class Manifest(
        val versionCode: Int,
        val versionName: String,
        val apkUrls: List<String>,
        val sha256: String?,
    )
    data class Candidate(val source: String, val apkUrl: String, val sha256: String?)
    private data class Probe(val candidate: Candidate, val nanosPerByte: Long)

    private val sources = listOf(
        Source("GitHub", "https://raw.githubusercontent.com/$GITHUB_REPOSITORY/main/version.json"),
        Source("Gitee", "https://gitee.com/$GITEE_REPOSITORY/raw/main/version.json"),
    )

    val MANIFEST_URLS: List<String> get() = sources.map { it.manifestUrl }

    data class Update(val versionCode: Int, val versionName: String, val candidates: List<Candidate>)

    data class DownloadProgress(
        val stage: Stage,
        val source: String = "",
        val bytesDownloaded: Long = 0L,
        val totalBytes: Long? = null,
        val bytesPerSecond: Long = 0L,
    ) {
        enum class Stage { Preparing, Downloading, Verifying }

        val fraction: Float?
            get() = if (stage == Stage.Downloading && totalBytes != null && totalBytes > 0L) {
                (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    private fun readManifest(source: Source): Manifest? = try {
        val connection = (URL(source.manifestUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            val code = json.optInt("versionCode", 0).takeIf { it > 0 } ?: return null
            val base = URL(source.manifestUrl)
            val urls = buildList {
                json.optString("apkUrl", "").trim().takeIf { it.isNotEmpty() }?.let {
                    add(URL(base, it).toString())
                }
                json.optJSONArray("mirrorUrls")?.let { mirrors ->
                    for (index in 0 until mirrors.length()) {
                        val value = mirrors.optString(index, "").trim()
                        if (value.isNotEmpty()) add(URL(base, value).toString())
                    }
                }
            }.distinct()
            if (urls.isEmpty()) return null
            Manifest(
                versionCode = code,
                versionName = json.optString("versionName", ""),
                apkUrls = urls,
                sha256 = json.optString("sha256", "").trim().takeIf { it.isNotEmpty() },
            )
        } finally {
            connection.disconnect()
        }
    } catch (_: Exception) {
        null
    }

    /** Checks both public release sources concurrently and keeps the newest version's sources. */
    suspend fun check(): Update? = withContext(Dispatchers.IO) {
        val manifests = coroutineScope {
            sources.map { source -> async { readManifest(source) } }.awaitAll()
        }
        val available = sources.mapIndexedNotNull { index, source ->
            manifests[index]?.let { source to it }
        }
        val newest = available.maxOfOrNull { it.second.versionCode } ?: return@withContext null
        if (newest <= BuildConfig.VERSION_CODE) return@withContext null
        val winners = available.filter { it.second.versionCode == newest }
        val versionName = winners.firstOrNull()?.second?.versionName.orEmpty()
        val candidates = mutableListOf<Candidate>()
        for ((source, manifest) in winners) {
            for ((index, url) in manifest.apkUrls.withIndex()) {
                if (candidates.none { candidate -> candidate.apkUrl == url }) {
                    candidates.add(
                        Candidate(
                            source = if (index == 0) source.name else "${source.name} mirror",
                            apkUrl = url,
                            sha256 = manifest.sha256,
                        ),
                    )
                }
            }
        }
        Update(newest, versionName, candidates)
    }

    /** Probes a download URL by fetching a small range and returns nanoseconds per byte. */
    private fun probe(candidate: Candidate): Probe? = try {
        val connection = (URL(candidate.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 5000
            instanceFollowRedirects = true
            setRequestProperty("Range", "bytes=0-${PROBE_BYTES - 1}")
            setRequestProperty("Accept-Encoding", "identity")
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val started = System.nanoTime()
            var read = 0
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (read < PROBE_BYTES) {
                    val count = input.read(buffer, 0, minOf(buffer.size, PROBE_BYTES - read))
                    if (count < 0) break
                    read += count
                }
            }
            if (read <= 0) return null
            Probe(candidate, (System.nanoTime() - started) / read)
        } finally {
            connection.disconnect()
        }
    } catch (_: Exception) {
        null
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private suspend fun downloadFrom(
        candidate: Candidate,
        target: File,
        onProgress: (DownloadProgress) -> Unit,
    ): File? {
        val connection = (URL(candidate.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 60_000
            instanceFollowRedirects = true
        }
        val temp = File(target.parentFile, "${target.name}.part")
        try {
            if (connection.responseCode !in 200..299) return null
            if (temp.exists()) temp.delete()
            val total = connection.contentLengthLong.takeIf { it > 0L }
            val started = System.nanoTime()
            var downloaded = 0L
            var lastReport = 0L
            fun report(stage: DownloadProgress.Stage) {
                val elapsedSeconds = ((System.nanoTime() - started) / 1_000_000_000.0).coerceAtLeast(0.001)
                onProgress(
                    DownloadProgress(
                        stage = stage,
                        source = candidate.source,
                        bytesDownloaded = downloaded,
                        totalBytes = total,
                        bytesPerSecond = (downloaded / elapsedSeconds).toLong(),
                    ),
                )
            }
            onProgress(
                DownloadProgress(
                    stage = DownloadProgress.Stage.Downloading,
                    source = candidate.source,
                    totalBytes = total,
                ),
            )
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        downloaded += count
                        val now = System.nanoTime()
                        if (now - lastReport >= 150_000_000L) {
                            lastReport = now
                            report(DownloadProgress.Stage.Downloading)
                        }
                    }
                }
            }
            if (downloaded <= 0L) {
                temp.delete()
                return null
            }
            report(DownloadProgress.Stage.Downloading)
            val expected = candidate.sha256?.lowercase()
            if (expected != null) {
                report(DownloadProgress.Stage.Verifying)
                if (sha256(temp) != expected) {
                    temp.delete()
                    return null
                }
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.delete()
                return null
            }
            return target
        } catch (e: CancellationException) {
            temp.delete()
            throw e
        } catch (_: Exception) {
            temp.delete()
            return null
        } finally {
            connection.disconnect()
        }
    }

    /** Probes both sources, downloads from the fastest, and falls back to the other on failure. */
    suspend fun download(
        context: Context,
        update: Update,
        onProgress: (DownloadProgress) -> Unit = {},
    ): File? = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(directory, "xiaoroubao-update.apk")
        onProgress(DownloadProgress(DownloadProgress.Stage.Preparing))
        val probes = coroutineScope {
            update.candidates.map { candidate -> async { probe(candidate) } }.awaitAll()
        }
        val ordered = probes.filterNotNull().sortedBy { it.nanosPerByte }.map { it.candidate } +
            update.candidates.filter { candidate -> probes.none { it?.candidate == candidate } }
        for (candidate in ordered) {
            coroutineContext.ensureActive()
            onProgress(DownloadProgress(DownloadProgress.Stage.Preparing, source = candidate.source))
            downloadFrom(candidate, target, onProgress)?.let { return@withContext it }
        }
        null
    }

    fun installIntent(context: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

/** A FileProvider of this app's own: devtools already registers one under its own authority. */
class NoPCUpdateProvider : FileProvider()

internal fun formatUpdateBytes(bytes: Long): String {
    val value = bytes.coerceAtLeast(0L).toDouble()
    return when {
        value >= 1024.0 * 1024.0 * 1024.0 -> String.format(Locale.US, "%.2f GB", value / (1024.0 * 1024.0 * 1024.0))
        value >= 1024.0 * 1024.0 -> String.format(Locale.US, "%.1f MB", value / (1024.0 * 1024.0))
        value >= 1024.0 -> String.format(Locale.US, "%.0f KB", value / 1024.0)
        else -> "${bytes.coerceAtLeast(0L)} B"
    }
}

/** The update prompt: checked once per launch, downloaded and handed to the installer on tap. */
@Composable
fun NoPCUpdater() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<NoPCUpdate.Update?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<NoPCUpdate.DownloadProgress?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    suspend fun refresh() {
        val found = withContext(Dispatchers.IO) { NoPCUpdate.check() }
        if (found != null) update = found
    }
    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        installing = false
        progress = null
    }
    LaunchedEffect(Unit) { refresh() }
    // Coming back to the app checks again, so a launch that missed the network still prompts later.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) scope.launch { refresh() }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val shown = update
    if (shown == null || dismissed) return
    AlertDialog(
        onDismissRequest = { if (!installing) dismissed = true },
        title = { Text(if (installing) "正在下载更新" else "发现新版本") },
        text = {
            val current = progress
            if (installing && current != null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val status = when (current.stage) {
                        NoPCUpdate.DownloadProgress.Stage.Preparing ->
                            if (current.source.isNotEmpty()) "正在连接 ${current.source}…" else "正在选择下载源…"
                        NoPCUpdate.DownloadProgress.Stage.Downloading ->
                            if (current.source.isNotEmpty()) "正在从 ${current.source} 下载…" else "正在下载更新…"
                        NoPCUpdate.DownloadProgress.Stage.Verifying -> "正在校验安装包…"
                    }
                    Text(status)
                    val fraction = current.fraction
                    if (fraction != null) {
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (current.stage == NoPCUpdate.DownloadProgress.Stage.Downloading) {
                        val percent = fraction?.let { "${(it * 100).toInt()}% · " }.orEmpty()
                        val total = current.totalBytes?.let { " / ${formatUpdateBytes(it)}" }.orEmpty()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "${percent}${formatUpdateBytes(current.bytesDownloaded)}$total",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                "${formatUpdateBytes(current.bytesPerSecond)}/s",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    } else if (current.stage == NoPCUpdate.DownloadProgress.Stage.Verifying) {
                        Text(
                            "${formatUpdateBytes(current.bytesDownloaded)} 已下载，正在校验完整性…",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            } else {
                Text("${shown.versionName} 已发布。更新会保留配对信息，安装时点一次确认即可。")
            }
        },
        confirmButton = {
            if (installing) {
                TextButton(onClick = { cancelDownload() }) { Text("取消下载") }
            } else {
                TextButton(
                    onClick = {
                        installing = true
                        progress = NoPCUpdate.DownloadProgress(NoPCUpdate.DownloadProgress.Stage.Preparing)
                        downloadJob = scope.launch {
                            try {
                                val apk = withContext(Dispatchers.IO) {
                                    NoPCUpdate.download(context, shown) { next -> progress = next }
                                }
                                installing = false
                                progress = null
                                dismissed = true
                                if (apk != null) context.startActivity(NoPCUpdate.installIntent(context, apk))
                            } catch (_: CancellationException) {
                                installing = false
                                progress = null
                            } finally {
                                downloadJob = null
                            }
                        }
                    },
                ) { Text("更新") }
            }
        },
        dismissButton = {
            if (!installing) {
                TextButton(onClick = { dismissed = true }) { Text("稍后") }
            }
        },
    )
}
