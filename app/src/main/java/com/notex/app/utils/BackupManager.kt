package com.notex.app.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.documentfile.provider.DocumentFile
import com.notex.app.data.FolderEntity
import com.notex.app.data.MediaEntity
import com.notex.app.data.MediaVaultManager
import com.notex.app.data.NoteEntity
import com.notex.app.data.NoteXDatabase
import com.notex.app.data.TaskEntity
import com.notex.app.model.BlockType
import com.notex.app.model.NoteBlock
import com.notex.app.model.NoteSkins
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupManifestInfo(
    val createdAt: Long,
    val noteCount: Int,
    val taskCount: Int,
    val folderCount: Int,
    val mediaCount: Int,
    val encrypted: Boolean
)

data class RestoreSummary(
    val notesRestored: Int,
    val tasksRestored: Int,
    val mediaRestored: Int
)

private sealed class DrawOp {
    data class LayoutOp(val layout: StaticLayout, val x: Float, val y: Float, val isQuote: Boolean = false) : DrawOp()
    data class ImageOp(val bmp: Bitmap, val rect: RectF, val y: Float, val caption: String?) : DrawOp()
    data class DividerOp(val y: Float) : DrawOp()
}

class BackupManager(
    private val context: Context,
    private val db: NoteXDatabase,
    private val mediaVault: MediaVaultManager
) {
    private val magic = byteArrayOf(0x4E, 0x58, 0x45, 0x31) // "NXE1"

    // ---------- 1. Full .notex.zip / Encrypted .notex Backup ----------
    // Privacy rule: hidden notes and hidden-only media are EXCLUDED unless explicitly requested WITH an encryption passphrase.
    suspend fun createBackupBytes(
        passphrase: String? = null,
        includeHidden: Boolean = false
    ): Pair<ByteArray, BackupManifestInfo> =
        withContext(Dispatchers.IO) {
            val allowHidden = includeHidden && !passphrase.isNullOrBlank()
            val allNotes = db.noteDao().getAllOnce()
            val notes = if (allowHidden) allNotes else allNotes.filter { !it.hidden }
            val tasks = db.taskDao().getAllOnce()
            val folders = db.folderDao().getAllOnce()
            val allMedia = db.mediaDao().getAllOnce()

            // Include ONLY media referenced by the notes/tasks being exported (never leak hidden-only media!)
            val allowedMediaIds = HashSet<String>()
            notes.forEach { n ->
                n.mediaIdsCsv.split(",").forEach { id -> if (id.isNotBlank()) allowedMediaIds.add(id) }
                NoteBlock.listFromJsonString(n.blocksJson).forEach { b ->
                    b.mediaId?.let { allowedMediaIds.add(it) }
                }
            }
            tasks.forEach { t ->
                t.audioMediaId?.let { allowedMediaIds.add(it) }
            }
            val media = allMedia.filter { it.id in allowedMediaIds }

            val mediaArr = JSONArray()
            val baos = ByteArrayOutputStream()
            ZipOutputStream(baos).use { zos ->
                for (m in media) {
                    val f = mediaVault.getMediaFile(m)
                    if (!f.exists()) continue
                    val zipPath = "media/${m.fileName}"
                    zos.putNextEntry(ZipEntry(zipPath))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()

                    mediaArr.put(JSONObject().apply {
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
                        put("zipPath", zipPath)
                    })
                }

                val notesArr = JSONArray().apply {
                    notes.forEach { n ->
                        put(JSONObject().apply {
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
                        })
                    }
                }

                val tasksArr = JSONArray().apply {
                    tasks.forEach { t ->
                        put(JSONObject().apply {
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
                        })
                    }
                }

                val foldersArr = JSONArray().apply {
                    folders.forEach { f ->
                        put(JSONObject().apply {
                            put("id", f.id)
                            put("name", f.name)
                            put("colorHex", f.colorHex)
                            put("sortOrder", f.sortOrder)
                            put("createdAt", f.createdAt)
                        })
                    }
                }

                val encrypted = !passphrase.isNullOrBlank()
                val manifest = BackupManifestInfo(
                    createdAt = System.currentTimeMillis(),
                    noteCount = notes.size,
                    taskCount = tasks.size,
                    folderCount = folders.size,
                    mediaCount = mediaArr.length(),
                    encrypted = encrypted
                )

                val manifestJson = JSONObject().apply {
                    put("format", "notex-backup-v1")
                    put("createdAt", manifest.createdAt)
                    put("noteCount", manifest.noteCount)
                    put("taskCount", manifest.taskCount)
                    put("folderCount", manifest.folderCount)
                    put("mediaCount", manifest.mediaCount)
                    put("encrypted", manifest.encrypted)
                }

                val vaultJson = JSONObject().apply {
                    put("notes", notesArr)
                    put("tasks", tasksArr)
                    put("folders", foldersArr)
                    put("mediaIndex", mediaArr)
                }

                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(manifestJson.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("vault.json"))
                zos.write(vaultJson.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val zipBytes = baos.toByteArray()
            val manifest = BackupManifestInfo(
                createdAt = System.currentTimeMillis(),
                noteCount = notes.size,
                taskCount = tasks.size,
                folderCount = folders.size,
                mediaCount = mediaArr.length(),
                encrypted = !passphrase.isNullOrBlank()
            )
            if (!passphrase.isNullOrBlank()) {
                encryptAesGcm(zipBytes, passphrase) to manifest
            } else {
                zipBytes to manifest
            }
        }

    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.size > 32 && bytes.sliceArray(0..3).contentEquals(magic)

    suspend fun inspectBackup(rawBytes: ByteArray, passphrase: String? = null): BackupManifestInfo =
        withContext(Dispatchers.IO) {
            val encrypted = isEncrypted(rawBytes)
            val zipBytes = if (encrypted) {
                require(!passphrase.isNullOrBlank()) { "Passphrase required" }
                decryptAesGcm(rawBytes, passphrase)
            } else rawBytes

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "manifest.json") {
                        val obj = JSONObject(zis.readBytes().toString(Charsets.UTF_8))
                        return@withContext BackupManifestInfo(
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            noteCount = obj.optInt("noteCount", 0),
                            taskCount = obj.optInt("taskCount", 0),
                            folderCount = obj.optInt("folderCount", 0),
                            mediaCount = obj.optInt("mediaCount", 0),
                            encrypted = encrypted
                        )
                    }
                    entry = zis.nextEntry
                }
            }
            throw IllegalArgumentException("Invalid NoteX backup archive.")
        }

    suspend fun restoreBackupBytes(
        rawBytes: ByteArray,
        replaceAll: Boolean,
        passphrase: String? = null
    ): RestoreSummary = withContext(Dispatchers.IO) {
        val zipBytes = if (isEncrypted(rawBytes)) {
            require(!passphrase.isNullOrBlank()) { "Passphrase required to decrypt backup." }
            decryptAesGcm(rawBytes, passphrase)
        } else rawBytes

        val entries = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        val vaultBytes = entries["vault.json"]
            ?: throw IllegalArgumentException("Invalid backup: missing vault.json")
        val vault = JSONObject(vaultBytes.toString(Charsets.UTF_8))

        if (replaceAll) {
            db.noteDao().clearAll()
            db.taskDao().clearAll()
            db.folderDao().clearAll()
            db.mediaDao().clearAll()
        }

        val mediaArr = vault.optJSONArray("mediaIndex") ?: JSONArray()
        var mediaRestored = 0
        for (i in 0 until mediaArr.length()) {
            val m = mediaArr.getJSONObject(i)
            val zipPath = m.getString("zipPath")
            val bin = entries[zipPath] ?: continue
            val entity = MediaEntity(
                id = m.getString("id"),
                fileName = m.getString("fileName"),
                originalName = m.optString("originalName", m.getString("fileName")),
                mimeType = m.optString("mimeType", "application/octet-stream"),
                ext = m.optString("ext", "bin"),
                sizeBytes = m.optLong("sizeBytes", bin.size.toLong()),
                width = m.optInt("width", 0),
                height = m.optInt("height", 0),
                durationSec = m.optInt("durationSec", 0),
                createdAt = m.optLong("createdAt", System.currentTimeMillis())
            )
            mediaVault.restoreMediaEntry(entity, bin)
            mediaRestored++
        }

        val foldersArr = vault.optJSONArray("folders") ?: JSONArray()
        val folders = (0 until foldersArr.length()).map { i ->
            val f = foldersArr.getJSONObject(i)
            FolderEntity(
                id = f.getString("id"),
                name = f.getString("name"),
                colorHex = f.optString("colorHex", "#0560F7"),
                sortOrder = f.optInt("sortOrder", i),
                createdAt = f.optLong("createdAt", System.currentTimeMillis())
            )
        }
        db.folderDao().upsertAll(folders)

        val existingNotes = db.noteDao().getAllOnce().associateBy { it.id }
        val notesArr = vault.optJSONArray("notes") ?: JSONArray()
        var notesRestored = 0
        for (i in 0 until notesArr.length()) {
            val n = notesArr.getJSONObject(i)
            val entity = NoteEntity(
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
                mediaIdsCsv = n.optString("mediaIdsCsv", "")
            )
            val cur = existingNotes[entity.id]
            if (replaceAll || cur == null || entity.updatedAt > cur.updatedAt) {
                db.noteDao().upsert(entity)
                notesRestored++
            }
        }

        val existingTasks = db.taskDao().getAllOnce().associateBy { it.id }
        val tasksArr = vault.optJSONArray("tasks") ?: JSONArray()
        var tasksRestored = 0
        for (i in 0 until tasksArr.length()) {
            val t = tasksArr.getJSONObject(i)
            val entity = TaskEntity(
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
            val cur = existingTasks[entity.id]
            if (replaceAll || cur == null || entity.updatedAt > cur.updatedAt) {
                db.taskDao().upsert(entity)
                tasksRestored++
            }
        }

        RestoreSummary(notesRestored, tasksRestored, mediaRestored)
    }

    // ---------- 2. Export Markdown + Media Bundle (.zip) or Bulk Vault ----------
    suspend fun exportSingleNoteBundleToCache(note: NoteEntity): Pair<File, String> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = note.title.ifBlank { "Untitled" }.replace(Regex("""[\\/:*?"<>|]"""), "_").take(50)
        val mediaMap = db.mediaDao().getAllOnce().associateBy { it.id }
        val blocks = NoteBlock.listFromJsonString(note.blocksJson)
        val usedIds = blocks.mapNotNull { it.mediaId }.distinct()

        if (usedIds.isEmpty()) {
            val mdFile = File(dir, "$safeTitle.md")
            mdFile.writeText(MarkdownConverter.noteToMarkdown(note, mediaMap))
            return@withContext mdFile to "text/markdown"
        }

        val zipFile = File(dir, "$safeTitle-markdown-bundle.zip")
        ZipOutputStream(zipFile.outputStream()).use { zos ->
            val md = MarkdownConverter.noteToMarkdown(note, mediaMap, mediaPrefix = "media/")
            zos.putNextEntry(ZipEntry("$safeTitle.md"))
            zos.write(md.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            for (id in usedIds) {
                val m = mediaMap[id] ?: continue
                val f = mediaVault.getMediaFile(m)
                if (!f.exists()) continue
                zos.putNextEntry(ZipEntry("media/${m.fileName}"))
                f.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        zipFile to "application/zip"
    }

    suspend fun exportAllMarkdownVaultBytes(): ByteArray = withContext(Dispatchers.IO) {
        // Privacy rule: NEVER export hidden notes or hidden-only media into plaintext Markdown ZIPs!
        val notes = db.noteDao().getAllOnce().filter { it.deletedAt == null && !it.hidden }
        val folders = db.folderDao().getAllOnce().associateBy { it.id }
        val allMedia = db.mediaDao().getAllOnce()
        val allowedMediaIds = HashSet<String>()
        notes.forEach { n ->
            NoteBlock.listFromJsonString(n.blocksJson).forEach { b ->
                b.mediaId?.let { allowedMediaIds.add(it) }
            }
        }
        val media = allMedia.filter { it.id in allowedMediaIds }
        val mediaMap = media.associateBy { it.id }

        val baos = ByteArrayOutputStream()
        val usedNames = HashSet<String>()
        ZipOutputStream(baos).use { zos ->
            for (n in notes) {
                val folderName = when {
                    n.hidden -> "Hidden_Vault"
                    else -> (folders[n.folderId]?.name ?: "Uncategorized").replace(Regex("""[\\/:*?"<>|]"""), "_")
                }
                val base = n.title.ifBlank { "Untitled" }.replace(Regex("""[\\/:*?"<>|]"""), "_").take(45)
                var path = "$folderName/$base.md"
                var i = 2
                while (!usedNames.add(path)) {
                    path = "$folderName/${base}_${i++}.md"
                }
                val md = MarkdownConverter.noteToMarkdown(n, mediaMap, mediaPrefix = "../media/")
                zos.putNextEntry(ZipEntry(path))
                zos.write(md.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            for (m in media) {
                val f = mediaVault.getMediaFile(m)
                if (!f.exists()) continue
                zos.putNextEntry(ZipEntry("media/${m.fileName}"))
                f.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        baos.toByteArray()
    }

    // ---------- 3. Mi Notes "Share as Long Image" PNG Card Renderer ----------
    suspend fun renderNoteToLongPngCache(note: NoteEntity, isDark: Boolean): File = withContext(Dispatchers.IO) {
        val skin = NoteSkins.byId(note.skinId)
        val bgColor = (if (isDark) skin.darkBg else skin.lightBg).toInt()
        val textColor = (if (isDark) skin.darkText else skin.lightText).toInt()
        val borderColor = (if (isDark) skin.darkBorder else skin.lightBorder).toInt()
        val accentColor = skin.accent.toInt()

        val width = 1000
        val pad = 64
        val contentWidth = width - pad * 2
        val blocks = NoteBlock.listFromJsonString(note.blocksJson)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val ops = mutableListOf<DrawOp>()
        val bitmaps = mutableListOf<Bitmap>()
        var y = 84f

        if (note.title.isNotBlank()) {
            val l = StaticLayout.Builder.obtain(note.title, 0, note.title.length, titlePaint, contentWidth).build()
            ops.add(DrawOp.LayoutOp(l, pad.toFloat(), y))
            y += l.height + 16f
        }

        val dateText = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()).format(Date(note.updatedAt)) + " • NoteX"
        val metaLayout = StaticLayout.Builder.obtain(dateText, 0, dateText.length, metaPaint, contentWidth).build()
        ops.add(DrawOp.LayoutOp(metaLayout, pad.toFloat(), y))
        y += metaLayout.height + 36f

        for (b in blocks) {
            if (b.type == BlockType.DIVIDER) {
                ops.add(DrawOp.DividerOp(y + 12f))
                y += 32f
                continue
            }
            if ((b.type == BlockType.IMAGE || b.type == BlockType.DOODLE) && b.mediaId != null) {
                val f = mediaVault.getMediaFileById(b.mediaId)
                if (f != null) {
                    val bmp = BitmapFactory.decodeFile(f.absolutePath)
                    if (bmp != null) {
                        bitmaps.add(bmp)
                        val scale = minOf(1f, contentWidth.toFloat() / bmp.width.coerceAtLeast(1))
                        val w = bmp.width * scale
                        val h = minOf(720f, bmp.height * scale)
                        ops.add(DrawOp.ImageOp(bmp, RectF(pad.toFloat(), y, pad + w, y + h), y, b.caption))
                        y += h + (if (!b.caption.isNullOrBlank()) 44f else 24f)
                    }
                }
                continue
            }
            val displayText = when (b.type) {
                BlockType.CHECKLIST -> "${if (b.checked) "☑ " else "☐ "}${b.text}"
                BlockType.BULLET -> "• ${b.text}"
                BlockType.AUDIO -> "🎙️ Voice Memo (${b.durationSec}s)${b.transcript?.let { " — $it" }.orEmpty()}"
                else -> b.text
            }
            if (displayText.isBlank()) {
                y += 18f
                continue
            }
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (b.type == BlockType.CHECKLIST && b.checked) 0xFF94A3B8.toInt() else textColor
                textSize = when (b.type) {
                    BlockType.HEADING1 -> 34f
                    BlockType.HEADING2 -> 29f
                    BlockType.HEADING3 -> 25f
                    BlockType.CODE -> 22f
                    else -> 24f
                }
                typeface = when {
                    b.type == BlockType.CODE -> Typeface.MONOSPACE
                    b.bold || b.type == BlockType.HEADING1 || b.type == BlockType.HEADING2 -> Typeface.DEFAULT_BOLD
                    b.italic -> Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                    else -> Typeface.DEFAULT
                }
                isStrikeThruText = b.strike || (b.type == BlockType.CHECKLIST && b.checked)
                isUnderlineText = b.underline
            }
            val isQuote = b.type == BlockType.QUOTE
            val xOff = pad + (if (isQuote) 24 else 0)
            val l = StaticLayout.Builder.obtain(displayText, 0, displayText.length, tp, width - xOff - pad).build()
            ops.add(DrawOp.LayoutOp(l, xOff.toFloat(), y, isQuote))
            y += l.height + 18f
        }

        val totalHeight = maxOf(520, (y + 100f).toInt())
        val outBmp = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)
        canvas.drawColor(bgColor)

        // NoteX Ribbon Top Gradient Bar
        val barPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), 0f,
                intArrayOf(0xFFE68900.toInt(), 0xFFFFAD08.toInt(), 0xFFFFD54F.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), 10f, barPaint)

        val linePaint = Paint().apply {
            color = borderColor
            strokeWidth = 2f
        }
        val quoteBarPaint = Paint().apply { color = accentColor }

        for (op in ops) {
            when (op) {
                is DrawOp.LayoutOp -> {
                    if (op.isQuote) {
                        canvas.drawRect(pad.toFloat(), op.y, pad + 6f, op.y + op.layout.height, quoteBarPaint)
                    }
                    canvas.save()
                    canvas.translate(op.x, op.y)
                    op.layout.draw(canvas)
                    canvas.restore()
                }
                is DrawOp.DividerOp -> {
                    canvas.drawLine(pad.toFloat(), op.y, (width - pad).toFloat(), op.y, linePaint)
                }
                is DrawOp.ImageOp -> {
                    canvas.drawBitmap(op.bmp, null, op.rect, null)
                    if (!op.caption.isNullOrBlank()) {
                        canvas.drawText(op.caption, pad.toFloat(), op.rect.bottom + 26f, metaPaint)
                    }
                }
            }
        }

        canvas.drawLine(pad.toFloat(), totalHeight - 72f, (width - pad).toFloat(), totalHeight - 72f, linePaint)
        canvas.drawText("Created with NoteX", pad.toFloat(), totalHeight - 32f, metaPaint)

        bitmaps.forEach { it.recycle() }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "NoteX-Card-${System.currentTimeMillis()}.png")
        file.outputStream().use { outBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        outBmp.recycle()
        file
    }

    // ---------- 4. SAF Folder / Syncthing Sync (0 INR, Unlimited Local/P2P Storage) ----------
    suspend fun syncToSafFolder(treeUriString: String): String = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(treeUriString)
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("Cannot access selected sync folder.")

        val (backupBytes, manifest) = createBackupBytes(passphrase = null)
        val backupName = "NoteX-Latest.notex.zip"
        root.findFile(backupName)?.delete()
        val backupDoc = root.createFile("application/zip", backupName)
            ?: throw IllegalStateException("Failed to create $backupName in sync folder.")
        context.contentResolver.openOutputStream(backupDoc.uri)?.use { it.write(backupBytes) }

        // Also mirror readable Markdown notes & deduplicated media/ folder for Syncthing
        val notesDir = root.findFile("notes") ?: root.createDirectory("notes")
        val mediaDir = root.findFile("media") ?: root.createDirectory("media")
        val media = db.mediaDao().getAllOnce()
        val mediaMap = media.associateBy { it.id }

        if (mediaDir != null) {
            val existingMedia = mediaDir.listFiles().associateBy { it.name }
            for (m in media) {
                if (!existingMedia.containsKey(m.fileName)) {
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
            val notes = db.noteDao().getAllOnce().filter { it.deletedAt == null && !it.hidden }
            for (n in notes) {
                val safe = "${n.title.ifBlank { "Untitled" }.replace(Regex("""[\\/:*?"<>|]"""), "_").take(40)}_${n.id.takeLast(6)}.md"
                notesDir.findFile(safe)?.delete()
                notesDir.createFile("text/markdown", safe)?.let { doc ->
                    val md = MarkdownConverter.noteToMarkdown(n, mediaMap, mediaPrefix = "../media/")
                    context.contentResolver.openOutputStream(doc.uri)?.use { it.write(md.toByteArray()) }
                }
            }
        }

        "Synced ${manifest.noteCount} notes & ${manifest.mediaCount} media files to ${root.name ?: "folder"}"
    }

    // ---------- 5. GitHub Private Repo Sync (0 INR Free Unlimited Private Repos) ----------
    suspend fun pushBackupToGithub(
        token: String,
        repo: String,
        branch: String,
        passphrase: String? = null
    ): String = withContext(Dispatchers.IO) {
        val cleanRepo = repo.trim()
        val cleanToken = token.trim()
        val (bytes, manifest) = createBackupBytes(passphrase)
        val path = if (manifest.encrypted) "backups/NoteX-Latest.notex" else "backups/NoteX-Latest.notex.zip"
        val apiUrl = "https://api.github.com/repos/$cleanRepo/contents/$path"

        var existingSha: String? = null
        (URL("$apiUrl?ref=$branch").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $cleanToken")
            setRequestProperty("Accept", "application/vnd.github+json")
            if (responseCode == 200) {
                val body = inputStream.bufferedReader().readText()
                existingSha = JSONObject(body).optString("sha", "").takeIf { it.isNotEmpty() }
            }
            disconnect()
        }

        val payload = JSONObject().apply {
            put("message", "NoteX sync (${manifest.noteCount} notes, ${manifest.mediaCount} media)")
            put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
            put("branch", branch.ifBlank { "main" })
            if (existingSha != null) put("sha", existingSha)
        }

        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            doOutput = true
            setRequestProperty("Authorization", "Bearer $cleanToken")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Content-Type", "application/json")
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val resp = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText().orEmpty()
        conn.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("GitHub sync failed ($code): ${resp.take(160)}")
        }
        "Pushed ${manifest.noteCount} notes & ${manifest.mediaCount} media to GitHub ($cleanRepo)"
    }

    suspend fun pullBackupFromGithub(
        token: String,
        repo: String,
        branch: String,
        replaceAll: Boolean,
        passphrase: String? = null
    ): RestoreSummary = withContext(Dispatchers.IO) {
        val cleanRepo = repo.trim()
        val cleanToken = token.trim()
        val candidates = listOf("backups/NoteX-Latest.notex.zip", "backups/NoteX-Latest.notex")
        var rawBytes: ByteArray? = null
        for (path in candidates) {
            val conn = (URL("https://api.github.com/repos/$cleanRepo/contents/$path?ref=$branch").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $cleanToken")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            if (conn.responseCode == 200) {
                val json = JSONObject(conn.inputStream.bufferedReader().readText())
                val b64 = json.optString("content", "")
                if (b64.isNotEmpty()) {
                    rawBytes = Base64.decode(b64, Base64.DEFAULT)
                } else {
                    val dlUrl = json.optString("download_url", "")
                    if (dlUrl.isNotEmpty()) {
                        rawBytes = URL(dlUrl).openStream().use { it.readBytes() }
                    }
                }
                conn.disconnect()
                break
            }
            conn.disconnect()
        }
        val bytes = rawBytes ?: throw IllegalStateException("No NoteX backup found on $cleanRepo.")
        restoreBackupBytes(bytes, replaceAll, passphrase)
    }

    // ---------- AES-256-GCM Helpers ----------
    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 100_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private fun encryptAesGcm(plain: ByteArray, passphrase: String): ByteArray {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val enc = cipher.doFinal(plain)
        return magic + salt + iv + enc
    }

    private fun decryptAesGcm(encrypted: ByteArray, passphrase: String): ByteArray {
        require(isEncrypted(encrypted)) { "Not a valid encrypted NoteX archive." }
        val salt = encrypted.sliceArray(4 until 20)
        val iv = encrypted.sliceArray(20 until 32)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        // Decrypt in-place from offset 32 to avoid allocating an extra 100+ MB sliceArray copy
        return cipher.doFinal(encrypted, 32, encrypted.size - 32)
    }
}
