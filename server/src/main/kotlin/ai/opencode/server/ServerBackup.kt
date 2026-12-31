package ai.opencode.server

import ai.opencode.core.sharing.shared
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * A portable backup of the saved server connections: addresses, passwords/session tokens, names
 * and custom headers. It is stored as plain JSON by the user (or a password manager); never write
 * it into the repository or logs.
 */
@Serializable
data class ServerBackup(
    val version: Int = 1,
    val servers: List<OpenCodeServer> = emptyList(),
)

object ServerBackupCodec {
    const val MIME = "application/json"
    const val DEFAULT_FILE_NAME = "xiaoroubao-servers.json"

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun encode(servers: List<OpenCodeServer>): String =
        json.encodeToString(ServerBackup(version = 1, servers = servers))

    fun decode(text: String): Result<List<OpenCodeServer>> = runCatching {
        val backup = json.decodeFromString<ServerBackup>(text)
        val servers = backup.servers
            .map { server ->
                server.copy(
                    url = server.url.trim(),
                    username = server.username.trim().ifEmpty { "opencode" },
                    name = server.name?.trim()?.ifEmpty { null },
                )
            }
            .filter { it.url.isNotEmpty() }
        if (servers.isEmpty()) error("备份文件中没有可用的服务器连接")
        servers
    }
}

/** Every saved connection, with the last-used one first, deduplicated by persistence identity. */
fun exportSavedServers(): List<OpenCodeServer> {
    val saved = shared(ServerSharedKeys.savedServers).value
    val current = shared(ServerSharedKeys.savedServer).value
    val seen = HashSet<String>()
    return buildList {
        for (server in listOfNotNull(current) + saved) {
            if (seen.add(server.persistenceID)) add(server)
        }
    }
}

/** All saved connections plus the last-used one, mostly for tests and diagnostics. */
fun savedServerConnections(): List<OpenCodeServer> = exportSavedServers()
