package com.notex.app.model

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(12)}"

enum class NoteKind { NOTE, MIND_MAP }

enum class BlockType {
    PARAGRAPH,
    HEADING1,
    HEADING2,
    HEADING3,
    CHECKLIST,
    BULLET,
    NUMBERED,
    QUOTE,
    CODE,
    DIVIDER,
    IMAGE,
    AUDIO,
    DOODLE
}

enum class TextAlignMode { LEFT, CENTER, RIGHT }

data class NoteBlock(
    val id: String = newId("blk"),
    val type: BlockType = BlockType.PARAGRAPH,
    val text: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val textColorHex: String? = null,
    val highlightHex: String? = null,
    val align: TextAlignMode = TextAlignMode.LEFT,
    val indent: Int = 0,
    val checked: Boolean = false,
    val mediaId: String? = null,
    val mediaName: String? = null,
    val mediaMime: String? = null,
    val caption: String? = null,
    val ocrText: String? = null,
    val durationSec: Int = 0,
    val transcript: String? = null,
    val strokesJson: String? = null,
    val sourceTitle: String? = null,
    val sourceUrl: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.name)
        put("text", text)
        put("bold", bold)
        put("italic", italic)
        put("underline", underline)
        put("strike", strike)
        if (textColorHex != null) put("textColorHex", textColorHex)
        if (highlightHex != null) put("highlightHex", highlightHex)
        put("align", align.name)
        put("indent", indent)
        put("checked", checked)
        if (mediaId != null) put("mediaId", mediaId)
        if (mediaName != null) put("mediaName", mediaName)
        if (mediaMime != null) put("mediaMime", mediaMime)
        if (caption != null) put("caption", caption)
        if (ocrText != null) put("ocrText", ocrText)
        put("durationSec", durationSec)
        if (transcript != null) put("transcript", transcript)
        if (strokesJson != null) put("strokesJson", strokesJson)
        if (sourceTitle != null) put("sourceTitle", sourceTitle)
        if (sourceUrl != null) put("sourceUrl", sourceUrl)
    }

    companion object {
        fun fromJson(obj: JSONObject): NoteBlock = NoteBlock(
            id = obj.optString("id", newId("blk")),
            type = runCatching { BlockType.valueOf(obj.optString("type", "PARAGRAPH")) }.getOrDefault(BlockType.PARAGRAPH),
            text = obj.optString("text", ""),
            bold = obj.optBoolean("bold", false),
            italic = obj.optBoolean("italic", false),
            underline = obj.optBoolean("underline", false),
            strike = obj.optBoolean("strike", false),
            textColorHex = obj.optString("textColorHex", "").takeIf { it.isNotEmpty() },
            highlightHex = obj.optString("highlightHex", "").takeIf { it.isNotEmpty() },
            align = runCatching { TextAlignMode.valueOf(obj.optString("align", "LEFT")) }.getOrDefault(TextAlignMode.LEFT),
            indent = obj.optInt("indent", 0).coerceIn(0, 3),
            checked = obj.optBoolean("checked", false),
            mediaId = obj.optString("mediaId", "").takeIf { it.isNotEmpty() },
            mediaName = obj.optString("mediaName", "").takeIf { it.isNotEmpty() },
            mediaMime = obj.optString("mediaMime", "").takeIf { it.isNotEmpty() },
            caption = obj.optString("caption", "").takeIf { it.isNotEmpty() },
            ocrText = obj.optString("ocrText", "").takeIf { it.isNotEmpty() },
            durationSec = obj.optInt("durationSec", 0),
            transcript = obj.optString("transcript", "").takeIf { it.isNotEmpty() },
            strokesJson = obj.optString("strokesJson", "").takeIf { it.isNotEmpty() },
            sourceTitle = obj.optString("sourceTitle", "").takeIf { it.isNotEmpty() },
            sourceUrl = obj.optString("sourceUrl", "").takeIf { it.isNotEmpty() }
        )

        fun listToJsonString(blocks: List<NoteBlock>): String {
            val arr = JSONArray()
            blocks.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(json: String?): List<NoteBlock> {
            if (json.isNullOrBlank()) return listOf(NoteBlock())
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
            }.getOrDefault(listOf(NoteBlock()))
        }
    }
}

data class MindMapNode(
    val id: String = newId("mm"),
    val text: String = "Topic",
    val parentId: String? = null,
    val colorHex: String = "#0560F7",
    val collapsed: Boolean = false,
    val note: String = "",
    val side: String = "right"
)

