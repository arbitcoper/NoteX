package com.notex.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.notex.app.NoteXApplication
import com.notex.app.data.FolderEntity
import com.notex.app.data.MediaEntity
import com.notex.app.data.NoteEntity
import com.notex.app.data.NoteSnapshotEntity
import com.notex.app.data.NoteSummary
import com.notex.app.data.TaskEntity
import com.notex.app.model.AppSettings
import com.notex.app.model.BlockType
import com.notex.app.model.MindMapData
import com.notex.app.model.NoteBlock
import com.notex.app.model.NoteKind
import com.notex.app.model.SortMode
import com.notex.app.model.StorageStats
import com.notex.app.model.SubTask
import com.notex.app.model.TaskPriority
import com.notex.app.model.TaskRepeat
import com.notex.app.model.ThemeMode
import com.notex.app.model.ViewMode
import com.notex.app.model.newId
import com.notex.app.utils.BackupManifestInfo
import com.notex.app.utils.DiscreteSyncEngine
import com.notex.app.utils.MarkdownConverter
import com.notex.app.utils.OcrHelper
import com.notex.app.utils.ReminderScheduler
import com.notex.app.utils.RestoreSummary
import com.notex.app.widget.NoteXWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class NoteXViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NoteXApplication
    private val db = app.database
    val mediaVault = app.mediaVault
    val backupManager = app.backupManager
    val syncEngine = app.syncEngine
    val settingsStore = app.settingsStore

    val settings: StateFlow<AppSettings> = settingsStore.settings

    val noteSummaries: StateFlow<List<NoteSummary>> = db.noteDao().observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderEntity>> = db.folderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTasks: StateFlow<List<TaskEntity>> = db.taskDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mediaMap: StateFlow<Map<String, MediaEntity>> = db.mediaDao().observeAll()
        .map { list -> list.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        refreshStorageStats()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun postMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = mediaVault.computeStorageStats()
        }
    }

    private fun triggerAutoSyncIfEnabled() {
        val s = settings.value
        val hasTarget = !s.safSyncFolderUri.isNullOrBlank() || (s.githubToken.isNotBlank() && s.githubRepo.isNotBlank())
        if (s.autoSyncOnEdit && hasTarget) {
            DiscreteSyncEngine.scheduleDebouncedEditSync(app)
        }
    }

    // ---------- Settings Helpers ----------
    fun setThemeMode(mode: ThemeMode) = settingsStore.update { it.copy(theme = mode) }
    fun toggleViewMode() = settingsStore.update {
        it.copy(viewMode = if (it.viewMode == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID)
    }
    fun setSortMode(mode: SortMode) = settingsStore.update { it.copy(sortMode = mode) }
    fun setAutoSortChecked(v: Boolean) = settingsStore.update { it.copy(autoSortChecked = v) }
    fun setQuickNoteHandle(v: Boolean) = settingsStore.update { it.copy(quickNoteHandleEnabled = v) }
    fun setCompressNonGif(v: Boolean) = settingsStore.update { it.copy(compressNonGifImages = v) }
    fun setBiometricEnabled(v: Boolean) = settingsStore.update { it.copy(biometricEnabled = v) }
    fun setAutoSyncOnEdit(v: Boolean) = settingsStore.update { it.copy(autoSyncOnEdit = v) }
    fun setAutoSyncEvery6Hours(v: Boolean) {
        settingsStore.update { it.copy(autoSyncEvery6Hours = v) }
        DiscreteSyncEngine.ensurePeriodic6HourSync(app, v)
    }
    fun setCloudConfig(token: String, repo: String, branch: String) = settingsStore.update {
        it.copy(githubToken = token, githubRepo = repo, githubBranch = branch.ifBlank { "main" })
    }
    fun setSafSyncUri(uri: String?) = settingsStore.update { it.copy(safSyncFolderUri = uri) }

    private fun NoteEntity.withDerivedSummary(blocks: List<NoteBlock>, mindMap: MindMapData?): NoteEntity {
        val firstVisual = blocks.firstOrNull { (it.type == BlockType.IMAGE || it.type == BlockType.DOODLE) && it.mediaId != null }
        val chkBlocks = blocks.filter { it.type == BlockType.CHECKLIST }
        return copy(
            blocksJson = NoteBlock.listToJsonString(blocks),
            mindMapJson = mindMap?.toJsonString() ?: mindMapJson,
            tagsCsv = MarkdownConverter.extractTags(title, blocks, mindMap),
            plainTextPreview = MarkdownConverter.extractPreview(blocks, mindMap),
            mediaIdsCsv = MarkdownConverter.extractMediaIds(blocks),
            hasAudio = blocks.any { it.type == BlockType.AUDIO },
            hasDoodle = blocks.any { it.type == BlockType.DOODLE },
            checklistTotal = chkBlocks.size,
            checklistDone = chkBlocks.count { it.checked },
            firstMediaId = firstVisual?.mediaId,
            firstMediaMime = firstVisual?.mediaMime
        )
    }

    fun isNoteContentEmpty(title: String, blocks: List<NoteBlock>, mindMap: MindMapData?): Boolean {
        if (title.isNotBlank()) return false
        if (mindMap != null && mindMap.nodes.size > 1) return false
        return blocks.none { b ->
            b.text.isNotBlank() ||
                b.mediaId != null ||
                b.type == BlockType.DIVIDER ||
                !b.transcript.isNullOrBlank()
        }
    }

    // ---------- Note CRUD ----------
    suspend fun createNewNote(
        kind: NoteKind = NoteKind.NOTE,
        folderId: String = "uncategorized",
        hidden: Boolean = false,
        initialChecklist: Boolean = false,
        title: String = "",
        blocks: List<NoteBlock>? = null,
        mindMap: MindMapData? = null
    ): NoteEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val finalBlocks = blocks ?: if (kind == NoteKind.MIND_MAP) {
            emptyList()
        } else if (initialChecklist) {
            listOf(NoteBlock(type = BlockType.CHECKLIST))
        } else {
            listOf(NoteBlock(type = BlockType.PARAGRAPH))
        }
        val finalMm = mindMap ?: if (kind == NoteKind.MIND_MAP) MindMapData.createEmpty(title) else null

        val base = NoteEntity(
            id = newId("note"),
            kind = kind.name,
            title = title,
            folderId = folderId,
            skinId = settings.value.defaultSkinId,
            hidden = hidden,
            createdAt = now,
            updatedAt = now
        )
        val entity = base.withDerivedSummary(finalBlocks, finalMm)
        db.noteDao().upsert(entity)
        if (!isNoteContentEmpty(entity.title, finalBlocks, finalMm)) {
            settingsStore.markNoteDirty(entity.id)
            triggerAutoSyncIfEnabled()
        }
        NoteXWidgetProvider.notifyRefresh(app)
        refreshStorageStats()
        entity
    }

    suspend fun getNoteById(id: String): NoteEntity? = withContext(Dispatchers.IO) {
        db.noteDao().getById(id)
    }

    fun saveNoteEdits(
        note: NoteEntity,
        blocks: List<NoteBlock>,
        mindMap: MindMapData?,
        saveSnapshot: Boolean = true
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val updated = note.copy(updatedAt = now).withDerivedSummary(blocks, mindMap)
            db.noteDao().upsert(updated)

            if (!isNoteContentEmpty(updated.title, blocks, mindMap)) {
                settingsStore.markNoteDirty(updated.id)
                triggerAutoSyncIfEnabled()
            }

            if (saveSnapshot && (updated.title.isNotBlank() || updated.plainTextPreview.isNotBlank())) {
                val snaps = db.snapshotDao().getForNote(updated.id)
                val last = snaps.firstOrNull()
                if (last == null || now - last.savedAt > 3 * 60 * 1000L) {
                    db.snapshotDao().insert(
                        NoteSnapshotEntity(
                            id = newId("snap"),
                            noteId = updated.id,
                            title = updated.title,
                            blocksJson = updated.blocksJson,
                            mindMapJson = updated.mindMapJson,
                            savedAt = now
                        )
                    )
                    if (snaps.size >= 15) {
                        db.snapshotDao().deleteByIds(snaps.drop(14).map { it.id })
                    }
                }
            }
            NoteXWidgetProvider.notifyRefresh(app)
        }
    }

    fun deleteIfBlankOnExit(note: NoteEntity, blocks: List<NoteBlock>, mindMap: MindMapData?) {
        if (!isNoteContentEmpty(note.title, blocks, mindMap)) {
            saveNoteEdits(note, blocks, mindMap, saveSnapshot = true)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.noteDao().deleteById(note.id)
            db.snapshotDao().deleteForNote(note.id)
            settingsStore.markNoteDeleted(note.id)
            NoteXWidgetProvider.notifyRefresh(app)
            refreshStorageStats()
        }
    }

    suspend fun getSnapshots(noteId: String): List<NoteSnapshotEntity> = withContext(Dispatchers.IO) {
        db.snapshotDao().getForNote(noteId)
    }

    fun togglePinned(ids: Set<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val list = db.noteDao().getAllOnce().filter { it.id in ids }
            val targetPin = list.any { !it.pinned }
            list.forEach {
                db.noteDao().upsert(it.copy(pinned = targetPin))
                settingsStore.markNoteDirty(it.id)
            }
            triggerAutoSyncIfEnabled()
            NoteXWidgetProvider.notifyRefresh(app)
        }
    }

    fun moveNotesToFolder(ids: Set<String>, folderId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val list = db.noteDao().getAllOnce().filter { it.id in ids }
            list.forEach {
                db.noteDao().upsert(it.copy(folderId = folderId, updatedAt = System.currentTimeMillis()))
                settingsStore.markNoteDirty(it.id)
            }
            triggerAutoSyncIfEnabled()
        }
    }

    fun setNotesHidden(ids: Set<String>, hidden: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val list = db.noteDao().getAllOnce().filter { it.id in ids }
            list.forEach {
                db.noteDao().upsert(it.copy(hidden = hidden, updatedAt = System.currentTimeMillis()))
                settingsStore.markNoteDirty(it.id)
            }
            triggerAutoSyncIfEnabled()
            NoteXWidgetProvider.notifyRefresh(app)
            refreshStorageStats()
        }
    }

    fun duplicateNote(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val n = db.noteDao().getById(id) ?: return@launch
            val now = System.currentTimeMillis()
            val copy = n.copy(
                id = newId("note"),
                title = if (n.title.isBlank()) "Copy" else "${n.title} (Copy)",
                pinned = false,
                createdAt = now,
                updatedAt = now
            )
            db.noteDao().upsert(copy)
            settingsStore.markNoteDirty(copy.id)
            triggerAutoSyncIfEnabled()
            refreshStorageStats()
        }
    }

    fun moveNotesToTrash(ids: Set<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            db.noteDao().getAllOnce().filter { it.id in ids }.forEach {
                db.noteDao().upsert(it.copy(deletedAt = now, pinned = false))
                settingsStore.markNoteDirty(it.id)
            }
            triggerAutoSyncIfEnabled()
            NoteXWidgetProvider.notifyRefresh(app)
            refreshStorageStats()
        }
    }

    fun restoreNotesFromTrash(ids: Set<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            db.noteDao().getAllOnce().filter { it.id in ids }.forEach {
                db.noteDao().upsert(it.copy(deletedAt = null, updatedAt = System.currentTimeMillis()))
                settingsStore.markNoteDirty(it.id)
            }
            triggerAutoSyncIfEnabled()
            NoteXWidgetProvider.notifyRefresh(app)
            refreshStorageStats()
        }
    }

    fun deleteNotesForever(ids: Set<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            ids.forEach {
                db.noteDao().deleteById(it)
                db.snapshotDao().deleteForNote(it)
                settingsStore.markNoteDeleted(it)
            }
            mediaVault.garbageCollectUnusedMedia()
            triggerAutoSyncIfEnabled()
            NoteXWidgetProvider.notifyRefresh(app)
            refreshStorageStats()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            db.noteDao().getAllOnce().filter { it.deletedAt != null }.forEach {
                db.noteDao().deleteById(it.id)
                db.snapshotDao().deleteForNote(it.id)
                settingsStore.markNoteDeleted(it.id)
            }
            db.taskDao().getAllOnce().filter { it.deletedAt != null }.forEach {
                db.taskDao().deleteById(it.id)
                settingsStore.markTaskDeleted(it.id)
            }
            mediaVault.garbageCollectUnusedMedia()
            triggerAutoSyncIfEnabled()
            refreshStorageStats()
        }
    }

    /** Last-resort recovery when user forgot PIN/Pattern and has no Biometric/Recovery Answer */
    fun factoryResetHiddenVault() {
        viewModelScope.launch(Dispatchers.IO) {
            db.noteDao().getAllOnce().filter { it.hidden }.forEach {
                db.noteDao().deleteById(it.id)
                db.snapshotDao().deleteForNote(it.id)
                settingsStore.markNoteDeleted(it.id)
            }
            settingsStore.clearVaultSecret()
            mediaVault.garbageCollectUnusedMedia()
            triggerAutoSyncIfEnabled()
            NoteXWidgetProvider.notifyRefresh(app)
            refreshStorageStats()
            postMessage("Hidden Vault erased and lock reset.")
        }
    }

    fun scheduleNoteReminder(note: NoteEntity, triggerAtMs: Long?) {
        viewModelScope.launch(Dispatchers.IO) {
            db.noteDao().upsert(note.copy(reminderAt = triggerAtMs))
            settingsStore.markNoteDirty(note.id)
            if (triggerAtMs != null) {
                ReminderScheduler.schedule(
                    context = app,
                    uniqueKey = note.id,
                    title = note.title.ifBlank { "Note Reminder" },
                    body = note.plainTextPreview.ifBlank { "Tap to open your note" },
                    triggerAtMs = triggerAtMs,
                    targetType = "note",
                    targetId = note.id
                )
            } else {
                ReminderScheduler.cancel(app, note.id)
            }
        }
    }

    // ---------- Folders ----------
    fun createFolder(name: String, colorHex: String) {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val count = db.folderDao().getAllOnce().size
            db.folderDao().upsert(
                FolderEntity(
                    id = newId("fld"),
                    name = name.trim(),
                    colorHex = colorHex,
                    sortOrder = count + 1
                )
            )
            settingsStore.markFoldersDirty()
            triggerAutoSyncIfEnabled()
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.folderDao().unassignFolder(folderId)
            db.folderDao().deleteById(folderId)
            settingsStore.markFoldersDirty()
            triggerAutoSyncIfEnabled()
        }
    }

    // ---------- Tasks ----------
    fun createTask(
        title: String,
        notes: String = "",
        dueAt: Long? = null,
        reminderAt: Long? = null,
        repeat: TaskRepeat = TaskRepeat.NONE,
        priority: TaskPriority = TaskPriority.NORMAL,
        folderId: String = "uncategorized",
        subtasks: List<SubTask> = emptyList()
    ) {
        if (title.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val task = TaskEntity(
                id = newId("task"),
                title = title.trim(),
                notes = notes.trim(),
                dueAt = dueAt,
                reminderAt = reminderAt,
                repeatType = repeat.name,
                priority = priority.name,
                folderId = folderId,
                subtasksJson = SubTask.listToJson(subtasks),
                createdAt = now,
                updatedAt = now
            )
            db.taskDao().upsert(task)
            settingsStore.markTaskDirty(task.id)
            triggerAutoSyncIfEnabled()
            if (reminderAt != null) {
                ReminderScheduler.schedule(
                    context = app,
                    uniqueKey = task.id,
                    title = "Task: ${task.title}",
                    body = task.notes.ifBlank { "Scheduled in NoteX Tasks" },
                    triggerAtMs = reminderAt,
                    targetType = "task",
                    targetId = task.id
                )
            }
            NoteXWidgetProvider.notifyRefresh(app)
            refreshStorageStats()
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.taskDao().upsert(task.copy(updatedAt = System.currentTimeMillis()))
            settingsStore.markTaskDirty(task.id)
            triggerAutoSyncIfEnabled()
            if (task.reminderAt != null && !task.done) {
                ReminderScheduler.schedule(
                    context = app,
                    uniqueKey = task.id,
                    title = "Task: ${task.title}",
                    body = task.notes.ifBlank { "Scheduled in NoteX Tasks" },
                    triggerAtMs = task.reminderAt,
                    targetType = "task",
                    targetId = task.id
                )
            } else {
                ReminderScheduler.cancel(app, task.id)
            }
            NoteXWidgetProvider.notifyRefresh(app)
        }
    }

    fun toggleTaskDone(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val nextDone = !task.done
            db.taskDao().upsert(
                task.copy(
                    done = nextDone,
                    completedAt = if (nextDone) now else null,
                    updatedAt = now
                )
            )
            settingsStore.markTaskDirty(task.id)
            if (nextDone) {
                ReminderScheduler.cancel(app, task.id)
                val repeat = runCatching { TaskRepeat.valueOf(task.repeatType) }.getOrDefault(TaskRepeat.NONE)
                if (repeat != TaskRepeat.NONE) {
                    val deltaMs = when (repeat) {
                        TaskRepeat.DAILY -> 24L * 3600 * 1000
                        TaskRepeat.WEEKLY -> 7L * 24 * 3600 * 1000
                        TaskRepeat.MONTHLY -> 30L * 24 * 3600 * 1000
                        TaskRepeat.NONE -> 0L
                    }
                    val nextDue = (task.dueAt ?: now) + deltaMs
                    val nextRem = task.reminderAt?.let { it + deltaMs }
                    val nextTask = task.copy(
                        id = newId("task"),
                        done = false,
                        completedAt = null,
                        dueAt = nextDue,
                        reminderAt = nextRem,
                        createdAt = now,
                        updatedAt = now
                    )
                    db.taskDao().upsert(nextTask)
                    settingsStore.markTaskDirty(nextTask.id)
                    if (nextRem != null) {
                        ReminderScheduler.schedule(
                            context = app,
                            uniqueKey = nextTask.id,
                            title = "Task: ${nextTask.title}",
                            body = "Repeating task reminder",
                            triggerAtMs = nextRem,
                            targetType = "task",
                            targetId = nextTask.id
                        )
                    }
                }
            }
            triggerAutoSyncIfEnabled()
            NoteXWidgetProvider.notifyRefresh(app)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            ReminderScheduler.cancel(app, task.id)
            db.taskDao().deleteById(task.id)
            settingsStore.markTaskDeleted(task.id)
            triggerAutoSyncIfEnabled()
            NoteXWidgetProvider.notifyRefresh(app)
            refreshStorageStats()
        }
    }

    // ---------- Media & OCR ----------
    suspend fun importMediaUri(uri: Uri): MediaEntity =
        mediaVault.importFromUri(uri, compressNonGifImages = settings.value.compressNonGifImages)

    suspend fun saveDoodlePng(pngBytes: ByteArray): MediaEntity =
        mediaVault.storeBytes(
            rawBytes = pngBytes,
            mimeType = "image/png",
            originalName = "Doodle_${System.currentTimeMillis()}.png",
            compressNonGifImages = false
        )

    suspend fun saveVoiceMemo(tempFile: File, durationSec: Int): MediaEntity =
        mediaVault.storeTempAudioFile(tempFile, durationSec)

    suspend fun runOcrOnMedia(mediaId: String): String {
        val file = mediaVault.getMediaFileById(mediaId)
            ?: throw IllegalStateException("Image file missing from vault.")
        return OcrHelper.recognizeTextFromFile(app, file)
    }

    fun runMediaGarbageCollection() {
        viewModelScope.launch {
            val (removed, freed) = mediaVault.garbageCollectUnusedMedia()
            refreshStorageStats()
            postMessage(
                if (removed == 0) "Vault is clean — no unused media found."
                else "Cleaned $removed unused media files (${freed / 1024} KB freed)."
            )
        }
    }

    // ---------- Incoming Android Share Intent ----------
    suspend fun handleSharedIntent(intent: Intent): NoteEntity? = withContext(Dispatchers.IO) {
        val action = intent.action ?: return@withContext null
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return@withContext null

        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
        val uris = mutableListOf<Uri>()
        @Suppress("DEPRECATION")
        if (action == Intent.ACTION_SEND) {
            (intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))?.let { uris.add(it) }
        } else {
            (intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM))?.let { uris.addAll(it) }
        }
        if (sharedText.isBlank() && uris.isEmpty()) return@withContext null

        val blocks = mutableListOf<NoteBlock>()
        if (sharedText.isNotBlank()) {
            blocks.add(
                NoteBlock(
                    type = if (sharedText.startsWith("http")) BlockType.QUOTE else BlockType.PARAGRAPH,
                    text = sharedText,
                    sourceTitle = "Clipped to NoteX",
                    sourceUrl = sharedText.takeIf { it.startsWith("http") }
                )
            )
        }
        for (uri in uris) {
            runCatching {
                val m = importMediaUri(uri)
                blocks.add(
                    NoteBlock(
                        type = BlockType.IMAGE,
                        mediaId = m.id,
                        mediaName = m.originalName,
                        mediaMime = m.mimeType
                    )
                )
            }
        }
        if (blocks.isEmpty()) blocks.add(NoteBlock())
        createNewNote(
            kind = NoteKind.NOTE,
            title = sharedSubject.ifBlank { "Quick Clip" },
            blocks = blocks
        )
    }

    // ---------- Backup, Restore & Discrete Sync ----------
    suspend fun exportBackupToUri(
        uri: Uri,
        passphrase: String?,
        includeHidden: Boolean = false
    ): BackupManifestInfo = withContext(Dispatchers.IO) {
        val (bytes, manifest) = backupManager.createBackupBytes(passphrase, includeHidden)
        app.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IllegalStateException("Cannot write to selected location.")
        manifest
    }

    suspend fun exportAllMarkdownToUri(uri: Uri) = withContext(Dispatchers.IO) {
        val bytes = backupManager.exportAllMarkdownVaultBytes()
        app.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IllegalStateException("Cannot write Markdown archive.")
    }

    suspend fun readUriBytes(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Cannot read selected file.")
    }

    suspend fun restoreFromBytes(bytes: ByteArray, replaceAll: Boolean, passphrase: String?): RestoreSummary {
        val res = backupManager.restoreBackupBytes(bytes, replaceAll, passphrase)
        NoteXWidgetProvider.notifyRefresh(app)
        refreshStorageStats()
        return res
    }

    suspend fun importMarkdownUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var count = 0
        for (uri in uris) {
            val text = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: continue
            val fallback = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Imported Note"
            val (title, blocks) = MarkdownConverter.markdownToNoteBlocks(text, fallback)
            createNewNote(kind = NoteKind.NOTE, title = title, blocks = blocks)
            count++
        }
        count
    }

    fun syncDiscreteNow() {
        viewModelScope.launch {
            runCatching {
                val msg = syncEngine.syncDirtyNow()
                postMessage(msg)
            }.onFailure {
                postMessage("Sync failed: ${it.message}")
            }
        }
    }

    fun pullDiscreteFromGithub() {
        viewModelScope.launch {
            runCatching {
                val res = syncEngine.pullDiscreteFromGithub()
                refreshStorageStats()
                postMessage("Pulled ${res.notesRestored} notes, ${res.tasksRestored} tasks, ${res.mediaRestored} media.")
            }.onFailure {
                postMessage("GitHub pull failed: ${it.message}")
            }
        }
    }
}
