package com.notex.app.data

import android.content.Context
import com.notex.app.model.AppSettings
import com.notex.app.model.SortMode
import com.notex.app.model.ThemeMode
import com.notex.app.model.ViewMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("notex_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(readFromPrefs())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun readFromPrefs(): AppSettings = AppSettings(
        theme = runCatching { ThemeMode.valueOf(prefs.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM),
        viewMode = runCatching { ViewMode.valueOf(prefs.getString("viewMode", "GRID")!!) }.getOrDefault(ViewMode.GRID),
        sortMode = runCatching { SortMode.valueOf(prefs.getString("sortMode", "UPDATED_DESC")!!) }.getOrDefault(SortMode.UPDATED_DESC),
        autoSortChecked = prefs.getBoolean("autoSortChecked", true),
        quickNoteHandleEnabled = prefs.getBoolean("quickNoteHandleEnabled", true),
        showSplashOnLaunch = prefs.getBoolean("showSplashOnLaunch", true),
        compressNonGifImages = prefs.getBoolean("compressNonGifImages", false),
        vaultPinHash = prefs.getString("vaultPinHash", null),
        vaultPinSalt = prefs.getString("vaultPinSalt", null),
        biometricEnabled = prefs.getBoolean("biometricEnabled", true),
        defaultSkinId = prefs.getString("defaultSkinId", "default") ?: "default",
        safSyncFolderUri = prefs.getString("safSyncFolderUri", null),
        githubToken = prefs.getString("githubToken", "") ?: "",
        githubRepo = prefs.getString("githubRepo", "") ?: "",
        githubBranch = prefs.getString("githubBranch", "main") ?: "main",
        lastSyncAt = prefs.getLong("lastSyncAt", 0L)
    )

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit().apply {
            putString("theme", next.theme.name)
            putString("viewMode", next.viewMode.name)
            putString("sortMode", next.sortMode.name)
            putBoolean("autoSortChecked", next.autoSortChecked)
            putBoolean("quickNoteHandleEnabled", next.quickNoteHandleEnabled)
            putBoolean("showSplashOnLaunch", next.showSplashOnLaunch)
            putBoolean("compressNonGifImages", next.compressNonGifImages)
            putString("vaultPinHash", next.vaultPinHash)
            putString("vaultPinSalt", next.vaultPinSalt)
            putBoolean("biometricEnabled", next.biometricEnabled)
            putString("defaultSkinId", next.defaultSkinId)
            putString("safSyncFolderUri", next.safSyncFolderUri)
            putString("githubToken", next.githubToken)
            putString("githubRepo", next.githubRepo)
            putString("githubBranch", next.githubBranch)
            putLong("lastSyncAt", next.lastSyncAt)
            apply()
        }
    }

    fun setVaultPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hash = pbkdf2(pin, salt)
        update { it.copy(vaultPinHash = hash, vaultPinSalt = saltHex) }
    }

    fun clearVaultPin() {
        update { it.copy(vaultPinHash = null, vaultPinSalt = null) }
    }

    fun verifyVaultPin(pin: String): Boolean {
        val hash = _settings.value.vaultPinHash ?: return false
        val saltHex = _settings.value.vaultPinSalt ?: return false
        val salt = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return pbkdf2(pin, salt) == hash
    }

    private fun pbkdf2(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 50_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
