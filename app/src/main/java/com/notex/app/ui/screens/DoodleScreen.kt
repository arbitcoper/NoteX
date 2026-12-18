package com.notex.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notex.app.model.DoodlePoint
import com.notex.app.model.DoodleStroke
import com.notex.app.model.parseHexColorOrNull
import com.notex.app.ui.theme.NoteXPalette
import java.io.ByteArrayOutputStream

enum class DoodleTool { PEN, MARKER, ERASER, LASSO }
enum class PaperBg { BLANK, LINED, GRID }

private val DOODLE_COLORS = listOf(
    "#17130B", "#FFAD08", "#E68900", "#0560F7",
    "#DC2626", "#059669", "#7C3AED", "#EC4899", "#64748B"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoodleScreen(
    initialStrokesJson: String? = null,
    onBack: () -> Unit,
    onSave: (pngBytes: ByteArray, strokesJson: String) -> Unit
) {
    val strokes = remember {
        mutableStateListOf<DoodleStroke>().apply {
            addAll(DoodleStroke.listFromJsonString(initialStrokesJson))
        }
    }
    val redoStack = remember { mutableStateListOf<DoodleStroke>() }

    var activeTool by remember { mutableStateOf(DoodleTool.PEN) }
    var activeColorHex by remember { mutableStateOf(DOODLE_COLORS[0]) }
    var strokeWidth by remember { mutableFloatStateOf(7f) }
    var paperBg by remember { mutableStateOf(PaperBg.BLANK) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1440)) }

    // Active drawing / lasso state
    var livePoints by remember { mutableStateOf<List<DoodlePoint>>(emptyList()) }
    var selectedStrokeIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lassoMoveActive by remember { mutableStateOf(false) }
    var dragTick by remember { mutableIntStateOf(0) }

    BackHandler { onBack() }

    fun pointInPolygon(pt: DoodlePoint, poly: List<DoodlePoint>): Boolean {
        if (poly.size < 3) return false
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val intersect = ((yi > pt.y) != (yj > pt.y)) &&
                (pt.x < (xj - xi) * (pt.y - yi) / ((yj - yi).takeIf { it != 0f } ?: 0.0001f) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    fun exportDoodlePng(): ByteArray {
        val w = canvasSize.width.coerceAtLeast(800)
        val h = canvasSize.height.coerceAtLeast(800)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)

        val gridPaint = AndroidPaint().apply {
            color = 0xFFE2E8F0.toInt()
            strokeWidth = 2f
        }
        if (paperBg == PaperBg.LINED) {
            var y = 60f
            while (y < h) {
                c.drawLine(0f, y, w.toFloat(), y, gridPaint)
                y += 60f
            }
        } else if (paperBg == PaperBg.GRID) {
            var x = 60f
            while (x < w) {
                c.drawLine(x, 0f, x, h.toFloat(), gridPaint)
                x += 60f
            }
            var y = 60f
            while (y < h) {
                c.drawLine(0f, y, w.toFloat(), y, gridPaint)
                y += 60f
            }
        }

        for (s in strokes) {
            if (s.points.isEmpty()) continue
            val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                style = AndroidPaint.Style.STROKE
                strokeCap = AndroidPaint.Cap.ROUND
                strokeJoin = AndroidPaint.Join.ROUND
                strokeWidth = s.strokeWidth
                color = if (s.isEraser) android.graphics.Color.WHITE
                else android.graphics.Color.parseColor(s.colorHex)
                alpha = (s.alpha * 255).toInt().coerceIn(0, 255)
            }
            val p = AndroidPath()
            p.moveTo(s.points[0].x, s.points[0].y)
            for (i in 1 until s.points.size) {
                p.lineTo(s.points[i].x, s.points[i].y)
            }
            if (s.points.size == 1) p.lineTo(s.points[0].x + 0.5f, s.points[0].y + 0.5f)
            c.drawPath(p, paint)
        }
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bmp.recycle()
        return baos.toByteArray()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Doodle Sketchpad") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (strokes.isNotEmpty()) {
                                redoStack.add(strokes.removeAt(strokes.lastIndex))
                            }
                        },
                        enabled = strokes.isNotEmpty()
                    ) { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo") }

                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                strokes.add(redoStack.removeAt(redoStack.lastIndex))
                            }
                        },
                        enabled = redoStack.isNotEmpty()
                    ) { Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo") }

                    IconButton(onClick = {
                        paperBg = when (paperBg) {
                            PaperBg.BLANK -> PaperBg.LINED
                            PaperBg.LINED -> PaperBg.GRID
                            PaperBg.GRID -> PaperBg.BLANK
                        }
                    }) { Icon(Icons.Default.GridOn, contentDescription = "Paper style") }

                    if (selectedStrokeIds.isNotEmpty()) {
                        IconButton(onClick = {
                            strokes.removeAll { it.id in selectedStrokeIds }
                            selectedStrokeIds = emptySet()
                        }) { Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error) }
                    } else {
                        IconButton(onClick = {
                            strokes.clear(); redoStack.clear(); selectedStrokeIds = emptySet()
                        }) { Icon(Icons.Default.DeleteSweep, contentDescription = "Clear") }
                    }

                    IconButton(onClick = {
                        val png = exportDoodlePng()
                        val json = DoodleStroke.listToJsonString(strokes)
                        onSave(png, json)
                    }) { Icon(Icons.Default.Check, contentDescription = "Save Doodle", tint = NoteXPalette.MiYellowDeep) }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
        ) {
            // Drawing Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.White)
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(activeTool, activeColorHex, strokeWidth, selectedStrokeIds) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val pt = DoodlePoint(offset.x, offset.y)
                                if (activeTool == DoodleTool.LASSO && selectedStrokeIds.isNotEmpty()) {
                                    // Check if drag starts near any selected stroke -> move!
                                    val nearSelected = strokes.any { s ->
                                        s.id in selectedStrokeIds && s.points.any {
                                            kotlin.math.hypot((it.x - pt.x).toDouble(), (it.y - pt.y).toDouble()) < 56.0
                                        }
                                    }
                                    if (nearSelected) {
                                        lassoMoveActive = true
                                        return@detectDragGestures
                                    } else {
                                        selectedStrokeIds = emptySet()
                                    }
                                }
                                lassoMoveActive = false
                                livePoints = listOf(pt)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (lassoMoveActive && selectedStrokeIds.isNotEmpty()) {
                                    for (idx in strokes.indices) {
                                        val s = strokes[idx]
                                        if (s.id in selectedStrokeIds) {
                                            strokes[idx] = s.copy(
                                                points = s.points.map { p ->
                                                    DoodlePoint(p.x + dragAmount.x, p.y + dragAmount.y)
                                                }
                                            )
                                        }
                                    }
                                    dragTick++
                                } else {
                                    livePoints = livePoints + DoodlePoint(change.position.x, change.position.y)
                                }
                            },
                            onDragEnd = {
                                if (lassoMoveActive) {
                                    lassoMoveActive = false
                                    return@detectDragGestures
                                }
                                if (activeTool == DoodleTool.LASSO) {
                                    val poly = livePoints
                                    selectedStrokeIds = strokes.filter { s ->
                                        !s.isEraser && s.points.any { pointInPolygon(it, poly) }
                                    }.map { it.id }.toSet()
                                    livePoints = emptyList()
                                } else if (livePoints.isNotEmpty()) {
                                    redoStack.clear()
                                    strokes.add(
                                        DoodleStroke(
                                            points = livePoints,
                                            colorHex = activeColorHex,
                                            strokeWidth = when (activeTool) {
                                                DoodleTool.MARKER -> strokeWidth * 2.4f
                                                DoodleTool.ERASER -> strokeWidth * 3.2f
                                                else -> strokeWidth
                                            },
                                            alpha = if (activeTool == DoodleTool.MARKER) 0.42f else 1f,
                                            isEraser = activeTool == DoodleTool.ERASER
                                        )
                                    )
                                    livePoints = emptyList()
                                }
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tick = dragTick // force redraw on lasso move
                    if (tick < 0) return@Canvas

                    val lineColor = Color(0xFFE2E8F0)
                    if (paperBg == PaperBg.LINED) {
                        var y = 60f
                        while (y < size.height) {
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 2f)
                            y += 60f
                        }
                    } else if (paperBg == PaperBg.GRID) {
                        var x = 60f
                        while (x < size.width) {
                            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 2f)
                            x += 60f
                        }
                        var y = 60f
                        while (y < size.height) {
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 2f)
                            y += 60f
                        }
                    }

                    fun drawStrokeList(s: DoodleStroke, highlightSelected: Boolean) {
                        if (s.points.isEmpty()) return
                        val path = Path().apply {
                            moveTo(s.points[0].x, s.points[0].y)
                            for (i in 1 until s.points.size) lineTo(s.points[i].x, s.points[i].y)
                            if (s.points.size == 1) lineTo(s.points[0].x + 0.5f, s.points[0].y + 0.5f)
                        }
                        if (highlightSelected) {
                            drawPath(
                                path = path,
                                color = NoteXPalette.MiYellow.copy(alpha = 0.45f),
                                style = Stroke(width = s.strokeWidth + 12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        val col = if (s.isEraser) Color.White else (parseHexColorOrNull(s.colorHex) ?: Color.Black)
                        drawPath(
                            path = path,
                            color = col.copy(alpha = s.alpha),
                            style = Stroke(width = s.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    strokes.forEach { s -> drawStrokeList(s, s.id in selectedStrokeIds) }

                    if (livePoints.isNotEmpty()) {
                        val path = Path().apply {
                            moveTo(livePoints[0].x, livePoints[0].y)
                            for (i in 1 until livePoints.size) lineTo(livePoints[i].x, livePoints[i].y)
                        }
                        if (activeTool == DoodleTool.LASSO) {
                            drawPath(
                                path = path,
                                color = NoteXPalette.MiYellowDeep,
                                style = Stroke(
                                    width = 3f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                                )
                            )
                        } else {
                            val col = if (activeTool == DoodleTool.ERASER) Color.White else (parseHexColorOrNull(activeColorHex) ?: Color.Black)
                            val w = when (activeTool) {
                                DoodleTool.MARKER -> strokeWidth * 2.4f
                                DoodleTool.ERASER -> strokeWidth * 3.2f
                                else -> strokeWidth
                            }
                            val a = if (activeTool == DoodleTool.MARKER) 0.42f else 1f
                            drawPath(
                                path = path,
                                color = col.copy(alpha = a),
                                style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }

                if (activeTool == DoodleTool.LASSO) {
                    Surface(
                        color = NoteXPalette.MiCharcoal.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                    ) {
                        Text(
                            text = if (selectedStrokeIds.isEmpty()) "Circle strokes with Lasso to select & move"
                            else "${selectedStrokeIds.size} strokes selected — drag to move or tap trash",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Mi Notes Doodle Tool Palette
            Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ToolButton("Pen", Icons.Default.Brush, activeTool == DoodleTool.PEN) {
                            activeTool = DoodleTool.PEN; selectedStrokeIds = emptySet()
                        }
                        ToolButton("Marker", Icons.Default.Highlight, activeTool == DoodleTool.MARKER) {
                            activeTool = DoodleTool.MARKER; selectedStrokeIds = emptySet()
                        }
                        ToolButton("Eraser", Icons.Default.AutoFixHigh, activeTool == DoodleTool.ERASER) {
                            activeTool = DoodleTool.ERASER; selectedStrokeIds = emptySet()
                        }
                        ToolButton("Lasso", Icons.Default.Gesture, activeTool == DoodleTool.LASSO) {
                            activeTool = DoodleTool.LASSO
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DOODLE_COLORS.forEach { hex ->
                            val c = parseHexColorOrNull(hex) ?: Color.Black
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .then(
                                        if (activeColorHex == hex && activeTool != DoodleTool.ERASER)
                                            Modifier.border(2.5.dp, NoteXPalette.MiYellow, CircleShape)
                                        else Modifier
                                    )
                                    .clickable {
                                        activeColorHex = hex
                                        if (activeTool == DoodleTool.ERASER || activeTool == DoodleTool.LASSO) {
                                            activeTool = DoodleTool.PEN
                                        }
                                    }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Size", fontSize = 12.sp, modifier = Modifier.width(36.dp))
                        Slider(
                            value = strokeWidth,
                            onValueChange = { strokeWidth = it },
                            valueRange = 2f..22f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${strokeWidth.toInt()}px", fontSize = 12.sp, modifier = Modifier.width(38.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) NoteXPalette.MiYellow else Color.Transparent,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) NoteXPalette.MiCharcoal else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                label,
                fontSize = 12.sp,
                color = if (selected) NoteXPalette.MiCharcoal else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
