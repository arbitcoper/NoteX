package com.notex.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notex.app.data.NoteEntity
import com.notex.app.model.MindMapData
import com.notex.app.model.MindMapNode
import com.notex.app.model.NoteBlock
import com.notex.app.model.newId
import com.notex.app.model.parseHexColorOrNull
import com.notex.app.ui.theme.NoteXPalette
import kotlin.math.roundToInt

private val NODE_COLORS = listOf("#17130B", "#FFAD08", "#E68900", "#10B981", "#0560F7", "#8B5CF6", "#E11D48")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindMapScreen(
    note: NoteEntity,
    onBack: () -> Unit,
    onSaveMindMap: (MindMapData, String) -> Unit,
    onConvertToTextNote: (MindMapData) -> Unit,
    onExportMarkdown: (MindMapData) -> Unit
) {
    var mindMap by remember(note.id) {
        mutableStateOf(
            MindMapData.fromJsonString(note.mindMapJson)
                ?: MindMapData.createEmpty(note.title)
        )
    }
    var selectedNodeId by remember { mutableStateOf(mindMap.rootId) }
    var editingNode by remember { mutableStateOf<MindMapNode?>(null) }

    var panX by remember { mutableFloatStateOf(420f) }
    var panY by remember { mutableFloatStateOf(650f) }
    var zoom by remember { mutableFloatStateOf(1f) }

    BackHandler { onBack() }

    fun updateAndSave(next: MindMapData) {
        mindMap = next
        val rootTitle = next.nodes[next.rootId]?.text ?: note.title
        onSaveMindMap(next, rootTitle)
    }

    // Simple deterministic tree layout returning Offset(x, y) in canvas coordinates
    val layoutPositions = remember(mindMap) {
        val pos = LinkedHashMap<String, Offset>()
        val children = mindMap.nodes.values.filter { it.parentId != null }.groupBy { it.parentId!! }

        fun subtreeUnits(id: String): Int {
            val node = mindMap.nodes[id] ?: return 1
            if (node.collapsed) return 1
            val kids = children[id].orEmpty()
            return if (kids.isEmpty()) 1 else kids.sumOf { subtreeUnits(it.id) }
        }

        val gapY = 128f
        val gapX = 330f

        fun placeBranch(nodeId: String, depth: Int, startY: Float, dirX: Float) {
            val node = mindMap.nodes[nodeId] ?: return
            val units = subtreeUnits(nodeId)
            val centerY = startY + (units * gapY) / 2f
            pos[nodeId] = Offset(depth * gapX * dirX, centerY)
            if (node.collapsed) return
            var cursorY = startY
            children[nodeId].orEmpty().forEach { child ->
                val cu = subtreeUnits(child.id)
                placeBranch(child.id, depth + 1, cursorY, dirX)
                cursorY += cu * gapY
            }
        }

        pos[mindMap.rootId] = Offset(0f, 0f)
        val rootKids = children[mindMap.rootId].orEmpty()
        if (mindMap.layout == "tree-right") {
            val total = rootKids.sumOf { subtreeUnits(it.id) }
            var cursorY = -(total * gapY) / 2f
            rootKids.forEach { k ->
                val ku = subtreeUnits(k.id)
                placeBranch(k.id, 1, cursorY, 1f)
                cursorY += ku * gapY
            }
        } else {
            val rightKids = rootKids.filterIndexed { idx, n -> if (n.side == "left") false else if (n.side == "right") true else idx % 2 == 0 }
            val leftKids = rootKids.filter { it !in rightKids }

            val rTotal = rightKids.sumOf { subtreeUnits(it.id) }
            var rCursor = -(rTotal * gapY) / 2f
            rightKids.forEach { k ->
                val ku = subtreeUnits(k.id)
                placeBranch(k.id, 1, rCursor, 1f)
                rCursor += ku * gapY
            }

            val lTotal = leftKids.sumOf { subtreeUnits(it.id) }
            var lCursor = -(lTotal * gapY) / 2f
            leftKids.forEach { k ->
                val ku = subtreeUnits(k.id)
                placeBranch(k.id, 1, lCursor, -1f)
                lCursor += ku * gapY
            }
        }
        pos
    }

    val selectedNode = mindMap.nodes[selectedNodeId]

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mind Map", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val nextLayout = if (mindMap.layout == "tree-both") "tree-right" else "tree-both"
                        updateAndSave(mindMap.copy(layout = nextLayout))
                    }) {
                        Icon(Icons.Default.AccountTree, contentDescription = "Switch Layout")
                    }
                    IconButton(onClick = { panX = 420f; panY = 650f; zoom = 1f }) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset View")
                    }
                    IconButton(onClick = { onExportMarkdown(mindMap) }) {
                        Icon(Icons.Default.Description, contentDescription = "Export Markdown")
                    }
                    TextButton(onClick = { onConvertToTextNote(mindMap) }) {
                        Text("As Text")
                    }
                }
            )
        }
    ) { pad ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        zoom = (zoom * zoomChange).coerceIn(0.45f, 2.2f)
                        panX += pan.x
                        panY += pan.y
                    }
                }
        ) {
            // Transformable mind map surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        translationX = panX,
                        translationY = panY,
                        scaleX = zoom,
                        scaleY = zoom
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    mindMap.nodes.values.forEach { node ->
                        val pId = node.parentId ?: return@forEach
                        val pPos = layoutPositions[pId] ?: return@forEach
                        val cPos = layoutPositions[node.id] ?: return@forEach
                        val lineCol = parseHexColorOrNull(node.colorHex) ?: NoteXPalette.MiYellow
                        val midX = (pPos.x + cPos.x) / 2f
                        val path = Path().apply {
                            moveTo(pPos.x, pPos.y)
                            cubicTo(midX, pPos.y, midX, cPos.y, cPos.x, cPos.y)
                        }
                        drawPath(path, color = lineCol.copy(alpha = 0.72f), style = Stroke(width = 4.5f))
                    }
                }

                layoutPositions.forEach { (id, pt) ->
                    val node = mindMap.nodes[id] ?: return@forEach
                    val isRoot = node.parentId == null
                    val isSelected = id == selectedNodeId
                    val col = parseHexColorOrNull(node.colorHex) ?: NoteXPalette.MiYellow

                    Surface(
                        shape = RoundedCornerShape(if (isRoot) 18.dp else 14.dp),
                        color = if (isRoot) NoteXPalette.MiCharcoal else MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            if (isSelected) 3.dp else 1.5.dp,
                            if (isSelected) NoteXPalette.MiYellow else col
                        ),
                        shadowElevation = if (isSelected) 6.dp else 2.dp,
                        modifier = Modifier
                            .offset { IntOffset((pt.x - 110f).roundToInt(), (pt.y - 36f).roundToInt()) }
                            .widthIn(min = 110.dp, max = 210.dp)
                            .clip(RoundedCornerShape(if (isRoot) 18.dp else 14.dp))
                            .clickable {
                                if (selectedNodeId == id) editingNode = node else selectedNodeId = id
                            }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                            Text(
                                text = node.text.ifBlank { "Topic" },
                                color = if (isRoot) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isRoot) FontWeight.Bold else FontWeight.Medium,
                                fontSize = if (isRoot) 15.sp else 13.5.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (node.collapsed) {
                                Text("… collapsed", fontSize = 10.sp, color = NoteXPalette.MiYellow)
                            }
                        }
                    }
                }
            }

            // Bottom Node Action Toolbar
            if (selectedNode != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(14.dp)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(onClick = {
                                val newId = newId("mm")
                                val newSide = if (selectedNode.parentId == null) {
                                    val count = mindMap.nodes.values.count { it.parentId == mindMap.rootId }
                                    if (count % 2 == 0) "right" else "left"
                                } else selectedNode.side
                                val added = MindMapNode(
                                    id = newId,
                                    text = "Sub-idea",
                                    parentId = selectedNode.id,
                                    colorHex = selectedNode.colorHex,
                                    side = newSide
                                )
                                val nextNodes = mindMap.nodes + (newId to added)
                                updateAndSave(mindMap.copy(nodes = nextNodes))
                                selectedNodeId = newId
                                editingNode = added
                            }) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Child")
                            }

                            if (selectedNode.parentId != null) {
                                TextButton(onClick = {
                                    val newId = newId("mm")
                                    val added = MindMapNode(
                                        id = newId,
                                        text = "Sibling idea",
                                        parentId = selectedNode.parentId,
                                        colorHex = selectedNode.colorHex,
                                        side = selectedNode.side
                                    )
                                    updateAndSave(mindMap.copy(nodes = mindMap.nodes + (newId to added)))
                                    selectedNodeId = newId
                                    editingNode = added
                                }) {
                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Sibling")
                                }
                            }

                            IconButton(onClick = { editingNode = selectedNode }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit node")
                            }

                            val hasKids = mindMap.nodes.values.any { it.parentId == selectedNode.id }
                            if (hasKids) {
                                IconButton(onClick = {
                                    val toggled = selectedNode.copy(collapsed = !selectedNode.collapsed)
                                    updateAndSave(mindMap.copy(nodes = mindMap.nodes + (selectedNode.id to toggled)))
                                }) {
                                    Icon(
                                        if (selectedNode.collapsed) Icons.Default.UnfoldMore else Icons.Default.UnfoldLess,
                                        contentDescription = "Collapse/Expand"
                                    )
                                }
                            }

                            if (selectedNode.parentId != null) {
                                IconButton(onClick = {
                                    // Delete node and descendants
                                    val toRemove = HashSet<String>()
                                    fun mark(id: String) {
                                        toRemove.add(id)
                                        mindMap.nodes.values.filter { it.parentId == id }.forEach { mark(it.id) }
                                    }
                                    mark(selectedNode.id)
                                    val remaining = mindMap.nodes.filterKeys { it !in toRemove }
                                    selectedNodeId = selectedNode.parentId
                                    updateAndSave(mindMap.copy(nodes = remaining))
                                }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Branch:", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            NODE_COLORS.forEach { hex ->
                                val c = parseHexColorOrNull(hex) ?: NoteXPalette.MiYellow
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .then(
                                            if (selectedNode.colorHex == hex) Modifier.border(2.dp, Color.White, CircleShape)
                                            else Modifier
                                        )
                                        .clickable {
                                            val updated = selectedNode.copy(colorHex = hex)
                                            updateAndSave(mindMap.copy(nodes = mindMap.nodes + (selectedNode.id to updated)))
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val editTarget = editingNode
    if (editTarget != null) {
        var text by remember(editTarget.id) { mutableStateOf(editTarget.text) }
        var noteText by remember(editTarget.id) { mutableStateOf(editTarget.note) }
        AlertDialog(
            onDismissRequest = { editingNode = null },
            title = { Text("Edit Mind Map Node") },
            text = {
                Column {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Node label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Optional details") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updated = editTarget.copy(text = text.ifBlank { "Topic" }, note = noteText)
                    updateAndSave(mindMap.copy(nodes = mindMap.nodes + (editTarget.id to updated)))
                    editingNode = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingNode = null }) { Text("Cancel") }
            }
        )
    }
}
