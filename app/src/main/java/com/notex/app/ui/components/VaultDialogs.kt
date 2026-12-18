package com.notex.app.ui.components

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.notex.app.model.BlockType
import com.notex.app.model.NoteBlock
import com.notex.app.model.NoteKind
import com.notex.app.model.parseHexColorOrNull
import com.notex.app.ui.theme.NoteXPalette

@Composable
fun HiddenVaultPinDialog(
    hasPinSet: Boolean,
    biometricEnabled: Boolean,
    verifyPin: (String) -> Boolean,
    onSetPin: (String) -> Unit,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var entered by remember { mutableStateOf("") }
    var firstSetupPin by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun launchBiometric() {
        val activity = context as? FragmentActivity ?: return
        val mgr = BiometricManager.from(activity)
        val canAuth = mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) return

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock NoteX Hidden Vault")
            .setSubtitle("Use fingerprint or face to view private notes")
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(hasPinSet, biometricEnabled) {
        if (hasPinSet && biometricEnabled) {
            launchBiometric()
        }
    }

    fun onDigit(d: String) {
        if (entered.length >= 6) return
        entered += d
        errorMsg = null
        if (entered.length == 4 && hasPinSet) {
            if (verifyPin(entered)) {
                onUnlocked()
            } else {
                // Allow 4-6 digit PINs; check on 4 or 6, show submit button too
            }
        }
    }

    fun submitPin() {
        if (entered.length < 4) {
            errorMsg = "Enter at least 4 digits"
            return
        }
        if (!hasPinSet) {
            if (firstSetupPin == null) {
                firstSetupPin = entered
                entered = ""
                errorMsg = null
            } else if (firstSetupPin == entered) {
                onSetPin(entered)
                onUnlocked()
            } else {
                firstSetupPin = null
                entered = ""
                errorMsg = "PINs didn't match. Try again."
            }
        } else {
            if (verifyPin(entered)) {
                onUnlocked()
            } else {
                entered = ""
                errorMsg = "Incorrect PIN"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Lock,
                contentDescription = null,
                tint = NoteXPalette.ElectricBlue,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                when {
                    !hasPinSet && firstSetupPin == null -> "Set Hidden Vault PIN"
                    !hasPinSet -> "Confirm Vault PIN"
                    else -> "Unlock Hidden Notes"
                }
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (!hasPinSet) "Protect private notes behind a 4-6 digit PIN (stored locally)."
                    else "Enter your 4-6 digit PIN",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (i in 0 until 6) {
                        val filled = i < entered.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) NoteXPalette.ElectricBlue
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                )
                        )
                    }
                }
                if (errorMsg != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
                Spacer(Modifier.height(16.dp))

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEach { key ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            when (key) {
                                                "DEL" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                                "BIO" -> if (hasPinSet) launchBiometric()
                                                else -> onDigit(key)
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when (key) {
                                            "DEL" -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", modifier = Modifier.size(20.dp))
                                            "BIO" -> if (hasPinSet && biometricEnabled) {
                                                Icon(Icons.Default.Fingerprint, contentDescription = "Biometric", tint = NoteXPalette.ElectricBlue)
                                            }
                                            else -> Text(key, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { submitPin() }, enabled = entered.length >= 4) {
                Text(if (!hasPinSet && firstSetupPin == null) "Next" else "Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NewFolderDialog(
    onCreate: (name: String, colorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = listOf("#0560F7", "#00B4D8", "#F59E0B", "#10B981", "#EF4444", "#8B5CF6", "#EC4899")
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Folder") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Text("Folder color", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        val c = parseHexColorOrNull(hex) ?: NoteXPalette.ElectricBlue
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(
                                    if (selectedColor == hex) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(name, selectedColor); onDismiss() }, enabled = name.isNotBlank()) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

data class NoteTemplateItem(
    val name: String,
    val subtitle: String,
    val kind: NoteKind,
    val title: String,
    val blocks: List<NoteBlock>
)

val BUILTIN_TEMPLATES = listOf(
    NoteTemplateItem(
        name = "Daily Journal",
        subtitle = "Gratitude, highlights & tomorrow's focus",
        kind = NoteKind.NOTE,
        title = "Daily Journal",
        blocks = listOf(
            NoteBlock(type = BlockType.HEADING2, text = "Today's Highlights"),
            NoteBlock(type = BlockType.BULLET, text = ""),
            NoteBlock(type = BlockType.HEADING2, text = "Grateful For"),
            NoteBlock(type = BlockType.BULLET, text = ""),
            NoteBlock(type = BlockType.HEADING2, text = "Top 3 Priorities Tomorrow"),
            NoteBlock(type = BlockType.CHECKLIST, text = ""),
            NoteBlock(type = BlockType.CHECKLIST, text = ""),
            NoteBlock(type = BlockType.CHECKLIST, text = "")
        )
    ),
    NoteTemplateItem(
        name = "Meeting / Lecture Notes",
        subtitle = "Agenda, key takeaways & action items",
        kind = NoteKind.NOTE,
        title = "Meeting Notes",
        blocks = listOf(
            NoteBlock(type = BlockType.QUOTE, text = "Date / Attendees:"),
            NoteBlock(type = BlockType.HEADING2, text = "Key Points"),
            NoteBlock(type = BlockType.BULLET, text = ""),
            NoteBlock(type = BlockType.HEADING2, text = "Action Items"),
            NoteBlock(type = BlockType.CHECKLIST, text = "")
        )
    ),
    NoteTemplateItem(
        name = "Shopping / Packing List",
        subtitle = "Interactive Mi Notes checklist",
        kind = NoteKind.NOTE,
        title = "Checklist",
        blocks = listOf(
            NoteBlock(type = BlockType.CHECKLIST, text = "Item 1"),
            NoteBlock(type = BlockType.CHECKLIST, text = "Item 2"),
            NoteBlock(type = BlockType.CHECKLIST, text = "Item 3")
        )
    ),
    NoteTemplateItem(
        name = "Project Brainstorm",
        subtitle = "Branching Mind Map canvas",
        kind = NoteKind.MIND_MAP,
        title = "Project Brainstorm",
        blocks = emptyList()
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesBottomSheet(
    onSelect: (NoteTemplateItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("NoteX Templates", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Start fast with structured Mi Notes & Mind Map layouts",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(BUILTIN_TEMPLATES) { tpl ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelect(tpl) }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(tpl.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                tpl.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickNoteToolboxSheet(
    onCreateQuickNote: (title: String, body: String, asTask: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    var asTask by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Quick Note Toolbox", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            Text(
                "Jot down an idea or task instantly — just like Xiaomi Quick Notes",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(if (asTask) "Quick task..." else "Type a quick thought, URL, or reminder...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (!asTask) NoteXPalette.ElectricBlue else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { asTask = false }
                    ) {
                        Text(
                            "Save as Note",
                            color = if (!asTask) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (asTask) NoteXPalette.ElectricBlue else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { asTask = true }
                    ) {
                        Text(
                            "Save as Task",
                            color = if (asTask) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                Button(
                    onClick = {
                        val lines = text.trim().lines()
                        val title = lines.firstOrNull().orEmpty().take(50)
                        onCreateQuickNote(title, text.trim(), asTask)
                        onDismiss()
                    },
                    enabled = text.isNotBlank()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
