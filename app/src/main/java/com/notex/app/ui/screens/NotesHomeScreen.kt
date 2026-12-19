package com.notex.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.notex.app.R
import com.notex.app.data.FolderEntity
import com.notex.app.data.MediaEntity
import com.notex.app.data.MediaVaultManager
import com.notex.app.data.NoteSummary
import com.notex.app.model.AppSettings
import com.notex.app.model.NoteKind
import com.notex.app.model.NoteSkins
import com.notex.app.model.SortMode
import com.notex.app.model.ThemeMode
import com.notex.app.model.ViewMode
import com.notex.app.model.parseHexColorOrNull
import com.notex.app.ui.theme.NoteXPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MediaFilter(val label: String) {
    ALL("All"),
    PINNED("Pinned"),
    IMAGES("GIFs & Images"),
    AUDIO("Voice"),
    DOODLES("Doodles"),
    MINDMAPS("Mind Maps"),
    CHECKLISTS("Checklists")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesHomeScreen(
    notes: List<NoteSummary>,
    folders: List<FolderEntity>,
    mediaMap: Map<String, MediaEntity>,
    mediaVault: MediaVaultManager,
    settings: AppSettings,
    onOpenNote: (NoteSummary) -> Unit,
    onCreateNote: (NoteKind, Boolean, String) -> Unit,
    onOpenDoodleQuick: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenHiddenVault: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenBackupSync: () -> Unit,
    onImportMarkdown: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSetSortMode: (SortMode) -> Unit,
    onCreateFolder: () -> Unit,
    onTogglePin: (Set<String>) -> Unit,
    onMoveToFolder: (Set<String>, String) -> Unit,
    onHideNotes: (Set<String>) -> Unit,
    onDuplicateNote: (String) -> Unit,
    onDeleteNotes: (Set<String>) -> Unit
) {
    val isDark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf("all") }
    var selectedFilter by remember { mutableStateOf(MediaFilter.ALL) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var fabExpanded by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showMoveFolderDialog by remember { mutableStateOf(false) }

    val gridState = rememberLazyStaggeredGridState()
    val listState = rememberLazyListState()

    fun isAtTop(): Boolean = if (settings.viewMode == ViewMode.GRID) {
        !gridState.canScrollBackward
    } else {
        !listState.canScrollBackward
    }

    // Reliable Xiaomi Notes pull-down gesture to unlock Hidden Vault
    var pullDownPx by remember { mutableFloatStateOf(0f) }
    val pullThreshold = 140f
    val pullProgress by animateFloatAsState(
        targetValue = (pullDownPx / pullThreshold).coerceIn(0f, 1f),
        label = "pullProgress"
    )

    fun releasePull() {
        if (pullDownPx >= pullThreshold) {
            pullDownPx = 0f
            onOpenHiddenVault()
        } else {
            pullDownPx = 0f
        }
    }

    val nestedScrollConn = remember(settings.viewMode) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && pullDownPx > 0f && source == NestedScrollSource.UserInput) {
                    val consumedY = maxOf(available.y, -pullDownPx)
                    pullDownPx = (pullDownPx + consumedY).coerceAtLeast(0f)
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput && isAtTop()) {
                    pullDownPx = (pullDownPx + available.y * 0.65f).coerceIn(0f, pullThreshold * 1.4f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullDownPx > 0f) releasePull()
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (pullDownPx > 0f) releasePull()
                return Velocity.Zero
            }
        }
    }

    // Zero-JSON-parse filtering on precomputed NoteEntity columns
    val visibleNotes = remember(notes, searchQuery, selectedFolderId, selectedFilter, settings.sortMode) {
        val q = searchQuery.trim().lowercase()
        notes.asSequence()
            .filter { it.deletedAt == null && !it.hidden }
            .filter { n ->
                when (selectedFolderId) {
                    "all" -> true
                    "uncategorized" -> n.folderId == "uncategorized"
                    else -> n.folderId == selectedFolderId
                }
            }
            .filter { n ->
                when (selectedFilter) {
                    MediaFilter.ALL -> true
                    MediaFilter.PINNED -> n.pinned
                    MediaFilter.IMAGES -> n.firstMediaId != null && !n.hasDoodle
                    MediaFilter.AUDIO -> n.hasAudio
                    MediaFilter.DOODLES -> n.hasDoodle
                    MediaFilter.MINDMAPS -> n.kind == NoteKind.MIND_MAP.name
                    MediaFilter.CHECKLISTS -> n.checklistTotal > 0
                }
            }
            .filter { n ->
                if (q.isEmpty()) true
                else n.title.lowercase().contains(q) ||
                    n.plainTextPreview.lowercase().contains(q) ||
                    n.tagsCsv.lowercase().contains(q)
            }
            .sortedWith(
                when (settings.sortMode) {
                    SortMode.UPDATED_DESC -> compareByDescending<NoteSummary> { it.pinned }.thenByDescending { it.updatedAt }
                    SortMode.CREATED_DESC -> compareByDescending<NoteSummary> { it.pinned }.thenByDescending { it.createdAt }
                    SortMode.TITLE_ASC -> compareByDescending<NoteSummary> { it.pinned }.thenBy { it.title.lowercase() }
                }
            )
            .toList()
    }

    val folderNameMap = remember(folders) { folders.associate { it.id to it.name } }
    val targetFolderForNew = if (selectedFolderId == "all") "uncategorized" else selectedFolderId

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConn)
            .pointerInput(settings.viewMode) {
                // Also handle slow finger release without fling + short non-scrollable lists!
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastY = down.position.y
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (pullDownPx > 0f) releasePull()
                            break
                        }
                        val dy = change.position.y - lastY
                        lastY = change.position.y
                        if (dy > 0f && isAtTop() && !change.isConsumed) {
                            pullDownPx = (pullDownPx + dy * 0.65f).coerceIn(0f, pullThreshold * 1.4f)
                        }
                    }
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pull-down Hidden Vault progress banner
            AnimatedVisibility(visible = pullProgress > 0.06f) {
                Surface(
                    color = NoteXPalette.MiCharcoal,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    ) {
                        CircularProgressIndicator(
                            progress = { pullProgress },
                            color = NoteXPalette.MiYellow,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (pullProgress >= 0.95f) "Release to unlock Hidden Vault"
                            else "Pull down to open Hidden Notes",
                            color = NoteXPalette.MiYellowBright,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Multi-select or Main Top Bar
            if (selectedIds.isNotEmpty()) {
                Surface(
                    color = NoteXPalette.MiCharcoal,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear selection", tint = Color.White)
                        }
                        Text("${selectedIds.size} selected", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onTogglePin(selectedIds); selectedIds = emptySet() }) {
                            Icon(Icons.Default.PushPin, contentDescription = "Pin", tint = NoteXPalette.MiYellow)
                        }
                        IconButton(onClick = { showMoveFolderDialog = true }) {
                            Icon(Icons.Default.Folder, contentDescription = "Move", tint = Color.White)
                        }
                        IconButton(onClick = { onHideNotes(selectedIds); selectedIds = emptySet() }) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = "Make Private", tint = Color.White)
                        }
                        if (selectedIds.size == 1) {
                            IconButton(onClick = { onDuplicateNote(selectedIds.first()); selectedIds = emptySet() }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = Color.White)
                            }
                        }
                        IconButton(onClick = { onDeleteNotes(selectedIds); selectedIds = emptySet() }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Trash", tint = Color(0xFFFCA5A5))
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 4.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.notex_ribbon),
                        contentDescription = "NoteX",
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("NoteX", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${visibleNotes.size} notes",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onOpenHiddenVault) {
                        Icon(Icons.Default.Lock, contentDescription = "Hidden Notes Vault", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onToggleViewMode) {
                        Icon(
                            if (settings.viewMode == ViewMode.GRID) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            contentDescription = "Toggle Grid/List"
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Last modified") },
                                onClick = { onSetSortMode(SortMode.UPDATED_DESC); showSortMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Date created") },
                                onClick = { onSetSortMode(SortMode.CREATED_DESC); showSortMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Title A–Z") },
                                onClick = { onSetSortMode(SortMode.TITLE_ASC); showSortMenu = false }
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.CloudUpload, null) },
                                text = { Text("Backup, Sync & Storage (₹0)") },
                                onClick = { showMoreMenu = false; onOpenBackupSync() }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.UploadFile, null) },
                                text = { Text("Import .md / .txt files") },
                                onClick = { showMoreMenu = false; onImportMarkdown() }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.AutoAwesome, null) },
                                text = { Text("Templates Gallery") },
                                onClick = { showMoreMenu = false; onOpenTemplates() }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.DeleteOutline, null) },
                                text = { Text("Recycle Bin (Trash)") },
                                onClick = { showMoreMenu = false; onOpenTrash() }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                text = { Text("Settings & Security") },
                                onClick = { showMoreMenu = false; onOpenBackupSync() }
                            )
                        }
                    }
                }
            }

            // Search bar (Xiaomi Notes rounded pill)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search notes, checklists, #tags...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    focusedBorderColor = NoteXPalette.MiYellow,
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            )

            // Folder Quick-Selection Sliding Bar
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FolderPill(
                        label = "All",
                        selected = selectedFolderId == "all",
                        dotColor = NoteXPalette.MiYellow,
                        onClick = { selectedFolderId = "all" }
                    )
                }
                item {
                    FolderPill(
                        label = "Uncategorized",
                        selected = selectedFolderId == "uncategorized",
                        dotColor = NoteXPalette.MutedSlate,
                        onClick = { selectedFolderId = "uncategorized" }
                    )
                }
                items(folders, key = { it.id }) { f ->
                    FolderPill(
                        label = f.name,
                        selected = selectedFolderId == f.id,
                        dotColor = parseHexColorOrNull(f.colorHex) ?: NoteXPalette.MiYellow,
                        onClick = { selectedFolderId = f.id }
                    )
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onCreateFolder() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Folder", fontSize = 12.5.sp)
                        }
                    }
                }
            }

            // Media & Type Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(MediaFilter.entries) { f ->
                    val active = selectedFilter == f
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) NoteXPalette.MiYellow.copy(alpha = 0.22f) else Color.Transparent,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (active) NoteXPalette.MiYellow else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedFilter = f }
                    ) {
                        Text(
                            text = f.label,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) NoteXPalette.MiYellowDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (visibleNotes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.notex_ribbon),
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            alpha = 0.75f
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("No notes here yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Tap + to create a Note, Checklist, Mind Map, or Doodle",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (settings.viewMode == ViewMode.GRID) {
                LazyVerticalStaggeredGrid(
                    state = gridState,
                    columns = StaggeredGridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalItemSpacing = 10.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visibleNotes, key = { it.id }, contentType = { "note_card" }) { note ->
                        NoteCard(
                            note = note,
                            isGrid = true,
                            isDark = isDark,
                            isSelected = note.id in selectedIds,
                            folderName = folderNameMap[note.folderId],
                            mediaMap = mediaMap,
                            mediaVault = mediaVault,
                            onClick = {
                                if (selectedIds.isNotEmpty()) {
                                    selectedIds = if (note.id in selectedIds) selectedIds - note.id else selectedIds + note.id
                                } else {
                                    onOpenNote(note)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (note.id in selectedIds) selectedIds - note.id else selectedIds + note.id
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visibleNotes, key = { it.id }, contentType = { "note_row" }) { note ->
                        NoteCard(
                            note = note,
                            isGrid = false,
                            isDark = isDark,
                            isSelected = note.id in selectedIds,
                            folderName = folderNameMap[note.folderId],
                            mediaMap = mediaMap,
                            mediaVault = mediaVault,
                            onClick = {
                                if (selectedIds.isNotEmpty()) {
                                    selectedIds = if (note.id in selectedIds) selectedIds - note.id else selectedIds + note.id
                                } else {
                                    onOpenNote(note)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (note.id in selectedIds) selectedIds - note.id else selectedIds + note.id
                            }
                        )
                    }
                }
            }
        }

        // Tap + to create a standard Text Note immediately; Hold (long-press) + for creation menu
        val haptics = LocalHapticFeedback.current
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
        ) {
            AnimatedVisibility(visible = fabExpanded) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FabMenuItem("Templates", Icons.Default.AutoAwesome) {
                        fabExpanded = false; onOpenTemplates()
                    }
                    FabMenuItem("Quick Doodle", Icons.Default.Brush) {
                        fabExpanded = false; onOpenDoodleQuick()
                    }
                    FabMenuItem("Mind Map", Icons.Default.AccountTree) {
                        fabExpanded = false; onCreateNote(NoteKind.MIND_MAP, false, targetFolderForNew)
                    }
                    FabMenuItem("Checklist", Icons.Default.CheckBox) {
                        fabExpanded = false; onCreateNote(NoteKind.NOTE, true, targetFolderForNew)
                    }
                    FabMenuItem("Text Note", Icons.Default.EditNote) {
                        fabExpanded = false; onCreateNote(NoteKind.NOTE, false, targetFolderForNew)
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = NoteXPalette.MiYellow,
                contentColor = NoteXPalette.MiCharcoal,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = {
                            if (fabExpanded) {
                                fabExpanded = false
                            } else {
                                onCreateNote(NoteKind.NOTE, false, targetFolderForNew)
                            }
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            fabExpanded = !fabExpanded
                        }
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (fabExpanded) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "New Note (hold for options)"
                    )
                }
            }
        }
    }

    if (showMoveFolderDialog) {
        AlertDialog(
            onDismissRequest = { showMoveFolderDialog = false },
            title = { Text("Move to Folder") },
            text = {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onMoveToFolder(selectedIds, "uncategorized")
                                selectedIds = emptySet()
                                showMoveFolderDialog = false
                            }
                            .padding(vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = NoteXPalette.MutedSlate)
                        Spacer(Modifier.width(12.dp))
                        Text("Uncategorized")
                    }
                    folders.forEach { f ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onMoveToFolder(selectedIds, f.id)
                                    selectedIds = emptySet()
                                    showMoveFolderDialog = false
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                tint = parseHexColorOrNull(f.colorHex) ?: NoteXPalette.MiYellow
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(f.name)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMoveFolderDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun FabMenuItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 3.dp
        ) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = NoteXPalette.MiCharcoal,
            contentColor = NoteXPalette.MiYellow
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun FolderPill(
    label: String,
    selected: Boolean,
    dotColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) NoteXPalette.MiYellow else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (selected) NoteXPalette.MiCharcoal else dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) NoteXPalette.MiCharcoal else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: NoteSummary,
    isGrid: Boolean,
    isDark: Boolean,
    isSelected: Boolean,
    folderName: String?,
    mediaMap: Map<String, MediaEntity>,
    mediaVault: MediaVaultManager,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val skin = NoteSkins.byId(note.skinId)
    val bg = Color(if (isDark) skin.darkCardBg else skin.lightCardBg)
    val fg = Color(if (isDark) skin.darkText else skin.lightText)
    val borderColor = if (isSelected) NoteXPalette.MiYellow else Color(if (isDark) skin.darkBorder else skin.lightBorder)

    val firstMedia = note.firstMediaId?.let { mediaMap[it] }
    val firstMediaFile = remember(firstMedia?.id) {
        firstMedia?.let { mediaVault.getMediaFile(it) }
    }
    val dateLabel = remember(note.updatedAt) {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(note.updatedAt))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = androidx.compose.foundation.BorderStroke(if (isSelected) 2.5.dp else 1.dp, borderColor),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            if (firstMediaFile != null && firstMediaFile.exists()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 90.dp, max = if (isGrid) 145.dp else 170.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    AsyncImage(
                        model = remember(firstMediaFile.absolutePath) {
                            ImageRequest.Builder(context)
                                .data(firstMediaFile)
                                .size(480)
                                .build()
                        },
                        contentDescription = firstMedia?.originalName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (firstMedia?.mimeType == "image/gif") {
                        Surface(
                            color = NoteXPalette.MiCharcoal.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                        ) {
                            Text(
                                "GIF",
                                color = NoteXPalette.MiYellow,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(9.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (note.pinned) {
                    Icon(
                        Icons.Default.PushPin,
                        contentDescription = "Pinned",
                        tint = Color(skin.accent),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                if (note.kind == NoteKind.MIND_MAP.name) {
                    Icon(
                        Icons.Default.AccountTree,
                        contentDescription = "Mind Map",
                        tint = Color(skin.accent),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = note.title.ifBlank { "Untitled" },
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            if (note.plainTextPreview.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = note.plainTextPreview,
                    color = fg.copy(alpha = 0.72f),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = if (isGrid) 4 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (note.checklistTotal > 0) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { note.checklistDone.toFloat() / note.checklistTotal.coerceAtLeast(1) },
                    color = Color(skin.accent),
                    trackColor = fg.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = dateLabel,
                    color = fg.copy(alpha = 0.52f),
                    fontSize = 11.sp
                )
                if (folderName != null) {
                    Text(
                        text = "• $folderName",
                        color = Color(skin.accent),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (note.hasAudio) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = Color(skin.accent), modifier = Modifier.size(13.dp))
                }
                if (note.hasDoodle) {
                    Icon(Icons.Default.Brush, contentDescription = null, tint = Color(skin.accent), modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}