data class MindMapData(
    val rootId: String,
    val layout: String = "tree-both",
    val nodes: Map<String, MindMapNode>
) {
    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("rootId", rootId)
        obj.put("layout", layout)
        val nodesArr = JSONArray()
        nodes.values.forEach { n ->
            nodesArr.put(JSONObject().apply {
                put("id", n.id)
                put("text", n.text)
                if (n.parentId != null) put("parentId", n.parentId)
                put("colorHex", n.colorHex)
                put("collapsed", n.collapsed)
                put("note", n.note)
                put("side", n.side)
            })
        }
        obj.put("nodes", nodesArr)
        return obj.toString()
    }

    companion object {
        fun createEmpty(title: String = "Central Topic"): MindMapData {
            val rId = newId("mm")
            val c1 = newId("mm")
            val c2 = newId("mm")
            return MindMapData(
                rootId = rId,
                layout = "tree-both",
                nodes = mapOf(
                    rId to MindMapNode(id = rId, text = title.ifBlank { "Central Topic" }, parentId = null, colorHex = "#04143B"),
                    c1 to MindMapNode(id = c1, text = "Branch 1", parentId = rId, colorHex = "#0560F7", side = "right"),
                    c2 to MindMapNode(id = c2, text = "Branch 2", parentId = rId, colorHex = "#00B4D8", side = "left")
                )
            )
        }

        fun fromJsonString(json: String?): MindMapData? {
            if (json.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(json)
                val rootId = obj.getString("rootId")
                val layout = obj.optString("layout", "tree-both")
                val arr = obj.getJSONArray("nodes")
                val map = LinkedHashMap<String, MindMapNode>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val node = MindMapNode(
                        id = o.getString("id"),
                        text = o.optString("text", ""),
                        parentId = o.optString("parentId", "").takeIf { it.isNotEmpty() },
                        colorHex = o.optString("colorHex", "#0560F7"),
                        collapsed = o.optBoolean("collapsed", false),
                        note = o.optString("note", ""),
                        side = o.optString("side", "right")
                    )
                    map[node.id] = node
                }
                MindMapData(rootId = rootId, layout = layout, nodes = map)
            }.getOrNull()
        }
    }
}

data class DoodlePoint(val x: Float, val y: Float)

data class DoodleStroke(
    val id: String = newId("stk"),
    val points: List<DoodlePoint>,
    val colorHex: String,
    val strokeWidth: Float,
    val alpha: Float = 1f,
    val isEraser: Boolean = false
) {
    companion object {
        fun listToJsonString(strokes: List<DoodleStroke>): String {
            val arr = JSONArray()
            strokes.forEach { s ->
                val pts = JSONArray()
                s.points.forEach { p ->
                    pts.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble()))
                }
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("colorHex", s.colorHex)
                    put("strokeWidth", s.strokeWidth.toDouble())
                    put("alpha", s.alpha.toDouble())
                    put("isEraser", s.isEraser)
                    put("points", pts)
                })
            }
            return arr.toString()
        }

        fun listFromJsonString(json: String?): List<DoodleStroke> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val ptsArr = o.getJSONArray("points")
                    val pts = (0 until ptsArr.length()).map { j ->
                        val pair = ptsArr.getJSONArray(j)
                        DoodlePoint(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat())
                    }
                    DoodleStroke(
                        id = o.optString("id", newId("stk")),
                        points = pts,
                        colorHex = o.optString("colorHex", "#04143B"),
                        strokeWidth = o.optDouble("strokeWidth", 6.0).toFloat(),
                        alpha = o.optDouble("alpha", 1.0).toFloat(),
                        isEraser = o.optBoolean("isEraser", false)
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}

enum class TaskRepeat { NONE, DAILY, WEEKLY, MONTHLY }
enum class TaskPriority { NORMAL, HIGH }

data class SubTask(
    val id: String = newId("sub"),
    val text: String,
    val done: Boolean = false
) {
    companion object {
        fun listToJson(list: List<SubTask>): String {
            val arr = JSONArray()
            list.forEach { s ->
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("text", s.text)
                    put("done", s.done)
                })
            }
            return arr.toString()
        }

        fun listFromJson(json: String?): List<SubTask> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    SubTask(
                        id = o.optString("id", newId("sub")),
                        text = o.optString("text", ""),
                        done = o.optBoolean("done", false)
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}

enum class SkinPattern { NONE, LINED, DOTS }

data class NoteSkin(
    val id: String,
    val name: String,
    val lightBg: Long,
    val lightCardBg: Long,
    val lightText: Long,
    val lightBorder: Long,
    val darkBg: Long,
    val darkCardBg: Long,
    val darkText: Long,
    val darkBorder: Long,
    val accent: Long,
    val pattern: SkinPattern = SkinPattern.NONE
)

