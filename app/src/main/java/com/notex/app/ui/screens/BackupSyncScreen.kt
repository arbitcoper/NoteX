package com.notex.app.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notex.app.model.AppSettings
import com.notex.app.model.StorageStats
import com.notex.app.model.ThemeMode
import com.notex.app.model.VaultLockType
import com.notex.app.ui.components.HiddenVaultAuthDialog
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

    BackHandler { onBack() }

    var backupPassphrase by remember { mutableStateOf("") }
    var includeHiddenInBackup by remember { mutableStateOf(false) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingManifest by remember { mutableStateOf<BackupManifestInfo?>(null) }
    var restorePassphrasePrompt by remember { mutableStateOf(false) }
    var restorePassphrase by remember { mutableStateOf("") }
    var restoreReplaceAll by remember { mutableStateOf(false) }

    var ghToken by remember(settings.githubToken) { mutableStateOf(settings.githubToken) }
    var ghRepo by remember(settings.githubRepo) { mutableStateOf(settings.githubRepo) }
    var ghBranch by remember(settings.githubBranch) { mutableStateOf(settings.githubBranch) }

    // Vault lock security flow (#7: ALWAYS verify current lock before resetting or changing!)
    var vaultActionPending by remember { mutableStateOf<String?>(null) } // "verify_change", "setup_new", "verify_clear"

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val m = vm.exportBackupToUri(
                        uri = uri,
                        passphrase = backupPassphrase.takeIf { it.isNotBlank() },
                        includeHidden = includeHiddenInBackup
                    )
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
            vm.postMessage("Sync folder connected! Discrete auto-sync is active.")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup, Sync & Settings") },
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
                OutlinedButton(onClick = { vm.runMediaGarbageCollection() }) {
                    Icon(Icons.Default.CleaningServices, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clean Unused Media")
                }
            }

            // 2. Discrete Incremental Auto-Sync (On Edit & Every 6 Hours)
            SectionCard(title = "Discrete Auto-Sync (Per-Note, ₹0)", icon = Icons.Default.CloudDone) {
                Text(
                    "Only edited notes (vault/notes/<id>.json) and new SHA-256 media files are pushed — zero full re-uploads.",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                if (settings.lastSyncAt > 0L) {
                    Text(
                        "Last synced: ${SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(settings.lastSyncAt))}",
                        fontSize = 12.sp,
                        color = NoteXPalette.MiYellowDeep,
                        fontWeight = FontWeight.Medium
                    )
                }
                SettingToggleRow("Auto-sync changed note on edit", settings.autoSyncOnEdit) { vm.setAutoSyncOnEdit(it) }
                SettingToggleRow("Background auto-sync every 6 hours", settings.autoSyncEvery6Hours) { vm.setAutoSyncEvery6Hours(it) }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(10.dp))

                Text(
                    "Option A — Local / Syncthing Folder (Unlimited GIFs & Audio, ₹0): Mirrors discrete notes, Markdown & media/ to a folder synced free with Syncthing.",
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
                        Button(onClick = { vm.syncDiscreteNow() }) {
                            Text("Sync Changed")
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(10.dp))

                Text(
                    "Option B — GitHub Private Repo (Batched single-commit per sync): Pushes only changed note JSONs & new media blobs via Git Data API.",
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
                        onClick = { vm.syncDiscreteNow() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Push Changed")
                    }
                    OutlinedButton(
                        onClick = { vm.pullDiscreteFromGithub() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pull & Merge")
                    }
                }
            }

            // 3. Full Backup & Restore (.notex.zip / Encrypted .notex)
            SectionCard(title = "Full Portable Backup & Restore", icon = Icons.Default.Backup) {
                Text(
                    "Hidden notes and their media are excluded by default so nobody unzipping a backup can view them. Turn on the encrypted toggle below only if you want to include them.",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                SettingToggleRow("Include Hidden Vault notes & media (requires lock + passphrase)", includeHiddenInBackup) { checked ->
                    if (!checked) {
                        includeHiddenInBackup = false
                    } else if (settings.vaultLockType != VaultLockType.NONE) {
                        vaultActionPending = "verify_include_hidden"
                    } else {
                        includeHiddenInBackup = true
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = backupPassphrase,
                    onValueChange = { backupPassphrase = it },
                    label = { Text(if (includeHiddenInBackup) "Required AES-256 encryption passphrase" else "Optional AES-256 encryption passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            if (includeHiddenInBackup && backupPassphrase.isBlank()) {
                                vm.postMessage("Enter an AES-256 passphrase to include Hidden Vault notes.")
                                return@Button
                            }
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

            // 4. Markdown Portability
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

            // 5. Hidden Vault Security & Preferences
            SectionCard(title = "Hidden Vault Lock & Theme", icon = Icons.Default.Lock) {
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
                SettingToggleRow("Optimize huge photos (>450KB) to WebP (GIFs stay lossless!)", settings.compressNonGifImages) { vm.setCompressNonGif(it) }
                SettingToggleRow("Use fingerprint/face for Hidden Vault", settings.biometricEnabled) { vm.setBiometricEnabled(it) }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(10.dp))
                val lockLabel = when (settings.vaultLockType) {
                    VaultLockType.PIN -> "Current Lock: PIN"
                    VaultLockType.PATTERN -> "Current Lock: Pattern"
                    VaultLockType.NONE -> "Current Lock: Not set yet"
                }
                Text(lockLabel, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            vaultActionPending = if (settings.vaultLockType == VaultLockType.NONE) "setup_new" else "verify_change"
                        }
                    ) {
                        Text(if (settings.vaultLockType == VaultLockType.NONE) "Set PIN / Pattern" else "Change PIN / Pattern")
                    }
                    if (settings.vaultLockType != VaultLockType.NONE) {
                        TextButton(onClick = { vaultActionPending = "verify_clear" }) {
                            Text("Remove Lock", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    // Verified PIN / Pattern change or reset dialogs (#7)
    when (vaultActionPending) {
        "verify_change" -> {
            HiddenVaultAuthDialog(
                lockType = settings.vaultLockType,
                biometricEnabled = settings.biometricEnabled,
                recoveryQuestion = settings.vaultRecoveryQuestion,
                verifySecret = { vm.settingsStore.verifyVaultSecret(it) },
                onSetSecret = { s, t -> vm.settingsStore.setVaultSecret(s, t) },
                onSetRecovery = { q, a -> vm.settingsStore.setVaultRecovery(q, a) },
                onVerifyRecovery = { vm.settingsStore.verifyVaultRecoveryAnswer(it) },
                onFactoryResetVault = { vm.factoryResetHiddenVault() },
                onSuccess = { vaultActionPending = "setup_new" },
                onDismiss = { vaultActionPending = null },
                titleOverride = "Verify Current Lock First"
            )
        }
        "setup_new" -> {
            HiddenVaultAuthDialog(
                lockType = VaultLockType.NONE,
                biometricEnabled = false,
                recoveryQuestion = settings.vaultRecoveryQuestion,
                verifySecret = { true },
                onSetSecret = { s, t -> vm.settingsStore.setVaultSecret(s, t) },
                onSetRecovery = { q, a -> vm.settingsStore.setVaultRecovery(q, a) },
                onSuccess = {
                    vaultActionPending = null
                    vm.postMessage("Hidden Vault lock updated!")
                },
                onDismiss = { vaultActionPending = null },
                titleOverride = "Set New PIN or Pattern",
                forceSetupMode = true
            )
        }
        "verify_include_hidden" -> {
            HiddenVaultAuthDialog(
                lockType = settings.vaultLockType,
                biometricEnabled = settings.biometricEnabled,
                recoveryQuestion = settings.vaultRecoveryQuestion,
                verifySecret = { vm.settingsStore.verifyVaultSecret(it) },
                onSetSecret = { _, _ -> },
                onVerifyRecovery = { vm.settingsStore.verifyVaultRecoveryAnswer(it) },
                onFactoryResetVault = { vm.factoryResetHiddenVault() },
                onSuccess = {
                    includeHiddenInBackup = true
                    vaultActionPending = null
                    vm.postMessage("Hidden Vault unlocked for encrypted backup.")
                },
                onDismiss = { vaultActionPending = null },
                titleOverride = "Verify Vault to Include Hidden Notes"
            )
        }
        "verify_clear" -> {
            HiddenVaultAuthDialog(
                lockType = settings.vaultLockType,
                biometricEnabled = settings.biometricEnabled,
                recoveryQuestion = settings.vaultRecoveryQuestion,
                verifySecret = { vm.settingsStore.verifyVaultSecret(it) },
                onSetSecret = { _, _ -> },
                onVerifyRecovery = { vm.settingsStore.verifyVaultRecoveryAnswer(it) },
                onFactoryResetVault = { vm.factoryResetHiddenVault() },
                onSuccess = {
                    vm.settingsStore.clearVaultSecret()
                    vaultActionPending = null
                    vm.postMessage("Hidden Vault lock removed.")
                },
                onDismiss = { vaultActionPending = null },
                titleOverride = "Verify Lock to Remove"
            )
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
                        }.onFailure { err ->
                            pendingRestoreBytes = null
                            val detail = when (err) {
                                is javax.crypto.AEADBadTagException -> "Wrong passphrase or corrupt archive."
                                is OutOfMemoryError -> "Backup too large for available RAM (OutOfMemoryError)."
                                else -> "Decrypt failed (${err.javaClass.simpleName}): ${err.message ?: "unknown error"}"
                            }
                            vm.postMessage(detail)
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
                Icon(icon, contentDescription = null, tint = NoteXPalette.MiYellowDeep, modifier = Modifier.size(20.dp))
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
