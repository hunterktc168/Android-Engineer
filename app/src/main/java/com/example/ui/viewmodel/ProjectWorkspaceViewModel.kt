package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Gate
import com.example.data.GateAuditResult
import com.example.data.GateTemplates
import com.example.data.HandoffSnapshot
import com.example.data.LogKind
import com.example.data.PipelineRepository
import com.example.data.Project
import com.example.data.ProjectLog
import com.example.ui.state.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProjectWorkspaceData(
    val project: Project,
    val gates: List<Gate>,
    val logs: List<ProjectLog>,
    val handoffs: List<HandoffSnapshot>,
    val selectedGateIndex: Int,
    val activeGate: Gate?,
    val activeAudit: GateAuditResult?
)

class ProjectWorkspaceViewModel(
    private val repository: PipelineRepository,
    private val projectId: String,
    val currentUserId: String
) : ViewModel() {

    private val _selectedGateIndex = MutableStateFlow<Int?>(null)
    private val _isActionBusy = MutableStateFlow(false)
    val isActionBusy: StateFlow<Boolean> = _isActionBusy.asStateFlow()

    private val _inviteCode = MutableStateFlow<String?>(null)
    val inviteCode: StateFlow<String?> = _inviteCode.asStateFlow()

    private val _latestAuditBanner = MutableStateFlow<GateAuditResult?>(null)
    val latestAuditBanner: StateFlow<GateAuditResult?> = _latestAuditBanner.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _deleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val deleted: SharedFlow<Unit> = _deleted.asSharedFlow()

    private var didSyncMembers = false

    val workspaceState: StateFlow<UiState<ProjectWorkspaceData>> = combine(
        repository.observeProject(projectId, currentUserId),
        repository.observeGates(projectId, currentUserId),
        repository.observeLogs(projectId, currentUserId),
        repository.observeHandoffs(projectId, currentUserId),
        _selectedGateIndex
    ) { project, gates, logs, handoffs, userSelectedGate ->
        if (project == null) {
            UiState.Error("Project not found or access removed")
        } else {
            val activeIdx = (userSelectedGate ?: project.currentGate).coerceIn(1, 5)
            val gateDoc = gates.firstOrNull { it.gateIndex == activeIdx }
            val audit = gateDoc?.let { GateTemplates.auditGate(it) }

            if (!didSyncMembers && (logs.any { it.memberUids != project.memberUids } ||
                    handoffs.any { it.memberUids != project.memberUids })
            ) {
                didSyncMembers = true
                viewModelScope.launch {
                    repository.syncMemberUidsOnLogsAndHandoffs(project, logs, handoffs)
                }
            }

            UiState.Success(
                ProjectWorkspaceData(
                    project = project,
                    gates = gates,
                    logs = logs,
                    handoffs = handoffs,
                    selectedGateIndex = activeIdx,
                    activeGate = gateDoc,
                    activeAudit = audit
                )
            )
        }
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing workspace for $projectId", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load project workspace"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    fun selectGate(gateIndex: Int) {
        _selectedGateIndex.value = gateIndex.coerceIn(1, 5)
        _latestAuditBanner.value = null
    }

    fun toggleDeliverable(gate: Gate, deliverableId: String) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.toggleDeliverable(projectId, gate, deliverableId)
            _isActionBusy.value = false
            result.onFailure {
                _messages.emit(it.localizedMessage ?: "Failed to update deliverable")
            }
        }
    }

    fun updateDeliverableNote(gate: Gate, deliverableId: String, notes: String) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.toggleDeliverable(projectId, gate, deliverableId, updatedNotes = notes)
            _isActionBusy.value = false
            result.onSuccess {
                _messages.emit("Verification note saved")
            }.onFailure {
                _messages.emit(it.localizedMessage ?: "Failed to save note")
            }
        }
    }

    fun addDeliverable(gate: Gate, title: String) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.addDeliverable(projectId, gate, title)
            _isActionBusy.value = false
            result.onSuccess {
                _messages.emit("Exit deliverable added to Gate ${gate.gateIndex}")
            }.onFailure {
                _messages.emit(it.localizedMessage ?: "Could not add deliverable")
            }
        }
    }

    fun runGateAudit(gate: Gate) {
        val audit = GateTemplates.auditGate(gate)
        _latestAuditBanner.value = audit
    }

    fun advanceGate(project: Project, currentGateDoc: Gate) {
        val audit = GateTemplates.auditGate(currentGateDoc)
        if (!audit.passed) {
            _latestAuditBanner.value = audit
            viewModelScope.launch {
                _messages.emit("Gate ${currentGateDoc.gateIndex} audit failed: ${audit.missingDeliverables.size} item(s) missing")
            }
            return
        }
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.advanceGate(project, currentGateDoc)
            _isActionBusy.value = false
            result.onSuccess {
                _latestAuditBanner.value = null
                val next = (project.currentGate + 1).coerceAtMost(5)
                if (project.currentGate >= 5) {
                    _messages.emit("Gate 5 passed — Project marked Completed")
                } else {
                    _selectedGateIndex.value = next
                    _messages.emit("Gate ${project.currentGate} passed — Advanced to Gate $next")
                }
            }.onFailure {
                _messages.emit(it.localizedMessage ?: "Could not advance gate")
            }
        }
    }

    fun addLog(project: Project, gateIndex: Int, kind: LogKind, title: String, detail: String) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.addLog(project, gateIndex, kind, title, detail)
            _isActionBusy.value = false
            result.onSuccess {
                _messages.emit("${kind.label} logged on Gate $gateIndex")
            }.onFailure {
                _messages.emit(it.localizedMessage ?: "Could not save log entry")
            }
        }
    }

    fun generateInviteCode(project: Project) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.createInviteCode(project)
            _isActionBusy.value = false
            result.onSuccess { code ->
                _inviteCode.value = code
            }.onFailure {
                _messages.emit(it.localizedMessage ?: "Could not generate invite code")
            }
        }
    }

    fun saveHandoffSnapshot(
        project: Project,
        gates: List<Gate>,
        logs: List<ProjectLog>,
        nextAction: String
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.saveHandoffSnapshot(project, gates, logs, nextAction)
            _isActionBusy.value = false
            result.onSuccess {
                _messages.emit("PROJECT STATE handoff archived to cloud")
            }.onFailure {
                _messages.emit(it.localizedMessage ?: "Could not archive handoff")
            }
        }
    }

    fun deleteProject() {
        viewModelScope.launch {
            _isActionBusy.value = true
            val result = repository.deleteProject(projectId)
            _isActionBusy.value = false
            result.onSuccess {
                _deleted.emit(Unit)
            }.onFailure {
                _messages.emit(it.localizedMessage ?: "Could not delete project")
            }
        }
    }

    private companion object {
        const val TAG = "WorkspaceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
