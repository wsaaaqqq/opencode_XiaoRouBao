package ai.opencode.feature.settings.connection

import ai.opencode.feature.settings.R
import ai.opencode.feature.settings.SettingsButtonRow
import ai.opencode.feature.settings.SettingsDivider
import ai.opencode.feature.settings.SettingsFeature.SettingsDelegate
import ai.opencode.feature.settings.SettingsFooterText
import ai.opencode.feature.settings.SettingsSection
import ai.opencode.server.ServerBackupCodec
import ai.opencode.server.exportSavedServers
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

/**
 * Export/import every saved server connection as a portable JSON backup. Useful after uninstalling
 * the app: importing restores the addresses and credentials without scanning a pairing code again.
 */
@Composable
fun SettingsServerBackupSection(
    send: (SettingsDelegate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ServerBackupCodec.MIME),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val servers = exportSavedServers()
        if (servers.isEmpty()) {
            Toast.makeText(context, context.getString(R.string.settings_server_backup_no_servers), Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        runCatching {
            val output = context.contentResolver.openOutputStream(uri) ?: error("无法打开目标文件")
            output.use { it.write(ServerBackupCodec.encode(servers).toByteArray(Charsets.UTF_8)) }
        }.onSuccess {
            Toast.makeText(
                context,
                context.getString(R.string.settings_server_backup_exported, servers.size),
                Toast.LENGTH_LONG,
            ).show()
        }.onFailure { error ->
            Toast.makeText(
                context,
                context.getString(R.string.settings_server_backup_export_failed, error.message.orEmpty()),
                Toast.LENGTH_LONG,
            ).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val input = context.contentResolver.openInputStream(uri) ?: error("无法打开备份文件")
            val text = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
            ServerBackupCodec.decode(text).getOrThrow()
        }.onSuccess { servers ->
            send(SettingsDelegate.ImportServerBackup(servers))
            Toast.makeText(
                context,
                context.getString(R.string.settings_server_backup_imported, servers.size),
                Toast.LENGTH_SHORT,
            ).show()
        }.onFailure { error ->
            Toast.makeText(
                context,
                context.getString(R.string.settings_server_backup_import_failed, error.message.orEmpty()),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    SettingsSection(
        modifier,
        header = stringResource(R.string.settings_server_backup_header),
        footer = { SettingsFooterText(stringResource(R.string.settings_server_backup_footer)) },
    ) {
        SettingsButtonRow(
            stringResource(R.string.settings_server_backup_export),
            onClick = { exportLauncher.launch(ServerBackupCodec.DEFAULT_FILE_NAME) },
        )
        SettingsDivider()
        SettingsButtonRow(
            stringResource(R.string.settings_server_backup_import),
            onClick = { importLauncher.launch(arrayOf("*/*")) },
        )
    }
}
