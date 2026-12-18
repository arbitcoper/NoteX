package com.notex.app

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.notex.app.data.MediaVaultManager
import com.notex.app.data.NoteXDatabase
import com.notex.app.data.SettingsStore
import com.notex.app.data.seedDatabaseIfNeeded
import com.notex.app.utils.BackupManager
import com.notex.app.utils.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NoteXApplication : Application(), ImageLoaderFactory {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { NoteXDatabase.getInstance(this) }
    val settingsStore by lazy { SettingsStore(this) }
    val mediaVault by lazy { MediaVaultManager(this, database) }
    val backupManager by lazy { BackupManager(this, database, mediaVault) }

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.ensureChannel(this)
        appScope.launch {
            seedDatabaseIfNeeded(this@NoteXApplication, database)
            // Auto-purge notes deleted more than 30 days ago
            val cutoff = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
            database.noteDao().purgeExpiredTrash(cutoff)
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .crossfade(true)
            .build()
    }
}
