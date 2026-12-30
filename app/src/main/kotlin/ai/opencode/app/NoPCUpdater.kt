package ai.opencode.app

import android.content.Context
import android.content.Intent
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

    private fun downloadFrom(candidate: Candidate, target: File): File? = try {
        val connection = (URL(candidate.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 60_000
            instanceFollowRedirects = true
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val temp = File(target.parentFile, "${target.name}.part")
            connection.inputStream.use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
            if (temp.length() <= 0L) {
                temp.delete()
                return null
            }
            val expected = candidate.sha256?.lowercase()
            if (expected != null && sha256(temp) != expected) {
                temp.delete()
                return null
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.delete()
                return null
            }
            target
        } finally {
            connection.disconnect()
        }
    } catch (_: Exception) {
        null
    }

    /** Probes both sources, downloads from the fastest, and falls back to the other on failure. */
    suspend fun download(context: Context, update: Update): File? = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(directory, "xiaoroubao-update.apk")
        val probes = coroutineScope {
            update.candidates.map { candidate -> async { probe(candidate) } }.awaitAll()
        }
        val ordered = probes.filterNotNull().sortedBy { it.nanosPerByte }.map { it.candidate } +
            update.candidates.filter { candidate -> probes.none { it?.candidate == candidate } }
        for (candidate in ordered) {
            downloadFrom(candidate, target)?.let { return@withContext it }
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

/** The update prompt: checked once per launch, downloaded and handed to the installer on tap. */
@Composable
fun NoPCUpdater() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<NoPCUpdate.Update?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    suspend fun refresh() {
        val found = withContext(Dispatchers.IO) { NoPCUpdate.check() }
        if (found != null) update = found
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
        onDismissRequest = { dismissed = true },
        title = { Text("发现新版本") },
        text = { Text(if (installing) "正在下载更新…" else "${shown.versionName} 已发布。更新会保留配对信息，安装时点一次确认即可。") },
        confirmButton = {
            TextButton(
                enabled = !installing,
                onClick = {
                    installing = true
                    scope.launch {
                        val apk = withContext(Dispatchers.IO) { NoPCUpdate.download(context, shown) }
                        installing = false
                        dismissed = true
                        if (apk != null) context.startActivity(NoPCUpdate.installIntent(context, apk))
                    }
                },
            ) { Text("更新") }
        },
        dismissButton = { TextButton(onClick = { dismissed = true }) { Text("稍后") } },
    )
}
