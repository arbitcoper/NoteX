package com.notex.app.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notex.app.data.MediaEntity
import com.notex.app.data.MediaVaultManager
import com.notex.app.data.NoteSummary
import com.notex.app.model.AppSettings
import com.notex.app.model.ThemeMode
import com.notex.app.ui.theme.NoteXPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    notes: List<NoteSummary>,
    onBack: () -> Unit,
    onRestore: (Set<String>) -> Unit,
    onDeleteForever: (Set<String>) -> Unit,
    onEmptyTrash: () -> Unit
) {
    val trashed = remember(notes) {
        notes.filter { it.deletedAt != null }.sortedByDescending { it.deletedAt }
    }
    var confirmEmpty by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recycle Bin (${trashed.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (trashed.isNotEmpty()) {
                        TextButton(onClick = { confirmEmpty = true }) {
                            Text("Empty", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Notes in Recycle Bin are automatically deleted after 30 days.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            if (trashed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(48.dp), tint = NoteXPalette.MutedSlate)
                        Spacer(Modifier.height(8.dp))
                        Text("Recycle Bin is empty")
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(trashed, key = { it.id }) { note ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(note.title.ifBlank { "Untitled" }, fontWeight = FontWeight.SemiBold)
                                    if (note.plainTextPreview.isNotBlank()) {
                                        Text(
                                            note.plainTextPreview,
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "Deleted ${SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(note.deletedAt ?: note.updatedAt))}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onRestore(setOf(note.id)) }) {
                                    Icon(Icons.Default.RestoreFromTrash, contentDescription = "Restore", tint = NoteXPalette.MiYellowDeep)
                                }
                                IconButton(onClick = { onDeleteForever(setOf(note.id)) }) {
                                    Icon(Icons.Default.DeleteForever, contentDescription = "Delete forever", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Empty Recycle Bin?") },
            text = { Text("All ${trashed.size} deleted notes will be permanently removed and unreferenced media freed.") },
            confirmButton = {
                TextButton(onClick = { onEmptyTrash(); confirmEmpty = false }) {
                    Text("Empty Forever", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenVaultScreen(
    notes: List<NoteSummary>,
    mediaMap: Map<String, MediaEntity>,
    mediaVault: MediaVaultManager,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenNote: (NoteSummary) -> Unit,
    onCreateHiddenNote: () -> Unit,
    onUnhideNote: (String) -> Unit,
    onTrashNote: (String) -> Unit
) {
    val isDark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val hiddenNotes = remember(notes) {
        notes.filter { it.deletedAt == null && it.hidden }.sortedByDescending { it.updatedAt }
    }

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = NoteXPalette.MiYellow, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Hidden Vault (${hiddenNotes.size})")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateHiddenNote,
                containerColor = NoteXPalette.MiYellow,
                contentColor = NoteXPalette.MiCharcoal
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Hidden Note")
            }
        }
    ) { pad ->
        if (hiddenNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                    Icon(Icons.Default.Lock, null, modifier = Modifier.size(48.dp), tint = NoteXPalette.MiYellow)
                    Spacer(Modifier.height(10.dp))
                    Text("No hidden notes yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tap + to write a private note, or hide any note from its menu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
            ) {
                items(hiddenNotes, key = { it.id }) { note ->
                    Column {
                        NoteCard(
                            note = note,
                            isGrid = false,
                            isDark = isDark,
                            isSelected = false,
                            folderName = "Private",
                            mediaMap = mediaMap,
                            mediaVault = mediaVault,
                            onClick = { onOpenNote(note) },
                            onLongClick = {}
                        )
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { onUnhideNote(note.id) }) {
                                Icon(Icons.Default.Visibility, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Unhide")
                            }
                            TextButton(onClick = { onTrashNote(note.id) }) {
                                Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(4.dp))
                                Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
