package com.notex.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.notex.app.model.BlockType
import com.notex.app.model.NoteBlock
import com.notex.app.model.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

class MediaVaultManager(
    private val context: Context,
    private val db: NoteXDatabase
) {
    val mediaDir: File by lazy {
        File(context.filesDir, "notex_media").apply { mkdirs() }
    }

    fun getMediaFile(entity: MediaEntity): File = File(mediaDir, entity.fileName)

    suspend fun getMediaFileById(mediaId: String): File? = withContext(Dispatchers.IO) {
        val entity = db.mediaDao().getById(mediaId) ?: return@withContext null
        val file = getMediaFile(entity)
        if (file.exists()) file else null
    }

    suspend fun storeBytes(
        rawBytes: ByteArray,
        mimeType: String,
        originalName: String,
        durationSec: Int = 0,
        compressNonGifImages: Boolean = false
    ): MediaEntity = withContext(Dispatchers.IO) {
        var finalBytes = rawBytes
        var finalMime = mimeType.ifBlank { "application/octet-stream" }
        var width = 0
        var height = 0

        // NEVER re-encode GIFs or SVGs — keeps animated GIFs 100% lossless and moving!
        if (finalMime.startsWith("image/") && finalMime != "image/gif" && finalMime != "image/svg+xml") {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            width = opts.outWidth
            height = opts.outHeight

            if (compressNonGifImages && rawBytes.size > 450 * 1024) {
                runCatching {
                    val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    if (bmp != null) {
                        val maxDim = 2048f
                        val scale = minOf(1f, maxDim / maxOf(bmp.width, bmp.height).coerceAtLeast(1))
                        val scaled = if (scale < 1f) {
                            Bitmap.createScaledBitmap(
                                bmp,
                                (bmp.width * scale).toInt().coerceAtLeast(1),
                                (bmp.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else bmp
                        val baos = ByteArrayOutputStream()
                        @Suppress("DEPRECATION")
                        scaled.compress(Bitmap.CompressFormat.WEBP, 86, baos)
                        val compressed = baos.toByteArray()
                        if (compressed.size < rawBytes.size) {
                            finalBytes = compressed
                            finalMime = "image/webp"
                            width = scaled.width
                            height = scaled.height
                        }
                        if (scaled !== bmp) scaled.recycle()
                        bmp.recycle()
                    }
                }
            }
        } else if (finalMime == "image/gif") {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            width = opts.outWidth
            height = opts.outHeight
        }

        val sha256 = sha256Hex(finalBytes)
        val existing = db.mediaDao().getById(sha256)
        if (existing != null && getMediaFile(existing).exists()) {
            return@withContext existing
        }

        val ext = guessExtension(finalMime, originalName)
        val fileName = "$sha256.$ext"
        val target = File(mediaDir, fileName)
        target.writeBytes(finalBytes)

        val entity = MediaEntity(
            id = sha256,
            fileName = fileName,
            originalName = originalName.ifBlank { fileName },
            mimeType = finalMime,
            ext = ext,
            sizeBytes = finalBytes.size.toLong(),
            width = width,
            height = height,
            durationSec = durationSec
        )
        db.mediaDao().insertIgnore(entity)
        entity
    }

    suspend fun importFromUri(
        uri: Uri,
        compressNonGifImages: Boolean = false
    ): MediaEntity = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val name = queryFileName(uri) ?: "attachment"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Cannot read selected file.")
        storeBytes(
            rawBytes = bytes,
            mimeType = mime,
            originalName = name,
            compressNonGifImages = compressNonGifImages
        )
    }

    suspend fun storeTempAudioFile(tempFile: File, durationSec: Int): MediaEntity = withContext(Dispatchers.IO) {
        val bytes = tempFile.readBytes()
        storeBytes(
            rawBytes = bytes,
            mimeType = "audio/mp4",
            originalName = "VoiceNote_${System.currentTimeMillis()}.m4a",
            durationSec = durationSec,
            compressNonGifImages = false
        )
    }

    suspend fun restoreMediaEntry(entity: MediaEntity, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val target = File(mediaDir, entity.fileName)
        if (!target.exists()) {
            target.writeBytes(bytes)
        }
        db.mediaDao().insertIgnore(entity)
    }

    suspend fun garbageCollectUnusedMedia(): Pair<Int, Long> = withContext(Dispatchers.IO) {
        val notes = db.noteDao().getAllOnce()
        val tasks = db.taskDao().getAllOnce()
        val allMedia = db.mediaDao().getAllOnce()

        val usedIds = HashSet<String>()
        notes.forEach { note ->
            NoteBlock.listFromJsonString(note.blocksJson).forEach { blk ->
                blk.mediaId?.let { usedIds.add(it) }
            }
        }
        tasks.forEach { t ->
            t.audioMediaId?.let { usedIds.add(it) }
        }

        var removed = 0
        var freed = 0L
        allMedia.forEach { m ->
            if (!usedIds.contains(m.id)) {
                val f = getMediaFile(m)
                if (f.exists()) f.delete()
                db.mediaDao().deleteById(m.id)
                removed++
                freed += m.sizeBytes
            }
        }
        removed to freed
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val notes = db.noteDao().getAllOnce()
        val tasks = db.taskDao().getAllOnce()
        val media = db.mediaDao().getAllOnce()

        val doodleIds = HashSet<String>()
        notes.forEach { n ->
            NoteBlock.listFromJsonString(n.blocksJson).forEach { b ->
                if (b.type == BlockType.DOODLE && b.mediaId != null) doodleIds.add(b.mediaId)
            }
        }

        var gifs = 0
        var images = 0
        var audio = 0
        var doodles = 0
        var totalBytes = 0L

        media.forEach { m ->
            totalBytes += m.sizeBytes
            when {
                doodleIds.contains(m.id) -> doodles++
                m.mimeType == "image/gif" -> gifs++
                m.mimeType.startsWith("image/") -> images++
                m.mimeType.startsWith("audio/") -> audio++
            }
        }

        val statFs = StatFs(context.filesDir.absolutePath)
        StorageStats(
            noteCount = notes.count { it.deletedAt == null && !it.hidden },
            hiddenNoteCount = notes.count { it.deletedAt == null && it.hidden },
            trashCount = notes.count { it.deletedAt != null },
            taskCount = tasks.count { it.deletedAt == null },
            mediaCount = media.size,
            gifCount = gifs,
            imageCount = images,
            audioCount = audio,
            doodleCount = doodles,
            totalMediaBytes = totalBytes,
            deviceFreeBytes = statFs.availableBytes,
            deviceTotalBytes = statFs.totalBytes
        )
    }

    private fun queryFileName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx)
            }
        }
        return uri.lastPathSegment
    }

    private fun guessExtension(mime: String, name: String): String {
        val fromMime = when (mime.lowercase()) {
            "image/gif" -> "gif"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/jpeg", "image/jpg" -> "jpg"
            "audio/mp4", "audio/m4a" -> "m4a"
            "audio/mpeg" -> "mp3"
            "audio/ogg" -> "ogg"
            "audio/wav" -> "wav"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        }
        if (!fromMime.isNullOrBlank()) return fromMime
        val fromName = name.substringAfterLast('.', "").lowercase()
        return if (fromName.length in 1..5) fromName else "bin"
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