object NoteSkins {
    val all = listOf(
        NoteSkin("default", "Classic", 0xFFFFFFFF, 0xFFFFFFFF, 0xFF1A1A1A, 0xFFEBE8DF, 0xFF121212, 0xFF1C1C1C, 0xFFF5F5F4, 0xFF2E2C26, 0xFFFFAD08),
        NoteSkin("warm-cream", "Mi Yellow", 0xFFFFF9E6, 0xFFFFF6D6, 0xFF2C220B, 0xFFF3DF9E, 0xFF251F10, 0xFF2E2614, 0xFFFFF3CC, 0xFF473A1A, 0xFFFFAD08),
        NoteSkin("sky-ribbon", "Sky Blue", 0xFFEAF4FF, 0xFFE4F0FF, 0xFF04143B, 0xFFC7DFFE, 0xFF0B1D42, 0xFF102652, 0xFFEAF4FF, 0xFF1E3C78, 0xFF0560F7),
        NoteSkin("mint-leaf", "Mint", 0xFFECFBF3, 0xFFE6F8EE, 0xFF0F291E, 0xFFC4EED7, 0xFF11271F, 0xFF163228, 0xFFDDF7EA, 0xFF234D3E, 0xFF059669),
        NoteSkin("blush-rose", "Blush", 0xFFFFF0F3, 0xFFFFEBF0, 0xFF31141C, 0xFFFAD0DA, 0xFF2B161E, 0xFF351B25, 0xFFFDE6EC, 0xFF4E2A37, 0xFFE11D48),
        NoteSkin("lavender-mist", "Lavender", 0xFFF4F0FF, 0xFFEFE9FF, 0xFF1F1638, 0xFFDDD0FE, 0xFF1D1733, 0xFF251E40, 0xFFEDE8FF, 0xFF392E61, 0xFF7C3AED),
        NoteSkin("lined-notebook", "Ruled", 0xFFFFFDF7, 0xFFFFFCF3, 0xFF1E293B, 0xFFE6DEC8, 0xFF181611, 0xFF201D16, 0xFFE2E8F0, 0xFF383225, 0xFFFFAD08, SkinPattern.LINED),
        NoteSkin("grid-dot", "Dot Grid", 0xFFFAF9F5, 0xFFF6F4EE, 0xFF1A1A1A, 0xFFE2DFD5, 0xFF141310, 0xFF1C1A15, 0xFFE2E8F0, 0xFF302D24, 0xFFFFAD08, SkinPattern.DOTS),
        NoteSkin("ribbon-navy", "Obsidian Gold", 0xFF17130B, 0xFF211C11, 0xFFFFF9E6, 0xFF473A1D, 0xFF17130B, 0xFF211C11, 0xFFFFF9E6, 0xFF473A1D, 0xFFFFAD08)
    )

    fun byId(id: String?): NoteSkin = all.firstOrNull { it.id == id } ?: all.first()
}

fun parseHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return runCatching {
        val clean = hex.removePrefix("#")
        val value = when (clean.length) {
            6 -> 0xFF000000L or clean.toLong(16)
            8 -> clean.toLong(16)
            else -> return null
        }
        Color(value)
    }.getOrNull()
}

enum class MainTab { NOTES, TASKS }
enum class ViewMode { GRID, LIST }
enum class SortMode { UPDATED_DESC, CREATED_DESC, TITLE_ASC }
enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class VaultLockType { NONE, PIN, PATTERN }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val viewMode: ViewMode = ViewMode.GRID,
    val sortMode: SortMode = SortMode.UPDATED_DESC,
    val autoSortChecked: Boolean = true,
    val quickNoteHandleEnabled: Boolean = true,
    val compressNonGifImages: Boolean = false,
    val vaultLockType: VaultLockType = VaultLockType.NONE,
    val vaultPinHash: String? = null,
    val vaultPinSalt: String? = null,
    val vaultRecoveryQuestion: String? = null,
    val vaultRecoveryHash: String? = null,
    val vaultRecoverySalt: String? = null,
    val biometricEnabled: Boolean = true,
    val defaultSkinId: String = "default",
    val safSyncFolderUri: String? = null,
    val githubToken: String = "",
    val githubRepo: String = "",
    val githubBranch: String = "main",
    val autoSyncOnEdit: Boolean = true,
    val autoSyncEvery6Hours: Boolean = true,
    val lastSyncAt: Long = 0L
)

data class StorageStats(
    val noteCount: Int = 0,
    val hiddenNoteCount: Int = 0,
    val trashCount: Int = 0,
    val taskCount: Int = 0,
    val mediaCount: Int = 0,
    val gifCount: Int = 0,
    val imageCount: Int = 0,
    val audioCount: Int = 0,
    val doodleCount: Int = 0,
    val totalMediaBytes: Long = 0L,
    val deviceFreeBytes: Long = 0L,
    val deviceTotalBytes: Long = 0L
)
