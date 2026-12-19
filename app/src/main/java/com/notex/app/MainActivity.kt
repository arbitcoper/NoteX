package com.notex.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.notex.app.data.MediaEntity
import com.notex.app.data.NoteEntity
import com.notex.app.model.BlockType
import com.notex.app.model.MainTab
import com.notex.app.model.NoteBlock
import com.notex.app.model.NoteKind
import com.notex.app.ui.components.HiddenVaultAuthDialog
import com.notex.app.ui.components.NewFolderDialog
import com.notex.app.ui.components.QuickNoteToolboxSheet
import com.notex.app.ui.components.TemplatesBottomSheet
import com.notex.app.ui.screens.BackupSyncScreen
import com.notex.app.ui.screens.DoodleScreen
import com.notex.app.ui.screens.HiddenVaultScreen
import com.notex.app.ui.screens.MindMapScreen
import com.notex.app.ui.screens.NoteEditorScreen
import com.notex.app.ui.screens.NotesHomeScreen
import com.notex.app.ui.screens.TasksScreen
import com.notex.app.ui.screens.TrashScreen
import com.notex.app.ui.theme.NoteXPalette
import com.notex.app.ui.theme.NoteXTheme
import com.notex.app.ui.viewmodel.NoteXViewModel
import com.notex.app.utils.MarkdownConverter
import kotlinx.coroutines.launch

sealed class ScreenRoute {
    data object Home : ScreenRoute()
    data class Editor(val note: NoteEntity) : ScreenRoute()
    data class MindMap(val note: NoteEntity) : ScreenRoute()
    data class Doodle(
        val returnToNote: NoteEntity?,
        val editBlockId: String?,
        val initialStrokesJson: String?
    ) : ScreenRoute()
    data object HiddenVault : ScreenRoute()
    data object Trash : ScreenRoute()
    data object BackupSync : ScreenRoute()
}

class MainActivity : AppCompatActivity() {
    private val vm: NoteXViewModel by viewModels()
    private val incomingIntentState = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingIntentState.value = intent

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val settings by vm.settings.collectAsState()
            NoteXTheme(themeMode = settings.theme) {
                NoteXRootApp(
                    vm = vm,
                    pendingIntent = incomingIntentState.value,
                    onConsumedIntent = { incomingIntentState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        incomingIntentState.value = intent
    }
}

@Composable
private fun NoteXRootApp(
    vm: NoteXViewModel,
    pendingIntent: Intent?,
    onConsumedIntent: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by vm.settings.collectAsState()
    val statusMsg by vm.statusMessage.collectAsState()

    var activeTab by remember { mutableStateOf(MainTab.NOTES) }
    var route by remember { mutableStateOf<ScreenRoute>(ScreenRoute.Home) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showVaultAuthDialog by remember { mutableStateOf(false) }
    var showQuickToolbox by remember { mutableStateOf(false) }
    var triggerTaskComposer by remember { mutableStateOf(false) }

    var pendingDoodleResult by remember { mutableStateOf<Triple<String?, MediaEntity, String>?>(null) }

    val importMdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val count = vm.importMarkdownUris(uris)
                vm.postMessage("Imported $count Markdown/text notes!")
            }
        }
    }

    // Back button from Tasks tab returns to Notes tab cleanly
    BackHandler(enabled = route == ScreenRoute.Home && activeTab == MainTab.TASKS) {
        activeTab = MainTab.NOTES
    }

    LaunchedEffect(statusMsg) {
        val msg = statusMsg ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearStatusMessage()
    }

