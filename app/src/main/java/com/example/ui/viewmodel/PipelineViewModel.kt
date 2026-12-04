package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PipelineRepository
import com.example.data.Project
import com.example.data.ProjectStatus
import com.example.data.ProjectType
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PipelineFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed")
}

class PipelineViewModel(
    private val repository: PipelineRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(PipelineFilter.ALL)
    val selectedFilter: StateFlow<PipelineFilter> = _selectedFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<PipelineEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PipelineEvent> = _events.asSharedFlow()

    private val allProjectsState: StateFlow<UiState<List<Project>>> =
        repository.observeProjects(currentUserId)
            .map<List<Project>, UiState<List<Project>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing projects", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load projects"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val projectsState: StateFlow<UiState<List<Project>>> = combine(
        allProjectsState,
        _selectedFilter
    ) { state, filter ->
        when (state) {
            is UiState.Success -> {
                val filtered = when (filter) {
                    PipelineFilter.ALL -> state.data
                    PipelineFilter.ACTIVE -> state.data.filter { it.statusEnum() == ProjectStatus.ACTIVE }
                    PipelineFilter.COMPLETED -> state.data.filter { it.statusEnum() == ProjectStatus.COMPLETED }
                }
                UiState.Success(filtered)
            }
            else -> state
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    val totalCounts: StateFlow<Pair<Int, Int>> = allProjectsState.map { state ->
        if (state is UiState.Success) {
            val active = state.data.count { it.statusEnum() == ProjectStatus.ACTIVE }
            val completed = state.data.count { it.statusEnum() == ProjectStatus.COMPLETED }
            active to completed
        } else 0 to 0
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = 0 to 0
    )

    fun selectFilter(filter: PipelineFilter) {
        _selectedFilter.value = filter
    }

    fun createProject(
        name: String,
        type: ProjectType,
        location: String,
        budget: String,
        timeline: String,
        builder: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createProjectWithIntake(
                name = name,
                projectType = type,
                location = location,
                budget = budget,
                timeline = timeline,
                builder = builder
            )
            _isBusy.value = false
            result.onSuccess { newProjectId ->
                _events.emit(PipelineEvent.OpenProject(newProjectId, "Project seeded at Gate 1"))
            }.onFailure { err ->
                _events.emit(PipelineEvent.Message(err.localizedMessage ?: "Could not create project"))
            }
        }
    }

    fun joinProjectByCode(code: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinProjectByInvite(code)
            _isBusy.value = false
            result.onSuccess { joinedId ->
                _events.emit(PipelineEvent.OpenProject(joinedId, "Joined shared project"))
            }.onFailure { err ->
                _events.emit(PipelineEvent.Message(err.localizedMessage ?: "Could not join project"))
            }
        }
    }

    private companion object {
        const val TAG = "PipelineVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

sealed interface PipelineEvent {
    data class OpenProject(val projectId: String, val message: String) : PipelineEvent
    data class Message(val text: String) : PipelineEvent
}
