package com.notex.app.utils

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.notex.app.NoteXApplication
import com.notex.app.data.FolderEntity
import com.notex.app.data.MediaEntity
import com.notex.app.data.MediaVaultManager
import com.notex.app.data.NoteEntity
import com.notex.app.data.NoteXDatabase
import com.notex.app.data.SettingsStore
import com.notex.app.data.TaskEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Discrete incremental sync engine for ₹0 lifetime budget:
 * - Stores each note individually as notes/<noteId>.json, tasks/<taskId>.json, folders.json
 * - Stores media immutably as media/<sha256>.<ext> (uploaded ONCE, never re-uploaded on note edits)
 * - Batches GitHub uploads into a single commit via Git Data API (blobs -> tree -> commit -> ref)
 */
class DiscreteSyncEngine(
    private val context: Context,
    private val db: NoteXDatabase,
    private val mediaVault: MediaVaultManager,
    private val settingsStore: SettingsStore
) {
    suspend fun syncDirtyNow(): String = withContext(Dispatchers.IO) {
        val s = settingsStore.settings.value
        val hasSaf = !s.safSyncFolderUri.isNullOrBlank()
        val hasGithub = s.githubToken.isNotBlank() && s.githubRepo.isNotBlank()
        if (!hasSaf && !hasGithub) {
            return@withContext "No sync target configured."
        }

        val dirty = settingsStore.getDirtySnapshot()
        // Privacy rule: hidden notes and hidden-only media are NEVER pushed in plaintext to sync folders or GitHub
        val visibleNotes = db.noteDao().getAllOnce().filter { !it.hidden }.associateBy { it.id }
        val allTasks = db.taskDao().getAllOnce().associateBy { it.id }
        val allMedia = db.mediaDao().getAllOnce().associateBy { it.id }

        // If first sync (never synced before), queue all visible notes/tasks once
        val isInitialSync = s.lastSyncAt == 0L && !dirty.hasChanges
        val noteIdsToPush = (if (isInitialSync) visibleNotes.keys else dirty.dirtyNoteIds).filter { it in visibleNotes }.toSet()
        val taskIdsToPush = if (isInitialSync) allTasks.keys else dirty.dirtyTaskIds
        val delNotes = dirty.deletedNoteIds
        val delTasks = dirty.deletedTaskIds
        val pushFolders = isInitialSync || dirty.dirtyFolders

        val neededMediaIds = HashSet<String>()
        noteIdsToPush.forEach { id ->
            visibleNotes[id]?.mediaIdsCsv?.split(",")?.filter { it.isNotBlank() }?.forEach { mId ->
                if (mId !in dirty.uploadedMediaIds) neededMediaIds.add(mId)
            }
        }
        taskIdsToPush.forEach { id ->
            allTasks[id]?.audioMediaId?.takeIf { it.isNotBlank() && it !in dirty.uploadedMediaIds }?.let { neededMediaIds.add(it) }
        }
        if (isInitialSync) {
            val visibleMediaIds = HashSet<String>()
            visibleNotes.values.forEach { n ->
                n.mediaIdsCsv.split(",").forEach { if (it.isNotBlank()) visibleMediaIds.add(it) }
            }
            allTasks.values.forEach { t ->
                t.audioMediaId?.takeIf { it.isNotBlank() }?.let { visibleMediaIds.add(it) }
            }
            visibleMediaIds.forEach { if (it !in dirty.uploadedMediaIds) neededMediaIds.add(it) }
        }

        if (noteIdsToPush.isEmpty() && taskIdsToPush.isEmpty() && delNotes.isEmpty() && delTasks.isEmpty() && neededMediaIds.isEmpty() && !pushFolders) {
            settingsStore.update { it.copy(lastSyncAt = System.currentTimeMillis()) }
            return@withContext "Already up to date."
        }

        val summaries = mutableListOf<String>()

        if (hasSaf) {
            val safMsg = syncDiscreteToSaf(
                treeUriStr = s.safSyncFolderUri!!,
                notesToPush = noteIdsToPush.mapNotNull { visibleNotes[it] },
                deletedNoteIds = delNotes,
                tasksToPush = taskIdsToPush.mapNotNull { allTasks[it] },
                deletedTaskIds = delTasks,
                mediaToPush = neededMediaIds.mapNotNull { allMedia[it] },
                pushFolders = pushFolders
            )
            summaries.add(safMsg)
        }

        if (hasGithub) {
            val ghMsg = pushDiscreteToGithub(
                token = s.githubToken.trim(),
                repo = s.githubRepo.trim(),
                branch = s.githubBranch.ifBlank { "main" },
                notesToPush = noteIdsToPush.mapNotNull { visibleNotes[it] },
                deletedNoteIds = delNotes,
                tasksToPush = taskIdsToPush.mapNotNull { allTasks[it] },
                deletedTaskIds = delTasks,
                mediaToPush = neededMediaIds.mapNotNull { allMedia[it] },
                pushFolders = pushFolders
            )
            summaries.add(ghMsg)
        }

        settingsStore.clearSyncedState(
            syncedNotes = noteIdsToPush,
            syncedDeletedNotes = delNotes,
            syncedTasks = taskIdsToPush,
            syncedDeletedTasks = delTasks,
            newlyUploadedMedia = neededMediaIds
        )
        settingsStore.update { it.copy(lastSyncAt = System.currentTimeMillis()) }
        summaries.joinToString(" • ")
    }

    private suspend fun syncDiscreteToSaf(
        treeUriStr: String,
        notesToPush: List<NoteEntity>,
        deletedNoteIds: Set<String>,
        tasksToPush: List<TaskEntity>,
        deletedTaskIds: Set<String>,
        mediaToPush: List<MediaEntity>,
        pushFolders: Boolean
    ): String {
        val root = DocumentFile.fromTreeUri(context, Uri.parse(treeUriStr))
            ?: throw IllegalStateException("Cannot access sync folder.")

        val notesDir = root.findFile("notes") ?: root.createDirectory("notes")
        val mdDir = root.findFile("notes_md") ?: root.createDirectory("notes_md")
        val tasksDir = root.findFile("tasks") ?: root.createDirectory("tasks")
        val mediaDir = root.findFile("media") ?: root.createDirectory("media")
        val mediaMap = db.mediaDao().getAllOnce().associateBy { it.id }

        if (mediaDir != null) {
            for (m in mediaToPush) {
                if (mediaDir.findFile(m.fileName) == null) {
                    val f = mediaVault.getMediaFile(m)
                    if (f.exists()) {
                        mediaDir.createFile(m.mimeType, m.fileName)?.let { doc ->
                            context.contentResolver.openOutputStream(doc.uri)?.use { out ->
                                f.inputStream().use { it.copyTo(out) }
                            }
                        }
                    }
                }
            }
        }

        if (notesDir != null) {
            for (n in notesToPush) {
                val jsonName = "${n.id}.json"
                notesDir.findFile(jsonName)?.delete()
                notesDir.createFile("application/json", jsonName)?.let { doc ->
                    context.contentResolver.openOutputStream(doc.uri)?.use {
                        it.write(noteToJson(n).toString(2).toByteArray(Charsets.UTF_8))
                    }
                }
                if (mdDir != null && !n.hidden && n.deletedAt == null) {
                    val mdName = "${n.id}.md"
                    mdDir.findFile(mdName)?.delete()
                    mdDir.createFile("text/markdown", mdName)?.let { doc ->
                        val md = MarkdownConverter.noteToMarkdown(n, mediaMap, mediaPrefix = "../media/")
                        context.contentResolver.openOutputStream(doc.uri)?.use { it.write(md.toByteArray(Charsets.UTF_8)) }
                    }
                }
            }
            for (delId in deletedNoteIds) {
                notesDir.findFile("$delId.json")?.delete()
                mdDir?.findFile("$delId.md")?.delete()
            }
        }

        if (tasksDir != null) {
            for (t in tasksToPush) {
                val jsonName = "${t.id}.json"
                tasksDir.findFile(jsonName)?.delete()
                tasksDir.createFile("application/json", jsonName)?.let { doc ->
                    context.contentResolver.openOutputStream(doc.uri)?.use {
                        it.write(taskToJson(t).toString(2).toByteArray(Charsets.UTF_8))
                    }
                }
            }
            for (delId in deletedTaskIds) {
                tasksDir.findFile("$delId.json")?.delete()
            }
        }

        if (pushFolders) {
            val folders = db.folderDao().getAllOnce()
            root.findFile("folders.json")?.delete()
            root.createFile("application/json", "folders.json")?.let { doc ->
                context.contentResolver.openOutputStream(doc.uri)?.use {
                    it.write(foldersToJson(folders).toString(2).toByteArray(Charsets.UTF_8))
                }
            }
        }

        return "Folder synced (${notesToPush.size} notes, ${mediaToPush.size} media)"
    }

    /**
     * Uses GitHub Git Data API to push ONLY changed notes/tasks/new media in ONE single commit.
     */
    private suspend fun pushDiscreteToGithub(
        token: String,
        repo: String,
        branch: String,
        notesToPush: List<NoteEntity>,
        deletedNoteIds: Set<String>,
        tasksToPush: List<TaskEntity>,
        deletedTaskIds: Set<String>,
        mediaToPush: List<MediaEntity>,
        pushFolders: Boolean
    ): String {
        val base = "https://api.github.com/repos/$repo"

        // 1. Get current branch HEAD commit SHA
        val refJson = githubRequest("GET", "$base/git/ref/heads/$branch", token, null)
        val headCommitSha = refJson.getJSONObject("object").getString("sha")
        val commitJson = githubRequest("GET", "$base/git/commits/$headCommitSha", token, null)
        val baseTreeSha = commitJson.getJSONObject("tree").getString("sha")

        val treeItems = JSONArray()

        suspend fun addTextBlob(path: String, text: String) {
            val blob = githubRequest(
                "POST",
                "$base/git/blobs",
                token,
                JSONObject().put("content", text).put("encoding", "utf-8")
            )
            treeItems.put(
                JSONObject()
                    .put("path", path)
                    .put("mode", "100644")
                    .put("type", "blob")
                    .put("sha", blob.getString("sha"))
            )
        }

        fun addDeleteEntry(path: String) {
            treeItems.put(
                JSONObject()
                    .put("path", path)
                    .put("mode", "100644")
                    .put("type", "blob")
                    .put("sha", JSONObject.NULL)
            )
        }

        for (n in notesToPush) {
            addTextBlob("vault/notes/${n.id}.json", noteToJson(n).toString())
        }
        for (id in deletedNoteIds) {
            addDeleteEntry("vault/notes/$id.json")
        }
        for (t in tasksToPush) {
            addTextBlob("vault/tasks/${t.id}.json", taskToJson(t).toString())
        }
        for (id in deletedTaskIds) {
            addDeleteEntry("vault/tasks/$id.json")
        }
        if (pushFolders) {
            val folders = db.folderDao().getAllOnce()
            addTextBlob("vault/folders.json", foldersToJson(folders).toString())
        }
        for (m in mediaToPush) {
            val f = mediaVault.getMediaFile(m)
            if (!f.exists()) continue
            val b64 = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
            val blob = githubRequest(
                "POST",
                "$base/git/blobs",
                token,
                JSONObject().put("content", b64).put("encoding", "base64")
            )
            treeItems.put(
                JSONObject()
                    .put("path", "vault/media/${m.fileName}")
                    .put("mode", "100644")
                    .put("type", "blob")
                    .put("sha", blob.getString("sha"))
            )
            addTextBlob(
                "vault/media/${m.id}.meta.json",
                JSONObject().apply {
                    put("id", m.id)
                    put("fileName", m.fileName)
                    put("originalName", m.originalName)
                    put("mimeType", m.mimeType)
                    put("ext", m.ext)
                    put("sizeBytes", m.sizeBytes)
                    put("width", m.width)
                    put("height", m.height)
                    put("durationSec", m.durationSec)
                    put("createdAt", m.createdAt)
                }.toString()
            )
        }

        if (treeItems.length() == 0) return "GitHub up to date"

        // 2. Create tree & commit & advance ref in one atomic push
        val newTree = githubRequest(
            "POST",
            "$base/git/trees",
            token,
            JSONObject().put("base_tree", baseTreeSha).put("tree", treeItems)
        )
        val newCommit = githubRequest(
            "POST",
            "$base/git/commits",
            token,
            JSONObject()
                .put("message", "sync: ${notesToPush.size} notes, ${tasksToPush.size} tasks, ${mediaToPush.size} media")
                .put("tree", newTree.getString("sha"))
                .put("parents", JSONArray().put(headCommitSha))
        )
        githubRequest(
            "PATCH",
            "$base/git/refs/heads/$branch",
            token,
            JSONObject().put("sha", newCommit.getString("sha"))
        )

        return "GitHub synced (${notesToPush.size} notes, ${mediaToPush.size} media)"
    }

    suspend fun pullDiscreteFromGithub(): RestoreSummary = withContext(Dispatchers.IO) {
        val s = settingsStore.settings.value
        val token = s.githubToken.trim()
        val repo = s.githubRepo.trim()
        val branch = s.githubBranch.ifBlank { "main" }
        require(token.isNotBlank() && repo.isNotBlank()) { "GitHub token and repo required." }

        val base = "https://api.github.com/repos/$repo"
        val refJson = githubRequest("GET", "$base/git/ref/heads/$branch", token, null)
        val commitSha = refJson.getJSONObject("object").getString("sha")
        val commitJson = githubRequest("GET", "$base/git/commits/$commitSha", token, null)
        val treeSha = commitJson.getJSONObject("tree").getString("sha")
        val treeResp = githubRequest("GET", "$base/git/trees/$treeSha?recursive=1", token, null)
        val entries = treeResp.optJSONArray("tree") ?: JSONArray()

        val existingNotes = db.noteDao().getAllOnce().associateBy { it.id }
        val existingTasks = db.taskDao().getAllOnce().associateBy { it.id }
        val existingMedia = db.mediaDao().getAllOnce().associateBy { it.id }

        var notesRestored = 0
        var tasksRestored = 0
        var mediaRestored = 0

        val mediaMetaMap = HashMap<String, JSONObject>()
        val mediaBinPaths = HashMap<String, String>()

        for (i in 0 until entries.length()) {
            val item = entries.getJSONObject(i)
            if (item.optString("type") != "blob") continue
            val path = item.optString("path")
            val sha = item.optString("sha")
            when {
                path == "vault/folders.json" -> {
                    val txt = fetchBlobText(base, sha, token)
                    val arr = JSONArray(txt)
                    val list = (0 until arr.length()).map { idx ->
                        val o = arr.getJSONObject(idx)
                        FolderEntity(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            colorHex = o.optString("colorHex", "#FFAD08"),
                            sortOrder = o.optInt("sortOrder", idx),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    }
                    db.folderDao().upsertAll(list)
                }
                path.startsWith("vault/notes/") && path.endsWith(".json") -> {
                    val obj = JSONObject(fetchBlobText(base, sha, token))
                    val entity = jsonToNote(obj)
                    val cur = existingNotes[entity.id]
                    if (cur == null || entity.updatedAt > cur.updatedAt) {
                        db.noteDao().upsert(entity)
                        notesRestored++
                    }
                }
                path.startsWith("vault/tasks/") && path.endsWith(".json") -> {
                    val obj = JSONObject(fetchBlobText(base, sha, token))
                    val entity = jsonToTask(obj)
                    val cur = existingTasks[entity.id]
                    if (cur == null || entity.updatedAt > cur.updatedAt) {
                        db.taskDao().upsert(entity)
                        tasksRestored++
                    }
                }
                path.startsWith("vault/media/") && path.endsWith(".meta.json") -> {
                    val obj = JSONObject(fetchBlobText(base, sha, token))
                    mediaMetaMap[obj.getString("id")] = obj
                }
                path.startsWith("vault/media/") -> {
                    val fileName = path.substringAfterLast('/')
                    val id = fileName.substringBeforeLast('.')
                    mediaBinPaths[id] = sha
                }
            }
        }

        for ((id, meta) in mediaMetaMap) {
            if (existingMedia.containsKey(id) && mediaVault.getMediaFileById(id) != null) continue
            val blobSha = mediaBinPaths[id] ?: continue
            val bytes = fetchBlobBytes(base, blobSha, token)
            val entity = MediaEntity(
                id = id,
                fileName = meta.getString("fileName"),
                originalName = meta.optString("originalName", meta.getString("fileName")),
                mimeType = meta.optString("mimeType", "application/octet-stream"),
                ext = meta.optString("ext", "bin"),
                sizeBytes = meta.optLong("sizeBytes", bytes.size.toLong()),
                width = meta.optInt("width", 0),
                height = meta.optInt("height", 0),
                durationSec = meta.optInt("durationSec", 0),
                createdAt = meta.optLong("createdAt", System.currentTimeMillis())
            )
            mediaVault.restoreMediaEntry(entity, bytes)
            mediaRestored++
        }

        settingsStore.update { it.copy(lastSyncAt = System.currentTimeMillis()) }
        RestoreSummary(notesRestored, tasksRestored, mediaRestored)
    }

    private fun githubRequest(method: String, urlStr: String, token: String, body: JSONObject?): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/vnd.github+json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
        if (body != null) {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText().orEmpty()
        conn.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("GitHub API $code: ${text.take(160)}")
        }
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    private fun fetchBlobBytes(base: String, sha: String, token: String): ByteArray {
        val blob = githubRequest("GET", "$base/git/blobs/$sha", token, null)
        val b64 = blob.getString("content")
        return Base64.decode(b64, Base64.DEFAULT)
    }

    private fun fetchBlobText(base: String, sha: String, token: String): String {
        return fetchBlobBytes(base, sha, token).toString(Charsets.UTF_8)
    }

    private fun noteToJson(n: NoteEntity): JSONObject = JSONObject().apply {
        put("id", n.id)
        put("kind", n.kind)
        put("title", n.title)
        put("blocksJson", n.blocksJson)
        if (n.mindMapJson != null) put("mindMapJson", n.mindMapJson)
        put("folderId", n.folderId)
        put("skinId", n.skinId)
        put("tagsCsv", n.tagsCsv)
        put("pinned", n.pinned)
        put("favorite", n.favorite)
        put("hidden", n.hidden)
        if (n.deletedAt != null) put("deletedAt", n.deletedAt)
        if (n.reminderAt != null) put("reminderAt", n.reminderAt)
        put("createdAt", n.createdAt)
        put("updatedAt", n.updatedAt)
        put("plainTextPreview", n.plainTextPreview)
        put("mediaIdsCsv", n.mediaIdsCsv)
        put("hasAudio", n.hasAudio)
        put("hasDoodle", n.hasDoodle)
        put("checklistTotal", n.checklistTotal)
        put("checklistDone", n.checklistDone)
        if (n.firstMediaId != null) put("firstMediaId", n.firstMediaId)
        if (n.firstMediaMime != null) put("firstMediaMime", n.firstMediaMime)
    }

    private fun jsonToNote(n: JSONObject): NoteEntity = NoteEntity(
        id = n.getString("id"),
        kind = n.optString("kind", "NOTE"),
        title = n.optString("title", ""),
        blocksJson = n.optString("blocksJson", "[]"),
        mindMapJson = n.optString("mindMapJson", "").takeIf { it.isNotEmpty() },
        folderId = n.optString("folderId", "uncategorized"),
        skinId = n.optString("skinId", "default"),
        tagsCsv = n.optString("tagsCsv", ""),
        pinned = n.optBoolean("pinned", false),
        favorite = n.optBoolean("favorite", false),
        hidden = n.optBoolean("hidden", false),
        deletedAt = if (n.has("deletedAt") && !n.isNull("deletedAt")) n.getLong("deletedAt") else null,
        reminderAt = if (n.has("reminderAt") && !n.isNull("reminderAt")) n.getLong("reminderAt") else null,
        createdAt = n.optLong("createdAt", System.currentTimeMillis()),
        updatedAt = n.optLong("updatedAt", System.currentTimeMillis()),
        plainTextPreview = n.optString("plainTextPreview", ""),
        mediaIdsCsv = n.optString("mediaIdsCsv", ""),
        hasAudio = n.optBoolean("hasAudio", false),
        hasDoodle = n.optBoolean("hasDoodle", false),
        checklistTotal = n.optInt("checklistTotal", 0),
        checklistDone = n.optInt("checklistDone", 0),
        firstMediaId = n.optString("firstMediaId", "").takeIf { it.isNotEmpty() },
        firstMediaMime = n.optString("firstMediaMime", "").takeIf { it.isNotEmpty() }
    )

    private fun taskToJson(t: TaskEntity): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("notes", t.notes)
        put("done", t.done)
        if (t.completedAt != null) put("completedAt", t.completedAt)
        if (t.dueAt != null) put("dueAt", t.dueAt)
        if (t.reminderAt != null) put("reminderAt", t.reminderAt)
        put("repeatType", t.repeatType)
        put("priority", t.priority)
        put("folderId", t.folderId)
        put("subtasksJson", t.subtasksJson)
        if (t.audioMediaId != null) put("audioMediaId", t.audioMediaId)
        put("audioDurationSec", t.audioDurationSec)
        if (t.deletedAt != null) put("deletedAt", t.deletedAt)
        put("createdAt", t.createdAt)
        put("updatedAt", t.updatedAt)
    }

    private fun jsonToTask(t: JSONObject): TaskEntity = TaskEntity(
        id = t.getString("id"),
        title = t.optString("title", ""),
        notes = t.optString("notes", ""),
        done = t.optBoolean("done", false),
        completedAt = if (t.has("completedAt") && !t.isNull("completedAt")) t.getLong("completedAt") else null,
        dueAt = if (t.has("dueAt") && !t.isNull("dueAt")) t.getLong("dueAt") else null,
        reminderAt = if (t.has("reminderAt") && !t.isNull("reminderAt")) t.getLong("reminderAt") else null,
        repeatType = t.optString("repeatType", "NONE"),
        priority = t.optString("priority", "NORMAL"),
        folderId = t.optString("folderId", "uncategorized"),
        subtasksJson = t.optString("subtasksJson", "[]"),
        audioMediaId = t.optString("audioMediaId", "").takeIf { it.isNotEmpty() },
        audioDurationSec = t.optInt("audioDurationSec", 0),
        deletedAt = if (t.has("deletedAt") && !t.isNull("deletedAt")) t.getLong("deletedAt") else null,
        createdAt = t.optLong("createdAt", System.currentTimeMillis()),
        updatedAt = t.optLong("updatedAt", System.currentTimeMillis())
    )

    private fun foldersToJson(list: List<FolderEntity>): JSONArray = JSONArray().apply {
        list.forEach { f ->
            put(JSONObject().apply {
                put("id", f.id)
                put("name", f.name)
                put("colorHex", f.colorHex)
                put("sortOrder", f.sortOrder)
                put("createdAt", f.createdAt)
            })
        }
    }

    companion object {
        fun scheduleDebouncedEditSync(context: Context) {
            val req = OneTimeWorkRequestBuilder<AutoSyncWorker>()
                .setInitialDelay(8, TimeUnit.SECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "notex_edit_autosync",
                ExistingWorkPolicy.REPLACE,
                req
            )
        }

        fun ensurePeriodic6HourSync(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork("notex_6h_autosync")
                return
            }
            val req = PeriodicWorkRequestBuilder<AutoSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(
                "notex_6h_autosync",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}

class AutoSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as NoteXApplication
        val s = app.settingsStore.settings.value
        val hasTarget = !s.safSyncFolderUri.isNullOrBlank() || (s.githubToken.isNotBlank() && s.githubRepo.isNotBlank())
        if (!hasTarget) return Result.success()
        return runCatching {
            app.syncEngine.syncDirtyNow()
            Result.success()
        }.getOrElse { Result.retry() }
    }
}
