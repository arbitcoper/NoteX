package com.notex.app

import com.notex.app.data.NoteEntity
import com.notex.app.model.BlockType
import com.notex.app.model.DoodlePoint
import com.notex.app.model.DoodleStroke
import com.notex.app.model.MindMapData
import com.notex.app.model.NoteBlock
import com.notex.app.model.NoteKind
import com.notex.app.utils.MarkdownConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownConverterTest {

    @Test
    fun noteRoundTripToMarkdownAndBack() {
        val blocks = listOf(
            NoteBlock(type = BlockType.HEADING2, text = "Roadmap"),
            NoteBlock(type = BlockType.CHECKLIST, checked = true, text = "Setup NoteX"),
            NoteBlock(type = BlockType.CHECKLIST, checked = false, text = "Backup GIFs"),
            NoteBlock(type = BlockType.BULLET, text = "Zero budget #notex"),
            NoteBlock(type = BlockType.QUOTE, text = "Keep it simple")
        )
        val note = NoteEntity(
            id = "n1",
            kind = NoteKind.NOTE.name,
            title = "My Mi Notes Replacement",
            blocksJson = NoteBlock.listToJsonString(blocks),
            tagsCsv = "notex",
            pinned = true
        )

        val md = MarkdownConverter.noteToMarkdown(note)
        assertTrue(md.contains("# My Mi Notes Replacement"))
        assertTrue(md.contains("- [x] Setup NoteX"))
        assertTrue(md.contains("- [ ] Backup GIFs"))
        assertTrue(md.contains("> Keep it simple"))

        val (parsedTitle, parsedBlocks) = MarkdownConverter.markdownToNoteBlocks(md, "Fallback")
        assertEquals("My Mi Notes Replacement", parsedTitle)
        assertTrue(parsedBlocks.any { it.type == BlockType.CHECKLIST && it.checked && it.text == "Setup NoteX" })
        assertTrue(parsedBlocks.any { it.type == BlockType.CHECKLIST && !it.checked && it.text == "Backup GIFs" })
    }

    @Test
    fun blocksConvertToMindMapAndSerialize() {
        val blocks = listOf(
            NoteBlock(type = BlockType.HEADING1, text = "Storage"),
            NoteBlock(type = BlockType.CHECKLIST, checked = false, text = "Syncthing"),
            NoteBlock(type = BlockType.HEADING2, text = "Exports"),
            NoteBlock(type = BlockType.BULLET, text = "Markdown")
        )
        val mm = MarkdownConverter.blocksToMindMap("NoteX Plan", blocks)
        val json = mm.toJsonString()
        val restored = MindMapData.fromJsonString(json)!!
        assertEquals(mm.rootId, restored.rootId)
        assertEquals(mm.nodes.size, restored.nodes.size)
        val md = MarkdownConverter.mindMapToMarkdown(restored)
        assertTrue(md.contains("# NoteX Plan"))
        assertTrue(md.contains("- Storage"))
    }

    @Test
    fun doodleStrokesJsonRoundTrip() {
        val strokes = listOf(
            DoodleStroke(
                points = listOf(DoodlePoint(10f, 20f), DoodlePoint(50f, 80f)),
                colorHex = "#0560F7",
                strokeWidth = 8f,
                alpha = 1f,
                isEraser = false
            )
        )
        val json = DoodleStroke.listToJsonString(strokes)
        val decoded = DoodleStroke.listFromJsonString(json)
        assertEquals(1, decoded.size)
        assertEquals(2, decoded[0].points.size)
        assertEquals("#0560F7", decoded[0].colorHex)
    }
}
