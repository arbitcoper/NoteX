package com.notex.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.notex.app.data.FolderEntity
import com.notex.app.data.MediaEntity
import com.notex.app.data.NoteEntity
import com.notex.app.data.NoteSnapshotEntity
import com.notex.app.model.AppSettings
import com.notex.app.model.BlockType
import com.notex.app.model.NoteBlock
import com.notex.app.model.NoteKind
import com.notex.app.model.NoteSkins
import com.notex.app.model.SkinPattern
import com.notex.app.model.TextAlignMode
import com.notex.app.model.ThemeMode
import com.notex.app.model.parseHexColorOrNull
import com.notex.app.ui.theme.NoteXPalette
import com.notex.app.ui.viewmodel.NoteXViewModel
import com.notex.app.utils.MarkdownConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SENTINEL = "\u200B"
private val FORMAT_TEXT_COLORS = listOf(null, "#1A1A1A", "#E68900", "#0560F7", "#DC2626", "#059669", "#7C3AED", "#64748B")
private val FORMAT_HIGHLIGHT_COLORS = listOf(null, "#FEF08A", "#FED7AA", "#BAE6FD", "#BBF7D0", "#FECDD3")

private fun BlockType.isTextual(): Boolean = when (this) {
    BlockType.PARAGRAPH,
    BlockType.HEADING1,
    BlockType.HEADING2,
    BlockType.HEADING3,
    BlockType.CHECKLIST,
    BlockType.BULLET,
    BlockType.NUMBERED,
    BlockType.QUOTE,
    BlockType.CODE -> true
    else -> false
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    initialNote: NoteEntity,
    folders: List<FolderEntity>,
    mediaMap: Map<String, MediaEntity>,
    settings: AppSettings,
    vm: NoteXViewModel,
    onBack: () -> Unit,
    onOpenDoodle: (existingBlockId: String?, strokesJson: String?) -> Unit,
    onOpenMindMap: (NoteEntity) -> Unit,
    pendingDoodleResult: Triple<String?, MediaEntity, String>?,
    onConsumedDoodleResult: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val isDark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var note by remember(initialNote.id) { mutableStateOf(initialNote) }
    val blocks = remember(initialNote.id) {
        mutableStateListOf<NoteBlock>().apply {
            val parsed = NoteBlock.listFromJsonString(initialNote.blocksJson)
            addAll(if (parsed.isEmpty()) listOf(NoteBlock()) else parsed)
        }
    }

    // Undo / Redo history for blocks
    val undoHistory = remember { mutableStateListOf<List<NoteBlock>>() }
    val redoHistory = remember { mutableStateListOf<List<NoteBlock>>() }

    val focusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    var focusedBlockId by remember { mutableStateOf(blocks.firstOrNull()?.id) }
    var pendingFocusRequest by remember { mutableStateOf<Triple<String, Int, Boolean>?>(null) } // blockId, cursorOffset, showKeyboard
    var pendingRemoveBlockId by remember { mutableStateOf<String?>(null) }

    var showSkinsSheet by remember { mutableStateOf(false) }
    var showFormatSheet by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showShareMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var snapshots by remember { mutableStateOf<List<NoteSnapshotEntity>>(emptyList()) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var lightboxMediaFile by remember { mutableStateOf<File?>(null) }

    // Clean Voice recorder state (NO SpeechRecognizer during MediaRecorder -> zero Google tingle!)
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var tempAudioFile by remember { mutableStateOf<File?>(null) }
    var recordAmplitude by remember { mutableFloatStateOf(0.15f) }

    fun pushUndo() {
        undoHistory.add(blocks.toList())
        if (undoHistory.size > 30) undoHistory.removeAt(0)
        redoHistory.clear()
    }

    fun persistNow() {
        if (!vm.isNoteContentEmpty(note.title, blocks, null)) {
            vm.saveNoteEdits(note, blocks.toList(), null, saveSnapshot = true)
        }
    }

    fun exitEditor() {
        vm.deleteIfBlankOnExit(note, blocks.toList(), null)
        onBack()
    }

    // Fix #1: Intercept system Back button so it closes lightbox or returns to Notes list instead of exiting app!
    BackHandler {
        if (lightboxMediaFile != null) {
            lightboxMediaFile = null
        } else {
            exitEditor()
        }
    }

    // Focus requested block cleanly; wait for frame commit before removing merged block so IME never hides keyboard
    LaunchedEffect(pendingFocusRequest, pendingRemoveBlockId) {
        val req = pendingFocusRequest
        if (req != null) {
            val (targetId, _, shouldShowKeyboard) = req
            val fr = focusRequesters[targetId]
            if (fr != null) {
                runCatching {
                    fr.requestFocus()
                    if (shouldShowKeyboard) keyboard?.show()
                }
                pendingFocusRequest = null
            }
        }
        val removeId = pendingRemoveBlockId
        if (removeId != null) {
            // Wait two frames so the target BasicTextField owns the active InputConnection before removing the old one
            withFrameNanos { }
            withFrameNanos { }
            val removeIdx = blocks.indexOfFirst { it.id == removeId }
            if (removeIdx >= 0 && blocks.size > 1) {
                blocks.removeAt(removeIdx)
            }
            pendingRemoveBlockId = null
        }
    }

    // Focus empty body area when tapped anywhere below or around content (#2)
    fun focusBodyEndOrAppend() {
        val lastTextIdx = blocks.indexOfLast { it.type.isTextual() }
        if (lastTextIdx >= 0 && lastTextIdx == blocks.lastIndex) {
            val b = blocks[lastTextIdx]
            focusedBlockId = b.id
            focusRequesters[b.id]?.let { runCatching { it.requestFocus(); keyboard?.show() } }
            pendingFocusRequest = Triple(b.id, Int.MAX_VALUE, true)
        } else {
            val nb = NoteBlock(type = BlockType.PARAGRAPH)
            blocks.add(nb)
            focusedBlockId = nb.id
            pendingFocusRequest = Triple(nb.id, 0, true)
        }
    }

    // Handle returning from DoodleScreen
    LaunchedEffect(pendingDoodleResult) {
        val res = pendingDoodleResult ?: return@LaunchedEffect
        val (editBlockId, media, strokesJson) = res
        pushUndo()
        val idx = blocks.indexOfFirst { it.id == editBlockId }
        if (idx >= 0) {
            blocks[idx] = blocks[idx].copy(
                mediaId = media.id,
                mediaName = media.originalName,
                mediaMime = media.mimeType,
                strokesJson = strokesJson
            )
        } else {
            blocks.add(
                NoteBlock(
                    type = BlockType.DOODLE,
                    mediaId = media.id,
                    mediaName = media.originalName,
                    mediaMime = media.mimeType,
                    strokesJson = strokesJson
                )
            )
        }
        persistNow()
        onConsumedDoodleResult()
    }

    // Off-main-thread debounced auto-save & word/char count via snapshotFlow (zero per-keystroke list copy or Regex!)
    var wordCount by remember { mutableIntStateOf(0) }
    var charCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(initialNote.id) {
        snapshotFlow {
            // Only observe lightweight change keys rather than cloning on composition
            listOf(note.title, note.skinId, note.folderId, note.pinned, note.favorite, blocks.size, blocks.hashCode())
        }
            .distinctUntilChanged()
            .collectLatest {
                delay(350)
                val titleCopy = note.title
                val textsCopy = blocks.map { it.text }
                val (wc, cc) = withContext(Dispatchers.Default) {
                    val c = titleCopy.length + textsCopy.sumOf { it.length }
                    val w = buildString {
                        append(titleCopy)
                        textsCopy.forEach { if (it.isNotEmpty()) { append(' '); append(it) } }
                    }.trim().let { if (it.isEmpty()) 0 else it.split(Regex("\\s+")).size }
                    w to c
                }
                wordCount = wc
                charCount = cc
                delay(550)
                persistNow()
            }
    }

    // Recording timer & waveform sampler
    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(200)
            val amp = runCatching { (recorder?.maxAmplitude ?: 0) / 32767f }.getOrDefault(0.1f)
            recordAmplitude = amp.coerceIn(0.1f, 1f)
        }
    }
    LaunchedEffect(isRecording) {
        recordSeconds = 0
        while (isRecording) {
            delay(1000)
            recordSeconds++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.stop(); recorder?.release() }
        }
    }

    fun startRecording() {
        val outFile = File(context.cacheDir, "rec_${System.currentTimeMillis()}.m4a")
        tempAudioFile = outFile
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioEncodingBitRate(96_000)
        mr.setAudioSamplingRate(44_100)
        mr.setOutputFile(outFile.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        isRecording = true
    }

    fun stopAndSaveRecording() {
        isRecording = false
        val dur = recordSeconds.coerceAtLeast(1)
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null

        val f = tempAudioFile ?: return
        if (!f.exists() || f.length() == 0L) return
        scope.launch {
            runCatching {
                val m = vm.saveVoiceMemo(f, dur)
                f.delete()
                pushUndo()
                blocks.add(
                    NoteBlock(
                        type = BlockType.AUDIO,
                        mediaId = m.id,
                        mediaName = m.originalName,
                        mediaMime = m.mimeType,
                        durationSec = dur
                    )
                )
                persistNow()
            }.onFailure { vm.postMessage("Voice save failed: ${it.message}") }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecording()
        else vm.postMessage("Microphone permission needed to record Voice Memos.")
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                pushUndo()
                for (uri in uris) {
                    runCatching {
                        val m = vm.importMediaUri(uri)
                        blocks.add(
                            NoteBlock(
                                type = BlockType.IMAGE,
                                mediaId = m.id,
                                mediaName = m.originalName,
                                mediaMime = m.mimeType
                            )
                        )
                    }
                }
                persistNow()
            }
        }
    }

    val skin = NoteSkins.byId(note.skinId)
    val bgColor = Color(if (isDark) skin.darkBg else skin.lightBg)
    val fgColor = Color(if (isDark) skin.darkText else skin.lightText)
    val borderColor = Color(if (isDark) skin.darkBorder else skin.lightBorder)
    val accentColor = Color(skin.accent)

    val focusedIndex = blocks.indexOfFirst { it.id == focusedBlockId }.let { if (it >= 0) it else blocks.lastIndex }
    val focusedBlock = blocks.getOrNull(focusedIndex)

    fun shareFile(file: File, mime: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun handleBackspaceAtLineStart(index: Int) {
        val blk = blocks.getOrNull(index) ?: return
        if (blk.type == BlockType.CHECKLIST || blk.type == BlockType.BULLET || blk.type == BlockType.NUMBERED) {
            pushUndo()
            blocks[index] = blk.copy(type = BlockType.PARAGRAPH, checked = false)
            pendingFocusRequest = Triple(blk.id, 0, false)
            return
        }
        if (index <= 0) return

        // Find nearest previous textual block to merge into
        var prevIdx = index - 1
        while (prevIdx >= 0 && !blocks[prevIdx].type.isTextual()) {
            prevIdx--
        }
        if (prevIdx < 0) return

        pushUndo()
        val prev = blocks[prevIdx]
        val joinOffset = prev.text.length
        blocks[prevIdx] = prev.copy(text = prev.text + blk.text)
        // Transfer focus FIRST and defer removing blk until after IME InputConnection moves to prev (prevents keyboard close/reopen!)
        focusedBlockId = prev.id
        pendingFocusRequest = Triple(prev.id, joinOffset, false)
        focusRequesters[prev.id]?.let { runCatching { it.requestFocus() } }
        pendingRemoveBlockId = blk.id
    }

    Scaffold(
        containerColor = bgColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = bgColor,
                    titleContentColor = fgColor,
                    navigationIconContentColor = fgColor,
                    actionIconContentColor = fgColor
                ),
                navigationIcon = {
                    IconButton(onClick = { exitEditor() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    val folderName = folders.firstOrNull { it.id == note.folderId }?.name ?: "Uncategorized"
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showFolderDialog = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Folder, null, tint = accentColor, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(folderName, fontSize = 12.sp, color = accentColor, fontWeight = FontWeight.Medium)
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (undoHistory.isNotEmpty()) {
                                redoHistory.add(blocks.toList())
                                val prev = undoHistory.removeAt(undoHistory.lastIndex)
                                blocks.clear()
                                blocks.addAll(prev)
                            }
                        },
                        enabled = undoHistory.isNotEmpty()
                    ) { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo") }

                    IconButton(
                        onClick = {
                            if (redoHistory.isNotEmpty()) {
                                undoHistory.add(blocks.toList())
                                val next = redoHistory.removeAt(redoHistory.lastIndex)
                                blocks.clear()
                                blocks.addAll(next)
                            }
                        },
                        enabled = redoHistory.isNotEmpty()
                    ) { Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo") }

                    IconButton(onClick = { showSkinsSheet = true }) {
                        Icon(Icons.Default.Palette, contentDescription = "Skins")
                    }

                    Box {
                        IconButton(onClick = { showShareMenu = true }) {
                            Icon(Icons.Default.Share, contentDescription = "Export & Share")
                        }
                        DropdownMenu(expanded = showShareMenu, onDismissRequest = { showShareMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Share as Long Image (.png)") },
                                onClick = {
                                    showShareMenu = false
                                    scope.launch {
                                        runCatching {
                                            val png = vm.backupManager.renderNoteToLongPngCache(
                                                note.copy(blocksJson = NoteBlock.listToJsonString(blocks)),
                                                isDark
                                            )
                                            shareFile(png, "image/png", "Share NoteX Card")
                                        }.onFailure { vm.postMessage("Export failed: ${it.message}") }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export Markdown (.md / .zip)") },
                                onClick = {
                                    showShareMenu = false
                                    scope.launch {
                                        runCatching {
                                            val (file, mime) = vm.backupManager.exportSingleNoteBundleToCache(
                                                note.copy(blocksJson = NoteBlock.listToJsonString(blocks))
                                            )
                                            shareFile(file, mime, "Export Markdown")
                                        }.onFailure { vm.postMessage("Export failed: ${it.message}") }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copy as Markdown") },
                                onClick = {
                                    showShareMenu = false
                                    val md = MarkdownConverter.noteToMarkdown(
                                        note.copy(blocksJson = NoteBlock.listToJsonString(blocks)),
                                        mediaMap
                                    )
                                    clipboard.setText(AnnotatedString(md))
                                    vm.postMessage("Markdown copied to clipboard!")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share as Plain Text") },
                                onClick = {
                                    showShareMenu = false
                                    val txt = MarkdownConverter.noteToPlainText(
                                        note.copy(blocksJson = NoteBlock.listToJsonString(blocks))
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, txt)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Note Text"))
                                }
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.PushPin, null) },
                                text = { Text(if (note.pinned) "Unpin" else "Pin to top") },
                                onClick = { note = note.copy(pinned = !note.pinned); showMoreMenu = false }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(if (note.favorite) Icons.Default.Star else Icons.Default.StarBorder, null) },
                                text = { Text(if (note.favorite) "Remove favorite" else "Favorite") },
                                onClick = { note = note.copy(favorite = !note.favorite); showMoreMenu = false }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(if (note.hidden) Icons.Default.Visibility else Icons.Default.VisibilityOff, null) },
                                text = { Text(if (note.hidden) "Move out of Hidden Vault" else "Make Private (Hide)") },
                                onClick = {
                                    note = note.copy(hidden = !note.hidden)
                                    showMoreMenu = false
                                    vm.postMessage(if (note.hidden) "Moved to Hidden Vault" else "Moved back to Notes")
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Alarm, null) },
                                text = { Text("Set Reminder") },
                                onClick = { showMoreMenu = false; showReminderDialog = true }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.AccountTree, null) },
                                text = { Text("Convert to Mind Map") },
                                onClick = {
                                    showMoreMenu = false
                                    val mm = MarkdownConverter.blocksToMindMap(note.title, blocks)
                                    val mmNote = note.copy(
                                        kind = NoteKind.MIND_MAP.name,
                                        mindMapJson = mm.toJsonString(),
                                        blocksJson = NoteBlock.listToJsonString(blocks)
                                    )
                                    vm.saveNoteEdits(mmNote, blocks.toList(), mm)
                                    onOpenMindMap(mmNote)
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.History, null) },
                                text = { Text("Version History") },
                                onClick = {
                                    showMoreMenu = false
                                    scope.launch {
                                        snapshots = vm.getSnapshots(note.id)
                                        showHistoryDialog = true
                                    }
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                                text = { Text("Move to Trash", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showMoreMenu = false
                                    vm.moveNotesToTrash(setOf(note.id))
                                    onBack()
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                if (isRecording) {
                    Surface(color = NoteXPalette.MiCharcoal, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                String.format(Locale.US, "Recording %02d:%02d", recordSeconds / 60, recordSeconds % 60),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.width(12.dp))
                            LinearProgressIndicator(
                                progress = { recordAmplitude },
                                color = NoteXPalette.MiYellow,
                                trackColor = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(10.dp))
                            Button(onClick = { stopAndSaveRecording() }) {
                                Icon(Icons.Default.Stop, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save")
                            }
                        }
                    }
                }

                // Xiaomi Notes Bottom Toolbar
                Surface(
                    color = if (isDark) Color(0xFF1A1A1A) else Color(0xFFF3F1EA),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        IconButton(onClick = {
                            pushUndo()
                            val cur = blocks.getOrNull(focusedIndex)
                            if (cur != null && cur.type == BlockType.PARAGRAPH && cur.text.isBlank()) {
                                blocks[focusedIndex] = cur.copy(type = BlockType.CHECKLIST, checked = false)
                                pendingFocusRequest = Triple(cur.id, 0, false)
                            } else {
                                val nb = NoteBlock(type = BlockType.CHECKLIST, checked = false)
                                blocks.add((focusedIndex + 1).coerceAtMost(blocks.size), nb)
                                focusedBlockId = nb.id
                                pendingFocusRequest = Triple(nb.id, 0, false)
                            }
                        }) {
                            Icon(Icons.Default.CheckBox, contentDescription = "Checklist", tint = accentColor)
                        }

                        IconButton(onClick = { showFormatSheet = true }) {
                            Icon(Icons.Default.TextFields, contentDescription = "Text Style (Aa)", tint = fgColor)
                        }

                        IconButton(onClick = { mediaPickerLauncher.launch("image/*") }) {
                            Icon(Icons.Default.Image, contentDescription = "Image or GIF", tint = fgColor)
                        }

                        IconButton(onClick = {
                            if (isRecording) {
                                stopAndSaveRecording()
                            } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                startRecording()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = "Voice Memo",
                                tint = if (isRecording) Color(0xFFEF4444) else fgColor
                            )
                        }

                        IconButton(onClick = { onOpenDoodle(null, null) }) {
                            Icon(Icons.Default.Brush, contentDescription = "Doodle", tint = fgColor)
                        }

                        IconButton(onClick = {
                            val mm = MarkdownConverter.blocksToMindMap(note.title, blocks)
                            val mmNote = note.copy(
                                kind = NoteKind.MIND_MAP.name,
                                mindMapJson = mm.toJsonString(),
                                blocksJson = NoteBlock.listToJsonString(blocks)
                            )
                            vm.saveNoteEdits(mmNote, blocks.toList(), mm)
                            onOpenMindMap(mmNote)
                        }) {
                            Icon(Icons.Default.AccountTree, contentDescription = "Mind Map", tint = fgColor)
                        }

                        IconButton(onClick = {
                            pushUndo()
                            val nb = NoteBlock(type = BlockType.QUOTE)
                            blocks.add((focusedIndex + 1).coerceAtMost(blocks.size), nb)
                            focusedBlockId = nb.id
                            pendingFocusRequest = Triple(nb.id, 0, false)
                        }) {
                            Icon(Icons.Default.FormatQuote, contentDescription = "Excerpt", tint = fgColor)
                        }
                    }
                }
            }
        }
    ) { pad ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    // Fix #2: Clicking ANY empty part of body sends cursor to body and opens keyboard!
                    focusBodyEndOrAppend()
                }
        ) {
            if (skin.pattern != SkinPattern.NONE) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineCol = borderColor.copy(alpha = 0.55f)
                    if (skin.pattern == SkinPattern.LINED) {
                        var y = 140f
                        while (y < size.height) {
                            drawLine(lineCol, Offset(36f, y), Offset(size.width - 36f, y), 1.5f)
                            y += 68f
                        }
                    } else if (skin.pattern == SkinPattern.DOTS) {
                        var y = 40f
                        while (y < size.height) {
                            var x = 40f
                            while (x < size.width) {
                                drawCircle(lineCol, radius = 2.2f, center = Offset(x, y))
                                x += 48f
                            }
                            y += 48f
                        }
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Title & Metadata Header
                item(key = "header") {
                    BasicTextField(
                        value = note.title,
                        onValueChange = { note = note.copy(title = it) },
                        textStyle = TextStyle(
                            color = fgColor,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(accentColor),
                        decorationBox = { inner ->
                            if (note.title.isEmpty()) {
                                Text("Title", color = fgColor.copy(alpha = 0.35f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            }
                            inner()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(Date(note.updatedAt))}  |  $wordCount words • $charCount chars",
                        color = fgColor.copy(alpha = 0.5f),
                        fontSize = 11.5.sp
                    )
                    Spacer(Modifier.height(8.dp))
                }

                // Rich Blocks
                itemsIndexed(blocks, key = { _, b -> b.id }) { index, blk ->
                    val fr = focusRequesters.getOrPut(blk.id) { FocusRequester() }
                    val pendingCursorForThis = if (pendingFocusRequest?.first == blk.id) pendingFocusRequest?.second else null
                    val numberedOrdinal = if (blk.type == BlockType.NUMBERED) {
                        var num = 1
                        for (k in index - 1 downTo 0) {
                            if (blocks[k].type == BlockType.NUMBERED) num++ else break
                        }
                        num
                    } else 0

                    BlockRowItem(
                        block = blk,
                        index = index,
                        numberedOrdinal = numberedOrdinal,
                        focusRequester = fr,
                        requestedCursorOffset = pendingCursorForThis,
                        fgColor = fgColor,
                        accentColor = accentColor,
                        borderColor = borderColor,
                        mediaMap = mediaMap,
                        vm = vm,
                        onFocus = { focusedBlockId = blk.id },
                        onUpdate = { updated ->
                            blocks[index] = updated
                            if (updated.type == BlockType.CHECKLIST && settings.autoSortChecked && updated.checked != blk.checked) {
                                val firstChkIdx = blocks.indexOfFirst { it.type == BlockType.CHECKLIST }
                                val lastChkIdx = blocks.indexOfLast { it.type == BlockType.CHECKLIST }
                                val slice = blocks.subList(firstChkIdx, lastChkIdx + 1)
                                val checked = slice.filter { it.checked }
                                val unchecked = slice.filter { !it.checked }
                                if (checked.isNotEmpty() && unchecked.isNotEmpty() && slice.all { it.type == BlockType.CHECKLIST }) {
                                    for (k in firstChkIdx..lastChkIdx) blocks.removeAt(firstChkIdx)
                                    blocks.addAll(firstChkIdx, unchecked + checked)
                                }
                            }
                        },
                        onEnterSplit = { textBefore, textAfter ->
                            pushUndo()
                            if ((blk.type == BlockType.CHECKLIST || blk.type == BlockType.BULLET || blk.type == BlockType.NUMBERED) &&
                                textBefore.isBlank() && textAfter.isBlank()
                            ) {
                                // Pressing Enter on an empty checkbox/bullet/numbered line converts it to a normal paragraph
                                blocks[index] = blk.copy(type = BlockType.PARAGRAPH, checked = false, text = "")
                                focusedBlockId = blk.id
                                pendingFocusRequest = Triple(blk.id, 0, false)
                            } else {
                                blocks[index] = blk.copy(text = textBefore)
                                val nextType = when (blk.type) {
                                    BlockType.CHECKLIST -> BlockType.CHECKLIST
                                    BlockType.BULLET -> BlockType.BULLET
                                    BlockType.NUMBERED -> BlockType.NUMBERED
                                    else -> BlockType.PARAGRAPH
                                }
                                val nb = NoteBlock(type = nextType, indent = blk.indent, text = textAfter)
                                blocks.add(index + 1, nb)
                                focusedBlockId = nb.id
                                pendingFocusRequest = Triple(nb.id, 0, false)
                            }
                        },
                        onBackspaceAtStart = { handleBackspaceAtLineStart(index) },
                        onDeleteBlock = {
                            if (blocks.size > 1) {
                                pushUndo()
                                blocks.removeAt(index)
                            }
                        },
                        onOpenLightbox = { f -> lightboxMediaFile = f },
                        onEditDoodle = { b -> onOpenDoodle(b.id, b.strokesJson) },
                        onInsertOcrText = { ocr ->
                            pushUndo()
                            blocks.add(index + 1, NoteBlock(type = BlockType.QUOTE, text = ocr, sourceTitle = "OCR Extracted Text"))
                        }
                    )
                }

                // Tappable empty canvas footer so clicking anywhere below text focuses & opens keyboard
                item(key = "footer_tap_area") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                focusBodyEndOrAppend()
                            }
                    )
                }
            }
        }
    }

    // Skins Picker Sheet
    if (showSkinsSheet) {
        ModalBottomSheet(onDismissRequest = { showSkinsSheet = false }) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Note Paper Skins", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(NoteSkins.all) { s ->
                        val active = s.id == note.skinId
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                note = note.copy(skinId = s.id)
                                showSkinsSheet = false
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(if (isDark) s.darkBg else s.lightBg))
                                    .border(
                                        if (active) 3.dp else 1.dp,
                                        if (active) NoteXPalette.MiYellow else Color(s.lightBorder),
                                        RoundedCornerShape(14.dp)
                                    )
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(s.name, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Rich Formatting Drawer (Aa)
    if (showFormatSheet && focusedBlock != null) {
        ModalBottomSheet(onDismissRequest = { showFormatSheet = false }) {
            fun updateFocused(transform: (NoteBlock) -> NoteBlock) {
                val i = blocks.indexOfFirst { it.id == focusedBlock.id }
                if (i >= 0) {
                    pushUndo()
                    blocks[i] = transform(blocks[i])
                }
            }

            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text("Text Formatting", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val types = listOf(
                        "Body" to BlockType.PARAGRAPH,
                        "H1" to BlockType.HEADING1,
                        "H2" to BlockType.HEADING2,
                        "H3" to BlockType.HEADING3,
                        "Code" to BlockType.CODE
                    )
                    items(types) { (label, t) ->
                        val active = focusedBlock.type == t
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) NoteXPalette.MiYellow else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                updateFocused { it.copy(type = t) }
                            }
                        ) {
                            Text(
                                label,
                                color = if (active) NoteXPalette.MiCharcoal else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = { updateFocused { it.copy(bold = !it.bold) } }) {
                        Icon(Icons.Default.FormatBold, null, tint = if (focusedBlock.bold) NoteXPalette.MiYellow else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { updateFocused { it.copy(italic = !it.italic) } }) {
                        Icon(Icons.Default.FormatItalic, null, tint = if (focusedBlock.italic) NoteXPalette.MiYellow else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { updateFocused { it.copy(underline = !it.underline) } }) {
                        Icon(Icons.Default.FormatUnderlined, null, tint = if (focusedBlock.underline) NoteXPalette.MiYellow else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { updateFocused { it.copy(strike = !it.strike) } }) {
                        Icon(Icons.Default.FormatStrikethrough, null, tint = if (focusedBlock.strike) NoteXPalette.MiYellow else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { updateFocused { it.copy(type = if (it.type == BlockType.BULLET) BlockType.PARAGRAPH else BlockType.BULLET) } }) {
                        Icon(Icons.AutoMirrored.Filled.FormatListBulleted, null)
                    }
                    IconButton(onClick = { updateFocused { it.copy(type = if (it.type == BlockType.NUMBERED) BlockType.PARAGRAPH else BlockType.NUMBERED) } }) {
                        Icon(Icons.Default.FormatListNumbered, null)
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = { updateFocused { it.copy(align = TextAlignMode.LEFT) } }) {
                        Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, null, tint = if (focusedBlock.align == TextAlignMode.LEFT) NoteXPalette.MiYellow else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { updateFocused { it.copy(align = TextAlignMode.CENTER) } }) {
                        Icon(Icons.Default.FormatAlignCenter, null, tint = if (focusedBlock.align == TextAlignMode.CENTER) NoteXPalette.MiYellow else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { updateFocused { it.copy(align = TextAlignMode.RIGHT) } }) {
                        Icon(Icons.AutoMirrored.Filled.FormatAlignRight, null, tint = if (focusedBlock.align == TextAlignMode.RIGHT) NoteXPalette.MiYellow else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { updateFocused { it.copy(indent = (it.indent - 1).coerceAtLeast(0)) } }) {
                        Icon(Icons.AutoMirrored.Filled.FormatIndentDecrease, null)
                    }
                    IconButton(onClick = { updateFocused { it.copy(indent = (it.indent + 1).coerceAtMost(3)) } }) {
                        Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, null)
                    }
                    IconButton(onClick = {
                        pushUndo()
                        blocks.add((focusedIndex + 1).coerceAtMost(blocks.size), NoteBlock(type = BlockType.DIVIDER))
                        showFormatSheet = false
                    }) {
                        Icon(Icons.Default.HorizontalRule, null)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Text Color", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FORMAT_TEXT_COLORS.forEach { hex ->
                        val c = parseHexColorOrNull(hex) ?: MaterialTheme.colorScheme.onSurface
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(if (hex == null) MaterialTheme.colorScheme.surfaceVariant else c)
                                .border(
                                    if (focusedBlock.textColorHex == hex) 2.5.dp else 1.dp,
                                    if (focusedBlock.textColorHex == hex) NoteXPalette.MiYellow else MaterialTheme.colorScheme.outline,
                                    CircleShape
                                )
                                .clickable { updateFocused { it.copy(textColorHex = hex) } }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Highlight", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FORMAT_HIGHLIGHT_COLORS.forEach { hex ->
                        val c = parseHexColorOrNull(hex) ?: Color.Transparent
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    if (focusedBlock.highlightHex == hex) 2.5.dp else 1.dp,
                                    if (focusedBlock.highlightHex == hex) NoteXPalette.MiYellow else MaterialTheme.colorScheme.outline,
                                    CircleShape
                                )
                                .clickable { updateFocused { it.copy(highlightHex = hex) } }
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Folder Picker Dialog
    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text("Choose Folder") },
            text = {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { note = note.copy(folderId = "uncategorized"); showFolderDialog = false }
                            .padding(vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Folder, null, tint = NoteXPalette.MutedSlate)
                        Spacer(Modifier.width(10.dp))
                        Text("Uncategorized")
                    }
                    folders.forEach { f ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { note = note.copy(folderId = f.id); showFolderDialog = false }
                                .padding(vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.Folder, null, tint = parseHexColorOrNull(f.colorHex) ?: NoteXPalette.MiYellow)
                            Spacer(Modifier.width(10.dp))
                            Text(f.name)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFolderDialog = false }) { Text("Close") } }
        )
    }

    // Version History Dialog
    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("Note Version History") },
            text = {
                if (snapshots.isEmpty()) {
                    Text("No automatic snapshots saved yet for this note.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(snapshots) { snap ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pushUndo()
                                        note = note.copy(title = snap.title)
                                        blocks.clear()
                                        blocks.addAll(NoteBlock.listFromJsonString(snap.blocksJson))
                                        showHistoryDialog = false
                                        vm.postMessage("Restored snapshot!")
                                    }
                                    .padding(vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(snap.title.ifBlank { "Untitled" }, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
                                    Text(
                                        SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()).format(Date(snap.savedAt)),
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("Restore", color = NoteXPalette.MiYellowDeep, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHistoryDialog = false }) { Text("Close") } }
        )
    }

    // Quick Reminder Dialog
    if (showReminderDialog) {
        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            title = { Text("Set Note Reminder") },
            text = {
                val now = System.currentTimeMillis()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        vm.scheduleNoteReminder(note, now + 3600_000L)
                        showReminderDialog = false
                        vm.postMessage("Reminder set for 1 hour from now.")
                    }, modifier = Modifier.fillMaxWidth()) { Text("In 1 Hour") }
                    Button(onClick = {
                        vm.scheduleNoteReminder(note, now + 24 * 3600_000L)
                        showReminderDialog = false
                        vm.postMessage("Reminder set for tomorrow.")
                    }, modifier = Modifier.fillMaxWidth()) { Text("Tomorrow (Same Time)") }
                    if (note.reminderAt != null) {
                        TextButton(onClick = {
                            vm.scheduleNoteReminder(note, null)
                            showReminderDialog = false
                            vm.postMessage("Reminder cleared.")
                        }) { Text("Clear Reminder", color = MaterialTheme.colorScheme.error) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showReminderDialog = false }) { Text("Close") } }
        )
    }

    // Zoomable Fullscreen Image / Animated GIF Lightbox
    val lbFile = lightboxMediaFile
    if (lbFile != null) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offX by remember { mutableFloatStateOf(0f) }
        var offY by remember { mutableFloatStateOf(0f) }
        Dialog(
            onDismissRequest = { lightboxMediaFile = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 4f)
                            offX += pan.x
                            offY += pan.y
                        }
                    }
            ) {
                AsyncImage(
                    model = lbFile,
                    contentDescription = "Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offX, translationY = offY)
                )
                IconButton(
                    onClick = { lightboxMediaFile = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun BlockRowItem(
    block: NoteBlock,
    index: Int,
    numberedOrdinal: Int,
    focusRequester: FocusRequester,
    requestedCursorOffset: Int?,
    fgColor: Color,
    accentColor: Color,
    borderColor: Color,
    mediaMap: Map<String, MediaEntity>,
    vm: NoteXViewModel,
    onFocus: () -> Unit,
    onUpdate: (NoteBlock) -> Unit,
    onEnterSplit: (textBefore: String, textAfter: String) -> Unit,
    onBackspaceAtStart: () -> Unit,
    onDeleteBlock: () -> Unit,
    onOpenLightbox: (File) -> Unit,
    onEditDoodle: (NoteBlock) -> Unit,
    onInsertOcrText: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val startPad = (block.indent * 20).dp

    when (block.type) {
        BlockType.DIVIDER -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                HorizontalDivider(color = borderColor, thickness = 1.5.dp, modifier = Modifier.weight(1f))
                IconButton(onClick = onDeleteBlock, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, null, tint = fgColor.copy(alpha = 0.4f), modifier = Modifier.size(14.dp))
                }
            }
        }

        BlockType.IMAGE, BlockType.DOODLE -> {
            val media = block.mediaId?.let { mediaMap[it] }
            val file = remember(media?.id) { media?.let { vm.mediaVault.getMediaFile(it) } }
            var ocrBusy by remember { mutableStateOf(false) }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = borderColor.copy(alpha = 0.2f),
                border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    if (file != null && file.exists()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenLightbox(file) }
                        ) {
                            AsyncImage(
                                model = file,
                                contentDescription = block.mediaName,
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (media?.mimeType == "image/gif") {
                                Surface(
                                    color = NoteXPalette.MiCharcoal.copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        "GIF",
                                        color = NoteXPalette.MiYellow,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        BasicTextField(
                            value = block.caption.orEmpty(),
                            onValueChange = { onUpdate(block.copy(caption = it)) },
                            textStyle = TextStyle(color = fgColor.copy(alpha = 0.75f), fontSize = 12.sp),
                            decorationBox = { inner ->
                                if (block.caption.isNullOrEmpty()) {
                                    Text("Add caption...", color = fgColor.copy(alpha = 0.4f), fontSize = 12.sp)
                                }
                                inner()
                            },
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                        )
                        if (block.type == BlockType.DOODLE) {
                            TextButton(onClick = { onEditDoodle(block) }) {
                                Icon(Icons.Default.Edit, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit Sketch", fontSize = 12.sp)
                            }
                        } else if (block.mediaId != null) {
                            TextButton(
                                onClick = {
                                    ocrBusy = true
                                    scope.launch {
                                        runCatching {
                                            val text = vm.runOcrOnMedia(block.mediaId)
                                            ocrBusy = false
                                            if (text.isBlank()) {
                                                vm.postMessage("No readable text found in image.")
                                            } else {
                                                onUpdate(block.copy(ocrText = text))
                                                onInsertOcrText(text)
                                                vm.postMessage("Recognised text inserted!")
                                            }
                                        }.onFailure {
                                            ocrBusy = false
                                            vm.postMessage("OCR failed: ${it.message}")
                                        }
                                    }
                                },
                                enabled = !ocrBusy
                            ) {
                                Icon(Icons.Default.DocumentScanner, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (ocrBusy) "Reading..." else "Recognise Text", fontSize = 12.sp)
                            }
                        }
                        IconButton(onClick = onDeleteBlock, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.DeleteOutline, null, tint = fgColor.copy(alpha = 0.55f), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        BlockType.AUDIO -> {
            val media = block.mediaId?.let { mediaMap[it] }
            val file = remember(media?.id) { media?.let { vm.mediaVault.getMediaFile(it) } }
            VoiceMemoWidget(
                file = file,
                durationSec = block.durationSec,
                transcript = block.transcript.orEmpty(),
                fgColor = fgColor,
                accentColor = accentColor,
                borderColor = borderColor,
                onTranscriptChange = { onUpdate(block.copy(transcript = it)) },
                onDelete = onDeleteBlock
            )
        }

        else -> {
            val isCheck = block.type == BlockType.CHECKLIST
            val isQuote = block.type == BlockType.QUOTE
            val isCode = block.type == BlockType.CODE

            val textCol = parseHexColorOrNull(block.textColorHex) ?: fgColor
            val bgHighlight = parseHexColorOrNull(block.highlightHex) ?: Color.Transparent

            val fontSize = when (block.type) {
                BlockType.HEADING1 -> 21.sp
                BlockType.HEADING2 -> 18.sp
                BlockType.HEADING3 -> 16.sp
                BlockType.CODE -> 13.5.sp
                else -> 15.5.sp
            }
            val weight = when (block.type) {
                BlockType.HEADING1, BlockType.HEADING2, BlockType.HEADING3 -> FontWeight.Bold
                else -> if (block.bold) FontWeight.Bold else FontWeight.Normal
            }
            val deco = when {
                (isCheck && block.checked) || block.strike -> TextDecoration.LineThrough
                block.underline -> TextDecoration.Underline
                else -> TextDecoration.None
            }

            // Use zero-width sentinel so IME Backspace at start of ANY line fires onValueChange reliably!
            val useSentinel = index > 0 || block.type != BlockType.PARAGRAPH
            var tfv by remember(block.id) {
                val initial = if (useSentinel) SENTINEL + block.text else block.text
                mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
            }
            // Track the latest text emitted by THIS field so stale recompositions never overwrite fast typing or jump the cursor
            var lastEmittedText by remember(block.id) { mutableStateOf(block.text) }

            // Sync ONLY genuinely external text changes (Undo/Redo, snapshot restore, backspace merge) or explicit cursor requests
            LaunchedEffect(block.text, requestedCursorOffset) {
                val isExternalChange = block.text != lastEmittedText
                val hasExplicitCursor = requestedCursorOffset != null
                if (!isExternalChange && !hasExplicitCursor) return@LaunchedEffect

                val expected = if (useSentinel) SENTINEL + block.text else block.text
                val offset = requestedCursorOffset?.let { off ->
                    val rawOff = if (off == Int.MAX_VALUE) block.text.length else off.coerceIn(0, block.text.length)
                    if (useSentinel) rawOff + 1 else rawOff
                }
                if (isExternalChange) {
                    lastEmittedText = block.text
                    val sel = offset ?: expected.length
                    tfv = TextFieldValue(expected, TextRange(sel.coerceIn(if (useSentinel) 1 else 0, expected.length)))
                } else if (offset != null) {
                    // Explicit cursor move on the already-current text
                    val curLen = tfv.text.length
                    val safeSel = offset.coerceIn(if (useSentinel) 1 else 0, curLen)
                    tfv = tfv.copy(selection = TextRange(safeSel))
                }
            }

            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = startPad)
                    .then(
                        if (isQuote) Modifier
                            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                            .padding(10.dp)
                        else if (isCode) Modifier
                            .background(borderColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(10.dp)
                        else Modifier
                    )
            ) {
                if (isCheck) {
                    Icon(
                        if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = "Checkbox",
                        tint = if (block.checked) accentColor else fgColor.copy(alpha = 0.55f),
                        modifier = Modifier
                            .padding(top = 2.dp, end = 8.dp)
                            .size(22.dp)
                            .clickable { onUpdate(block.copy(checked = !block.checked)) }
                    )
                } else if (block.type == BlockType.BULLET) {
                    Text("•", color = accentColor, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
                } else if (block.type == BlockType.NUMBERED) {
                    Text("$numberedOrdinal.", color = accentColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 8.dp, top = 1.dp))
                }

                BasicTextField(
                    value = tfv,
                    onValueChange = { incoming ->
                        // Check if Android IME Backspace deleted the leading sentinel!
                        if (useSentinel && !incoming.text.startsWith(SENTINEL)) {
                            onBackspaceAtStart()
                            return@BasicTextField
                        }

                        val cleanRaw = incoming.text.removePrefix(SENTINEL)
                        // Handle Enter key splitting line & moving cursor immediately to new line!
                        if (cleanRaw.contains('\n') && block.type != BlockType.CODE) {
                            val nlIdx = cleanRaw.indexOf('\n')
                            val before = cleanRaw.substring(0, nlIdx).replace("\n", "")
                            val after = cleanRaw.substring(nlIdx + 1).replace("\n", "")
                            lastEmittedText = before
                            tfv = TextFieldValue(
                                if (useSentinel) SENTINEL + before else before,
                                TextRange((if (useSentinel) 1 else 0) + before.length)
                            )
                            onEnterSplit(before, after)
                            return@BasicTextField
                        }

                        if (!useSentinel) {
                            // Keep IME TextFieldValue (selection & composing range) completely untouched
                            tfv = incoming
                        } else {
                            val minSel = 1
                            val needsClamp = incoming.selection.start < minSel || incoming.selection.end < minSel
                            tfv = if (needsClamp) {
                                incoming.copy(
                                    selection = TextRange(
                                        incoming.selection.start.coerceIn(minSel, incoming.text.length),
                                        incoming.selection.end.coerceIn(minSel, incoming.text.length)
                                    )
                                )
                            } else {
                                incoming
                            }
                        }
                        if (cleanRaw != lastEmittedText) {
                            lastEmittedText = cleanRaw
                            onUpdate(block.copy(text = cleanRaw))
                        }
                    },
                    textStyle = TextStyle(
                        color = if (isCheck && block.checked) fgColor.copy(alpha = 0.45f) else textCol,
                        background = bgHighlight,
                        fontSize = fontSize,
                        fontWeight = weight,
                        fontStyle = if (block.italic || isQuote) FontStyle.Italic else FontStyle.Normal,
                        fontFamily = if (isCode) FontFamily.Monospace else FontFamily.Default,
                        textDecoration = deco,
                        textAlign = when (block.align) {
                            TextAlignMode.LEFT -> TextAlign.Start
                            TextAlignMode.CENTER -> TextAlign.Center
                            TextAlignMode.RIGHT -> TextAlign.End
                        }
                    ),
                    cursorBrush = SolidColor(accentColor),
                    decorationBox = { inner ->
                        if (block.text.isEmpty()) {
                            val hint = when (block.type) {
                                BlockType.HEADING1, BlockType.HEADING2, BlockType.HEADING3 -> "Heading..."
                                BlockType.CHECKLIST -> "To-do item..."
                                BlockType.QUOTE -> "Excerpt / quote..."
                                BlockType.CODE -> "Code block..."
                                else -> if (index == 0) "Start typing..." else ""
                            }
                            if (hint.isNotEmpty()) {
                                Text(hint, color = fgColor.copy(alpha = 0.35f), fontSize = fontSize)
                            }
                        }
                        inner()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged { if (it.isFocused) onFocus() }
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.Backspace) {
                                val minStart = if (useSentinel) 1 else 0
                                if (tfv.selection.start <= minStart && tfv.selection.end <= minStart) {
                                    onBackspaceAtStart()
                                    return@onPreviewKeyEvent true
                                }
                            }
                            false
                        }
                )
            }
        }
    }
}

@Composable
private fun VoiceMemoWidget(
    file: File?,
    durationSec: Int,
    transcript: String,
    fgColor: Color,
    accentColor: Color,
    borderColor: Color,
    onTranscriptChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    var playing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(playing) {
        while (playing) {
            delay(150)
            val p = player
            if (p != null && p.duration > 0) {
                progress = (p.currentPosition.toFloat() / p.duration).coerceIn(0f, 1f)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { runCatching { player?.release() } }
    }

    fun togglePlay() {
        if (file == null || !file.exists()) return
        if (playing) {
            runCatching { player?.pause() }
            playing = false
        } else {
            val p = player ?: MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    playing = false
                    progress = 0f
                }
            }.also { player = it }
            runCatching {
                p.playbackParams = p.playbackParams.setSpeed(speed)
            }
            p.start()
            playing = true
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { togglePlay() },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                ) {
                    Icon(
                        if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = NoteXPalette.MiCharcoal
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Slider(
                        value = progress,
                        onValueChange = { v ->
                            progress = v
                            player?.let { if (it.duration > 0) it.seekTo((v * it.duration).toInt()) }
                        },
                        modifier = Modifier.height(24.dp)
                    )
                    Text(
                        String.format(Locale.US, "Voice Memo • %02d:%02d", durationSec / 60, durationSec % 60),
                        fontSize = 11.5.sp,
                        color = fgColor.copy(alpha = 0.7f)
                    )
                }
                TextButton(onClick = {
                    speed = when (speed) {
                        1f -> 1.5f
                        1.5f -> 2f
                        else -> 1f
                    }
                    runCatching {
                        if (playing) player?.let { it.playbackParams = it.playbackParams.setSpeed(speed) }
                    }
                }) {
                    Text("${speed}x", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.DeleteOutline, null, tint = fgColor.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                }
            }
            BasicTextField(
                value = transcript,
                onValueChange = onTranscriptChange,
                textStyle = TextStyle(color = fgColor.copy(alpha = 0.8f), fontSize = 12.5.sp),
                decorationBox = { inner ->
                    if (transcript.isEmpty()) {
                        Text("Add voice note label / transcript...", color = fgColor.copy(alpha = 0.4f), fontSize = 12.sp)
                    }
                    inner()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 4.dp, end = 4.dp)
            )
        }
    }
}
