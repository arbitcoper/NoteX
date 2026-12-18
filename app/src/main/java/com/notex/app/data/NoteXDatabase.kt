package com.notex.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.notex.app.model.BlockType
import com.notex.app.model.MindMapData
import com.notex.app.model.MindMapNode
import com.notex.app.model.NoteBlock
import com.notex.app.model.NoteKind
import com.notex.app.model.SubTask
import com.notex.app.model.newId
import com.notex.app.utils.MarkdownConverter

@Database(
    entities = [
        NoteEntity::class,
        FolderEntity::class,
        TaskEntity::class,
        MediaEntity::class,
        NoteSnapshotEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NoteXDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun folderDao(): FolderDao
    abstract fun taskDao(): TaskDao
    abstract fun mediaDao(): MediaDao
    abstract fun snapshotDao(): SnapshotDao

    companion object {
        @Volatile
        private var INSTANCE: NoteXDatabase? = null

        fun getInstance(context: Context): NoteXDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NoteXDatabase::class.java,
                    "notex_vault.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

suspend fun seedDatabaseIfNeeded(context: Context, db: NoteXDatabase) {
    val prefs = context.getSharedPreferences("notex_settings", Context.MODE_PRIVATE)
    if (prefs.getBoolean("seeded_v1", false)) return
    if (db.noteDao().countAll() > 0) {
        prefs.edit().putBoolean("seeded_v1", true).apply()
        return
    }

    val now = System.currentTimeMillis()
    val folders = listOf(
        FolderEntity("folder_personal", "Personal", "#0560F7", 1, now),
        FolderEntity("folder_ideas", "Ideas & Mind Maps", "#00B4D8", 2, now),
        FolderEntity("folder_work", "Work & Study", "#8B5CF6", 3, now)
    )
    db.folderDao().upsertAll(folders)

    val welcomeBlocks = listOf(
        NoteBlock(
            type = BlockType.PARAGRAPH,
            text = "Built to preserve everything you love about Xiaomi / Mi Notes across any Android phone — with ₹0 lifetime cost."
        ),
        NoteBlock(type = BlockType.HEADING2, text = "Core Features Ready Out of the Box"),
        NoteBlock(
            type = BlockType.CHECKLIST,
            checked = true,
            text = "Rich formatting: Bold, Italic, Underline, Colors, Highlights & Alignment"
        ),
        NoteBlock(
            type = BlockType.CHECKLIST,
            checked = true,
            text = "Animated GIFs & photos stored losslessly in your SHA-256 deduplicated vault"
        ),
        NoteBlock(
            type = BlockType.CHECKLIST,
            checked = false,
            text = "Record Voice Memos, sketch Doodles (Brush, Eraser, Lasso), or draw Mind Maps"
        ),
        NoteBlock(
            type = BlockType.CHECKLIST,
            checked = false,
            text = "Pull down past the top of the Notes list to unlock your Hidden Private Vault"
        ),
        NoteBlock(
            type = BlockType.QUOTE,
            text = "Tip: Open Settings → Backup & Sync anytime to export a single .notex.zip (with all GIFs, audio & notes) or sync for ₹0 via Syncthing, Google Drive, or GitHub.",
            sourceTitle = "NoteX Vault Engine"
        )
    )

    val welcomeNote = NoteEntity(
        id = newId("note"),
        kind = NoteKind.NOTE.name,
        title = "Welcome to NoteX — Mi Notes, Everywhere",
        blocksJson = NoteBlock.listToJsonString(welcomeBlocks),
        folderId = "folder_personal",
        skinId = "sky-ribbon",
        tagsCsv = "welcome,guide",
        pinned = true,
        favorite = true,
        createdAt = now - 300_000,
        updatedAt = now - 100_000,
        plainTextPreview = MarkdownConverter.extractPreview(welcomeBlocks, null)
    )

    val rootId = newId("mm")
    val b1 = newId("mm")
    val b2 = newId("mm")
    val b3 = newId("mm")
    val b1a = newId("mm")
    val b2a = newId("mm")
    val mm = MindMapData(
        rootId = rootId,
        layout = "tree-both",
        nodes = mapOf(
            rootId to MindMapNode(rootId, "NoteX ₹0 Architecture", null, "#04143B"),
            b1 to MindMapNode(b1, "On-Device Vault", rootId, "#0560F7", side = "right"),
            b1a to MindMapNode(b1a, "Deduplicated GIFs, Audio & Doodles", b1, "#00B4D8"),
            b2 to MindMapNode(b2, "Zero-Cost Sync", rootId, "#10B981", side = "left"),
            b2a to MindMapNode(b2a, "Syncthing / Drive / GitHub Private Repo", b2, "#059669"),
            b3 to MindMapNode(b3, "Markdown & .notex.zip", rootId, "#8B5CF6", side = "right")
        )
    )

    val mindMapNote = NoteEntity(
        id = newId("note"),
        kind = NoteKind.MIND_MAP.name,
        title = "Zero-Budget Storage & Backup Map",
        blocksJson = "[]",
        mindMapJson = mm.toJsonString(),
        folderId = "folder_ideas",
        skinId = "default",
        tagsCsv = "mindmap,storage",
        createdAt = now - 200_000,
        updatedAt = now - 150_000,
        plainTextPreview = MarkdownConverter.extractPreview(emptyList(), mm)
    )

    db.noteDao().upsertAll(listOf(welcomeNote, mindMapNote))

    val tasks = listOf(
        TaskEntity(
            id = newId("task"),
            title = "Export a full .notex.zip backup in Settings → Backup & Sync",
            dueAt = now + 86_400_000L,
            priority = "HIGH",
            folderId = "folder_personal",
            subtasksJson = SubTask.listToJson(
                listOf(SubTask(text = "Bundles all notes, GIFs, images, voice memos & tasks"))
            ),
            createdAt = now - 100_000,
            updatedAt = now - 100_000
        ),
        TaskEntity(
            id = newId("task"),
            title = "Tap the checkbox to test Mi Notes completion drop animation",
            priority = "NORMAL",
            folderId = "uncategorized",
            createdAt = now - 90_000,
            updatedAt = now - 90_000
        )
    )
    db.taskDao().upsertAll(tasks)

    prefs.edit().putBoolean("seeded_v1", true).apply()
}