    LaunchedEffect(pendingIntent) {
        val intent = pendingIntent ?: return@LaunchedEffect
        onConsumedIntent()
        val quick = intent.getStringExtra("quick_action")
        val openType = intent.getStringExtra("open_type")
        val openId = intent.getStringExtra("open_id")

        when {
            quick == "new_note" -> {
                val created = vm.createNewNote()
                route = ScreenRoute.Editor(created)
            }
            quick == "new_task" -> {
                activeTab = MainTab.TASKS
                route = ScreenRoute.Home
                triggerTaskComposer = true
            }
            openType == "note" && !openId.isNullOrBlank() -> {
                vm.getNoteById(openId)?.let { n ->
                    route = if (n.kind == NoteKind.MIND_MAP.name) ScreenRoute.MindMap(n) else ScreenRoute.Editor(n)
                }
            }
            openType == "task" -> {
                activeTab = MainTab.TASKS
                route = ScreenRoute.Home
            }
            else -> {
                val sharedNote = vm.handleSharedIntent(intent)
                if (sharedNote != null) {
                    route = ScreenRoute.Editor(sharedNote)
                    vm.postMessage("Clipped to NoteX!")
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val cur = route) {
            is ScreenRoute.Home -> {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = activeTab == MainTab.NOTES,
                                onClick = { activeTab = MainTab.NOTES },
                                icon = { Icon(Icons.Default.Description, contentDescription = "Notes") },
                                label = { Text("Notes") }
                            )
                            NavigationBarItem(
                                selected = activeTab == MainTab.TASKS,
                                onClick = { activeTab = MainTab.TASKS },
                                icon = { Icon(Icons.Default.CheckCircle, contentDescription = "Tasks") },
                                label = { Text("Tasks") }
                            )
                        }
                    }
                ) { pad ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(pad)
                    ) {
                        if (activeTab == MainTab.NOTES) {
                            val notes by vm.noteSummaries.collectAsState()
                            val folders by vm.folders.collectAsState()
                            val mediaMap by vm.mediaMap.collectAsState()
                            NotesHomeScreen(
                                notes = notes,
                                folders = folders,
                                mediaMap = mediaMap,
                                mediaVault = vm.mediaVault,
                                settings = settings,
                                onOpenNote = { summary ->
                                    scope.launch {
                                        val full = vm.getNoteById(summary.id) ?: return@launch
                                        route = if (full.kind == NoteKind.MIND_MAP.name) ScreenRoute.MindMap(full)
                                        else ScreenRoute.Editor(full)
                                    }
                                },
                                onCreateNote = { kind, checklist, folderId ->
                                    scope.launch {
                                        val created = vm.createNewNote(
                                            kind = kind,
                                            folderId = folderId,
                                            initialChecklist = checklist
                                        )
                                        route = if (kind == NoteKind.MIND_MAP) ScreenRoute.MindMap(created)
                                        else ScreenRoute.Editor(created)
                                    }
                                },
                                onOpenDoodleQuick = {
                                    route = ScreenRoute.Doodle(null, null, null)
                                },
                                onOpenTemplates = { showTemplatesSheet = true },
                                onOpenHiddenVault = { showVaultAuthDialog = true },
                                onOpenTrash = { route = ScreenRoute.Trash },
                                onOpenBackupSync = {
                                    vm.refreshStorageStats()
                                    route = ScreenRoute.BackupSync
                                },
                                onImportMarkdown = {
                                    importMdLauncher.launch(arrayOf("text/markdown", "text/plain", "*/*"))
                                },
                                onToggleViewMode = { vm.toggleViewMode() },
                                onSetSortMode = { vm.setSortMode(it) },
                                onCreateFolder = { showNewFolderDialog = true },
                                onTogglePin = { vm.togglePinned(it) },
                                onMoveToFolder = { ids, fId -> vm.moveNotesToFolder(ids, fId) },
                                onHideNotes = {
                                    vm.setNotesHidden(it, true)
                                    vm.postMessage("Moved to Hidden Vault (pull down to open)")
                                },
                                onDuplicateNote = { vm.duplicateNote(it) },
                                onDeleteNotes = {
                                    vm.moveNotesToTrash(it)
                                    vm.postMessage("Moved to Recycle Bin")
                                }
                            )
                        } else {
                            val tasks by vm.allTasks.collectAsState()
                            TasksScreen(
                                tasks = tasks,
                                openComposerInitially = triggerTaskComposer,
                                onConsumedComposerTrigger = { triggerTaskComposer = false },
                                onToggleDone = { vm.toggleTaskDone(it) },
                                onCreateTask = { title, tNotes, dueAt, remAt, repeat, priority, subs ->
                                    vm.createTask(title, tNotes, dueAt, remAt, repeat, priority, "uncategorized", subs)
                                },
                                onUpdateTask = { vm.updateTask(it) },
                                onDeleteTask = { vm.deleteTask(it) }
                            )
                        }

                        // Subtle Xiaomi Quick Notes Floating Edge Handle
                        if (settings.quickNoteHandleEnabled) {
                            Surface(
                                shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp),
                                color = NoteXPalette.MiCharcoal.copy(alpha = 0.90f),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp))
                                    .clickable { showQuickToolbox = true }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 7.dp, end = 5.dp, top = 12.dp, bottom = 12.dp)
                                ) {
                                    Icon(
                                        Icons.Default.EditNote,
                                        contentDescription = "Quick Note",
                                        tint = NoteXPalette.MiYellow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            is ScreenRoute.Editor -> {
                val folders by vm.folders.collectAsState()
                val mediaMap by vm.mediaMap.collectAsState()
                Box(modifier = Modifier.fillMaxSize()) {
                    NoteEditorScreen(
                        initialNote = cur.note,
                        folders = folders,
                        mediaMap = mediaMap,
                        settings = settings,
                        vm = vm,
                        onBack = { route = ScreenRoute.Home },
                        onOpenDoodle = { blkId, strokesJson ->
                            route = ScreenRoute.Doodle(cur.note, blkId, strokesJson)
                        },
                        onOpenMindMap = { mmNote ->
                            route = ScreenRoute.MindMap(mmNote)
                        },
                        pendingDoodleResult = pendingDoodleResult,
                        onConsumedDoodleResult = { pendingDoodleResult = null }
                    )
                    SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
                }
            }

            is ScreenRoute.MindMap -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    MindMapScreen(
                        note = cur.note,
                        onBack = { route = ScreenRoute.Home },
                        onSaveMindMap = { mm, rootTitle ->
                            val updated = cur.note.copy(
                                title = rootTitle,
                                mindMapJson = mm.toJsonString()
                            )
                            vm.saveNoteEdits(updated, emptyList(), mm)
                        },
                        onConvertToTextNote = { mm ->
                            val md = MarkdownConverter.mindMapToMarkdown(mm)
                            val (_, blocks) = MarkdownConverter.markdownToNoteBlocks(md, cur.note.title)
                            val textNote = cur.note.copy(
                                kind = NoteKind.NOTE.name,
                                blocksJson = NoteBlock.listToJsonString(blocks)
                            )
                            vm.saveNoteEdits(textNote, blocks, mm)
                            route = ScreenRoute.Editor(textNote)
                        },
                        onExportMarkdown = { mm ->
                            val md = MarkdownConverter.mindMapToMarkdown(mm)
                            clipboard.setText(AnnotatedString(md))
                            vm.postMessage("Mind Map Markdown copied to clipboard!")
                        }
                    )
                    SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
                }
            }

            is ScreenRoute.Doodle -> {
                DoodleScreen(
                    initialStrokesJson = cur.initialStrokesJson,
                    onBack = {
                        route = if (cur.returnToNote != null) ScreenRoute.Editor(cur.returnToNote) else ScreenRoute.Home
                    },
                    onSave = { pngBytes, strokesJson ->
                        scope.launch {
                            val media = vm.saveDoodlePng(pngBytes)
                            val parentNote = cur.returnToNote
                            if (parentNote != null) {
                                pendingDoodleResult = Triple(cur.editBlockId, media, strokesJson)
                                route = ScreenRoute.Editor(parentNote)
                            } else {
                                val created = vm.createNewNote(
                                    kind = NoteKind.NOTE,
                                    title = "Doodle Sketch",
                                    blocks = listOf(
                                        NoteBlock(
                                            type = BlockType.DOODLE,
                                            mediaId = media.id,
                                            mediaName = media.originalName,
                                            mediaMime = media.mimeType,
                                            strokesJson = strokesJson
                                        )
                                    )
                                )
                                route = ScreenRoute.Editor(created)
                            }
                        }
                    }
                )
            }

            is ScreenRoute.HiddenVault -> {
                val notes by vm.noteSummaries.collectAsState()
                val mediaMap by vm.mediaMap.collectAsState()
                HiddenVaultScreen(
                    notes = notes,
                    mediaMap = mediaMap,
                    mediaVault = vm.mediaVault,
                    settings = settings,
                    onBack = { route = ScreenRoute.Home },
                    onOpenNote = { summary ->
                        scope.launch {
                            val full = vm.getNoteById(summary.id) ?: return@launch
                            route = if (full.kind == NoteKind.MIND_MAP.name) ScreenRoute.MindMap(full)
                            else ScreenRoute.Editor(full)
                        }
                    },
                    onCreateHiddenNote = {
                        scope.launch {
                            val created = vm.createNewNote(hidden = true, title = "")
                            route = ScreenRoute.Editor(created)
                        }
                    },
                    onUnhideNote = { id ->
                        vm.setNotesHidden(setOf(id), false)
                        vm.postMessage("Moved back to main Notes")
                    },
                    onTrashNote = { id ->
                        vm.moveNotesToTrash(setOf(id))
                    }
                )
            }

            is ScreenRoute.Trash -> {
                val notes by vm.noteSummaries.collectAsState()
                TrashScreen(
                    notes = notes,
                    onBack = { route = ScreenRoute.Home },
                    onRestore = {
                        vm.restoreNotesFromTrash(it)
                        vm.postMessage("Note restored!")
                    },
                    onDeleteForever = {
                        vm.deleteNotesForever(it)
                        vm.postMessage("Deleted permanently")
                    },
                    onEmptyTrash = {
                        vm.emptyTrash()
                        vm.postMessage("Recycle Bin emptied")
                    }
                )
            }

            is ScreenRoute.BackupSync -> {
                val stats by vm.storageStats.collectAsState()
                Box(modifier = Modifier.fillMaxSize()) {
                    BackupSyncScreen(
                        vm = vm,
                        settings = settings,
                        stats = stats,
                        onBack = { route = ScreenRoute.Home },
                        onImportMarkdown = {
                            importMdLauncher.launch(arrayOf("text/markdown", "text/plain", "*/*"))
                        }
                    )
                    SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }

    if (showNewFolderDialog) {
        NewFolderDialog(
            onCreate = { name, color -> vm.createFolder(name, color) },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    if (showTemplatesSheet) {
        TemplatesBottomSheet(
            onSelect = { tpl ->
                showTemplatesSheet = false
                scope.launch {
                    val created = vm.createNewNote(
                        kind = tpl.kind,
                        title = tpl.title,
                        blocks = tpl.blocks
                    )
                    route = if (tpl.kind == NoteKind.MIND_MAP) ScreenRoute.MindMap(created)
                    else ScreenRoute.Editor(created)
                }
            },
            onDismiss = { showTemplatesSheet = false }
        )
    }

    if (showVaultAuthDialog) {
        HiddenVaultAuthDialog(
            lockType = settings.vaultLockType,
            biometricEnabled = settings.biometricEnabled,
            recoveryQuestion = settings.vaultRecoveryQuestion,
            verifySecret = { vm.settingsStore.verifyVaultSecret(it) },
            onSetSecret = { s, t -> vm.settingsStore.setVaultSecret(s, t) },
            onSetRecovery = { q, a -> vm.settingsStore.setVaultRecovery(q, a) },
            onVerifyRecovery = { vm.settingsStore.verifyVaultRecoveryAnswer(it) },
            onFactoryResetVault = { vm.factoryResetHiddenVault() },
            onSuccess = {
                showVaultAuthDialog = false
                route = ScreenRoute.HiddenVault
            },
            onDismiss = { showVaultAuthDialog = false }
        )
    }

    if (showQuickToolbox) {
        QuickNoteToolboxSheet(
            onCreateQuickNote = { title, body, asTask ->
                if (asTask) {
                    vm.createTask(title = body)
                    vm.postMessage("Added to Tasks!")
                } else {
                    scope.launch {
                        vm.createNewNote(
                            title = title,
                            blocks = listOf(NoteBlock(type = BlockType.PARAGRAPH, text = body))
                        )
                        vm.postMessage("Saved Quick Note!")
                    }
                }
            },
            onDismiss = { showQuickToolbox = false }
        )
    }
}
