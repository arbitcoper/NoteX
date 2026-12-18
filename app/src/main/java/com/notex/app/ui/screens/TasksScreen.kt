package com.notex.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notex.app.R
import com.notex.app.data.TaskEntity
import com.notex.app.model.SubTask
import com.notex.app.model.TaskPriority
import com.notex.app.model.TaskRepeat
import com.notex.app.ui.theme.NoteXPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TasksScreen(
    tasks: List<TaskEntity>,
    openComposerInitially: Boolean = false,
    onConsumedComposerTrigger: () -> Unit = {},
    onToggleDone: (TaskEntity) -> Unit,
    onCreateTask: (
        title: String,
        notes: String,
        dueAt: Long?,
        reminderAt: Long?,
        repeat: TaskRepeat,
        priority: TaskPriority,
        subtasks: List<SubTask>
    ) -> Unit,
    onUpdateTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit
) {
    var showComposer by remember { mutableStateOf(openComposerInitially) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showCompleted by remember { mutableStateOf(true) }

    if (openComposerInitially) {
        onConsumedComposerTrigger()
    }

    val pending = remember(tasks) {
        tasks.filter { it.deletedAt == null && !it.done }
            .sortedWith(compareByDescending<TaskEntity> { it.priority == "HIGH" }.thenBy { it.dueAt ?: Long.MAX_VALUE })
    }
    val completed = remember(tasks) {
        tasks.filter { it.deletedAt == null && it.done }
            .sortedByDescending { it.completedAt ?: it.updatedAt }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.notex_ribbon),
                    contentDescription = "NoteX Tasks",
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tasks", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "${pending.size} pending • ${completed.size} completed",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (pending.isEmpty() && completed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = NoteXPalette.ElectricBlue.copy(alpha = 0.5f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No tasks yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap + to add tasks with reminders, subtasks & repeats",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(pending, key = { it.id }) { task ->
                        TaskCard(
                            task = task,
                            onToggle = { onToggleDone(task) },
                            onClick = { editingTask = task },
                            onToggleSubtask = { subId ->
                                val subs = SubTask.listFromJson(task.subtasksJson).map {
                                    if (it.id == subId) it.copy(done = !it.done) else it
                                }
                                onUpdateTask(task.copy(subtasksJson = SubTask.listToJson(subs)))
                            },
                            onDelete = { onDeleteTask(task) }
                        )
                    }

                    if (completed.isNotEmpty()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showCompleted = !showCompleted }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                Icon(
                                    if (showCompleted) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Completed (${completed.size})",
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (showCompleted) {
                            items(completed, key = { it.id }) { task ->
                                TaskCard(
                                    task = task,
                                    onToggle = { onToggleDone(task) },
                                    onClick = { editingTask = task },
                                    onToggleSubtask = {},
                                    onDelete = { onDeleteTask(task) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showComposer = true },
            containerColor = NoteXPalette.ElectricBlue,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Task")
        }
    }

    if (showComposer || editingTask != null) {
        TaskEditorSheet(
            existing = editingTask,
            onSave = { title, notes, dueAt, reminderAt, repeat, priority, subtasks ->
                val cur = editingTask
                if (cur == null) {
                    onCreateTask(title, notes, dueAt, reminderAt, repeat, priority, subtasks)
                } else {
                    onUpdateTask(
                        cur.copy(
                            title = title,
                            notes = notes,
                            dueAt = dueAt,
                            reminderAt = reminderAt,
                            repeatType = repeat.name,
                            priority = priority.name,
                            subtasksJson = SubTask.listToJson(subtasks)
                        )
                    )
                }
                showComposer = false
                editingTask = null
            },
            onDismiss = {
                showComposer = false
                editingTask = null
            }
        )
    }
}

@Composable
private fun TaskCard(
    task: TaskEntity,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onToggleSubtask: (String) -> Unit,
    onDelete: () -> Unit
) {
    val alpha by animateFloatAsState(if (task.done) 0.58f else 1f, label = "taskAlpha")
    val subtasks = remember(task.subtasksJson) { SubTask.listFromJson(task.subtasksJson) }
    val isHigh = task.priority == "HIGH"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isHigh && !task.done) NoteXPalette.ElectricBlue.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                IconButton(onClick = onToggle, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (task.done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Toggle task",
                        tint = if (task.done) NoteXPalette.ElectricBlue else if (isHigh) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None
                    )
                    if (task.notes.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = task.notes,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    if (task.dueAt != null || task.repeatType != "NONE" || isHigh) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (task.dueAt != null) {
                                val overdue = !task.done && task.dueAt < System.currentTimeMillis()
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Alarm,
                                        contentDescription = null,
                                        tint = if (overdue) MaterialTheme.colorScheme.error else NoteXPalette.ElectricBlue,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(task.dueAt)),
                                        fontSize = 11.5.sp,
                                        color = if (overdue) MaterialTheme.colorScheme.error else NoteXPalette.ElectricBlue
                                    )
                                }
                            }
                            if (task.repeatType != "NONE") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Repeat, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(task.repeatType.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                            if (isHigh) {
                                Icon(Icons.Default.Star, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }

            if (subtasks.isNotEmpty() && !task.done) {
                Spacer(Modifier.height(6.dp))
                subtasks.forEach { sub ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 34.dp)
                            .clickable { onToggleSubtask(sub.id) }
                    ) {
                        Checkbox(
                            checked = sub.done,
                            onCheckedChange = { onToggleSubtask(sub.id) },
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            sub.text,
                            fontSize = 13.sp,
                            textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorSheet(
    existing: TaskEntity?,
    onSave: (String, String, Long?, Long?, TaskRepeat, TaskPriority, List<SubTask>) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var dueAt by remember { mutableStateOf(existing?.dueAt) }
    var reminderAt by remember { mutableStateOf(existing?.reminderAt) }
    var repeat by remember {
        mutableStateOf(runCatching { TaskRepeat.valueOf(existing?.repeatType ?: "NONE") }.getOrDefault(TaskRepeat.NONE))
    }
    var priority by remember {
        mutableStateOf(runCatching { TaskPriority.valueOf(existing?.priority ?: "NORMAL") }.getOrDefault(TaskPriority.NORMAL))
    }
    val subtasks = remember {
        mutableStateListOf<SubTask>().apply {
            addAll(SubTask.listFromJson(existing?.subtasksJson))
        }
    }
    var newSub by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(if (existing == null) "New Task" else "Edit Task", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    priority = if (priority == TaskPriority.HIGH) TaskPriority.NORMAL else TaskPriority.HIGH
                }) {
                    Icon(
                        if (priority == TaskPriority.HIGH) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Priority",
                        tint = if (priority == TaskPriority.HIGH) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("What needs to be done?") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Details (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            // Quick reminder presets (like Mi Notes quick reminder chips)
            Text("Quick Reminder & Due", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val now = System.currentTimeMillis()
                FilterChip(
                    selected = dueAt != null && dueAt!! - now < 4 * 3600_000L,
                    onClick = { val t = now + 3600_000L; dueAt = t; reminderAt = t },
                    label = { Text("In 1 hr") }
                )
                FilterChip(
                    selected = dueAt != null && dueAt!! - now in 4 * 3600_000L..36 * 3600_000L,
                    onClick = { val t = now + 24 * 3600_000L; dueAt = t; reminderAt = t },
                    label = { Text("Tomorrow") }
                )
                FilterChip(
                    selected = dueAt != null && dueAt!! - now > 36 * 3600_000L,
                    onClick = { val t = now + 7L * 24 * 3600_000L; dueAt = t; reminderAt = t },
                    label = { Text("Next Week") }
                )
                if (dueAt != null) {
                    TextButton(onClick = { dueAt = null; reminderAt = null }) { Text("Clear") }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("Repeat", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TaskRepeat.entries.forEach { r ->
                    FilterChip(
                        selected = repeat == r,
                        onClick = { repeat = r },
                        label = { Text(r.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("Subtasks", style = MaterialTheme.typography.labelMedium)
            subtasks.forEachIndexed { idx, s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("• ${s.text}", modifier = Modifier.weight(1f), fontSize = 13.sp)
                    TextButton(onClick = { subtasks.removeAt(idx) }) { Text("Remove") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newSub,
                    onValueChange = { newSub = it },
                    placeholder = { Text("Add subtask...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        if (newSub.isNotBlank()) {
                            subtasks.add(SubTask(text = newSub.trim()))
                            newSub = ""
                        }
                    }
                ) { Text("Add") }
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onSave(title, notes, dueAt, reminderAt, repeat, priority, subtasks.toList()) },
                enabled = title.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (existing == null) "Create Task" else "Save Changes")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
