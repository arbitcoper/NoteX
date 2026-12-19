package com.notex.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notes",
    indices = [Index("updatedAt"), Index("folderId"), Index("deletedAt")]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val kind: String = "NOTE", // NOTE or MIND_MAP
    val title: String = "",
    val blocksJson: String = "[]",
    val mindMapJson: String? = null,
    val folderId: String = "uncategorized",
    val skinId: String = "default",
    val tagsCsv: String = "",
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    val hidden: Boolean = false,
    val deletedAt: Long? = null,
    val reminderAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val plainTextPreview: String = "",
    val mediaIdsCsv: String = "",
    // Precomputed summary fields so NotesHomeScreen never parses blocksJson on scroll/filter
    val hasAudio: Boolean = false,
    val hasDoodle: Boolean = false,
    val checklistTotal: Int = 0,
    val checklistDone: Int = 0,
    val firstMediaId: String? = null,
    val firstMediaMime: String? = null
)

/**
 * Lightweight projection for Home / Hidden Vault / Trash lists.
 * Never loads blocksJson or mindMapJson into memory, keeping scroll & navigation
 * fast even with thousands of notes.
 */
data class NoteSummary(
    val id: String,
    val kind: String,
    val title: String,
    val folderId: String,
    val skinId: String,
    val tagsCsv: String,
    val pinned: Boolean,
    val favorite: Boolean,
    val hidden: Boolean,
    val deletedAt: Long?,
    val reminderAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val plainTextPreview: String,
    val hasAudio: Boolean,
    val hasDoodle: Boolean,
    val checklistTotal: Int,
    val checklistDone: Int,
    val firstMediaId: String?,
    val firstMediaMime: String?
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String = "#0560F7",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tasks",
    indices = [Index("done"), Index("updatedAt")]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String = "",
    val done: Boolean = false,
    val completedAt: Long? = null,
    val dueAt: Long? = null,
    val reminderAt: Long? = null,
    val repeatType: String = "NONE",
    val priority: String = "NORMAL",
    val folderId: String = "uncategorized",
    val subtasksJson: String = "[]",
    val audioMediaId: String? = null,
    val audioDurationSec: Int = 0,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "media")
data class MediaEntity(
    @PrimaryKey val id: String, // SHA-256 hex content address
    val fileName: String,
    val originalName: String,
    val mimeType: String,
    val ext: String,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationSec: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "snapshots",
    indices = [Index("noteId")]
)
data class NoteSnapshotEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val title: String,
    val blocksJson: String,
    val mindMapJson: String?,
    val savedAt: Long = System.currentTimeMillis()
)
