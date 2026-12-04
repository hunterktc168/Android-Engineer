package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.DeliverableItem
import com.example.data.Gate
import com.example.data.GateTemplates
import com.example.data.LogKind
import com.example.data.PipelineRepository
import com.example.data.ProjectStatus
import com.example.ui.components.StatusPill
import com.example.ui.state.UiState
import com.example.ui.theme.LocalGateStatusColors
import com.example.ui.viewmodel.ProjectWorkspaceData
import com.example.ui.viewmodel.ProjectWorkspaceViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun ProjectDetailRoute(
    projectId: String,
    currentUserId: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val vm: ProjectWorkspaceViewModel = viewModel(
        key = "$currentUserId:$projectId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                ProjectWorkspaceViewModel(
                    repository = PipelineRepository(db),
                    projectId = projectId,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val uiState by vm.workspaceState.collectAsStateWithLifecycle()
    val isBusy by vm.isActionBusy.collectAsStateWithLifecycle()
    val inviteCode by vm.inviteCode.collectAsStateWithLifecycle()
    val auditBanner by vm.latestAuditBanner.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(vm) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(vm) {
        vm.deleted.collect {
            onBack?.invoke()
        }
    }

    ProjectWorkspaceScreen(
        uiState = uiState,
        currentUserId = currentUserId,
        isBusy = isBusy,
        inviteCode = inviteCode,
        auditBanner = auditBanner,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onSelectGate = vm::selectGate,
        onToggleDeliverable = vm::toggleDeliverable,
        onSaveDeliverableNote = vm::updateDeliverableNote,
        onAddDeliverable = vm::addDeliverable,
        onRunAudit = vm::runGateAudit,
        onAdvanceGate = vm::advanceGate,
        onAddLog = vm::addLog,
        onGenerateInvite = vm::generateInviteCode,
        onSaveHandoff = vm::saveHandoffSnapshot,
        onDeleteProject = vm::deleteProject,
        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectWorkspaceScreen(
    uiState: UiState<ProjectWorkspaceData>,
    currentUserId: String,
    isBusy: Boolean,
    inviteCode: String?,
    auditBanner: com.example.data.GateAuditResult?,
    snackbarHostState: SnackbarHostState,
    onBack: (() -> Unit)?,
    onSelectGate: (Int) -> Unit,
    onToggleDeliverable: (Gate, String) -> Unit,
    onSaveDeliverableNote: (Gate, String, String) -> Unit,
    onAddDeliverable: (Gate, String) -> Unit,
    onRunAudit: (Gate) -> Unit,
    onAdvanceGate: (com.example.data.Project, Gate) -> Unit,
    onAddLog: (com.example.data.Project, Int, LogKind, String, String) -> Unit,
    onGenerateInvite: (com.example.data.Project) -> Unit,
    onSaveHandoff: (com.example.data.Project, List<Gate>, List<com.example.data.ProjectLog>, String) -> Unit,
    onDeleteProject: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showInviteDialog by remember { mutableStateOf(false) }
    var showHandoffSheet by remember { mutableStateOf(false) }
    var showAddLogSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var editingDeliverable by remember { mutableStateOf<Pair<Gate, DeliverableItem>?>(null) }
    var newDeliverableTitle by remember { mutableStateOf("") }
    var logFilter by remember { mutableStateOf<LogKind?>(null) }

    val successData = (uiState as? UiState.Success)?.data

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = successData?.project?.name ?: "Project Workspace",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1
                        )
                        if (successData != null) {
                            Text(
                                text = "${successData.project.typeEnum().label} • Gate ${successData.project.currentGate}/5",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to pipeline"
                            )
                        }
                    }
                },
                actions = {
                    if (successData != null) {
                        IconButton(
                            onClick = { showInviteDialog = true },
                            modifier = Modifier.testTag("open_invite_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GroupAdd,
                                contentDescription = stringResource(R.string.invite_team)
                            )
                        }
                        IconButton(
                            onClick = { showHandoffSheet = true },
                            modifier = Modifier.testTag("open_handoff_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.IosShare,
                                contentDescription = stringResource(R.string.handoff)
                            )
                        }
                        if (successData.project.ownerId == currentUserId) {
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("delete_project_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete project"
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = uiState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            is UiState.Success -> {
                val data = uiState.data
                val project = data.project
                val activeGate = data.activeGate
                val statusColors = LocalGateStatusColors.current
                val isCompleted = project.statusEnum() == ProjectStatus.COMPLETED
                val isViewingCurrentGate = data.selectedGateIndex == project.currentGate && !isCompleted

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 1. Intake Telemetry Header
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusPill(
                                        text = project.typeEnum().label.uppercase(),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    StatusPill(
                                        text = project.budget,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    StatusPill(
                                        text = project.timeline,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    StatusPill(
                                        text = project.builder,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Market / Site: ${project.location}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Interactive 5-Gate Stepper
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    for (idx in 1..5) {
                                        val isGatePassed = isCompleted || idx < project.currentGate
                                        val isGateActive = !isCompleted && idx == project.currentGate
                                        val isSelected = idx == data.selectedGateIndex
                                        val pillBg = when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isGatePassed -> statusColors.passContainer
                                            isGateActive -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                        val pillFg = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isGatePassed -> statusColors.pass
                                            isGateActive -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Surface(
                                            color = pillBg,
                                            contentColor = pillFg,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onSelectGate(idx) }
                                                .testTag("gate_tab_$idx")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = "G$idx",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                                Text(
                                                    text = when {
                                                        isGatePassed -> "PASS"
                                                        isGateActive -> "OPEN"
                                                        else -> "WAIT"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Active Gate Audit & Deliverables
                    if (activeGate != null) {
                        val gateAudit = data.activeAudit ?: GateTemplates.auditGate(activeGate)
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Gate ${activeGate.gateIndex}: ${activeGate.title}",
                                                style = MaterialTheme.typography.titleLarge
                                            )
                                            Text(
                                                text = activeGate.exitRule,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            text = "${gateAudit.completedCount}/${gateAudit.totalCount}",
                                            containerColor = if (gateAudit.passed) statusColors.passContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (gateAudit.passed) statusColors.pass else MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    AnimatedVisibility(visible = auditBanner != null && auditBanner.gateIndex == activeGate.gateIndex) {
                                        val banner = auditBanner ?: gateAudit
                                        Surface(
                                            color = if (banner.passed) statusColors.passContainer else statusColors.blockedContainer,
                                            contentColor = if (banner.passed) statusColors.pass else statusColors.blocked,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = if (banner.passed) Icons.AutoMirrored.Outlined.FactCheck else Icons.Outlined.WarningAmber,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        text = if (banner.passed) {
                                                            "Gate ${banner.gateIndex} audit passed — ready to advance."
                                                        } else {
                                                            "Gate ${banner.gateIndex} blocked — missing deliverables:"
                                                        },
                                                        style = MaterialTheme.typography.labelLarge
                                                    )
                                                }
                                                banner.missingDeliverables.forEach { missing ->
                                                    Text(
                                                        text = "• ${missing.title}",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Deliverables Checklist
                                    activeGate.deliverables.forEach { item ->
                                        val canEdit = !isCompleted
                                        Surface(
                                            shape = MaterialTheme.shapes.medium,
                                            border = BorderStroke(
                                                1.dp,
                                                if (item.done) statusColors.pass.copy(alpha = 0.45f)
                                                else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clip(MaterialTheme.shapes.medium)
                                                .clickable(enabled = canEdit && !isBusy) {
                                                    onToggleDeliverable(activeGate, item.id)
                                                }
                                                .testTag("deliverable_${item.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = item.done,
                                                    onCheckedChange = if (canEdit && !isBusy) {
                                                        { onToggleDeliverable(activeGate, item.id) }
                                                    } else null
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                                                    )
                                                    if (item.notes.isNotBlank()) {
                                                        Text(
                                                            text = item.notes,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    if (item.updatedBy.isNotBlank()) {
                                                        Text(
                                                            text = "Updated by ${item.updatedBy}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                if (canEdit) {
                                                    IconButton(
                                                        onClick = { editingDeliverable = activeGate to item },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.EditNote,
                                                            contentDescription = "Edit deliverable note"
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Add Custom Deliverable
                                    if (!isCompleted && activeGate.deliverables.size < 15) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = newDeliverableTitle,
                                                onValueChange = { newDeliverableTitle = it },
                                                placeholder = { Text("Add exit deliverable...") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("new_deliverable_input")
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    if (newDeliverableTitle.isNotBlank()) {
                                                        onAddDeliverable(activeGate, newDeliverableTitle)
                                                        newDeliverableTitle = ""
                                                    }
                                                },
                                                enabled = newDeliverableTitle.isNotBlank() && !isBusy,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("add_deliverable_button")
                                            ) {
                                                Icon(Icons.Outlined.Add, contentDescription = "Add deliverable")
                                            }
                                        }
                                    }

                                    // Gate Action Bar (Audit & Advance)
                                    if (isViewingCurrentGate) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onRunAudit(activeGate) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("audit_gate_button")
                                            ) {
                                                Icon(Icons.AutoMirrored.Outlined.FactCheck, null, Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(stringResource(R.string.run_gate_audit))
                                            }
                                            Button(
                                                onClick = { onAdvanceGate(project, activeGate) },
                                                enabled = !isBusy,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("advance_gate_button")
                                            ) {
                                                Text(
                                                    if (project.currentGate >= 5) {
                                                        stringResource(R.string.complete_project)
                                                    } else {
                                                        stringResource(R.string.advance_gate)
                                                    }
                                                )
                                            }
                                        }
                                    } else if (isCompleted) {
                                        Surface(
                                            color = statusColors.passContainer,
                                            contentColor = statusColors.pass,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Outlined.Lock, null, Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "Project completed and locked. Open Handoff to share final state.",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Decisions, Assumptions & Change Log Header
                    item {
                        Column(
                            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Decisions & Change Log (${data.logs.size})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                OutlinedButton(
                                    onClick = { showAddLogSheet = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("open_add_log_button")
                                ) {
                                    Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Log Entry")
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = logFilter == null,
                                    onClick = { logFilter = null },
                                    label = { Text("All") }
                                )
                                LogKind.entries.forEach { kind ->
                                    FilterChip(
                                        selected = logFilter == kind,
                                        onClick = { logFilter = kind },
                                        label = { Text(kind.label) }
                                    )
                                }
                            }
                        }
                    }

                    val filteredLogs = data.logs.filter { logFilter == null || it.kindEnum() == logFilter }
                    if (filteredLogs.isEmpty()) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
                            ) {
                                Text(
                                    text = "No records logged yet. Capture key decisions, assumptions, open questions, or scope changes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredLogs, key = { it.id }) { log ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val (bg, fg) = when (log.kindEnum()) {
                                            LogKind.DECISION -> statusColors.passContainer to statusColors.pass
                                            LogKind.ASSUMPTION -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                                            LogKind.QUESTION -> statusColors.reviewContainer to statusColors.review
                                            LogKind.CHANGE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                        StatusPill(
                                            text = "G${log.gateIndex} ${log.kindEnum().label.uppercase()}",
                                            containerColor = bg,
                                            contentColor = fg
                                        )
                                        Text(
                                            text = log.authorName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = log.title,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    if (log.detail.isNotBlank()) {
                                        Text(
                                            text = log.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLogSheet && successData != null) {
        AddLogSheet(
            gateIndex = successData.selectedGateIndex,
            isBusy = isBusy,
            onDismiss = { showAddLogSheet = false },
            onSubmit = { kind, title, detail ->
                onAddLog(successData.project, successData.selectedGateIndex, kind, title, detail)
                showAddLogSheet = false
            }
        )
    }

    if (showInviteDialog && successData != null) {
        InviteTeamDialog(
            project = successData.project,
            currentUserId = currentUserId,
            inviteCode = inviteCode,
            isBusy = isBusy,
            onGenerateCode = { onGenerateInvite(successData.project) },
            onDismiss = { showInviteDialog = false },
            onCopied = onShowMessage
        )
    }

    if (showHandoffSheet && successData != null) {
        HandoffSheet(
            project = successData.project,
            gates = successData.gates,
            logs = successData.logs,
            handoffs = successData.handoffs,
            isBusy = isBusy,
            onArchiveSnapshot = { nextAction ->
                onSaveHandoff(successData.project, successData.gates, successData.logs, nextAction)
            },
            onCopied = onShowMessage,
            onDismiss = { showHandoffSheet = false }
        )
    }

    if (editingDeliverable != null) {
        val (gate, item) = editingDeliverable!!
        var noteText by remember(item.id) { mutableStateOf(item.notes) }
        AlertDialog(
            onDismissRequest = { editingDeliverable = null },
            title = { Text(item.title) },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Verification Notes / Link") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveDeliverableNote(gate, item.id, noteText)
                    editingDeliverable = null
                }) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingDeliverable = null }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Project?") },
            text = { Text("This permanently removes the project, all 5 gates, logs, and handoff snapshots for all team members.") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDeleteProject()
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
