package com.notex.app.data

import android.content.Context
import com.notex.app.model.AppSettings
import com.notex.app.model.SortMode
import com.notex.app.model.ThemeMode
import com.notex.app.model.VaultLockType
import com.notex.app.model.ViewMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("notex_settings", Context.MODE_PRIVATE)
    private val syncPrefs = context.getSharedPreferences("notex_sync_state", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(readFromPrefs())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun readFromPrefs(): AppSettings {
        val pinHash = prefs.getString("vaultPinHash", null)
        val defaultLockType = if (pinHash != null) VaultLockType.PIN else VaultLockType.NONE
        return AppSettings(
            theme = runCatching { ThemeMode.valueOf(prefs.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM),
            viewMode = runCatching { ViewMode.valueOf(prefs.getString("viewMode", "GRID")!!) }.getOrDefault(ViewMode.GRID),
            sortMode = runCatching { SortMode.valueOf(prefs.getString("sortMode", "UPDATED_DESC")!!) }.getOrDefault(SortMode.UPDATED_DESC),
            autoSortChecked = prefs.getBoolean("autoSortChecked", true),
            quickNoteHandleEnabled = prefs.getBoolean("quickNoteHandleEnabled", true),
            compressNonGifImages = prefs.getBoolean("compressNonGifImages", false),
            vaultLockType = runCatching {
                VaultLockType.valueOf(prefs.getString("vaultLockType", defaultLockType.name)!!)
            }.getOrDefault(defaultLockType),
            vaultPinHash = pinHash,
            vaultPinSalt = prefs.getString("vaultPinSalt", null),
            vaultRecoveryQuestion = prefs.getString("vaultRecoveryQuestion", null),
            vaultRecoveryHash = prefs.getString("vaultRecoveryHash", null),
            vaultRecoverySalt = prefs.getString("vaultRecoverySalt", null),
            biometricEnabled = prefs.getBoolean("biometricEnabled", true),
            defaultSkinId = prefs.getString("defaultSkinId", "default") ?: "default",
            safSyncFolderUri = prefs.getString("safSyncFolderUri", null),
            githubToken = prefs.getString("githubToken", "") ?: "",
            githubRepo = prefs.getString("githubRepo", "") ?: "",
            githubBranch = prefs.getString("githubBranch", "main") ?: "main",
            autoSyncOnEdit = prefs.getBoolean("autoSyncOnEdit", true),
            autoSyncEvery6Hours = prefs.getBoolean("autoSyncEvery6Hours", true),
            lastSyncAt = prefs.getLong("lastSyncAt", 0L)
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit().apply {
            putString("theme", next.theme.name)
            putString("viewMode", next.viewMode.name)
            putString("sortMode", next.sortMode.name)
            putBoolean("autoSortChecked", next.autoSortChecked)
            putBoolean("quickNoteHandleEnabled", next.quickNoteHandleEnabled)
            putBoolean("compressNonGifImages", next.compressNonGifImages)
            putString("vaultLockType", next.vaultLockType.name)
            putString("vaultPinHash", next.vaultPinHash)
            putString("vaultPinSalt", next.vaultPinSalt)
            putString("vaultRecoveryQuestion", next.vaultRecoveryQuestion)
            putString("vaultRecoveryHash", next.vaultRecoveryHash)
            putString("vaultRecoverySalt", next.vaultRecoverySalt)
            putBoolean("biometricEnabled", next.biometricEnabled)
            putString("defaultSkinId", next.defaultSkinId)
            putString("safSyncFolderUri", next.safSyncFolderUri)
            putString("githubToken", next.githubToken)
            putString("githubRepo", next.githubRepo)
            putString("githubBranch", next.githubBranch)
            putBoolean("autoSyncOnEdit", next.autoSyncOnEdit)
            putBoolean("autoSyncEvery6Hours", next.autoSyncEvery6Hours)
            putLong("lastSyncAt", next.lastSyncAt)
            apply()
        }
    }

    fun setVaultSecret(secret: String, type: VaultLockType) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hash = pbkdf2(secret, salt)
        update { it.copy(vaultLockType = type, vaultPinHash = hash, vaultPinSalt = saltHex) }
    }

    fun clearVaultSecret() {
        update {
            it.copy(
                vaultLockType = VaultLockType.NONE,
                vaultPinHash = null,
                vaultPinSalt = null,
                vaultRecoveryQuestion = null,
                vaultRecoveryHash = null,
                vaultRecoverySalt = null
            )
        }
    }

    fun verifyVaultSecret(secret: String): Boolean {
        val hash = _settings.value.vaultPinHash ?: return false
        val saltHex = _settings.value.vaultPinSalt ?: return false
        val salt = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return pbkdf2(secret, salt) == hash
    }

    fun setVaultRecovery(question: String, answer: String) {
        val normalized = answer.trim().lowercase()
        if (question.isBlank() || normalized.isEmpty()) return
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hash = pbkdf2(normalized, salt)
        update {
            it.copy(
                vaultRecoveryQuestion = question.trim(),
                vaultRecoveryHash = hash,
                vaultRecoverySalt = saltHex
            )
        }
    }

    fun verifyVaultRecoveryAnswer(answer: String): Boolean {
        val hash = _settings.value.vaultRecoveryHash ?: return false
        val saltHex = _settings.value.vaultRecoverySalt ?: return false
        val salt = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return pbkdf2(answer.trim().lowercase(), salt) == hash
    }

    // ---------- Discrete Incremental Sync Dirty Queue ----------
    @Synchronized
    fun markNoteDirty(noteId: String) {
        val set = syncPrefs.getStringSet("dirty_notes", emptySet())?.toMutableSet() ?: mutableSetOf()
        set.add(noteId)
        syncPrefs.edit().putStringSet("dirty_notes", set).apply()
    }

    @Synchronized
    fun markNoteDeleted(noteId: String) {
        val dirty = syncPrefs.getStringSet("dirty_notes", emptySet())?.toMutableSet() ?: mutableSetOf()
        dirty.remove(noteId)
        val deleted = syncPrefs.getStringSet("deleted_notes", emptySet())?.toMutableSet() ?: mutableSetOf()
        deleted.add(noteId)
        syncPrefs.edit()
            .putStringSet("dirty_notes", dirty)
            .putStringSet("deleted_notes", deleted)
            .apply()
    }

    @Synchronized
    fun markTaskDirty(taskId: String) {
        val set = syncPrefs.getStringSet("dirty_tasks", emptySet())?.toMutableSet() ?: mutableSetOf()
        set.add(taskId)
        syncPrefs.edit().putStringSet("dirty_tasks", set).apply()
    }

    @Synchronized
    fun markTaskDeleted(taskId: String) {
        val dirty = syncPrefs.getStringSet("dirty_tasks", emptySet())?.toMutableSet() ?: mutableSetOf()
        dirty.remove(taskId)
        val deleted = syncPrefs.getStringSet("deleted_tasks", emptySet())?.toMutableSet() ?: mutableSetOf()
        deleted.add(taskId)
        syncPrefs.edit()
            .putStringSet("dirty_tasks", dirty)
            .putStringSet("deleted_tasks", deleted)
            .apply()
    }

    @Synchronized
    fun markFoldersDirty() {
        syncPrefs.edit().putBoolean("dirty_folders", true).apply()
    }

    @Synchronized
    fun getDirtySnapshot(): DirtySyncSnapshot {
        return DirtySyncSnapshot(
            dirtyNoteIds = syncPrefs.getStringSet("dirty_notes", emptySet())?.toSet().orEmpty(),
            deletedNoteIds = syncPrefs.getStringSet("deleted_notes", emptySet())?.toSet().orEmpty(),
            dirtyTaskIds = syncPrefs.getStringSet("dirty_tasks", emptySet())?.toSet().orEmpty(),
            deletedTaskIds = syncPrefs.getStringSet("deleted_tasks", emptySet())?.toSet().orEmpty(),
            dirtyFolders = syncPrefs.getBoolean("dirty_folders", false),
            uploadedMediaIds = syncPrefs.getStringSet("uploaded_media", emptySet())?.toSet().orEmpty()
        )
    }

    @Synchronized
    fun clearSyncedState(
        syncedNotes: Set<String>,
        syncedDeletedNotes: Set<String>,
        syncedTasks: Set<String>,
        syncedDeletedTasks: Set<String>,
        newlyUploadedMedia: Set<String>
    ) {
        val dn = (syncPrefs.getStringSet("dirty_notes", emptySet()) ?: emptySet()).toMutableSet().apply { removeAll(syncedNotes) }
        val delN = (syncPrefs.getStringSet("deleted_notes", emptySet()) ?: emptySet()).toMutableSet().apply { removeAll(syncedDeletedNotes) }
        val dt = (syncPrefs.getStringSet("dirty_tasks", emptySet()) ?: emptySet()).toMutableSet().apply { removeAll(syncedTasks) }
        val delT = (syncPrefs.getStringSet("deleted_tasks", emptySet()) ?: emptySet()).toMutableSet().apply { removeAll(syncedDeletedTasks) }
        val upM = (syncPrefs.getStringSet("uploaded_media", emptySet()) ?: emptySet()).toMutableSet().apply { addAll(newlyUploadedMedia) }
        syncPrefs.edit()
            .putStringSet("dirty_notes", dn)
            .putStringSet("deleted_notes", delN)
            .putStringSet("dirty_tasks", dt)
            .putStringSet("deleted_tasks", delT)
            .putBoolean("dirty_folders", false)
            .putStringSet("uploaded_media", upM)
            .apply()
    }

    @Synchronized
    fun markAllCleanAndUploaded(noteIds: Set<String>, taskIds: Set<String>, mediaIds: Set<String>) {
        val upM = (syncPrefs.getStringSet("uploaded_media", emptySet()) ?: emptySet()).toMutableSet().apply { addAll(mediaIds) }
        syncPrefs.edit()
            .putStringSet("dirty_notes", emptySet())
            .putStringSet("deleted_notes", emptySet())
            .putStringSet("dirty_tasks", emptySet())
            .putStringSet("deleted_tasks", emptySet())
            .putBoolean("dirty_folders", false)
            .putStringSet("uploaded_media", upM)
            .apply()
    }

    private fun pbkdf2(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 50_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

data class DirtySyncSnapshot(
    val dirtyNoteIds: Set<String>,
    val deletedNoteIds: Set<String>,
    val dirtyTaskIds: Set<String>,
    val deletedTaskIds: Set<String>,
    val dirtyFolders: Boolean,
    val uploadedMediaIds: Set<String>
) {
    val hasChanges: Boolean
        get() = dirtyNoteIds.isNotEmpty() || deletedNoteIds.isNotEmpty() ||
            dirtyTaskIds.isNotEmpty() || deletedTaskIds.isNotEmpty() || dirtyFolders
}
