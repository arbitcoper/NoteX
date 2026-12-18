package com.notex.app.ui.components

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.notex.app.model.BlockType
import com.notex.app.model.NoteBlock
import com.notex.app.model.NoteKind
import com.notex.app.model.VaultLockType
import com.notex.app.model.parseHexColorOrNull
import com.notex.app.ui.theme.NoteXPalette
import kotlin.math.hypot

@Composable
fun HiddenVaultAuthDialog(
    lockType: VaultLockType,
    biometricEnabled: Boolean,
    recoveryQuestion: String? = null,
    verifySecret: (String) -> Boolean,
    onSetSecret: (secret: String, type: VaultLockType) -> Unit,
    onSetRecovery: ((question: String, answer: String) -> Unit)? = null,
    onVerifyRecovery: ((String) -> Boolean)? = null,
    onFactoryResetVault: (() -> Unit)? = null,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit,
    titleOverride: String? = null,
    forceSetupMode: Boolean = false
) {
    val context = LocalContext.current
    var inSetupRecoveryStep by remember { mutableStateOf(false) }
    var inForgotFlow by remember { mutableStateOf(false) }
    var forceResetSetup by remember { mutableStateOf(forceSetupMode) }

    val hasSecret = lockType != VaultLockType.NONE && !forceResetSetup
    var setupMethod by remember { mutableStateOf(if (lockType == VaultLockType.PATTERN) VaultLockType.PATTERN else VaultLockType.PIN) }
    val activeMethod = if (hasSecret) lockType else setupMethod

    var enteredPin by remember { mutableStateOf("") }
    var firstSetupSecret by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var recQuestion by remember { mutableStateOf(recoveryQuestion ?: "What is your favorite childhood nickname?") }
    var recAnswer by remember { mutableStateOf("") }

    fun launchBiometric(onBioVerified: () -> Unit = onSuccess) {
        val activity = context as? FragmentActivity ?: return
        val mgr = BiometricManager.from(activity)
        val canAuth = mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            errorMsg = "Biometric unlock not available on this device"
            return
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onBioVerified()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(titleOverride ?: "Verify Identity")
            .setSubtitle("Use fingerprint or face to unlock or reset your vault")
            .setNegativeButtonText("Cancel")
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(hasSecret, biometricEnabled, inForgotFlow, inSetupRecoveryStep) {
        if (hasSecret && biometricEnabled && !inForgotFlow && !inSetupRecoveryStep) {
            launchBiometric()
        }
    }

    fun handleSecretSubmitted(secret: String, method: VaultLockType) {
        if (secret.length < 4) {
            errorMsg = if (method == VaultLockType.PATTERN) "Connect at least 4 dots" else "Enter at least 4 digits"
            return
        }
        if (!hasSecret) {
            if (firstSetupSecret == null) {
                firstSetupSecret = secret
                enteredPin = ""
                errorMsg = null
            } else if (firstSetupSecret == secret) {
                onSetSecret(secret, method)
                if (onSetRecovery != null) {
                    inSetupRecoveryStep = true
                } else {
                    onSuccess()
                }
            } else {
                firstSetupSecret = null
                enteredPin = ""
                errorMsg = "Didn't match. Please draw/enter again."
            }
        } else {
            if (verifySecret(secret)) {
                onSuccess()
            } else {
                enteredPin = ""
                errorMsg = if (method == VaultLockType.PATTERN) "Incorrect pattern" else "Incorrect PIN"
            }
        }
    }

    if (inForgotFlow) {
        var answerInput by remember { mutableStateOf("") }
        var confirmEraseText by remember { mutableStateOf("") }
        var showEraseConfirm by remember { mutableStateOf(false) }
        var forgotErr by remember { mutableStateOf<String?>(null) }

        val canBio = remember {
            val act = context as? FragmentActivity
            act != null && BiometricManager.from(act).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
            ) == BiometricManager.BIOMETRIC_SUCCESS
        }

        AlertDialog(
            onDismissRequest = { inForgotFlow = false },
            icon = { Icon(Icons.Default.Lock, null, tint = NoteXPalette.MiYellow) },
            title = { Text("Forgot PIN / Pattern?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (canBio) {
                        Button(
                            onClick = {
                                launchBiometric {
                                    inForgotFlow = false
                                    forceResetSetup = true
                                    firstSetupSecret = null
                                    enteredPin = ""
                                    errorMsg = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Fingerprint, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset via Fingerprint / Face")
                        }
                    }

                    if (!recoveryQuestion.isNullOrBlank() && onVerifyRecovery != null) {
                        HorizontalDivider()
                        Text("Recovery Question:", style = MaterialTheme.typography.labelMedium)
                        Text(recoveryQuestion, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
                        OutlinedTextField(
                            value = answerInput,
                            onValueChange = { answerInput = it; forgotErr = null },
                            label = { Text("Your answer") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (onVerifyRecovery(answerInput)) {
                                    inForgotFlow = false
                                    forceResetSetup = true
                                    firstSetupSecret = null
                                    enteredPin = ""
                                    errorMsg = null
                                } else {
                                    forgotErr = "Incorrect recovery answer"
                                }
                            },
                            enabled = answerInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Verify Answer & Reset Lock")
                        }
                    }

                    if (forgotErr != null) {
                        Text(forgotErr!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }

                    if (onFactoryResetVault != null) {
                        HorizontalDivider()
                        if (!showEraseConfirm) {
                            TextButton(
                                onClick = { showEraseConfirm = true },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Erase Hidden Notes & Reset Lock", color = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            Text(
                                "To protect privacy, resetting without verification permanently deletes all Hidden Notes (normal notes & tasks are untouched). Type RESET to confirm:",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                            OutlinedTextField(
                                value = confirmEraseText,
                                onValueChange = { confirmEraseText = it },
                                placeholder = { Text("Type RESET") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onFactoryResetVault()
                                    inForgotFlow = false
                                    onDismiss()
                                },
                                enabled = confirmEraseText.trim().equals("RESET", ignoreCase = true),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Confirm Erase & Reset")
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { inForgotFlow = false }) { Text("Back") }
            }
        )
        return
    }

    if (inSetupRecoveryStep) {
        AlertDialog(
            onDismissRequest = { inSetupRecoveryStep = false; onSuccess() },
            title = { Text("Set Recovery Question") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "If you ever forget your PIN or Pattern (and biometrics aren't available), this lets you reset it without losing Hidden Notes.",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = recQuestion,
                        onValueChange = { recQuestion = it },
                        label = { Text("Security question") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = recAnswer,
                        onValueChange = { recAnswer = it },
                        label = { Text("Answer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetRecovery?.invoke(recQuestion, recAnswer)
                        inSetupRecoveryStep = false
                        onSuccess()
                    },
                    enabled = recQuestion.isNotBlank() && recAnswer.isNotBlank()
                ) { Text("Save Recovery") }
            },
            dismissButton = {
                TextButton(onClick = { inSetupRecoveryStep = false; onSuccess() }) { Text("Skip") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Lock,
                contentDescription = null,
                tint = NoteXPalette.MiYellow,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                titleOverride ?: when {
                    !hasSecret && firstSetupSecret == null -> "Protect Hidden Vault"
                    !hasSecret -> "Confirm ${if (setupMethod == VaultLockType.PATTERN) "Pattern" else "PIN"}"
                    else -> "Unlock Hidden Notes"
                }
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (!hasSecret && firstSetupSecret == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = setupMethod == VaultLockType.PIN,
                            onClick = { setupMethod = VaultLockType.PIN; enteredPin = ""; errorMsg = null },
                            label = { Text("PIN") }
                        )
                        FilterChip(
                            selected = setupMethod == VaultLockType.PATTERN,
                            onClick = { setupMethod = VaultLockType.PATTERN; enteredPin = ""; errorMsg = null },
                            label = { Text("Pattern Lock") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Text(
                    text = when {
                        !hasSecret && activeMethod == VaultLockType.PATTERN && firstSetupSecret == null -> "Draw a pattern connecting at least 4 dots"
                        !hasSecret && activeMethod == VaultLockType.PATTERN -> "Draw your pattern again to confirm"
                        !hasSecret && firstSetupSecret == null -> "Set a 4–6 digit PIN for Hidden Vault"
                        !hasSecret -> "Re-enter your PIN to confirm"
                        activeMethod == VaultLockType.PATTERN -> "Draw your unlock pattern"
                        else -> "Enter your 4–6 digit PIN"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (errorMsg != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }

                Spacer(Modifier.height(12.dp))

                if (activeMethod == VaultLockType.PATTERN) {
                    PatternLockPad(
                        onPatternComplete = { seq ->
                            handleSecretSubmitted(seq, VaultLockType.PATTERN)
                        }
                    )
                    if (hasSecret && biometricEnabled) {
                        TextButton(onClick = { launchBiometric() }) {
                            Icon(Icons.Default.Fingerprint, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Use Fingerprint / Face")
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (i in 0 until 6) {
                            val filled = i < enteredPin.length
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (filled) NoteXPalette.MiYellow
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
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
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                when (key) {
                                                    "DEL" -> if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                                    "BIO" -> if (hasSecret) launchBiometric()
                                                    else -> if (enteredPin.length < 6) {
                                                        enteredPin += key
                                                        errorMsg = null
                                                    }
                                                }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            when (key) {
                                                "DEL" -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", modifier = Modifier.size(19.dp))
                                                "BIO" -> if (hasSecret && biometricEnabled) {
                                                    Icon(Icons.Default.Fingerprint, contentDescription = "Biometric", tint = NoteXPalette.MiYellowDeep)
                                                }
                                                else -> Text(key, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (hasSecret) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { inForgotFlow = true }) {
                        Text("Forgot PIN / Pattern?", fontSize = 12.5.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (activeMethod == VaultLockType.PIN) {
                Button(
                    onClick = { handleSecretSubmitted(enteredPin, VaultLockType.PIN) },
                    enabled = enteredPin.length >= 4
                ) {
                    Text(if (!hasSecret && firstSetupSecret == null) "Next" else "Confirm")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PatternLockPad(
    onPatternComplete: (String) -> Unit
) {
    var boxSize by remember { mutableStateOf(IntSize(220, 220)) }
    val selectedNodes = remember { mutableStateListOf<Int>() }
    var pointerPos by remember { mutableStateOf<Offset?>(null) }

    fun nodeCenter(idx: Int, size: IntSize): Offset {
        val row = idx / 3
        val col = idx % 3
        val stepX = size.width / 3f
        val stepY = size.height / 3f
        return Offset(stepX * (col + 0.5f), stepY * (row + 0.5f))
    }

    fun hitTest(pt: Offset, size: IntSize): Int? {
        val threshold = (minOf(size.width, size.height) / 3f) * 0.36f
        for (i in 0..8) {
            val c = nodeCenter(i, size)
            if (hypot((pt.x - c.x).toDouble(), (pt.y - c.y).toDouble()) <= threshold) {
                return i
            }
        }
        return null
    }

    Box(
        modifier = Modifier
            .size(210.dp)
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        selectedNodes.clear()
                        pointerPos = offset
                        hitTest(offset, boxSize)?.let { selectedNodes.add(it) }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        pointerPos = change.position
                        hitTest(change.position, boxSize)?.let { hit ->
                            if (hit !in selectedNodes) selectedNodes.add(hit)
                        }
                    },
                    onDragEnd = {
                        pointerPos = null
                        val seq = selectedNodes.joinToString("")
                        selectedNodes.clear()
                        if (seq.isNotEmpty()) onPatternComplete(seq)
                    },
                    onDragCancel = {
                        pointerPos = null
                        selectedNodes.clear()
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Draw lines between connected nodes
            if (selectedNodes.isNotEmpty()) {
                val path = Path()
                val first = nodeCenter(selectedNodes.first(), boxSize)
                path.moveTo(first.x, first.y)
                for (i in 1 until selectedNodes.size) {
                    val p = nodeCenter(selectedNodes[i], boxSize)
                    path.lineTo(p.x, p.y)
                }
                pointerPos?.let { path.lineTo(it.x, it.y) }
                drawPath(
                    path = path,
                    color = NoteXPalette.MiYellow,
                    style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Draw 3x3 dots
            for (i in 0..8) {
                val c = nodeCenter(i, boxSize)
                val active = i in selectedNodes
                if (active) {
                    drawCircle(
                        color = NoteXPalette.MiYellow.copy(alpha = 0.25f),
                        radius = 26f,
                        center = c
                    )
                }
                drawCircle(
                    color = if (active) NoteXPalette.MiYellow else Color(0xFF9CA3AF),
                    radius = if (active) 13f else 9f,
                    center = c
                )
            }
        }
    }
}

@Composable
fun NewFolderDialog(
    onCreate: (name: String, colorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = listOf("#FFAD08", "#E68900", "#10B981", "#EF4444", "#0560F7", "#8B5CF6", "#EC4899")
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
                        val c = parseHexColorOrNull(hex) ?: NoteXPalette.MiYellow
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
                        color = if (!asTask) NoteXPalette.MiYellow else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { asTask = false }
                    ) {
                        Text(
                            "Save as Note",
                            color = if (!asTask) NoteXPalette.MiCharcoal else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (asTask) NoteXPalette.MiYellow else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { asTask = true }
                    ) {
                        Text(
                            "Save as Task",
                            color = if (asTask) NoteXPalette.MiCharcoal else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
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
