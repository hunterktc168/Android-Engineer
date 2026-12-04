package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Gate
import com.example.data.GateTemplates
import com.example.data.HandoffSnapshot
import com.example.data.LogKind
import com.example.data.Project
import com.example.data.ProjectLog
import com.example.ui.theme.MonoCodeBlockStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddLogSheet(
    gateIndex: Int,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (kind: LogKind, title: String, detail: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var kind by remember { mutableStateOf(LogKind.DECISION) }
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Log Gate $gateIndex Record",
                style = MaterialTheme.typography.headlineSmall
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LogKind.entries.forEach { option ->
                    FilterChip(
                        selected = kind == option,
                        onClick = { kind = option },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("log_kind_${option.key}")
                    )
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; error = null },
                label = {
                    Text(
                        when (kind) {
                            LogKind.CHANGE -> "New Fact / Scope Change"
                            LogKind.QUESTION -> "Open Question"
                            LogKind.ASSUMPTION -> "Assumption"
                            LogKind.DECISION -> "Decision"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("log_title_input")
            )
            OutlinedTextField(
                value = detail,
                onValueChange = { detail = it },
                label = {
                    Text(
                        if (kind == LogKind.CHANGE) {
                            "Rebuilt Plan & Remaining Assumptions"
                        } else {
                            "Reasoning / Evidence"
                        }
                    )
                },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("log_detail_input")
            )
            if (error != null) {
                Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            error = "Title cannot be empty."
                        } else {
                            onSubmit(kind, title.trim(), detail.trim())
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("log_submit_button")
                ) {
                    Text("Save Record")
                }
            }
        }
    }
}

@Composable
fun InviteTeamDialog(
    project: Project,
    currentUserId: String,
    inviteCode: String?,
    isBusy: Boolean,
    onGenerateCode: () -> Unit,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit
) {
    val context = LocalContext.current
    val isOwner = project.ownerId == currentUserId

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Team Collaboration") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Members (${project.memberUids.size}/20):",
                    style = MaterialTheme.typography.labelLarge
                )
                project.memberNames.values.forEach { memberName ->
                    Text(
                        text = "• $memberName",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (inviteCode != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "INVITE CODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = inviteCode,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                copyText(context, "GateLine Invite", inviteCode)
                                onCopied("Invite code copied")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = {
                                shareText(
                                    context,
                                    "Join ${project.name} on GateLine",
                                    "Join our 5-gate pipeline '${project.name}' on GateLine using invite code: $inviteCode"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Share, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                } else if (isOwner) {
                    Text(
                        text = "Generate an 8-character invite code so teammates can join and audit gates in real time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Only the project owner can generate new invite codes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (inviteCode == null && isOwner) {
                Button(
                    onClick = onGenerateCode,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("generate_invite_button")
                ) {
                    if (isBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Generate Code")
                }
            } else {
                Button(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandoffSheet(
    project: Project,
    gates: List<Gate>,
    logs: List<ProjectLog>,
    handoffs: List<HandoffSnapshot>,
    isBusy: Boolean,
    onArchiveSnapshot: (String) -> Unit,
    onCopied: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nextAction by remember {
        mutableStateOf("Verify Gate ${project.currentGate} exit deliverables with team.")
    }
    val stateBlock = remember(project, gates, logs, nextAction) {
        GateTemplates.buildHandoffBlock(project, gates, logs, nextAction)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Project State Handoff", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = nextAction,
                onValueChange = { nextAction = it },
                label = { Text("Next Action for Receiving Lead") },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("handoff_next_action_input")
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text(
                    text = stateBlock,
                    style = MonoCodeBlockStyle,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        copyText(context, "PROJECT STATE", stateBlock)
                        onCopied("PROJECT STATE copied to clipboard")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("handoff_copy_button")
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    onClick = {
                        shareText(context, "${project.name} Handoff", stateBlock)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Outlined.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
            Button(
                onClick = { onArchiveSnapshot(nextAction) },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("handoff_archive_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Archive, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save Handoff Snapshot")
                }
            }

            if (handoffs.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("Archived Snapshots (${handoffs.size})", style = MaterialTheme.typography.titleMedium)
                handoffs.take(3).forEach { snap ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "G${snap.gateIndex} • By ${snap.createdByName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Next: ${snap.nextAction}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}
