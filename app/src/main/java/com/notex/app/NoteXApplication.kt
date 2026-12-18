package com.notex.app

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.notex.app.data.MediaVaultManager
import com.notex.app.data.NoteXDatabase
import com.notex.app.data.SettingsStore
import com.notex.app.data.seedDatabaseIfNeeded
import com.notex.app.utils.BackupManager
import com.notex.app.utils.DiscreteSyncEngine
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
    val syncEngine by lazy { DiscreteSyncEngine(this, database, mediaVault, settingsStore) }

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.ensureChannel(this)
        DiscreteSyncEngine.ensurePeriodic6HourSync(this, settingsStore.settings.value.autoSyncEvery6Hours)
        appScope.launch {
            seedDatabaseIfNeeded(this@NoteXApplication, database)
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
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_cache"))
                    .maxSizePercent(0.05)
                    .build()
            }
            .crossfade(false)
            .build()
    }
}
