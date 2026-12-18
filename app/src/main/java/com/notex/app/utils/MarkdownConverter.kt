package com.notex.app.utils

import com.notex.app.data.MediaEntity
import com.notex.app.data.NoteEntity
import com.notex.app.model.BlockType
import com.notex.app.model.MindMapData
import com.notex.app.model.MindMapNode
import com.notex.app.model.NoteBlock
import com.notex.app.model.NoteKind
import com.notex.app.model.newId
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MarkdownConverter {

    fun extractPreview(blocks: List<NoteBlock>, mindMap: MindMapData?): String {
        val parts = mutableListOf<String>()
        if (mindMap != null) {
            mindMap.nodes.values.forEach { if (it.text.isNotBlank()) parts.add(it.text.trim()) }
        }
        for (b in blocks) {
            when (b.type) {
                BlockType.CHECKLIST -> if (b.text.isNotBlank()) parts.add("${if (b.checked) "☑" else "☐"} ${b.text.trim()}")
                BlockType.IMAGE -> parts.add(b.caption?.takeIf { it.isNotBlank() } ?: "[Image/GIF]")
                BlockType.DOODLE -> parts.add("[Doodle]")
                BlockType.AUDIO -> parts.add("[Voice ${b.durationSec}s]")
                BlockType.DIVIDER -> Unit
                else -> if (b.text.isNotBlank()) parts.add(b.text.trim())
            }
        }
        return parts.joinToString(" • ").take(260)
    }

    fun extractTags(title: String, blocks: List<NoteBlock>, mindMap: MindMapData?): String {
        val regex = Regex("""(?:^|\s)#([a-zA-Z0-9_-]{2,30})""")
        val tags = LinkedHashSet<String>()
        fun scan(s: String) {
            regex.findAll(s).forEach { tags.add(it.groupValues[1]) }
        }
        scan(title)
        blocks.forEach { scan(it.text) }
        mindMap?.nodes?.values?.forEach { scan(it.text) }
        return tags.joinToString(",")
    }

    fun extractMediaIds(blocks: List<NoteBlock>): String {
        return blocks.mapNotNull { it.mediaId }.distinct().joinToString(",")
    }

    fun mindMapToMarkdown(mindMap: MindMapData): String {
        val children = mindMap.nodes.values.filter { it.parentId != null }.groupBy { it.parentId!! }
        val sb = StringBuilder()
        fun walk(nodeId: String, depth: Int) {
            val node = mindMap.nodes[nodeId] ?: return
            if (depth == 0) {
                sb.appendLine("# ${node.text}")
            } else {
                sb.appendLine("${"  ".repeat(depth - 1)}- ${node.text}")
            }
            if (node.note.isNotBlank()) {
                sb.appendLine("${"  ".repeat(depth)}> ${node.note}")
            }
            children[nodeId].orEmpty().forEach { walk(it.id, depth + 1) }
        }
        walk(mindMap.rootId, 0)
        return sb.toString().trim()
    }

    fun blocksToMindMap(title: String, blocks: List<NoteBlock>): MindMapData {
        val rId = newId("mm")
        val nodes = LinkedHashMap<String, MindMapNode>()
        nodes[rId] = MindMapNode(id = rId, text = title.ifBlank { "Central Topic" }, parentId = null, colorHex = "#04143B")
        var currentHeadingId = rId
        var sideFlip = true
        for (b in blocks) {
            val txt = b.text.trim()
            if (txt.isEmpty()) continue
            when (b.type) {
                BlockType.HEADING1, BlockType.HEADING2, BlockType.HEADING3 -> {
                    val id = newId("mm")
                    val side = if (sideFlip) "right" else "left"
                    sideFlip = !sideFlip
                    nodes[id] = MindMapNode(id = id, text = txt, parentId = rId, colorHex = "#0560F7", side = side)
                    currentHeadingId = id
                }
                BlockType.CHECKLIST -> {
                    val id = newId("mm")
                    nodes[id] = MindMapNode(
                        id = id,
                        text = "${if (b.checked) "☑ " else "☐ "}$txt",
                        parentId = currentHeadingId,
                        colorHex = "#00B4D8"
                    )
                }
                BlockType.BULLET, BlockType.NUMBERED, BlockType.PARAGRAPH, BlockType.QUOTE -> {
                    val id = newId("mm")
                    nodes[id] = MindMapNode(id = id, text = txt.take(120), parentId = currentHeadingId, colorHex = "#00B4D8")
                }
                else -> Unit
            }
        }
        if (nodes.size == 1) {
            val c1 = newId("mm")
            nodes[c1] = MindMapNode(id = c1, text = "Key Idea", parentId = rId, colorHex = "#0560F7", side = "right")
        }
        return MindMapData(rootId = rId, layout = "tree-both", nodes = nodes)
    }

    fun noteToMarkdown(
        note: NoteEntity,
        mediaMap: Map<String, MediaEntity> = emptyMap(),
        mediaPrefix: String = "media/",
        includeFrontmatter: Boolean = true
    ): String {
        val sb = StringBuilder()
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        if (includeFrontmatter) {
            sb.appendLine("---")
            sb.appendLine("title: \"${note.title.ifBlank { "Untitled" }.replace("\"", "\\\"")}\"")
            sb.appendLine("created: ${iso.format(Date(note.createdAt))}")
            sb.appendLine("updated: ${iso.format(Date(note.updatedAt))}")
            sb.appendLine("skin: ${note.skinId}")
            if (note.tagsCsv.isNotBlank()) sb.appendLine("tags: [${note.tagsCsv}]")
            if (note.pinned) sb.appendLine("pinned: true")
            sb.appendLine("---")
            sb.appendLine()
        }

        if (note.title.isNotBlank()) {
            sb.appendLine("# ${note.title}")
            sb.appendLine()
        }

        if (note.kind == NoteKind.MIND_MAP.name) {
            MindMapData.fromJsonString(note.mindMapJson)?.let {
                sb.appendLine(mindMapToMarkdown(it))
                sb.appendLine()
            }
        }

        val blocks = NoteBlock.listFromJsonString(note.blocksJson)
        var num = 1
        for (b in blocks) {
            if (b.type != BlockType.NUMBERED) num = 1
            val indentStr = "  ".repeat(b.indent)
            val formattedText = applyInlineMarkdown(b)
            when (b.type) {
                BlockType.HEADING1 -> sb.appendLine("# ${b.text}")
                BlockType.HEADING2 -> sb.appendLine("## ${b.text}")
                BlockType.HEADING3 -> sb.appendLine("### ${b.text}")
                BlockType.CHECKLIST -> sb.appendLine("$indentStr- [${if (b.checked) "x" else " "}] $formattedText")
                BlockType.BULLET -> sb.appendLine("$indentStr- $formattedText")
                BlockType.NUMBERED -> sb.appendLine("$indentStr${num++}. $formattedText")
                BlockType.QUOTE -> {
                    sb.appendLine("> $formattedText")
                    if (!b.sourceTitle.isNullOrBlank() || !b.sourceUrl.isNullOrBlank()) {
                        sb.appendLine("> — ${b.sourceTitle.orEmpty()} ${b.sourceUrl?.let { "($it)" }.orEmpty()}".trim())
                    }
                }
                BlockType.CODE -> {
                    sb.appendLine("```")
                    sb.appendLine(b.text)
                    sb.appendLine("```")
                }
                BlockType.DIVIDER -> sb.appendLine("---")
                BlockType.IMAGE, BlockType.DOODLE -> {
                    val media = b.mediaId?.let { mediaMap[it] }
                    val path = if (media != null) "$mediaPrefix${media.fileName}" else "$mediaPrefix${b.mediaId ?: "image"}.png"
                    val label = b.caption?.takeIf { it.isNotBlank() } ?: b.mediaName ?: if (b.type == BlockType.DOODLE) "Doodle" else "Image"
                    sb.appendLine("![$label]($path)")
                    if (!b.ocrText.isNullOrBlank()) sb.appendLine("> OCR: ${b.ocrText}")
                }
                BlockType.AUDIO -> {
                    val media = b.mediaId?.let { mediaMap[it] }
                    val path = if (media != null) "$mediaPrefix${media.fileName}" else "$mediaPrefix${b.mediaId ?: "voice"}.m4a"
                    sb.appendLine("🎙️ [Voice Note (${b.durationSec}s)]($path)")
                    if (!b.transcript.isNullOrBlank()) sb.appendLine("> Transcript: ${b.transcript}")
                }
                BlockType.PARAGRAPH -> sb.appendLine(formattedText)
            }
        }
        return sb.toString().trim() + "\n"
    }

    private fun applyInlineMarkdown(b: NoteBlock): String {
        var s = b.text
        if (s.isEmpty()) return s
        if (b.bold) s = "**$s**"
        if (b.italic) s = "*$s*"
        if (b.strike) s = "~~$s~~"
        if (b.underline) s = "<u>$s</u>"
        if (b.highlightHex != null) s = "==$s=="
        return s
    }

    fun noteToPlainText(note: NoteEntity): String {
        val sb = StringBuilder()
        if (note.title.isNotBlank()) {
            sb.appendLine(note.title)
            sb.appendLine()
        }
        if (note.kind == NoteKind.MIND_MAP.name) {
            MindMapData.fromJsonString(note.mindMapJson)?.let { sb.appendLine(mindMapToMarkdown(it)) }
        }
        NoteBlock.listFromJsonString(note.blocksJson).forEach { b ->
            when (b.type) {
                BlockType.CHECKLIST -> sb.appendLine("${if (b.checked) "[x]" else "[ ]"} ${b.text}")
                BlockType.BULLET -> sb.appendLine("• ${b.text}")
                BlockType.DIVIDER -> sb.appendLine("──────────")
                BlockType.IMAGE -> sb.appendLine("[Image: ${b.caption ?: b.mediaName ?: "attachment"}]")
                BlockType.DOODLE -> sb.appendLine("[Doodle Sketch]")
                BlockType.AUDIO -> sb.appendLine("[Voice Note ${b.durationSec}s]${b.transcript?.let { " — $it" }.orEmpty()}")
                else -> if (b.text.isNotBlank()) sb.appendLine(b.text)
            }
        }
        return sb.toString().trim()
    }

    fun markdownToNoteBlocks(rawText: String, fallbackTitle: String): Pair<String, List<NoteBlock>> {
        var lines = rawText.replace("\r\n", "\n").split("\n")
        var title = ""

        if (lines.firstOrNull()?.trim() == "---") {
            val endIdx = lines.drop(1).indexOfFirst { it.trim() == "---" }
            if (endIdx != -1) {
                lines.subList(1, endIdx + 1).forEach { l ->
                    if (l.startsWith("title:", ignoreCase = true)) {
                        title = l.substringAfter(":").trim().trim('"')
                    }
                }
                lines = lines.drop(endIdx + 2)
            }
        }

        val blocks = mutableListOf<NoteBlock>()
        var inCode = false
        val codeBuf = mutableListOf<String>()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                if (inCode) {
                    blocks.add(NoteBlock(type = BlockType.CODE, text = codeBuf.joinToString("\n")))
                    codeBuf.clear()
                    inCode = false
                } else {
                    inCode = true
                }
                continue
            }
            if (inCode) {
                codeBuf.add(line)
                continue
            }
            if (trimmed.isEmpty()) continue

            if (title.isEmpty() && trimmed.startsWith("# ")) {
                title = trimmed.removePrefix("# ").trim()
                continue
            }

            val chk = Regex("""^(\s*)[-*]\s+\[([ xX])]\s+(.*)$""").find(line)
            if (chk != null) {
                blocks.add(
                    NoteBlock(
                        type = BlockType.CHECKLIST,
                        indent = (chk.groupValues[1].length / 2).coerceIn(0, 3),
                        checked = chk.groupValues[2].equals("x", ignoreCase = true),
                        text = stripInlineMd(chk.groupValues[3])
                    )
                )
                continue
            }
            val bul = Regex("""^(\s*)[-*+]\s+(.*)$""").find(line)
            if (bul != null) {
                blocks.add(
                    NoteBlock(
                        type = BlockType.BULLET,
                        indent = (bul.groupValues[1].length / 2).coerceIn(0, 3),
                        text = stripInlineMd(bul.groupValues[2])
                    )
                )
                continue
            }
            val num = Regex("""^(\s*)\d+\.\s+(.*)$""").find(line)
            if (num != null) {
                blocks.add(
                    NoteBlock(
                        type = BlockType.NUMBERED,
                        indent = (num.groupValues[1].length / 2).coerceIn(0, 3),
                        text = stripInlineMd(num.groupValues[2])
                    )
                )
                continue
            }
            when {
                trimmed == "---" || trimmed == "***" -> blocks.add(NoteBlock(type = BlockType.DIVIDER))
                trimmed.startsWith("### ") -> blocks.add(NoteBlock(type = BlockType.HEADING3, text = trimmed.removePrefix("### ")))
                trimmed.startsWith("## ") -> blocks.add(NoteBlock(type = BlockType.HEADING2, text = trimmed.removePrefix("## ")))
                trimmed.startsWith("# ") -> blocks.add(NoteBlock(type = BlockType.HEADING1, text = trimmed.removePrefix("# ")))
                trimmed.startsWith("> ") -> blocks.add(NoteBlock(type = BlockType.QUOTE, text = stripInlineMd(trimmed.removePrefix("> "))))
                else -> blocks.add(NoteBlock(type = BlockType.PARAGRAPH, text = stripInlineMd(trimmed)))
            }
        }
        if (blocks.isEmpty()) blocks.add(NoteBlock())
        return title.ifBlank { fallbackTitle } to blocks
    }

    private fun stripInlineMd(s: String): String = s
        .replace(Regex("""\*\*(.+?)\*\*"""), "$1")
        .replace(Regex("""\*(.+?)\*"""), "$1")
        .replace(Regex("""~~(.+?)~~"""), "$1")
        .replace(Regex("""==(.+?)=="""), "$1")
}
