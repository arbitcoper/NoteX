package com.notex.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notex.app.model.AppSettings
import com.notex.app.model.StorageStats
import com.notex.app.model.ThemeMode
import com.notex.app.ui.theme.NoteXPalette
import com.notex.app.ui.viewmodel.NoteXViewModel
import com.notex.app.utils.BackupManifestInfo
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupSyncScreen(
    vm: NoteXViewModel,
    settings: AppSettings,
    stats: StorageStats,
    onBack: () -> Unit,
    onImportMarkdown: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var backupPassphrase by remember { mutableStateOf("") }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingManifest by remember { mutableStateOf<BackupManifestInfo?>(null) }
    var restorePassphrasePrompt by remember { mutableStateOf(false) }
    var restorePassphrase by remember { mutableStateOf("") }
    var restoreReplaceAll by remember { mutableStateOf(false) }

    var ghToken by remember(settings.githubToken) { mutableStateOf(settings.githubToken) }
    var ghRepo by remember(settings.githubRepo) { mutableStateOf(settings.githubRepo) }
    var ghBranch by remember(settings.githubBranch) { mutableStateOf(settings.githubBranch) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val m = vm.exportBackupToUri(uri, backupPassphrase.takeIf { it.isNotBlank() })
                    vm.postMessage("Backup saved! (${m.noteCount} notes, ${m.taskCount} tasks, ${m.mediaCount} media)")
                }.onFailure { vm.postMessage("Backup failed: ${it.message}") }
            }
        }
    }

    val createMdVaultLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    vm.exportAllMarkdownToUri(uri)
                    vm.postMessage("Exported all notes + media as Markdown .zip!")
                }.onFailure { vm.postMessage("Markdown export failed: ${it.message}") }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val bytes = vm.readUriBytes(uri)
                    pendingRestoreBytes = bytes
                    if (vm.backupManager.isEncrypted(bytes)) {
                        restorePassphrasePrompt = true
                    } else {
                        pendingManifest = vm.backupManager.inspectBackup(bytes)
                    }
                }.onFailure { vm.postMessage("Cannot open backup: ${it.message}") }
            }
        }
    }

    val pickSafFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            vm.setSafSyncUri(uri.toString())
            vm.postMessage("Sync folder connected! Tap 'Sync Now' to mirror vault + media.")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup, Storage & Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // 1. Storage Inspector (0 INR Local Vault)
            SectionCard(title = "On-Device Media Vault (₹0 Lifetime)", icon = Icons.Default.SdStorage) {
                Text(
                    "${stats.noteCount} Notes • ${stats.hiddenNoteCount} Hidden • ${stats.taskCount} Tasks • ${stats.trashCount} Trash",
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Media stored (SHA-256 deduplicated): ${formatBytes(stats.totalMediaBytes)}\n" +
                        "GIFs: ${stats.gifCount} • Images: ${stats.imageCount} • Voice: ${stats.audioCount} • Doodles: ${stats.doodleCount}\n" +
                        "Phone free space: ${formatBytes(stats.deviceFreeBytes)}",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.runMediaGarbageCollection() }) {
                        Icon(Icons.Default.CleaningServices, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clean Unused Media")
                    }
                }
            }

            // 2. Full Backup & Restore (.notex.zip / Encrypted .notex)
            SectionCard(title = "Full Backup & Restore (With GIFs & Audio)", icon = Icons.Default.Backup) {
                Text(
                    "Bundles every note, hidden vault, task, folder, GIF, photo, doodle & voice memo into one portable file. Save it to Downloads, Google Drive app, USB, or Telegram Saved Messages!",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = backupPassphrase,
                    onValueChange = { backupPassphrase = it },
                    label = { Text("Optional AES-256 encryption passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            val ext = if (backupPassphrase.isBlank()) "notex.zip" else "notex"
                            createBackupLauncher.launch("NoteX-Backup-$stamp.$ext")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Backup, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Backup")
                    }
                    OutlinedButton(
                        onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Restore, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore")
                    }
                }
            }

            // 3. Markdown & Plain Text Portability
            SectionCard(title = "Markdown Portability (.md + media/)", icon = Icons.Default.Description) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            createMdVaultLauncher.launch("NoteX-Markdown-Vault-$stamp.zip")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Export All (.md .zip)")
                    }
                    OutlinedButton(
                        onClick = onImportMarkdown,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Import .md / .txt")
                    }
                }
            }

            // 4. Zero-Cost Cloud & P2P Sync Options (₹0 Forever)
            SectionCard(title = "₹0 Cloud & P2P Media Sync", icon = Icons.Default.CloudDone) {
                Text(
                    "Option A — Local Folder / Syncthing (Unlimited, ₹0): Pick a phone folder synced with free Syncthing to your PC/laptop. Mirrors NoteX-Latest.notex.zip + readable .md files + media/.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickSafFolderLauncher.launch(null) }) {
                        Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (settings.safSyncFolderUri == null) "Pick Sync Folder" else "Change Folder")
                    }
                    if (settings.safSyncFolderUri != null) {
                        Button(onClick = { vm.syncToSafFolderNow() }) {
                            Text("Sync Folder Now")
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                Text(
                    "Option B — GitHub Private Repo (Free Unlimited Private Repos, ₹0): Paste a fine-grained PAT & private repo name (e.g., yourname/notex-vault).",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = ghRepo,
                    onValueChange = { ghRepo = it; vm.setCloudConfig(ghToken, it, ghBranch) },
                    label = { Text("Repo (owner/repo)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = ghToken,
                    onValueChange = { ghToken = it; vm.setCloudConfig(it, ghRepo, ghBranch) },
                    label = { Text("GitHub Personal Access Token") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { vm.pushToGithub(backupPassphrase.takeIf { it.isNotBlank() }) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Push Backup")
                    }
                    OutlinedButton(
                        onClick = { vm.pullFromGithub(false, backupPassphrase.takeIf { it.isNotBlank() }) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pull & Merge")
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Option C — Google Drive (15 GB Free): Tap 'Create Backup' above and pick Drive directly in Android's file picker — zero API keys or billing required!",
                    fontSize = 12.sp,
                    color = NoteXPalette.ElectricBlue
                )
            }

            // 5. App Preferences & Hidden Vault Security
            SectionCard(title = "Appearance & Behavior", icon = Icons.Default.Lock) {
                Text("Theme", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.theme == mode,
                            onClick = { vm.setThemeMode(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingToggleRow("Auto-sort checked items to bottom", settings.autoSortChecked) { vm.setAutoSortChecked(it) }
                SettingToggleRow("Quick Note floating edge handle", settings.quickNoteHandleEnabled) { vm.setQuickNoteHandle(it) }
                SettingToggleRow("Show Ribbon splash on launch", settings.showSplashOnLaunch) { vm.setShowSplash(it) }
                SettingToggleRow("Optimize huge photos (>450KB) to WebP (GIFs stay lossless!)", settings.compressNonGifImages) { vm.setCompressNonGif(it) }
                SettingToggleRow("Use fingerprint/face for Hidden Vault", settings.biometricEnabled) { vm.setBiometricEnabled(it) }

                if (settings.vaultPinHash != null) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = {
                        vm.settingsStore.clearVaultPin()
                        vm.postMessage("Hidden Vault PIN cleared.")
                    }) {
                        Text("Reset Hidden Vault PIN", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (restorePassphrasePrompt && pendingRestoreBytes != null) {
        AlertDialog(
            onDismissRequest = { restorePassphrasePrompt = false; pendingRestoreBytes = null },
            title = { Text("Encrypted Backup") },
            text = {
                OutlinedTextField(
                    value = restorePassphrase,
                    onValueChange = { restorePassphrase = it },
                    label = { Text("Enter backup passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val bytes = pendingRestoreBytes ?: return@Button
                    restorePassphrasePrompt = false
                    scope.launch {
                        runCatching {
                            pendingManifest = vm.backupManager.inspectBackup(bytes, restorePassphrase)
                        }.onFailure {
                            pendingRestoreBytes = null
                            vm.postMessage("Wrong passphrase or corrupt archive.")
                        }
                    }
                }) { Text("Decrypt") }
            },
            dismissButton = {
                TextButton(onClick = { restorePassphrasePrompt = false; pendingRestoreBytes = null }) { Text("Cancel") }
            }
        )
    }

    val manifest = pendingManifest
    if (manifest != null && pendingRestoreBytes != null) {
        AlertDialog(
            onDismissRequest = { pendingManifest = null; pendingRestoreBytes = null },
            title = { Text("Restore NoteX Backup?") },
            text = {
                Column {
                    Text("Backup contents: ${manifest.noteCount} notes, ${manifest.taskCount} tasks, ${manifest.folderCount} folders, ${manifest.mediaCount} media files.")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !restoreReplaceAll,
                            onClick = { restoreReplaceAll = false },
                            label = { Text("Merge (Keep newer)") }
                        )
                        FilterChip(
                            selected = restoreReplaceAll,
                            onClick = { restoreReplaceAll = true },
                            label = { Text("Replace All") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val bytes = pendingRestoreBytes ?: return@Button
                    val pass = restorePassphrase.takeIf { it.isNotBlank() }
                    pendingManifest = null
                    pendingRestoreBytes = null
                    scope.launch {
                        runCatching {
                            val res = vm.restoreFromBytes(bytes, restoreReplaceAll, pass)
                            vm.postMessage("Restored ${res.notesRestored} notes, ${res.tasksRestored} tasks, ${res.mediaRestored} media!")
                        }.onFailure { vm.postMessage("Restore failed: ${it.message}") }
                    }
                }) { Text("Restore Now") }
            },
            dismissButton = {
                TextButton(onClick = { pendingManifest = null; pendingRestoreBytes = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = NoteXPalette.ElectricBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
